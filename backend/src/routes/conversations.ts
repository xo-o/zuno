import { randomBytes, randomUUID } from "node:crypto";
import { and, desc, eq, exists, isNotNull, isNull, sql } from "drizzle-orm";
import { Hono } from "hono";
import { HTTPException } from "hono/http-exception";
import { z } from "zod";
import { chatReminder, chatReport, conversation, conversationDraft, message, roleplay, course, vocabPhrase } from "../db/app-schema.js";
import { db } from "../db/index.js";
import {
  appendTranscript,
  createConversation,
  DEFAULT_FREE_TALK_TITLE,
  ensureFreeTalkConversation,
  findConversation,
  listMessages,
  listRecentMessages,
  sendUserMessage,
} from "../lib/conversations.js";
import { attachmentsForSend, collectConversationFiles, MAX_ATTACHMENTS_PER_MESSAGE } from "../lib/attachments.js";
import { recordPracticeActivity } from "../lib/activity.js";
import { sendEmail } from "../lib/email.js";
import { cancelJob, enqueue, pollSoon } from "../lib/jobs.js";
import { parseBody, rateLimit, requireAuth, type AuthEnv } from "../lib/http.js";
import { CHAT_REMINDER_JOB, onCourseCompleted } from "../lib/notifications.js";
import { getProfile, getProfileForLanguage } from "../lib/profile.js";
import { serializeConversation, serializeMessage, serializeMessages, shareUrlOf, courseProgressLabel } from "../lib/serializers.js";
import { putObjectBytes } from "../lib/storage.js";
import {
  evaluatePronunciationVoiceNote,
  explainGrammar,
  explainMessageStructured,
  generateCallCoachingNotes,
  generateTypingHint,
  sanitizePracticeBridge,
  translateMessageText,
} from "../lib/tutor.js";
import { resolveTutor, TUTOR_IDS } from "../lib/voices.js";
import { resolveRequestLang, uiT } from "../lib/ui-copy.js";
import { normalizeVocabPhrase, sanitizeExtractedPhrase } from "./vocabulary.js";

const uuidSchema = z.string().uuid();

export const createConversationSchema = z.object({
  /** Optional client-generated UUID for instant lazy-draft persistence (idempotent per user). */
  id: uuidSchema.optional(),
  kind: z.literal("freetalk").default("freetalk"),
  /** "Find my level": the tutor runs a short level check and sets the learner's level. */
  levelCheck: z.boolean().default(false),
  /** Optional Messages AI Friend persona id (scoped to this conversation; null uses Home Zuno Free Talk). */
  tutorId: z.enum(TUTOR_IDS).optional(),
});
export const sendMessageSchema = z
  .object({
    text: z.string().trim().max(1000).default(""),
    viaVoice: z.boolean().optional(),
    attachmentIds: z.array(z.string().min(1).max(64)).max(MAX_ATTACHMENTS_PER_MESSAGE).default([]),
    /**
     * When sending the first message on a lazy local draft chat, atomically creates the conversation
     * with `:id` in the same HTTP roundtrip (zero extra RTT).
     */
    createIfMissing: z
      .object({
        tutorId: z.enum(TUTOR_IDS).nullable().optional(),
      })
      .optional(),
  })
  .refine((body) => body.text.length > 0 || body.attachmentIds.length > 0, {
    message: "Write a message or attach a file",
    path: ["text"],
  });
const transcriptSchema = z.object({
  turns: z
    .array(z.object({ role: z.enum(["user", "assistant"]), text: z.string().trim().min(1).max(2000) }))
    .max(200),
});
const callSummarySchema = z.object({
  durationSec: z.number().int().min(0).max(36_000),
  isVideo: z.boolean().default(false),
  tipsCount: z.number().int().min(0).max(50).optional(),
  turns: z
    .array(z.object({ role: z.enum(["user", "assistant"]), text: z.string().trim().min(1).max(2000) }))
    .max(80)
    .optional(),
});
const hintSchema = z.object({
  text: z.string().trim().min(1).max(300),
  lastMessage: z.string().trim().max(600).optional(),
  isAiFriend: z.boolean().optional(),
});

const VOICE_NOTE_MIMES: Record<string, string> = {
  "audio/mp4": "m4a",
  "audio/m4a": "m4a",
  "audio/x-m4a": "m4a",
  "audio/aac": "aac",
  "audio/wav": "wav",
  "audio/x-wav": "wav",
  "audio/webm": "webm",
  "audio/ogg": "ogg",
};
const MAX_VOICE_NOTE_BYTES = 5 * 1024 * 1024;
const voiceNoteLimit = rateLimit({ windowMs: 60_000, max: 20 });

function isAiFriendRow(row: { kind: string; tutorId: string | null | undefined }): boolean {
  return row.kind === "freetalk" && Boolean(row.tutorId && row.tutorId.trim());
}

async function listSavedNormalizedPhrases(userId: string, language: string): Promise<string[]> {
  const rows = await db
    .select({ phrase: vocabPhrase.phrase, normalizedPhrase: vocabPhrase.normalizedPhrase })
    .from(vocabPhrase)
    .where(and(eq(vocabPhrase.userId, userId), eq(vocabPhrase.language, language)));
  const set = new Set<string>();
  for (const r of rows) {
    const norm = r.normalizedPhrase?.trim() || normalizeVocabPhrase(r.phrase);
    if (norm) set.add(norm);
  }
  return [...set];
}
const updateSchema = z
  .object({
    title: z.string().trim().min(1).max(80).optional(),
    pinned: z.boolean().optional(),
  })
  .refine((body) => body.title !== undefined || body.pinned !== undefined, { message: "Nothing to update" });
const shareSchema = z.object({ visibility: z.enum(["private", "public"]) });
const reportSchema = z.object({
  reason: z.enum(["wrong_correction", "wrong_language_level", "offensive", "unsafe", "other"]),
  details: z.string().trim().max(1000).optional(),
});
const reminderSchema = z.object({ remindAt: z.iso.datetime({ offset: true }) });
const draftSchema = z.object({
  text: z.string().max(4000).default(""),
  attachmentIds: z.array(z.string().min(1).max(64)).max(MAX_ATTACHMENTS_PER_MESSAGE).default([]),
});

async function requireConversation(userId: string, id: string) {
  const row = await findConversation(userId, id);
  if (!row) throw new HTTPException(404, { message: "Conversation not found" });
  return row;
}

const chatLimit = rateLimit({ windowMs: 60_000, max: 30 });
const hintLimit = rateLimit({ windowMs: 60_000, max: 40 });
const reportLimit = rateLimit({ windowMs: 60 * 60_000, max: 10 });

/** Latest pin time among a topic's or roleplay's conversations (pinning a lesson pins its topic row). */
function latestPin(rows: { pinnedAt: Date | null }[]) {
  return rows.reduce<Date | null>((latest, row) => (row.pinnedAt && (!latest || row.pinnedAt > latest) ? row.pinnedAt : latest), null);
}

export const conversationRoutes = new Hono<AuthEnv>()
  .use(requireAuth)
  /**
   * Drawer sessions for the current learning language: Free Talk threads plus one row per topic and
   * roleplay. Pinned rows come first (latest pin first), then the rest by latest activity.
   */
  .get("/recent", async (c) => {
    const userId = c.get("user").id;
    const limit = Math.min(Number(c.req.query("limit")) || 20, 50);
    const profile = await getProfile(userId);
    const { targetLanguage } = profile;
    const lang = resolveRequestLang(c, profile.nativeLanguage);
    const [freeTalks, courses, roleplays, pinnedChildren] = await Promise.all([
      db.query.conversation.findMany({
        // Home Free Talk threads only (tutorId IS NULL) that have at least 1 message.
        // AI Friend social threads live strictly in Messages (`GET /api/messages/overview`).
        where: and(
          eq(conversation.userId, userId),
          eq(conversation.kind, "freetalk"),
          isNull(conversation.tutorId),
          eq(conversation.language, targetLanguage),
          exists(db.select({ id: message.id }).from(message).where(eq(message.conversationId, conversation.id))),
        ),
        orderBy: [desc(conversation.updatedAt)],
        limit: limit + 20,
      }),
      db.query.course.findMany({
        where: and(eq(course.userId, userId), eq(course.language, targetLanguage)),
        with: { lessons: true },
        orderBy: [desc(course.updatedAt)],
        limit: limit + 20,
      }),
      db.query.roleplay.findMany({
        where: and(eq(roleplay.userId, userId), eq(roleplay.language, targetLanguage)),
        orderBy: [desc(roleplay.updatedAt)],
        limit: limit + 20,
      }),
      db
        .select({ courseId: conversation.courseId, roleplayId: conversation.roleplayId, id: conversation.id, pinnedAt: conversation.pinnedAt })
        .from(conversation)
        .where(and(eq(conversation.userId, userId), isNotNull(conversation.pinnedAt), sql`${conversation.kind} <> 'freetalk'`)),
    ]);

    const sessions = [
      ...freeTalks.map((row) => ({
        kind: "freetalk",
        id: row.id,
        conversationId: row.id,
        title: row.title,
        meta: uiT(lang, "sessionFreeTalk"),
        unread: row.unreadCount > 0,
        at: row.updatedAt,
        pinnedAt: row.pinnedAt,
      })),
      ...courses.map((row) => {
        const pins = pinnedChildren.filter((child) => child.courseId === row.id);
        return {
          kind: "course",
          id: row.id,
          conversationId: pins[0]?.id ?? null,
          title: row.title,
          meta: uiT(lang, "sessionCoursePrefix", { detail: courseProgressLabel(row.lessons, lang) }),
          unread: false,
          at: row.updatedAt,
          pinnedAt: latestPin([...pins, { pinnedAt: row.pinnedAt }]),
        };
      }),
      ...roleplays.map((row) => {
        const pins = pinnedChildren.filter((child) => child.roleplayId === row.id);
        return {
          kind: "roleplay",
          id: row.id,
          conversationId: pins[0]?.id ?? null,
          title: row.title,
          meta: uiT(lang, "sessionRoleplay"),
          unread: false,
          at: row.updatedAt,
          pinnedAt: latestPin([...pins, { pinnedAt: row.pinnedAt }]),
        };
      }),
    ];
    const pinned = sessions
      .filter((s) => s.pinnedAt)
      .sort((a, b) => b.pinnedAt!.getTime() - a.pinnedAt!.getTime());
    const rest = sessions
      .filter((s) => !s.pinnedAt)
      .sort((a, b) => b.at.getTime() - a.at.getTime())
      .slice(0, limit);

    return c.json({
      sessions: [...pinned, ...rest].map(({ at, pinnedAt, ...row }) => ({
        ...row,
        pinned: pinnedAt !== null,
        pinnedAt: pinnedAt?.toISOString() ?? null,
        updatedAt: at.toISOString(),
      })),
    });
  })
  .post("/", async (c) => {
    const userId = c.get("user").id;
    const body = await parseBody(c, createConversationSchema);
    const profile = await getProfile(userId);
    let row;
    if (body.id) {
      try {
        row = await ensureFreeTalkConversation({
          id: body.id,
          userId,
          language: profile.targetLanguage,
          tutorId: body.tutorId ?? null,
          levelCheck: body.levelCheck,
        });
      } catch {
        throw new HTTPException(409, { message: "Conversation ID already exists" });
      }
    } else {
      row = await createConversation(
        {
          userId,
          kind: "freetalk",
          title: body.levelCheck ? "Level check" : DEFAULT_FREE_TALK_TITLE,
          titleEdited: body.levelCheck,
          levelCheck: body.levelCheck,
          language: profile.targetLanguage,
          tutorId: body.tutorId ?? null,
        },
        profile,
        { withOpening: false },
      );
    }
    return c.json(
      { conversation: serializeConversation(row), messages: [] },
      201,
    );
  })
  .get("/:id", async (c) => {
    const userId = c.get("user").id;
    const row = await requireConversation(userId, c.req.param("id"));
    if (row.unreadCount > 0) {
      await db.update(conversation).set({ unreadCount: 0, lastReadAt: new Date() }).where(eq(conversation.id, row.id));
    }
    const includeSavedPhrases = row.kind === "freetalk";
    const [messages, savedNormalizedPhrases] = await Promise.all([
      listMessages(row.id),
      includeSavedPhrases ? listSavedNormalizedPhrases(userId, row.language) : Promise.resolve([] as string[]),
    ]);
    return c.json({
      conversation: serializeConversation(row),
      messages: await serializeMessages(messages),
      ...(includeSavedPhrases ? { savedNormalizedPhrases } : {}),
    });
  })
  /** Rename and/or pin. A rename stops the tutor from auto-titling the chat. */
  .patch("/:id", async (c) => {
    const row = await requireConversation(c.get("user").id, c.req.param("id"));
    const body = await parseBody(c, updateSchema);
    const [updated] = await db
      .update(conversation)
      .set({
        ...(body.title !== undefined && { title: body.title, titleEdited: true }),
        ...(body.pinned !== undefined && { pinnedAt: body.pinned ? new Date() : null }),
      })
      .where(eq(conversation.id, row.id))
      .returning();
    return c.json({ conversation: serializeConversation(updated) });
  })
  .delete("/:id", async (c) => {
    const row = await requireConversation(c.get("user").id, c.req.param("id"));
    const removeFiles = await collectConversationFiles([row.id]);
    await db.delete(conversation).where(eq(conversation.id, row.id));
    await removeFiles();
    return c.body(null, 204);
  })
  /** Only me / Public access. The first public share mints the link; going private keeps it but hides the page. */
  .put("/:id/share", async (c) => {
    const row = await requireConversation(c.get("user").id, c.req.param("id"));
    const { visibility } = await parseBody(c, shareSchema);
    const [updated] = await db
      .update(conversation)
      .set({ visibility, ...(visibility === "public" && !row.shareToken && { shareToken: randomBytes(18).toString("base64url") }) })
      .where(eq(conversation.id, row.id))
      .returning();
    return c.json({ visibility: updated.visibility, shareUrl: shareUrlOf(updated) });
  })
  .post("/:id/report", reportLimit, async (c) => {
    const current = c.get("user");
    const row = await requireConversation(current.id, c.req.param("id"));
    const body = await parseBody(c, reportSchema);
    const id = randomUUID();
    await db.insert(chatReport).values({
      id,
      userId: current.id,
      conversationId: row.id,
      reason: body.reason,
      details: body.details || null,
    });
    const to = process.env.REPORTS_EMAIL;
    if (to) {
      sendEmail({
        to,
        subject: `Chat report: ${body.reason}`,
        heading: `Report on “${row.title}”`,
        paragraphs: [
          `Reason: ${body.reason}`,
          `Details: ${body.details || "(none)"}`,
          `Conversation: ${row.id} (${row.kind}, ${row.language})`,
          `Reporter: ${current.email} (${current.id})`,
          `Report id: ${id}`,
        ],
      }).catch((err) => console.error("Report email failed:", err));
    }
    return c.json({ id }, 201);
  })
  /** "Remind me to continue": a push at [remindAt] that reopens this chat. */
  .post("/:id/reminders", async (c) => {
    const userId = c.get("user").id;
    const row = await requireConversation(userId, c.req.param("id"));
    const { remindAt } = await parseBody(c, reminderSchema);
    const at = new Date(remindAt);
    if (at.getTime() < Date.now() - 60_000) throw new HTTPException(400, { message: "Pick a time in the future" });
    // One pending reminder per chat: a new one replaces the old.
    const previous = await db
      .update(chatReminder)
      .set({ status: "cancelled" })
      .where(and(eq(chatReminder.conversationId, row.id), eq(chatReminder.status, "pending")))
      .returning({ id: chatReminder.id });
    await Promise.all(previous.map((p) => cancelJob(`reminder:${p.id}`)));
    const id = randomUUID();
    await db.insert(chatReminder).values({ id, userId, conversationId: row.id, remindAt: at });
    await enqueue(CHAT_REMINDER_JOB, at, { reminderId: id }, `reminder:${id}`);
    if (at.getTime() - Date.now() < 60_000) pollSoon();
    return c.json({ id, remindAt: at.toISOString() }, 201);
  })
  .get("/:id/draft", async (c) => {
    const row = await requireConversation(c.get("user").id, c.req.param("id"));
    const draft = await db.query.conversationDraft.findFirst({ where: eq(conversationDraft.conversationId, row.id) });
    return c.json({ text: draft?.text ?? "", attachmentIds: draft?.attachmentIds ?? [], updatedAt: draft?.updatedAt.toISOString() ?? null });
  })
  .put("/:id/draft", async (c) => {
    const row = await requireConversation(c.get("user").id, c.req.param("id"));
    const body = await parseBody(c, draftSchema);
    if (!body.text.trim() && body.attachmentIds.length === 0) {
      await db.delete(conversationDraft).where(eq(conversationDraft.conversationId, row.id));
    } else {
      await db
        .insert(conversationDraft)
        .values({ conversationId: row.id, text: body.text, attachmentIds: body.attachmentIds })
        .onConflictDoUpdate({ target: conversationDraft.conversationId, set: { text: body.text, attachmentIds: body.attachmentIds } });
    }
    return c.body(null, 204);
  })
  .post("/:id/messages", chatLimit, async (c) => {
    const userId = c.get("user").id;
    const conversationId = c.req.param("id");
    const body = await parseBody(c, sendMessageSchema);

    const [profile, existingRow, attachments, preloadedHistory] = await Promise.all([
      getProfile(userId),
      findConversation(userId, conversationId),
      attachmentsForSend(userId, body.attachmentIds),
      body.createIfMissing ? Promise.resolve(undefined) : listRecentMessages(conversationId),
    ]);

    let row = existingRow;
    let isNewConversation = false;
    if (!row && body.createIfMissing) {
      if (!uuidSchema.safeParse(conversationId).success) {
        throw new HTTPException(400, { message: "Invalid conversation ID" });
      }
      try {
        row = await ensureFreeTalkConversation({
          id: conversationId,
          userId,
          language: profile.targetLanguage,
          tutorId: body.createIfMissing.tutorId ?? null,
        });
        isNewConversation = true;
      } catch {
        throw new HTTPException(409, { message: "Conversation ID already exists" });
      }
    }
    if (!row) throw new HTTPException(404, { message: "Conversation not found" });

    const result = await sendUserMessage(row, profile, body.text, body.viaVoice ?? false, attachments, {
      preloadedHistory,
      isNewConversation,
    });

    // Non-blocking activity tracking so daily XP/streak writes never add latency to chat replies.
    void recordPracticeActivity(userId, row.language, {
      messagesCount: 1,
      spokenSec: body.viaVoice ? 15 : 0,
      lessonsCompleted: result.lessonCompleted ? 1 : 0,
    }).catch((err) => console.warn("recordPracticeActivity(message) failed:", err));
    if (result.lessonCompleted && row.courseId) {
      void checkCourseCompleted(row.courseId).catch((err) => console.warn("checkCourseCompleted failed:", err));
    }

    return c.json({
      conversation: serializeConversation(result.conversation),
      userMessage: await serializeMessage(result.userMessage),
      reply: await serializeMessage(result.assistantMessage),
      lessonCompleted: result.lessonCompleted,
      levelAssessed: result.levelAssessed,
      suggestedReplies: result.suggestedReplies,
    });
  })
  .post("/:id/transcript", async (c) => {
    const userId = c.get("user").id;
    const row = await requireConversation(userId, c.req.param("id"));
    const { turns } = await parseBody(c, transcriptSchema);
    const saved = await appendTranscript(row, turns);
    const userTurns = turns.filter((t) => t.role === "user").length;
    if (userTurns > 0) {
      await recordPracticeActivity(userId, row.language, { messagesCount: userTurns }).catch((err) =>
        console.warn("recordPracticeActivity(transcript) failed:", err),
      );
    }
    return c.json({ messages: await serializeMessages(saved) });
  })
  .post("/:id/voice-note", voiceNoteLimit, async (c) => {
    const userId = c.get("user").id;
    const conversationId = c.req.param("id");
    const form = await c.req.formData().catch(() => {
      throw new HTTPException(400, { message: "Expected multipart form data" });
    });

    let row = await findConversation(userId, conversationId);
    const createIfMissingFlag = String(form.get("createIfMissing") ?? "").trim() === "true";
    if (!row && createIfMissingFlag) {
      if (!uuidSchema.safeParse(conversationId).success) {
        throw new HTTPException(400, { message: "Invalid conversation ID" });
      }
      const rawTutorId = String(form.get("tutorId") ?? "").trim();
      const parsedTutorId = rawTutorId ? z.enum(TUTOR_IDS).safeParse(rawTutorId) : null;
      if (parsedTutorId && !parsedTutorId.success) {
        throw new HTTPException(400, { message: "Invalid tutorId" });
      }
      const profile = await getProfile(userId);
      try {
        row = await ensureFreeTalkConversation({
          id: conversationId,
          userId,
          language: profile.targetLanguage,
          tutorId: parsedTutorId?.data ?? null,
        });
      } catch {
        throw new HTTPException(409, { message: "Conversation ID already exists" });
      }
    }
    if (!row) throw new HTTPException(404, { message: "Conversation not found" });
    if (row.kind !== "freetalk") {
      throw new HTTPException(400, { message: "Voice note pronunciation practice is only available in Free Talk and AI Friend chats." });
    }

    const audioField = form.get("audio");
    if (!(audioField instanceof File)) {
      throw new HTTPException(400, { message: "Missing audio file" });
    }
    const rawMime = (audioField.type || "audio/mp4").split(";")[0].trim().toLowerCase();
    const ext = VOICE_NOTE_MIMES[rawMime];
    if (!ext) {
      throw new HTTPException(415, { message: "Unsupported audio format" });
    }
    if (audioField.size === 0 || audioField.size > MAX_VOICE_NOTE_BYTES) {
      throw new HTTPException(413, { message: "Voice note must be under 5 MB" });
    }

    const durationRaw = Number(form.get("durationSec") ?? 0);
    const durationSec = Number.isFinite(durationRaw) ? Math.max(1, Math.min(30, Math.round(durationRaw))) : 1;
    const targetWord = String(form.get("targetWord") ?? "").trim().slice(0, 120) || null;
    const pronunciationCue = String(form.get("pronunciationCue") ?? "").trim().slice(0, 200) || null;

    let waveform: number[] = [];
    const waveformRaw = form.get("waveform");
    if (typeof waveformRaw === "string" && waveformRaw.trim()) {
      try {
        const parsed = JSON.parse(waveformRaw);
        if (Array.isArray(parsed)) {
          waveform = parsed
            .map((n) => Number(n))
            .filter((n) => Number.isFinite(n))
            .map((n) => Math.max(0.08, Math.min(1, Math.round(n * 100) / 100)))
            .slice(0, 24);
        }
      } catch {
        waveform = [];
      }
    }

    const audioBytes = Buffer.from(await audioField.arrayBuffer());
    const messageId = randomUUID();
    const storageKey = `u/${userId}/vn/${messageId}.${ext}`;
    const effectiveProfile = await getProfileForLanguage(userId, row.language);

    const [evalResult] = await Promise.all([
      evaluatePronunciationVoiceNote({
        audioBytes,
        mimeType: rawMime === "audio/m4a" || rawMime === "audio/x-m4a" ? "audio/mp4" : rawMime,
        targetWord,
        pronunciationCue,
        profile: effectiveProfile,
      }),
      putObjectBytes(storageKey, audioBytes, rawMime).catch((err) => {
        console.warn("Voice note R2 upload failed:", err);
      }),
    ]);

    const [saved] = await db
      .insert(message)
      .values({
        id: messageId,
        conversationId: row.id,
        role: "user",
        kind: "voice_note",
        text: evalResult.transcript.trim() || targetWord || "Voice note",
        feedback: evalResult.feedback.trim(),
        viaVoice: true,
        metadata: {
          feedbackKind: evalResult.feedbackKind,
          voiceNote: {
            storageKey,
            mimeType: rawMime,
            durationSec,
            waveform,
            ...(targetWord ? { targetWord } : {}),
            score: evalResult.score,
          },
        },
      })
      .returning();

    await db.update(conversation).set({ updatedAt: sql`now()` }).where(eq(conversation.id, row.id));
    await recordPracticeActivity(userId, row.language, {
      messagesCount: 1,
      spokenSec: durationSec,
    }).catch((err) => console.warn("recordPracticeActivity(voice-note) failed:", err));

    return c.json(
      {
        conversation: serializeConversation(row),
        userMessage: await serializeMessage({ ...saved, attachments: [] }),
        score: evalResult.score,
        passed: evalResult.passed,
      },
      201,
    );
  })
  .post("/:id/call-summary", async (c) => {
    const userId = c.get("user").id;
    const row = await requireConversation(userId, c.req.param("id"));
    const body = await parseBody(c, callSummarySchema);
    const mins = Math.floor(body.durationSec / 60);
    const secs = body.durationSec % 60;
    const durationLabel = `${String(mins).padStart(2, "0")}:${String(secs).padStart(2, "0")}`;
    const title = `${body.isVideo ? "Video call" : "Voice call"} · ${durationLabel} · Ended`;
    const aiFriend = isAiFriendRow(row);

    const effectiveProfile = await getProfileForLanguage(userId, row.language);
    const tutor = row.tutorId
      ? resolveTutor(row.tutorId)
      : resolveTutor(effectiveProfile.tutorId, effectiveProfile.tutorVoice);

    // Gather recent voice turns since the last call_summary to produce real coaching notes & backfill translations.
    const existingMessages = await listMessages(row.id);
    const lastSummaryIdx = existingMessages.map((m) => m.kind).lastIndexOf("call_summary");
    const recentVoiceRows = existingMessages
      .slice(lastSummaryIdx + 1)
      .filter((m) => m.viaVoice && m.kind !== "call_summary");

    const turnsForNotes: Array<{ role: "user" | "assistant"; text: string }> =
      recentVoiceRows.length > 0
        ? recentVoiceRows.map((m) => ({
            role: m.role === "user" ? "user" : "assistant",
            text: m.text,
          }))
        : (body.turns ?? []);

    const needsTitle = row.kind === "freetalk" && !row.titleEdited && row.title === DEFAULT_FREE_TALK_TITLE;
    const hasUntranslatedAssistant = recentVoiceRows.some((m) => m.role === "assistant" && !m.translation);

    const tutorNameForNotes = aiFriend ? tutor.name : "Zuno";
    let coachingTips: Array<{ segments: Array<{ text: string; highlight: boolean }>; explanation: string }> = [];
    let phrases: Array<{ phrase: string; translation: string }> = [];
    let practiceBridge: Array<{ kind: "roleplay" | "course"; label: string; seedPrompt: string }> = [];
    let updatedTitle: string | null = null;
    let followUpReply = "";
    let followUpTranslation = "";

    if (turnsForNotes.length > 0) {
      try {
        const notes = await generateCallCoachingNotes({
          turns: turnsForNotes.slice(-30),
          profile: effectiveProfile,
          tutorName: tutorNameForNotes,
          needsTitle,
          backfillTranslations: hasUntranslatedAssistant,
          includeFollowUp: aiFriend,
          includePracticeBridge: !aiFriend && row.kind === "freetalk",
        });
        coachingTips = notes.coachingTips
          .map((tip) => ({
            segments: tip.segments
              .map((seg) => ({ text: seg.text.trim(), highlight: Boolean(seg.highlight) }))
              .filter((seg) => seg.text.length > 0),
            explanation: tip.explanation.trim(),
          }))
          .filter((tip) => tip.segments.length > 0 && tip.explanation.length > 0)
          .slice(0, 3);
        const seen = new Set<string>();
        for (const item of notes.phrases) {
          const clean = sanitizeExtractedPhrase(item.phrase);
          if (!clean) continue;
          const key = clean.toLowerCase();
          if (seen.has(key)) continue;
          seen.add(key);
          phrases.push({ phrase: clean, translation: item.translation.trim() });
        }
        if (needsTitle && notes.title.trim()) {
          updatedTitle = notes.title.trim();
        }
        followUpReply = notes.followUpReply.trim();
        followUpTranslation = notes.followUpTranslation.trim();
        practiceBridge = sanitizePracticeBridge(notes.practiceBridge ?? []);
        if (recentVoiceRows.length > 0 && notes.assistantTranslations.length > 0) {
          const sliceOffset = Math.max(0, recentVoiceRows.length - 30);
          await Promise.all(
            notes.assistantTranslations.map(async (tr) => {
              const targetRow = recentVoiceRows[sliceOffset + tr.index];
              const cleanTr = tr.translation.trim();
              if (targetRow && targetRow.role === "assistant" && !targetRow.translation && cleanTr) {
                await db.update(message).set({ translation: cleanTr }).where(eq(message.id, targetRow.id));
              }
            }),
          );
        }
      } catch (err) {
        console.warn("generateCallCoachingNotes failed:", err);
      }
    }

    const [saved] = await db
      .insert(message)
      .values({
        id: randomUUID(),
        conversationId: row.id,
        role: "assistant",
        kind: "call_summary",
        text: title,
        viaVoice: true,
        metadata: {
          durationSec: body.durationSec,
          isVideo: body.isVideo,
          isFreeTalk: !aiFriend && row.kind === "freetalk",
          tipsCount: coachingTips.length,
          coachingTips,
          phrases,
          ...(practiceBridge.length > 0 ? { practiceBridge } : {}),
        },
      })
      .returning();

    let followUpRow: (typeof message.$inferSelect) | null = null;
    if (aiFriend && followUpReply) {
      const [inserted] = await db
        .insert(message)
        .values({
          id: randomUUID(),
          conversationId: row.id,
          role: "assistant",
          kind: "text",
          text: followUpReply,
          translation: followUpTranslation || null,
          viaVoice: false,
          createdAt: sql`now() + interval '2 milliseconds'`,
        })
        .returning();
      followUpRow = inserted ?? null;
    }

    await db
      .update(conversation)
      .set({
        updatedAt: sql`now()`,
        unreadCount: 0,
        lastReadAt: new Date(),
        ...(updatedTitle ? { title: updatedTitle } : {}),
      })
      .where(eq(conversation.id, row.id));

    if (body.durationSec > 0) {
      await recordPracticeActivity(userId, row.language, { spokenSec: body.durationSec }).catch((err) =>
        console.warn("recordPracticeActivity(call-summary) failed:", err),
      );
    }
    return c.json(
      {
        message: await serializeMessage(saved),
        followUpMessage: followUpRow ? await serializeMessage(followUpRow) : null,
        title: updatedTitle ?? row.title,
      },
      201,
    );
  });

/** Queues the "Topic complete" milestone once every lesson is done. */
export async function checkCourseCompleted(courseId: string) {
  const row = await db.query.course.findFirst({ where: eq(course.id, courseId), with: { lessons: true } });
  if (row && row.lessons.length > 0 && row.lessons.every((lesson) => lesson.completedAt)) await onCourseCompleted(row.id);
}

export const reminderRoutes = new Hono<AuthEnv>()
  .use(requireAuth)
  .get("/", async (c) => {
    const userId = c.get("user").id;
    const status = c.req.query("status");
    const rows = await db.query.chatReminder.findMany({
      where: and(
        eq(chatReminder.userId, userId),
        status === "pending" || status === "sent" || status === "cancelled" ? eq(chatReminder.status, status) : undefined,
      ),
      with: { conversation: true },
      orderBy: [desc(chatReminder.remindAt)],
      limit: 50,
    });
    return c.json({
      reminders: rows.map((row) => ({
        id: row.id,
        conversationId: row.conversationId,
        title: row.conversation.title,
        remindAt: row.remindAt.toISOString(),
        status: row.status,
      })),
    });
  })
  /** Undo. */
  .delete("/:id", async (c) => {
    const userId = c.get("user").id;
    const [row] = await db
      .update(chatReminder)
      .set({ status: "cancelled" })
      .where(and(eq(chatReminder.id, c.req.param("id")), eq(chatReminder.userId, userId), eq(chatReminder.status, "pending")))
      .returning();
    if (row) await cancelJob(`reminder:${row.id}`);
    return c.body(null, 204);
  });

export const messageRoutes = new Hono<AuthEnv>()
  .use(requireAuth)
  .post("/:id/explain", chatLimit, async (c) => {
    const userId = c.get("user").id;
    const row = await db.query.message.findFirst({
      where: eq(message.id, c.req.param("id")),
      with: { conversation: true },
    });
    if (!row || row.conversation.userId !== userId) throw new HTTPException(404, { message: "Message not found" });

    const aiFriend = isAiFriendRow(row.conversation);
    if (aiFriend) {
      let structured = row.explanationData ?? null;
      let explanation = row.explanation ?? null;
      if (!structured) {
        const effectiveProfile = await getProfileForLanguage(userId, row.conversation.language);
        const generated = await explainMessageStructured(row.text, row.translation, effectiveProfile);
        structured = generated.structured;
        explanation = generated.explanation;
        await db
          .update(message)
          .set({ explanation, explanationData: structured })
          .where(eq(message.id, row.id));
      }
      const savedSet = new Set(await listSavedNormalizedPhrases(userId, row.conversation.language));
      return c.json({
        explanation: explanation ?? structured.translation,
        structured: {
          ...structured,
          keyPhrases: structured.keyPhrases.map((kp) => ({
            ...kp,
            alreadySaved: savedSet.has(normalizeVocabPhrase(kp.phrase)),
          })),
        },
      });
    }

    if (row.explanation) return c.json({ explanation: row.explanation });
    const explanation = await explainGrammar(row.text, await getProfile(userId));
    await db.update(message).set({ explanation }).where(eq(message.id, row.id));
    return c.json({ explanation });
  })
  .post("/:id/translate", chatLimit, async (c) => {
    const userId = c.get("user").id;
    const row = await db.query.message.findFirst({
      where: eq(message.id, c.req.param("id")),
      with: { conversation: true },
    });
    if (!row || row.conversation.userId !== userId) throw new HTTPException(404, { message: "Message not found" });
    if (row.translation && row.translation.trim()) {
      return c.json({ translation: row.translation });
    }
    const effectiveProfile = await getProfileForLanguage(userId, row.conversation.language);
    const translation = await translateMessageText(row.text, effectiveProfile);
    await db.update(message).set({ translation }).where(eq(message.id, row.id));
    return c.json({ translation });
  });

export const tutorRoutes = new Hono<AuthEnv>()
  .use(requireAuth)
  .post("/hint", hintLimit, async (c) => {
    const userId = c.get("user").id;
    const { text, lastMessage, isAiFriend } = await parseBody(c, hintSchema);
    if (text.trim().length < 4) return c.json({ hint: null, annotations: [] });
    const profile = await getProfile(userId);
    // "Suggest a reply" off: no live tips while typing.
    if (!profile.suggestReplies) return c.json({ hint: null, annotations: [] });
    try {
      const result = await generateTypingHint(text, profile, lastMessage, { isAiFriend });
      return c.json({ hint: result.hint, annotations: result.annotations });
    } catch (err) {
      // Typing hints are strictly best-effort; never surface transient AI timeouts as 502s.
      console.warn("generateTypingHint failed:", err instanceof Error ? err.message : String(err));
      return c.json({ hint: null, annotations: [] });
    }
  });

