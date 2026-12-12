import { randomUUID, timingSafeEqual } from "node:crypto";
import { and, desc, eq, inArray, isNull } from "drizzle-orm";
import { Hono } from "hono";
import { HTTPException } from "hono/http-exception";
import { AccessToken } from "livekit-server-sdk";
import { z } from "zod";
import {
  conversation,
  lessonEvaluation,
  lessonSessionCheckpoint,
  course,
  courseLesson,
  type LessonCheckpointState,
  type LessonCheckpointTurn,
  type LessonCurriculum,
} from "../db/app-schema.js";
import { db } from "../db/index.js";
import { recordPracticeActivity } from "../lib/activity.js";
import { createConversation } from "../lib/conversations.js";
import { parseBody, rateLimit, requireAuth, type AuthEnv } from "../lib/http.js";
import { languageName } from "../lib/languages.js";
import { getProfile, getProfileForLanguage, resolveExplanationLanguage } from "../lib/profile.js";
import {
  serializeLessonCheckpoint,
  serializeLessonEvaluation,
  serializeCourseDetail,
} from "../lib/serializers.js";
import { generateLessonCurriculum, variety } from "../lib/tutor.js";
import { resolveRequestLang } from "../lib/ui-copy.js";
import { resolveTutor } from "../lib/voices.js";
import { checkCourseCompleted } from "./conversations.js";

const TOKEN_TTL = "6h";

const startSessionSchema = z
  .object({
    quietMode: z.boolean().optional().default(false),
    resume: z.boolean().optional().default(true),
    startFresh: z.boolean().optional().default(false),
  })
  .optional()
  .default({ quietMode: false, resume: true, startFresh: false });

const checkpointTurnSchema = z.object({
  id: z.string().min(1).max(80),
  speaker: z.enum(["agent", "user"]),
  senderLabel: z.string().max(80).default(""),
  text: z.string().max(1000).default(""),
  translation: z.string().max(1000).nullable().optional(),
  modality: z.enum(["spoken", "written", "quiet", "audio_prompt"]).optional(),
  score: z.number().int().min(0).max(100).nullable().optional(),
  textHidden: z.boolean().optional(),
  audioDurationSec: z.number().min(0).max(120).nullable().optional(),
  actions: z.array(z.string().max(40)).max(6).optional(),
  isFinal: z.boolean().optional(),
});

const checkpointSchema = z.object({
  conversationId: z.string().min(1).max(64).nullable().optional(),
  status: z.enum(["active", "paused", "completed"]).default("paused"),
  stage: z.string().min(1).max(40).default("teach_model"),
  stageNumber: z.number().int().min(1).max(6).default(1),
  totalStages: z.number().int().min(1).max(6).default(4),
  stageLabel: z.string().min(1).max(80).default("Stage 1"),
  progressPct: z.number().int().min(0).max(100).default(0),
  elapsedSec: z.number().int().min(0).max(7200).default(0),
  quietMode: z.boolean().default(false),
  stateSnapshot: z.record(z.string(), z.unknown()).default({}),
  recentTurns: z.array(checkpointTurnSchema).max(24).default([]),
});

const completeEvaluationSchema = z.object({
  sessionId: z.string().min(1).max(80).optional(),
  conversationId: z.string().min(1).max(64).optional(),
  durationSec: z.number().int().min(1).max(7200).default(300),
  pronunciationScore: z.number().int().min(0).max(100).optional(),
  speakingScore: z.number().int().min(0).max(100).nullable().optional(),
  writingScore: z.number().int().min(0).max(100).nullable().optional(),
  spokenTurnsCount: z.number().int().min(0).max(500).default(0),
  writtenTurnsCount: z.number().int().min(0).max(500).default(0),
  partial: z.boolean().default(false),
  goalsCompleted: z.number().int().min(0).max(20).default(5),
  goalsTotal: z.number().int().min(1).max(20).default(5),
  fluencyLabel: z.enum(["Developing", "Steady", "Natural", "Fluent"]).default("Natural"),
  coachNotes: z
    .array(
      z.object({
        category: z.string().min(1).max(80),
        correction: z.string().min(1).max(240),
        ttsSampleText: z.string().min(1).max(240),
        kind: z.enum(["speaking", "writing", "grammar", "pronunciation"]),
      }),
    )
    .max(6)
    .default([]),
  phraseResults: z
    .array(
      z.object({
        phrase: z.string().min(1).max(200),
        status: z.enum(["mastered", "practice"]),
        modality: z.enum(["spoken", "written", "both"]).optional(),
      }),
    )
    .max(12)
    .default([]),
});

const internalCheckpointSchema = checkpointSchema.extend({
  userId: z.string().min(1).max(80),
  lessonId: z.string().min(1).max(80),
});

const internalCompleteSchema = completeEvaluationSchema.extend({
  userId: z.string().min(1).max(80),
  lessonId: z.string().min(1).max(80),
});

async function loadLessonWithCourse(userId: string, lessonId: string) {
  const lesson = await db.query.courseLesson.findFirst({
    where: eq(courseLesson.id, lessonId),
  });
  if (!lesson) throw new HTTPException(404, { message: "Lesson not found" });

  const parent = await db.query.course.findFirst({
    where: and(eq(course.id, lesson.courseId), eq(course.userId, userId)),
    with: { lessons: true },
  });
  if (!parent) throw new HTTPException(404, { message: "Lesson not found" });

  const sortedLessons = [...parent.lessons].sort((a, b) => a.position - b.position);
  return { lesson, parent, sortedLessons };
}

function computeNextLessonId(sortedLessons: (typeof courseLesson.$inferSelect)[], currentLessonId: string): string | null {
  const currentIdx = sortedLessons.findIndex((l) => l.id === currentLessonId);
  const afterCurrentIncomplete = sortedLessons.slice(currentIdx + 1).find((l) => !l.completedAt);
  if (afterCurrentIncomplete) return afterCurrentIncomplete.id;
  const anyIncomplete = sortedLessons.find((l) => !l.completedAt && l.id !== currentLessonId);
  if (anyIncomplete) return anyIncomplete.id;
  const immediateNext = sortedLessons[currentIdx + 1];
  return immediateNext ? immediateNext.id : null;
}

async function upsertLessonCheckpoint(
  userId: string,
  lessonId: string,
  courseId: string,
  input: z.infer<typeof checkpointSchema>,
) {
  let validConversationId: string | null = null;
  if (input.conversationId) {
    const existingConv = await db.query.conversation.findFirst({
      where: and(eq(conversation.id, input.conversationId), eq(conversation.userId, userId)),
    });
    if (existingConv) validConversationId = existingConv.id;
  }

  const now = new Date();
  const [row] = await db
    .insert(lessonSessionCheckpoint)
    .values({
      id: randomUUID(),
      userId,
      lessonId,
      courseId,
      conversationId: validConversationId,
      status: input.status,
      stage: input.stage,
      stageNumber: input.stageNumber,
      totalStages: input.totalStages,
      stageLabel: input.stageLabel,
      progressPct: input.progressPct,
      elapsedSec: input.elapsedSec,
      quietMode: input.quietMode,
      stateSnapshot: input.stateSnapshot as LessonCheckpointState,
      recentTurns: input.recentTurns as LessonCheckpointTurn[],
      updatedAt: now,
    })
    .onConflictDoUpdate({
      target: [lessonSessionCheckpoint.userId, lessonSessionCheckpoint.lessonId],
      set: {
        conversationId: validConversationId,
        status: input.status,
        stage: input.stage,
        stageNumber: input.stageNumber,
        totalStages: input.totalStages,
        stageLabel: input.stageLabel,
        progressPct: input.progressPct,
        elapsedSec: input.elapsedSec,
        quietMode: input.quietMode,
        stateSnapshot: input.stateSnapshot as LessonCheckpointState,
        recentTurns: input.recentTurns as LessonCheckpointTurn[],
        updatedAt: now,
      },
    })
    .returning();

  return row;
}

async function persistLessonCompletion(
  userId: string,
  lessonId: string,
  body: z.infer<typeof completeEvaluationSchema>,
  uiLang?: string | null,
) {
  const { lesson, parent, sortedLessons } = await loadLessonWithCourse(userId, lessonId);

  // Idempotent lookup if both voice-agent and client submit completion for the same sessionId.
  if (body.sessionId) {
    const existing = await db.query.lessonEvaluation.findFirst({
      where: and(eq(lessonEvaluation.sessionId, body.sessionId), eq(lessonEvaluation.userId, userId)),
    });
    if (existing) {
      const checkpoints = await db
        .select()
        .from(lessonSessionCheckpoint)
        .where(and(eq(lessonSessionCheckpoint.userId, userId), eq(lessonSessionCheckpoint.courseId, parent.id)));
      const nextLessonId = computeNextLessonId(sortedLessons, lesson.id);
      return {
        evaluation: serializeLessonEvaluation(existing, lesson, sortedLessons.length, nextLessonId),
        course: serializeCourseDetail(parent, sortedLessons, checkpoints, uiLang),
        nextLessonId,
      };
    }
  }

  let validConversationId: string | null = null;
  if (body.conversationId) {
    const existingConv = await db.query.conversation.findFirst({
      where: and(eq(conversation.id, body.conversationId), eq(conversation.userId, userId)),
    });
    if (existingConv) validConversationId = existingConv.id;
  }

  const speakingScore =
    body.speakingScore !== undefined ? body.speakingScore : (body.pronunciationScore ?? null);
  const writingScore = body.writingScore ?? null;
  const legacyPronScore = speakingScore ?? writingScore ?? body.pronunciationScore ?? 90;

  const [evalRow] = await db
    .insert(lessonEvaluation)
    .values({
      id: randomUUID(),
      sessionId: body.sessionId ?? null,
      lessonId: lesson.id,
      conversationId: validConversationId,
      userId,
      durationSec: body.durationSec,
      pronunciationScore: legacyPronScore,
      speakingScore,
      writingScore,
      spokenTurnsCount: body.spokenTurnsCount,
      writtenTurnsCount: body.writtenTurnsCount,
      partial: body.partial,
      goalsCompleted: body.goalsCompleted,
      goalsTotal: Math.max(body.goalsTotal, body.goalsCompleted, 1),
      fluencyLabel: body.fluencyLabel,
      coachNotes: body.coachNotes,
      phraseResults: body.phraseResults,
    })
    .returning();

  // Split duration between spoken and written practice based on turn ratio.
  const totalTurns = body.spokenTurnsCount + body.writtenTurnsCount;
  const spokenRatio = totalTurns > 0 ? body.spokenTurnsCount / totalTurns : speakingScore !== null ? 1 : 0;
  const spokenSec = Math.round(body.durationSec * spokenRatio);
  const writtenSec = Math.max(0, body.durationSec - spokenSec);

  if (!body.partial) {
    await db
      .update(courseLesson)
      .set({ completedAt: new Date() })
      .where(and(eq(courseLesson.id, lesson.id), isNull(courseLesson.completedAt)));
    await db
      .update(lessonSessionCheckpoint)
      .set({ status: "completed", progressPct: 100, updatedAt: new Date() })
      .where(and(eq(lessonSessionCheckpoint.userId, userId), eq(lessonSessionCheckpoint.lessonId, lesson.id)));
  }

  await db.update(course).set({ updatedAt: new Date() }).where(eq(course.id, parent.id));
  await recordPracticeActivity(userId, parent.language, {
    spokenSec,
    writtenSec,
    lessonsCompleted: body.partial ? 0 : 1,
  }).catch((err) => console.warn("recordPracticeActivity(lesson) failed:", err));

  if (!body.partial) {
    await checkCourseCompleted(parent.id);
  }

  const [freshParent, checkpoints] = await Promise.all([
    db.query.course.findFirst({
      where: eq(course.id, parent.id),
      with: { lessons: true },
    }),
    db
      .select()
      .from(lessonSessionCheckpoint)
      .where(and(eq(lessonSessionCheckpoint.userId, userId), eq(lessonSessionCheckpoint.courseId, parent.id))),
  ]);
  const freshSorted = [...(freshParent?.lessons ?? sortedLessons)].sort((a, b) => a.position - b.position);
  const nextLessonId = computeNextLessonId(freshSorted, lesson.id);

  return {
    evaluation: serializeLessonEvaluation(evalRow, lesson, freshSorted.length, nextLessonId),
    course: freshParent ? serializeCourseDetail(freshParent, freshSorted, checkpoints, uiLang) : null,
    nextLessonId,
  };
}

function verifyInternalAgentSecret(provided: string | undefined): void {
  const expected = (process.env.INTERNAL_AGENT_SECRET ?? "").trim();
  if (!expected) {
    throw new HTTPException(503, { message: "Internal agent secret is not configured" });
  }
  const actual = (provided ?? "").trim();
  const a = Buffer.from(actual);
  const b = Buffer.from(expected);
  if (a.length !== b.length || !timingSafeEqual(a, b)) {
    throw new HTTPException(401, { message: "Unauthorized agent callback" });
  }
}

const sessionLimit = rateLimit({ windowMs: 60_000, max: 15 });

export const lessonRoutes = new Hono<AuthEnv>()
  .use(requireAuth)
  /** Starts or resumes a Speaking & Writing Topic session and returns a LiveKit token + curriculum + checkpoint. */
  .post("/:lessonId/session", sessionLimit, async (c) => {
    const { LIVEKIT_URL, LIVEKIT_API_KEY, LIVEKIT_API_SECRET } = process.env;
    if (!LIVEKIT_URL || !LIVEKIT_API_KEY || !LIVEKIT_API_SECRET) {
      throw new HTTPException(500, { message: "LiveKit is not configured" });
    }

    const rawBody = await c.req.json().catch(() => ({}));
    const opts = startSessionSchema.parse(rawBody);

    const user = c.get("user");
    const { lesson, parent, sortedLessons } = await loadLessonWithCourse(user.id, c.req.param("lessonId"));
    const profile = await getProfile(user.id);
    const targetLanguage = parent.language || profile.targetLanguage;
    const effectiveProfile =
      targetLanguage !== profile.targetLanguage
        ? await getProfileForLanguage(user.id, targetLanguage)
        : profile;
    const explainCode = resolveExplanationLanguage(effectiveProfile);

    let baseCurriculum: LessonCurriculum | null =
      lesson.curriculum && lesson.curriculumLanguage === explainCode ? lesson.curriculum : null;
    if (!baseCurriculum) {
      baseCurriculum = await generateLessonCurriculum(
        {
          courseTitle: parent.title,
          lessonTitle: lesson.title,
          lessonTranslation: lesson.translation,
          objective: lesson.objective,
          position: lesson.position,
          totalLessons: sortedLessons.length,
          material: parent.material,
        },
        effectiveProfile,
      );
      await db
        .update(courseLesson)
        .set({ curriculum: baseCurriculum, curriculumLanguage: explainCode })
        .where(eq(courseLesson.id, lesson.id));
    }

    // Spaced-repetition injection: pull up to 1 "practice" phrase from earlier lessons into active_recall.
    const earlierLessonIds = sortedLessons.filter((l) => l.position < lesson.position).map((l) => l.id);
    const sessionCurriculum: LessonCurriculum = structuredClone(baseCurriculum);
    if (earlierLessonIds.length > 0) {
      const priorEvals = await db.query.lessonEvaluation.findMany({
        where: and(eq(lessonEvaluation.userId, user.id), inArray(lessonEvaluation.lessonId, earlierLessonIds)),
        orderBy: [desc(lessonEvaluation.createdAt)],
        limit: 5,
      });
      const reviewItem = priorEvals
        .flatMap((ev) => ev.phraseResults ?? [])
        .find((pr) => pr.status === "practice");
      const reviewPhrase = reviewItem?.phrase;
      if (reviewPhrase && !sessionCurriculum.recallPrompts.some((r) => r.expectedTargets.includes(reviewPhrase))) {
        const firstWords = reviewPhrase.split(/\s+/).slice(0, 2).join(" ") + "…";
        const cueLangName = languageName(parent.language || profile.targetLanguage);
        const priorLessonWithPhrase = sortedLessons.find((l) =>
          l.curriculum?.targetPhrases.some((tp) => tp.phrase.toLowerCase() === reviewPhrase.toLowerCase()),
        );
        const phraseMeta = priorLessonWithPhrase?.curriculum?.targetPhrases.find(
          (tp) => tp.phrase.toLowerCase() === reviewPhrase.toLowerCase(),
        );
        const situationPrompt = phraseMeta?.translation
          ? `Quick review from earlier: how do you say "${phraseMeta.translation}" in ${cueLangName}?`
          : `Quick review from earlier: express this concept in ${cueLangName}.`;

        sessionCurriculum.recallPrompts.push({
          situationNative: situationPrompt,
          firstWordHint: firstWords,
          expectedTargets: [reviewPhrase],
        });
      }
    }

    let thread = await db.query.conversation.findFirst({
      where: and(eq(conversation.userId, user.id), eq(conversation.lessonId, lesson.id)),
      orderBy: [desc(conversation.updatedAt)],
    });
    if (!thread) {
      thread = await createConversation(
        {
          userId: user.id,
          kind: "lesson",
          title: lesson.title,
          language: parent.language || profile.targetLanguage,
          courseId: parent.id,
          lessonId: lesson.id,
        },
        profile,
        { withOpening: false },
      );
    }

    // Lessons are atomic: clear any stale non-completed checkpoint so unfinished lessons start fresh.
    const activeCheckpoint = await db.query.lessonSessionCheckpoint.findFirst({
      where: and(eq(lessonSessionCheckpoint.userId, user.id), eq(lessonSessionCheckpoint.lessonId, lesson.id)),
    });
    if (activeCheckpoint && activeCheckpoint.status !== "completed") {
      await db
        .delete(lessonSessionCheckpoint)
        .where(and(eq(lessonSessionCheckpoint.userId, user.id), eq(lessonSessionCheckpoint.lessonId, lesson.id)));
    }
    const resumableCheckpoint = null;

    const sessionId = randomUUID();
    const room = `zuno-les-${randomUUID().slice(0, 8)}`;
    const tutor = resolveTutor(effectiveProfile.tutorId, effectiveProfile.tutorVoice);
    const voice = tutor.voiceId;
    const effectiveQuietMode = opts.quietMode;

    const token = new AccessToken(LIVEKIT_API_KEY, LIVEKIT_API_SECRET, {
      identity: user.id,
      name: user.name || user.email,
      ttl: TOKEN_TTL,
      metadata: JSON.stringify({
        mode: "lesson",
        protocolVersion: 2,
        sessionId,
        userId: user.id,
        provider: "elevenlabs",
        voice,
        tutorId: tutor.id,
        tutorName: "ZunoAI",
        tutorVoice: tutor.voicePreset,
        speakingPace: tutor.pace,
        lessonId: lesson.id,
        courseId: parent.id,
        conversationId: thread.id,
        position: lesson.position,
        totalLessons: sortedLessons.length,
        courseTitle: parent.title,
        lessonTitle: lesson.title,
        lessonTranslation: lesson.translation,
        objective: lesson.objective,
        curriculum: sessionCurriculum,
        checkpoint: resumableCheckpoint,
        quietMode: effectiveQuietMode,
        keyboardTipDismissed: effectiveProfile.keyboardTipDismissed,
        nativeLanguage: effectiveProfile.nativeLanguage,
        language: targetLanguage,
        targetLanguage,
        targetLanguageName: languageName(targetLanguage),
        nativeLanguageName: languageName(effectiveProfile.nativeLanguage),
        explanationLanguage: explainCode,
        explanationLanguageName: languageName(explainCode),
        accent: effectiveProfile.accent,
        varietyName: variety(effectiveProfile),
        level: effectiveProfile.level,
        teachingStyle: effectiveProfile.teachingStyle,
        strictMode: effectiveProfile.strictMode,
        teachInTarget: explainCode === targetLanguage,
        handsFree: effectiveProfile.handsFree,
      }),
    });

    token.addGrant({
      room,
      roomJoin: true,
      canPublish: true,
      canSubscribe: true,
      canPublishData: true,
    });

    return c.json({
      sessionId,
      token: await token.toJwt(),
      url: LIVEKIT_URL,
      room,
      identity: user.id,
      conversationId: thread.id,
      courseId: parent.id,
      lessonId: lesson.id,
      position: lesson.position,
      totalLessons: sortedLessons.length,
      lessonTitle: lesson.title,
      lessonTranslation: lesson.translation,
      quietMode: effectiveQuietMode,
      keyboardTipDismissed: profile.keyboardTipDismissed,
      curriculum: sessionCurriculum,
      checkpoint: resumableCheckpoint,
    });
  })
  /** Saves a mid-lesson pause/resume checkpoint (UC-13) from the client. */
  .put("/:lessonId/checkpoint", async (c) => {
    const user = c.get("user");
    const [{ lesson, parent, sortedLessons }, profile] = await Promise.all([
      loadLessonWithCourse(user.id, c.req.param("lessonId")),
      getProfile(user.id),
    ]);
    const lang = resolveRequestLang(c, profile.nativeLanguage);
    const body = await parseBody(c, checkpointSchema);
    const saved = await upsertLessonCheckpoint(user.id, lesson.id, parent.id, body);
    const checkpoints = await db
      .select()
      .from(lessonSessionCheckpoint)
      .where(and(eq(lessonSessionCheckpoint.userId, user.id), eq(lessonSessionCheckpoint.courseId, parent.id)));
    return c.json({
      checkpoint: serializeLessonCheckpoint(saved),
      course: serializeCourseDetail(parent, sortedLessons, checkpoints, lang),
    });
  })
  /** Persists 04 · Evaluation results (full or partial), updates topic/checkpoint, and returns nextLessonId. */
  .post("/:lessonId/complete", async (c) => {
    const user = c.get("user");
    const [profile, body] = await Promise.all([getProfile(user.id), parseBody(c, completeEvaluationSchema)]);
    const lang = resolveRequestLang(c, profile.nativeLanguage);
    const result = await persistLessonCompletion(user.id, c.req.param("lessonId"), body, lang);
    return c.json(result);
  })
  /** Loads the latest saved 04 · Evaluation for a lesson. */
  .get("/:lessonId/evaluation", async (c) => {
    const user = c.get("user");
    const { lesson, sortedLessons } = await loadLessonWithCourse(user.id, c.req.param("lessonId"));
    const nextLessonId = computeNextLessonId(sortedLessons, lesson.id);

    const latest = await db.query.lessonEvaluation.findFirst({
      where: and(eq(lessonEvaluation.lessonId, lesson.id), eq(lessonEvaluation.userId, user.id)),
      orderBy: [desc(lessonEvaluation.createdAt)],
    });

    if (latest) {
      return c.json({
        evaluation: serializeLessonEvaluation(latest, lesson, sortedLessons.length, nextLessonId),
        nextLessonId,
      });
    }

    throw new HTTPException(404, { message: "No evaluation found for this lesson yet" });
  });

/**
 * Signed internal callbacks called by `voice-agent` on stage transitions, disconnect pause, and completion.
 * Protected by `X-Agent-Secret` matching `INTERNAL_AGENT_SECRET`.
 */
export const internalAgentLessonRoutes = new Hono()
  .post("/lesson-checkpoint", async (c) => {
    verifyInternalAgentSecret(c.req.header("x-agent-secret"));
    const body = await parseBody(c, internalCheckpointSchema);
    const { lesson, parent } = await loadLessonWithCourse(body.userId, body.lessonId);
    const saved = await upsertLessonCheckpoint(body.userId, lesson.id, parent.id, body);
    return c.json({ checkpoint: serializeLessonCheckpoint(saved) });
  })
  .post("/lesson-complete", async (c) => {
    verifyInternalAgentSecret(c.req.header("x-agent-secret"));
    const body = await parseBody(c, internalCompleteSchema);
    const result = await persistLessonCompletion(body.userId, body.lessonId, body);
    return c.json(result);
  });
