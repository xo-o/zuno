import { randomBytes, randomUUID } from "node:crypto";
import { and, desc, eq, isNull, sql } from "drizzle-orm";
import { Hono } from "hono";
import { HTTPException } from "hono/http-exception";
import { z } from "zod";
import {
  communityReport,
  conversation,
  lessonEvaluation,
  lessonSessionCheckpoint,
  course,
  courseLesson,
} from "../db/app-schema.js";
import { db } from "../db/index.js";
import {
  bindMaterial,
  collectConversationFiles,
  collectCourseFiles,
  materialForCourse,
  materialNotes,
  MAX_COURSE_MATERIAL,
} from "../lib/attachments.js";
import { findSeedCourse, seedCoursesForLanguage } from "../lib/community-seeds.js";
import { conversationIdsWhere, createConversation, listMessages } from "../lib/conversations.js";
import { sendEmail } from "../lib/email.js";
import { parseBody, rateLimit, requireAuth, type AuthEnv } from "../lib/http.js";
import { checkCourseCompleted } from "./conversations.js";
import { getProfile, resolveExplanationLanguage, updateProfile, type LearnerProfile } from "../lib/profile.js";
import {
  publicBaseUrl,
  serializeConversation,
  serializeMessages,
  serializeCourseDetail,
  serializeCourseSummary,
  courseShareUrlOf,
} from "../lib/serializers.js";
import { resolveRequestLang } from "../lib/ui-copy.js";
import {
  analyzeMaterial,
  generateLessonCurriculum,
  generateCourse,
  generateCourseBuilderTurn,
  MAX_LESSONS_PER_COURSE,
  MIN_LESSONS_PER_COURSE,
  type GeneratedCourse,
} from "../lib/tutor.js";

const attachmentIds = z.array(z.string().min(1).max(64)).max(MAX_COURSE_MATERIAL);

const courseCategoryEnum = z.enum(["travel", "food", "work", "daily_life", "grammar", "culture"]);

const draftLessonSchema = z.object({
  title: z.string().trim().min(1).max(60),
  translation: z.string().trim().min(1).max(60),
  objective: z.string().trim().min(1).max(240),
});

const draftCourseSchema = z.object({
  title: z.string().trim().min(1).max(80),
  translation: z.string().trim().min(1).max(80),
  category: courseCategoryEnum.default("daily_life"),
  prompt: z.string().trim().min(2).max(200),
  lessons: z.array(draftLessonSchema).min(MIN_LESSONS_PER_COURSE).max(MAX_LESSONS_PER_COURSE),
});

const createSchema = z.object({
  prompt: z.string().trim().min(2).max(200),
  recommendationId: z.string().trim().min(1).max(64).optional(),
  attachmentIds: attachmentIds.default([]),
  /** Sub-topics from /analyze the learner kept selected. */
  parts: z.array(z.string().trim().min(1).max(40)).max(10).default([]),
  /** Optional pre-built draft from the interactive chat builder (`10b`). */
  draft: draftCourseSchema.optional(),
});

const builderTurnSchema = z.object({
  turns: z
    .array(
      z.object({
        role: z.enum(["user", "assistant"]),
        text: z.string().trim().min(1).max(1000),
      }),
    )
    .min(1)
    .max(20),
  attachmentIds: attachmentIds.default([]),
});

const updateCourseSchema = z.object({
  pinned: z.boolean().optional(),
  category: courseCategoryEnum.optional(),
  title: z.string().trim().min(1).max(80).optional(),
});

const shareSchema = z.object({
  visibility: z.enum(["private", "public"]),
});

const reportSchema = z.object({
  reason: z.enum(["wrong_correction", "wrong_language_level", "offensive", "unsafe", "other"]),
  details: z.string().trim().max(1000).optional(),
});

export function authorHandleFor(name?: string | null, email?: string | null) {
  const base = (name?.trim() || email?.split("@")[0] || "learner")
    .toLowerCase()
    .replace(/[^a-z0-9._-]+/g, ".")
    .replace(/^\.+|\.+$/g, "")
    .slice(0, 18);
  return `@${base || "learner"}`;
}

export async function persistAndWarmCourse(options: {
  userId: string;
  prompt: string;
  generated: GeneratedCourse;
  profile: LearnerProfile;
  trimmedMaterial?: string | null;
  sourceKind?: "user" | "system" | "community";
  sourceCourseId?: string | null;
  authorHandle?: string | null;
}) {
  const courseId = randomUUID();
  const trimmedMaterial = options.trimmedMaterial ?? null;
  const row = await db.transaction(async (tx) => {
    const [created] = await tx
      .insert(course)
      .values({
        id: courseId,
        userId: options.userId,
        prompt: options.prompt,
        title: options.generated.title,
        translation: options.generated.translation,
        language: options.profile.targetLanguage,
        level: options.profile.level,
        category: options.generated.category ?? "daily_life",
        sourceKind: options.sourceKind ?? "user",
        sourceCourseId: options.sourceCourseId ?? null,
        authorHandle: options.authorHandle ?? null,
        material: trimmedMaterial,
      })
      .returning();
    const lessons = await tx
      .insert(courseLesson)
      .values(
        options.generated.lessons.map((lesson, index) => ({
          id: randomUUID(),
          courseId,
          position: index + 1,
          title: lesson.title,
          translation: lesson.translation,
          objective: lesson.objective,
        })),
      )
      .returning();
    return { ...created, lessons };
  });

  // Pre-generate structured voice curricula in the background so lessons launch instantaneously.
  const explainCode = resolveExplanationLanguage(options.profile);
  void (async () => {
    const ordered = [...row.lessons].sort((a, b) => a.position - b.position);
    const totalLessons = ordered.length;
    for (const lesson of ordered) {
      try {
        const curriculum = await generateLessonCurriculum(
          {
            courseTitle: row.title,
            lessonTitle: lesson.title,
            lessonTranslation: lesson.translation,
            objective: lesson.objective,
            position: lesson.position,
            totalLessons,
            material: trimmedMaterial,
          },
          options.profile,
        );
        await db
          .update(courseLesson)
          .set({ curriculum, curriculumLanguage: explainCode })
          .where(eq(courseLesson.id, lesson.id));
      } catch (err) {
        console.warn(`Background curriculum pre-warm skipped for lesson ${lesson.id}:`, err);
      }
    }
  })();

  return row;
}

const analyzeSchema = z.object({
  prompt: z.string().trim().max(200).default(""),
  attachmentIds: attachmentIds.min(1),
});

async function loadCourse(userId: string, id: string) {
  const row = await db.query.course.findFirst({
    where: and(eq(course.id, id), eq(course.userId, userId)),
    with: { lessons: true },
  });
  if (!row) throw new HTTPException(404, { message: "Course not found" });
  return row;
}

function normalizeSearch(s: string) {
  return s
    .normalize("NFD")
    .replace(/[\u0300-\u036f]/g, "")
    .toLowerCase()
    .trim();
}

const aiLimit = rateLimit({ windowMs: 60_000, max: 15 });
const reportLimit = rateLimit({ windowMs: 3600_000, max: 10 });

export const courseRoutes = new Hono<AuthEnv>()
  .use(requireAuth)
  /** Personal library: returns only the user's own + saved topics, pinned first. */
  .get("/", async (c) => {
    const userId = c.get("user").id;
    const { targetLanguage } = await getProfile(userId);
    const rows = await db.query.course.findMany({
      where: and(eq(course.userId, userId), eq(course.language, targetLanguage)),
      with: { lessons: true },
      orderBy: [desc(course.updatedAt)],
    });
    const sorted = [...rows].sort((a, b) => {
      if (a.pinnedAt && b.pinnedAt) return b.pinnedAt.getTime() - a.pinnedAt.getTime();
      if (a.pinnedAt) return -1;
      if (b.pinnedAt) return 1;
      return b.updatedAt.getTime() - a.updatedAt.getTime();
    });
    return c.json({ courses: sorted.map((row) => serializeCourseSummary(row, row.lessons)) });
  })
  /** Dedicated Explore view (`08` / `12`): Zuno Official + Public Community topics by category & search query. */
  .get("/discover", async (c) => {
    const userId = c.get("user").id;
    const { targetLanguage, level } = await getProfile(userId);
    const category = (c.req.query("category") ?? "all").toLowerCase();
    const levelFilter = (c.req.query("level") ?? "all").toUpperCase();
    const rawQ = c.req.query("q") ?? "";
    const q = normalizeSearch(rawQ);

    const [publicRows, myRows] = await Promise.all([
      db.query.course.findMany({
        where: and(eq(course.language, targetLanguage), eq(course.visibility, "public")),
        with: { lessons: true },
        orderBy: [desc(course.learnersCount), desc(course.publishedAt), desc(course.updatedAt)],
        limit: 50,
      }),
      db.query.course.findMany({
        where: and(eq(course.userId, userId), eq(course.language, targetLanguage)),
        columns: { id: true, sourceCourseId: true },
      }),
    ]);

    const savedSourceIds = new Set(myRows.map((r) => r.sourceCourseId).filter(Boolean) as string[]);
    const myCourseIds = new Set(myRows.map((r) => r.id));

    const seeds = seedCoursesForLanguage(targetLanguage).map((seed) => ({
      id: seed.id,
      title: seed.generated.title,
      translation: seed.generated.translation,
      language: seed.language,
      category: seed.category,
      sourceKind: seed.sourceKind,
      authorHandle: seed.authorHandle,
      level: seed.level,
      learnersCount: seed.learnersCount,
      totalLessons: seed.generated.lessons.length,
      shareUrl: `${publicBaseUrl()}/c/${seed.id}`,
      alreadySaved: savedSourceIds.has(seed.id),
      lessons: seed.generated.lessons.map((l, idx) => ({
        position: idx + 1,
        title: l.title,
        translation: l.translation,
        objective: l.objective,
      })),
    }));

    const community = publicRows.map((row) => {
      const ordered = [...row.lessons].sort((a, b) => a.position - b.position);
      return {
        id: row.id,
        title: row.title,
        translation: row.translation,
        language: row.language,
        category: row.category ?? "daily_life",
        sourceKind: row.sourceKind === "system" ? ("system" as const) : ("community" as const),
        authorHandle: row.authorHandle ?? "@learner",
        level: row.level || level,
        learnersCount: row.learnersCount ?? 0,
        totalLessons: ordered.length,
        shareUrl: courseShareUrlOf(row),
        alreadySaved: myCourseIds.has(row.id) || savedSourceIds.has(row.id),
        lessons: ordered.map((l, idx) => ({
          position: l.position,
          title: l.title,
          translation: l.translation,
          objective: l.objective,
          estimatedMinutes: idx % 3 === 0 ? 4 : 5,
        })),
      };
    });

    const combined = [...seeds, ...community].filter((item) => {
      const catOk = category === "all" || item.category === category;
      if (!catOk) return false;
      const lvlOk = levelFilter === "ALL" || item.level.toUpperCase() === levelFilter;
      if (!lvlOk) return false;
      if (!q) return true;
      const hay = normalizeSearch(`${item.title} ${item.translation} ${item.authorHandle ?? ""} ${item.category}`);
      return hay.includes(q);
    });

    return c.json({
      official: combined.filter((i) => i.sourceKind === "system"),
      community: combined.filter((i) => i.sourceKind !== "system"),
    });
  })
  /** Preview a public or system topic by ID or shareToken (`09 · Community Preview`). */
  .get("/discover/:idOrToken", async (c) => {
    const userId = c.get("user").id;
    const idOrToken = c.req.param("idOrToken");
    const { level } = await getProfile(userId);

    const seed = findSeedCourse(idOrToken);
    if (seed) {
      const existing = await db.query.course.findFirst({
        where: and(eq(course.userId, userId), eq(course.sourceCourseId, seed.id)),
      });
      return c.json({
        course: {
          id: seed.id,
          title: seed.generated.title,
          translation: seed.generated.translation,
          language: seed.language,
          category: seed.category,
          sourceKind: seed.sourceKind,
          authorHandle: seed.authorHandle,
          level: seed.level,
          learnersCount: seed.learnersCount,
          totalLessons: seed.generated.lessons.length,
          shareUrl: `${publicBaseUrl()}/c/${seed.id}`,
          alreadySaved: Boolean(existing),
          savedCourseId: existing?.id ?? null,
          lessons: seed.generated.lessons.map((l, idx) => ({
            position: idx + 1,
            title: l.title,
            translation: l.translation,
            objective: l.objective,
            estimatedMinutes: idx % 3 === 0 ? 4 : 5,
          })),
        },
      });
    }

    const row =
      (await db.query.course.findFirst({
        where: and(eq(course.id, idOrToken), eq(course.visibility, "public")),
        with: { lessons: true },
      })) ??
      (await db.query.course.findFirst({
        where: and(eq(course.shareToken, idOrToken), eq(course.visibility, "public")),
        with: { lessons: true },
      }));

    if (!row) throw new HTTPException(404, { message: "Course not found or private" });
    const existing =
      row.userId === userId
        ? row
        : await db.query.course.findFirst({
            where: and(eq(course.userId, userId), eq(course.sourceCourseId, row.id)),
          });
    const ordered = [...row.lessons].sort((a, b) => a.position - b.position);
    return c.json({
      course: {
        id: row.id,
        title: row.title,
        translation: row.translation,
        language: row.language,
        category: row.category ?? "daily_life",
        sourceKind: row.sourceKind === "system" ? "system" : "community",
        authorHandle: row.authorHandle ?? "@learner",
        level: row.level || level,
        learnersCount: row.learnersCount ?? 0,
        totalLessons: ordered.length,
        shareUrl: courseShareUrlOf(row),
        alreadySaved: Boolean(existing),
        savedCourseId: existing?.id ?? null,
        lessons: ordered.map((l, idx) => ({
          position: l.position,
          title: l.title,
          translation: l.translation,
          objective: l.objective,
          estimatedMinutes: idx % 3 === 0 ? 4 : 5,
        })),
      },
    });
  })
  /** Interactive conversational Topic Builder turn (`10a` → `10b`) with mid-chat file uploads. */
  .post("/builder/turn", aiLimit, async (c) => {
    const userId = c.get("user").id;
    const body = await parseBody(c, builderTurnSchema);
    const profile = await getProfile(userId);
    const material = await materialForCourse(userId, body.attachmentIds);
    const notes = material.length ? materialNotes(material, 16_000) : null;
    const contextNote =
      material.length > 0
        ? `Read ${material[material.length - 1].fileName} · ${Math.max(2, material[material.length - 1].digest?.items.length || 3)} themes found`
        : null;
    const result = await generateCourseBuilderTurn({ turns: body.turns, materialNotes: notes }, profile);
    return c.json({ ...result, contextNote });
  })
  /** "Found in your material": sub-topics the learner can include or skip before creating the topic. */
  .post("/analyze", aiLimit, async (c) => {
    const userId = c.get("user").id;
    const body = await parseBody(c, analyzeSchema);
    const material = await materialForCourse(userId, body.attachmentIds);
    const parts = await analyzeMaterial(materialNotes(material), body.prompt, await getProfile(userId));
    return c.json({ parts });
  })
  .post("/", aiLimit, async (c) => {
    const currentUser = c.get("user");
    const userId = currentUser.id;
    const { prompt, recommendationId, attachmentIds, parts, draft } = await parseBody(c, createSchema);
    const profile = await getProfile(userId);
    const matchedRec = recommendationId
      ? profile.recommendedCourses.find((r) => r.id === recommendationId)
      : undefined;
    const material = await materialForCourse(userId, attachmentIds);
    const notes = material.length ? materialNotes(material) : null;

    let generated: GeneratedCourse;
    if (draft) {
      generated = {
        title: draft.title,
        translation: draft.translation,
        category: draft.category,
        lessons: draft.lessons,
      };
    } else {
      const rawGenerated = await generateCourse(
        matchedRec ? `${matchedRec.title} (${matchedRec.translation}): ${matchedRec.prompt}` : prompt,
        profile,
        notes ? { notes, focus: parts } : undefined,
      );
      generated = matchedRec
        ? { ...rawGenerated, title: matchedRec.title, translation: matchedRec.translation }
        : rawGenerated;
    }

    const trimmedMaterial = notes ? materialNotes(material, 12_000) : null;
    const row = await persistAndWarmCourse({
      userId,
      prompt: matchedRec?.prompt ?? draft?.prompt ?? prompt,
      generated,
      profile,
      trimmedMaterial,
      sourceKind: "user",
      authorHandle: authorHandleFor(currentUser.name, currentUser.email),
    });
    await bindMaterial(row.id, material);

    if (matchedRec) {
      await updateProfile(userId, {
        recommendedCourses: profile.recommendedCourses.filter((r) => r.id !== matchedRec.id),
      });
    }

    const lang = resolveRequestLang(c, profile.nativeLanguage);
    return c.json({ course: serializeCourseDetail(row, row.lessons, [], lang) }, 201);
  })
  /** Saves / forks a Zuno Official or Community topic into the user's personal library (`+ Add to my Topics`). */
  .post("/:id/save", aiLimit, async (c) => {
    const userId = c.get("user").id;
    const sourceId = c.req.param("id");
    const profile = await getProfile(userId);
    const lang = resolveRequestLang(c, profile.nativeLanguage);

    // Idempotent if already owned or saved
    const alreadyOwned = await db.query.course.findFirst({
      where: and(eq(course.id, sourceId), eq(course.userId, userId)),
      with: { lessons: true },
    });
    if (alreadyOwned) return c.json({ course: serializeCourseDetail(alreadyOwned, alreadyOwned.lessons, [], lang) });

    const alreadySaved = await db.query.course.findFirst({
      where: and(eq(course.userId, userId), eq(course.sourceCourseId, sourceId)),
      with: { lessons: true },
    });
    if (alreadySaved) return c.json({ course: serializeCourseDetail(alreadySaved, alreadySaved.lessons, [], lang) });

    const seed = findSeedCourse(sourceId);
    if (seed) {
      const saved = await persistAndWarmCourse({
        userId,
        prompt: seed.prompt,
        generated: seed.generated,
        profile: { ...profile, targetLanguage: seed.language as LearnerProfile["targetLanguage"] },
        sourceKind: seed.sourceKind,
        sourceCourseId: seed.id,
        authorHandle: seed.authorHandle,
      });
      return c.json({ course: serializeCourseDetail(saved, saved.lessons, [], lang) }, 201);
    }

    const source = await db.query.course.findFirst({
      where: and(eq(course.id, sourceId), eq(course.visibility, "public")),
      with: { lessons: true },
    });
    if (!source) throw new HTTPException(404, { message: "Course is no longer available" });

    const ordered = [...source.lessons].sort((a, b) => a.position - b.position);
    const courseId = randomUUID();
    const cloned = await db.transaction(async (tx) => {
      const [created] = await tx
        .insert(course)
        .values({
          id: courseId,
          userId,
          prompt: source.prompt,
          title: source.title,
          translation: source.translation,
          language: source.language,
          level: profile.level,
          category: source.category,
          visibility: "private",
          sourceKind: source.sourceKind === "system" ? "system" : "community",
          sourceCourseId: source.id,
          authorHandle: source.authorHandle ?? "@learner",
          // Never copy private raw material attachments — only generated lesson curriculum
          material: null,
        })
        .returning();
      const sameLevel = (source.level || "B1") === profile.level;
      const explainCode = resolveExplanationLanguage(profile);
      const lessons = await tx
        .insert(courseLesson)
        .values(
          ordered.map((l) => {
            const canReuseCurriculum = sameLevel && l.curriculum && l.curriculumLanguage === explainCode;
            return {
              id: randomUUID(),
              courseId,
              position: l.position,
              title: l.title,
              translation: l.translation,
              objective: l.objective,
              curriculum: canReuseCurriculum ? l.curriculum : null,
              curriculumLanguage: canReuseCurriculum ? explainCode : null,
            };
          }),
        )
        .returning();
      await tx
        .update(course)
        .set({ learnersCount: sql`${course.learnersCount} + 1` })
        .where(eq(course.id, source.id));
      return { ...created, lessons };
    });

    return c.json({ course: serializeCourseDetail(cloned, cloned.lessons, [], lang) }, 201);
  })
  .get("/:id", async (c) => {
    const userId = c.get("user").id;
    const [row, profile] = await Promise.all([loadCourse(userId, c.req.param("id")), getProfile(userId)]);
    const lang = resolveRequestLang(c, profile.nativeLanguage);
    const checkpoints = await db
      .select()
      .from(lessonSessionCheckpoint)
      .where(and(eq(lessonSessionCheckpoint.userId, userId), eq(lessonSessionCheckpoint.courseId, row.id)));
    return c.json({ course: serializeCourseDetail(row, row.lessons, checkpoints, lang) });
  })
  /** Pin / unpin, rename, or update category. */
  .patch("/:id", async (c) => {
    const userId = c.get("user").id;
    const [row, profile] = await Promise.all([loadCourse(userId, c.req.param("id")), getProfile(userId)]);
    const lang = resolveRequestLang(c, profile.nativeLanguage);
    const body = await parseBody(c, updateCourseSchema);
    const [updated] = await db
      .update(course)
      .set({
        ...(body.pinned !== undefined && { pinnedAt: body.pinned ? new Date() : null }),
        ...(body.category !== undefined && { category: body.category }),
        ...(body.title !== undefined && { title: body.title }),
      })
      .where(eq(course.id, row.id))
      .returning();
    const checkpoints = await db
      .select()
      .from(lessonSessionCheckpoint)
      .where(and(eq(lessonSessionCheckpoint.userId, userId), eq(lessonSessionCheckpoint.courseId, row.id)));
    return c.json({ course: serializeCourseDetail(updated, row.lessons, checkpoints, lang) });
  })
  /** Topic settings (`10c` / `11`): Only me vs Public to community. */
  .put("/:id/share", async (c) => {
    const currentUser = c.get("user");
    const [row, profile] = await Promise.all([loadCourse(currentUser.id, c.req.param("id")), getProfile(currentUser.id)]);
    const lang = resolveRequestLang(c, profile.nativeLanguage);
    if (row.sourceKind !== "user") {
      throw new HTTPException(403, { message: "Only courses you created can change visibility." });
    }
    const { visibility } = await parseBody(c, shareSchema);
    const [updated] = await db
      .update(course)
      .set({
        visibility,
        ...(visibility === "public" && !row.shareToken && { shareToken: randomBytes(12).toString("base64url") }),
        ...(visibility === "public" && !row.publishedAt && { publishedAt: new Date() }),
        ...(!row.authorHandle && { authorHandle: authorHandleFor(currentUser.name, currentUser.email) }),
      })
      .where(eq(course.id, row.id))
      .returning();
    const checkpoints = await db
      .select()
      .from(lessonSessionCheckpoint)
      .where(and(eq(lessonSessionCheckpoint.userId, currentUser.id), eq(lessonSessionCheckpoint.courseId, row.id)));
    return c.json({
      visibility: updated.visibility,
      shareUrl: courseShareUrlOf(updated),
      learnersCount: updated.learnersCount,
      course: serializeCourseDetail(updated, row.lessons, checkpoints, lang),
    });
  })
  /** Report a saved or discovered community topic (`14`). */
  .post("/:id/report", reportLimit, async (c) => {
    const current = c.get("user");
    const targetId = c.req.param("id");
    const body = await parseBody(c, reportSchema);
    const id = randomUUID();
    await db.insert(communityReport).values({
      id,
      userId: current.id,
      targetKind: "course",
      targetId,
      reason: body.reason,
      details: body.details || null,
    });
    const to = process.env.REPORTS_EMAIL;
    if (to) {
      sendEmail({
        to,
        subject: `Community course report: ${body.reason}`,
        heading: `Report on course ${targetId}`,
        paragraphs: [
          `Reason: ${body.reason}`,
          `Details: ${body.details || "(none)"}`,
          `Reporter: ${current.email} (${current.id})`,
          `Report id: ${id}`,
        ],
      }).catch((err) => console.error("Report email failed:", err));
    }
    return c.json({ id }, 201);
  })
  .delete("/:id", async (c) => {
    const row = await loadCourse(c.get("user").id, c.req.param("id"));
    const removeFiles = await collectConversationFiles(await conversationIdsWhere(eq(conversation.courseId, row.id)));
    const removeMaterial = await collectCourseFiles(row.id);
    await db.delete(course).where(eq(course.id, row.id));
    await Promise.all([removeFiles(), removeMaterial()]);
    return c.body(null, 204);
  })
  .post("/:id/reset", async (c) => {
    const row = await loadCourse(c.get("user").id, c.req.param("id"));
    const removeFiles = await collectConversationFiles(await conversationIdsWhere(eq(conversation.courseId, row.id)));
    const lessonIds = row.lessons.map((l) => l.id);
    await db.transaction(async (tx) => {
      await tx.update(courseLesson).set({ completedAt: null }).where(eq(courseLesson.courseId, row.id));
      if (lessonIds.length > 0) {
        for (const lid of lessonIds) {
          await tx.delete(lessonEvaluation).where(eq(lessonEvaluation.lessonId, lid));
          await tx.delete(lessonSessionCheckpoint).where(eq(lessonSessionCheckpoint.lessonId, lid));
        }
      }
      await tx.delete(conversation).where(eq(conversation.courseId, row.id));
    });
    await removeFiles();
    const [fresh, profile] = await Promise.all([loadCourse(row.userId, row.id), getProfile(row.userId)]);
    const lang = resolveRequestLang(c, profile.nativeLanguage);
    return c.json({ course: serializeCourseDetail(fresh, fresh.lessons, [], lang) });
  })
  /** Opens the lesson's conversation, creating it (with the tutor's opening line) on first visit. */
  .post("/:id/lessons/:lessonId/start", aiLimit, async (c) => {
    const userId = c.get("user").id;
    const row = await loadCourse(userId, c.req.param("id"));
    const lesson = row.lessons.find((item) => item.id === c.req.param("lessonId"));
    if (!lesson) throw new HTTPException(404, { message: "Lesson not found" });

    let thread = await db.query.conversation.findFirst({
      where: and(eq(conversation.userId, userId), eq(conversation.lessonId, lesson.id)),
      orderBy: [desc(conversation.updatedAt)],
    });
    if (!thread) {
      const profile = await getProfile(userId);
      thread = await createConversation(
        { userId, kind: "lesson", title: lesson.title, language: row.language, courseId: row.id, lessonId: lesson.id },
        profile,
        { withOpening: true },
      );
    }
    const messages = await listMessages(thread.id);
    return c.json({ conversation: serializeConversation(thread), messages: await serializeMessages(messages) });
  })
  .post("/:id/lessons/:lessonId/complete", async (c) => {
    const row = await loadCourse(c.get("user").id, c.req.param("id"));
    const lessonId = c.req.param("lessonId");
    if (!row.lessons.some((item) => item.id === lessonId)) throw new HTTPException(404, { message: "Lesson not found" });
    await db
      .update(courseLesson)
      .set({ completedAt: new Date() })
      .where(and(eq(courseLesson.id, lessonId), eq(courseLesson.courseId, row.id), isNull(courseLesson.completedAt)));
    await db.update(course).set({ updatedAt: new Date() }).where(eq(course.id, row.id));
    await checkCourseCompleted(row.id);
    const [fresh, profile] = await Promise.all([loadCourse(row.userId, row.id), getProfile(row.userId)]);
    const lang = resolveRequestLang(c, profile.nativeLanguage);
    return c.json({ course: serializeCourseDetail(fresh, fresh.lessons, [], lang) });
  });
