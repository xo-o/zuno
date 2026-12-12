import { randomUUID } from "node:crypto";
import { and, asc, desc, eq, inArray, isNull, sql, type SQL } from "drizzle-orm";
import { attachment, conversation, conversationDraft, message, roleplay, course, courseLesson } from "../db/app-schema.js";
import { db } from "../db/index.js";
import {
  describeAttachment,
  filesForTurn,
  loadImageFiles,
  recentImages,
  type AttachmentRow,
} from "./attachments.js";
import type { GeminiTurn } from "./gemini.js";
import { stripLangTags } from "./bilingual-tts.js";
import { getProfileForLanguage, updateProfile, type LearnerProfile } from "./profile.js";
import { DEFAULT_LESSONS_PER_COURSE, generateOpening, generateReply, type ConversationContext } from "./tutor.js";

export type ConversationRow = typeof conversation.$inferSelect;

export const DEFAULT_FREE_TALK_TITLE = "Free Talk";

/** Keeps the tutor's context window bounded on long conversations. */
const HISTORY_LIMIT = 30;

export async function findConversation(userId: string, id: string) {
  return db.query.conversation.findFirst({
    where: and(eq(conversation.id, id), eq(conversation.userId, userId)),
  });
}

export async function listMessages(conversationId: string) {
  return db.query.message.findMany({
    where: eq(message.conversationId, conversationId),
    orderBy: [asc(message.createdAt)],
    with: { attachments: { orderBy: [asc(attachment.createdAt)] } },
  });
}

/** Fetches only the most recent [limit] messages in chronological order for fast tutor turns. */
export async function listRecentMessages(conversationId: string, limit = HISTORY_LIMIT) {
  const recentDesc = await db.query.message.findMany({
    where: eq(message.conversationId, conversationId),
    orderBy: [desc(message.createdAt)],
    limit,
    with: { attachments: { orderBy: [asc(attachment.createdAt)] } },
  });
  return recentDesc.reverse();
}

export type MessageWithAttachments = Awaited<ReturnType<typeof listMessages>>[number];

export async function conversationIdsWhere(where: SQL | undefined) {
  const rows = await db.select({ id: conversation.id }).from(conversation).where(where);
  return rows.map((row) => row.id);
}

export async function contextFor(row: ConversationRow): Promise<ConversationContext> {
  if (row.kind === "roleplay" && row.roleplayId) {
    const rp = await db.query.roleplay.findFirst({ where: eq(roleplay.id, row.roleplayId) });
    if (rp) return { kind: "roleplay", scenario: rp.scenario, userRole: rp.userRole, aiRole: rp.aiRole, setting: rp.setting };
  }
  if (row.kind === "lesson" && row.lessonId && row.courseId) {
    const [lesson, parent] = await Promise.all([
      db.query.courseLesson.findFirst({ where: eq(courseLesson.id, row.lessonId) }),
      db.query.course.findFirst({
        where: eq(course.id, row.courseId),
        with: { lessons: { columns: { id: true } } },
      }),
    ]);
    if (lesson && parent) {
      return {
        kind: "lesson",
        courseTitle: parent.title,
        lessonTitle: lesson.title,
        objective: lesson.objective,
        position: lesson.position,
        total: parent.lessons.length || DEFAULT_LESSONS_PER_COURSE,
        material: parent.material,
      };
    }
  }
  return row.levelCheck ? { kind: "levelcheck" } : { kind: "freetalk" };
}

/** Bumps parent topic/roleplay (and existing conversation) so they float to the top of "Recent sessions". */
async function touch(row: ConversationRow, isNew = false) {
  const now = sql`now()`;
  if (!isNew) {
    await db.update(conversation).set({ updatedAt: now }).where(eq(conversation.id, row.id));
  }
  if (row.courseId) await db.update(course).set({ updatedAt: now }).where(eq(course.id, row.courseId));
  if (row.roleplayId) await db.update(roleplay).set({ updatedAt: now }).where(eq(roleplay.id, row.roleplayId));
}

export async function createConversation(
  values: Omit<typeof conversation.$inferInsert, "id"> & { id?: string },
  profile: LearnerProfile,
  options: { withOpening: boolean },
) {
  const id = values.id ?? randomUUID();
  const [row] = await db.insert(conversation).values({ ...values, id }).returning();
  if (options.withOpening) {
    const opening = await generateOpening(await contextFor(row), profile, row.tutorId);
    await db.insert(message).values({
      id: randomUUID(),
      conversationId: row.id,
      role: "assistant",
      text: stripLangTags(opening.reply) || opening.reply,
      translation: stripLangTags(opening.translation).trim() || null,
      glossary: opening.glossary,
      metadata: opening.suggestedReplies.length > 0 ? { suggestedReplies: opening.suggestedReplies } : null,
    });
  }
  await touch(row, true);
  return row;
}

/**
 * Idempotently finds or creates a Free Talk / AI Friend conversation for a client-generated UUID.
 * Used by lazy draft creation so opening a chat takes 0 ms and persistence happens atomically on first action.
 */
export async function ensureFreeTalkConversation(options: {
  id: string;
  userId: string;
  language: string;
  tutorId: string | null;
  levelCheck?: boolean;
}): Promise<ConversationRow> {
  const existing = await findConversation(options.userId, options.id);
  if (existing) return existing;

  const [inserted] = await db
    .insert(conversation)
    .values({
      id: options.id,
      userId: options.userId,
      kind: "freetalk",
      title: options.levelCheck ? "Level check" : DEFAULT_FREE_TALK_TITLE,
      titleEdited: Boolean(options.levelCheck),
      levelCheck: Boolean(options.levelCheck),
      language: options.language,
      tutorId: options.tutorId,
    })
    .onConflictDoNothing({ target: conversation.id })
    .returning();

  if (inserted) return inserted;

  const afterConflict = await findConversation(options.userId, options.id);
  if (afterConflict) return afterConflict;
  throw new Error("Conversation ID conflict");
}

/**
 * Builds the tutor's view of the conversation. Files shared earlier appear as their digest
 * text; the most recent images are resent as pixels; new files are sent in full.
 * Excludes non-dialogue UI cards such as `call_summary`.
 */
export async function buildTurns(recent: MessageWithAttachments[], text: string, attachments: AttachmentRow[]) {
  const dialogue = recent.filter((m) => m.kind !== "call_summary");
  const resent = await loadImageFiles(recentImages(dialogue.flatMap((m) => m.attachments)));
  const turns: GeminiTurn[] = dialogue.map((m) => {
    const notes = m.attachments.map(describeAttachment);
    return {
      role: m.role === "user" ? "user" : "model",
      text: [...notes, m.text].filter(Boolean).join("\n") || "(sent an attachment)",
      files: m.attachments.map((a) => resent.get(a.id)).filter((file) => file !== undefined),
    };
  });
  const current = await filesForTurn(attachments);
  turns.push({
    role: "user",
    text: [...current.notes, text || "(The learner shared this without a message.)"].join("\n"),
    files: current.files,
  });
  // Gemini requires the conversation to start with a user turn.
  if (turns[0]?.role === "model") turns.unshift({ role: "user", text: "(The learner opened the conversation.)" });
  return turns;
}

/** Stores the learner's turn, asks the tutor for a reply and applies lesson completion. */
export async function sendUserMessage(
  row: ConversationRow,
  profile: LearnerProfile,
  text: string,
  viaVoice: boolean,
  attachments: AttachmentRow[] = [],
  options?: { preloadedHistory?: MessageWithAttachments[]; isNewConversation?: boolean },
) {
  const [effectiveProfile, history, context] = await Promise.all([
    row.language !== profile.targetLanguage
      ? getProfileForLanguage(row.userId, row.language)
      : Promise.resolve(profile),
    options?.preloadedHistory !== undefined
      ? Promise.resolve(options.preloadedHistory)
      : options?.isNewConversation
        ? Promise.resolve([] as MessageWithAttachments[])
        : listRecentMessages(row.id, HISTORY_LIMIT),
    contextFor(row),
  ]);
  const turns = await buildTurns(history.slice(-HISTORY_LIMIT), text, attachments);

  const needsTitle = row.kind === "freetalk" && !row.titleEdited && row.title === DEFAULT_FREE_TALK_TITLE;
  const reply = await generateReply({
    context,
    profile: effectiveProfile,
    history: turns,
    needsTitle,
    withAttachments: attachments.length > 0,
    tutorId: row.tutorId,
  });

  const userMetadata: Record<string, unknown> | null =
    reply.feedbackKind !== "none"
      ? { feedbackKind: reply.feedbackKind }
      : null;
  const assistantMetadata: Record<string, unknown> = {};
  if (reply.suggestedReplies.length > 0) {
    assistantMetadata.suggestedReplies = reply.suggestedReplies;
  }
  if (reply.learningCard) {
    assistantMetadata.learningCard = reply.learningCard;
  }
  if (reply.practiceBridge.length > 0) {
    assistantMetadata.practiceBridge = reply.practiceBridge;
  }

  const nextTitle = needsTitle ? reply.title.trim() : "";

  const { userMessage, assistantMessage, linked, updated } = await db.transaction(async (tx) => {
    const [userMessage, assistantMessage] = await tx
      .insert(message)
      .values([
        {
          id: randomUUID(),
          conversationId: row.id,
          role: "user",
          text,
          feedback: reply.feedback.trim() || null,
          viaVoice,
          metadata: userMetadata,
          createdAt: sql`now()`,
        },
        {
          id: randomUUID(),
          conversationId: row.id,
          role: "assistant",
          text: stripLangTags(reply.reply) || reply.reply,
          translation: stripLangTags(reply.translation).trim() || null,
          glossary: reply.glossary,
          contextNote: attachments.length ? reply.contextNote.trim() || null : null,
          metadata: Object.keys(assistantMetadata).length > 0 ? assistantMetadata : null,
          createdAt: sql`now() + interval '1 millisecond'`,
        },
      ])
      .returning();

    const convSet: Record<string, unknown> = { updatedAt: sql`now()` };
    if (nextTitle && !row.titleEdited) convSet.title = nextTitle;
    if (row.unreadCount > 0) {
      convSet.unreadCount = 0;
      convSet.lastReadAt = new Date();
    }

    const [linked, updatedRows] = await Promise.all([
      attachments.length
        ? tx
            .update(attachment)
            .set({ messageId: userMessage.id, conversationId: row.id })
            .where(
              and(
                inArray(
                  attachment.id,
                  attachments.map((a) => a.id),
                ),
                isNull(attachment.messageId),
              ),
            )
            .returning()
        : Promise.resolve([] as AttachmentRow[]),
      tx.update(conversation).set(convSet).where(eq(conversation.id, row.id)).returning(),
      tx.delete(conversationDraft).where(eq(conversationDraft.conversationId, row.id)),
      ...(row.courseId
        ? [tx.update(course).set({ updatedAt: sql`now()` }).where(eq(course.id, row.courseId))]
        : []),
      ...(row.roleplayId
        ? [tx.update(roleplay).set({ updatedAt: sql`now()` }).where(eq(roleplay.id, row.roleplayId))]
        : []),
    ]);

    return { userMessage, assistantMessage, linked, updated: updatedRows[0] ?? row };
  });

  let lessonCompleted = false;
  if (row.kind === "lesson" && row.lessonId && reply.objectiveMet) {
    const done = await db
      .update(courseLesson)
      .set({ completedAt: new Date() })
      .where(and(eq(courseLesson.id, row.lessonId), isNull(courseLesson.completedAt)))
      .returning();
    lessonCompleted = done.length > 0;
  }

  // A level check ends once the tutor has assessed the learner: that becomes their level for this language.
  let levelAssessed: string | null = null;
  if (row.levelCheck && reply.assessedLevel && row.language === profile.targetLanguage) {
    await updateProfile(row.userId, { level: reply.assessedLevel, markLevelChecked: true });
    levelAssessed = reply.assessedLevel;
  }

  const ordered = attachments.map((a) => linked.find((l) => l.id === a.id) ?? a);
  return {
    userMessage: { ...userMessage, attachments: ordered },
    assistantMessage: { ...assistantMessage, attachments: [] as AttachmentRow[] },
    conversation: updated,
    lessonCompleted,
    levelAssessed,
    suggestedReplies: reply.suggestedReplies ?? [],
  };
}

/** Saves turns spoken in a realtime voice session (already answered by the voice agent). */
export async function appendTranscript(row: ConversationRow, turns: { role: "user" | "assistant"; text: string }[]) {
  if (turns.length === 0) return [];
  const rows = await db
    .insert(message)
    .values(
      turns.map((turn, index) => ({
        id: randomUUID(),
        conversationId: row.id,
        role: turn.role,
        text: turn.text,
        viaVoice: true,
        createdAt: sql`now() + make_interval(secs => ${index / 1000})`,
      })),
    )
    .returning();
  await touch(row);
  return rows;
}
