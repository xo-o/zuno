import type {
  conversation,
  lessonEvaluation,
  lessonSessionCheckpoint,
  message,
  roleplay,
  course,
  courseLesson,
} from "../db/app-schema.js";
import { serializeAttachment, type AttachmentRow } from "./attachments.js";
import { presignDownload } from "./storage.js";
import { uiT } from "./ui-copy.js";

type CourseRow = typeof course.$inferSelect;
type LessonRow = typeof courseLesson.$inferSelect;
type LessonEvaluationRow = typeof lessonEvaluation.$inferSelect;
type LessonCheckpointRow = typeof lessonSessionCheckpoint.$inferSelect;

export const MINUTES_PER_LESSON = 5;

export type CourseStatus = "not_started" | "in_progress" | "completed";
export type LessonStatus = "done" | "paused" | "current" | "upcoming";

function progressOf(lessons: LessonRow[]) {
  const total = lessons.length;
  const completed = lessons.filter((lesson) => lesson.completedAt).length;
  const status: CourseStatus = completed === 0 ? "not_started" : completed >= total ? "completed" : "in_progress";
  const remaining = Math.max(0, total - completed);
  return {
    total,
    completed,
    percent: total ? Math.round((completed / total) * 100) : 0,
    estimatedMinutesLeft: remaining * MINUTES_PER_LESSON,
    status,
  };
}

export function courseProgressLabel(lessons: LessonRow[], lang?: string | null) {
  const { status, completed, total } = progressOf(lessons);
  return status === "completed"
    ? uiT(lang, "courseCompleted")
    : uiT(lang, "courseLessonsProgress", { completed, total });
}

export function courseShareUrlOf(row: Pick<CourseRow, "visibility" | "shareToken">) {
  return row.visibility === "public" && row.shareToken ? `${publicBaseUrl()}/c/${row.shareToken}` : null;
}

export function roleplayShareUrlOf(row: Pick<typeof roleplay.$inferSelect, "visibility" | "shareToken">) {
  return row.visibility === "public" && row.shareToken ? `${publicBaseUrl()}/r/${row.shareToken}` : null;
}

export function serializeCourseSummary(row: CourseRow, lessons: LessonRow[]) {
  const progress = progressOf(lessons);
  return {
    id: row.id,
    title: row.title,
    translation: row.translation,
    language: row.language,
    level: row.level ?? "B1",
    category: row.category ?? "daily_life",
    visibility: row.visibility ?? "private",
    sourceKind: row.sourceKind ?? "user",
    shareUrl: courseShareUrlOf(row),
    sourceCourseId: row.sourceCourseId ?? null,
    authorHandle: row.authorHandle ?? null,
    learnersCount: row.learnersCount ?? 0,
    pinned: row.pinnedAt !== null && row.pinnedAt !== undefined,
    pinnedAt: row.pinnedAt?.toISOString() ?? null,
    totalLessons: progress.total,
    completedLessons: progress.completed,
    estimatedMinutesLeft: progress.estimatedMinutesLeft,
    progress: progress.percent,
    status: progress.status,
    updatedAt: row.updatedAt.toISOString(),
  };
}

export function serializeLessonCheckpoint(cp: LessonCheckpointRow) {
  return {
    id: cp.id,
    lessonId: cp.lessonId,
    status: cp.status,
    stage: cp.stage,
    stageNumber: cp.stageNumber,
    totalStages: cp.totalStages,
    stageLabel: cp.stageLabel,
    progressPct: cp.progressPct,
    elapsedSec: cp.elapsedSec,
    quietMode: cp.quietMode,
    stateSnapshot: cp.stateSnapshot ?? {},
    recentTurns: cp.recentTurns ?? [],
    updatedAt: cp.updatedAt.toISOString(),
  };
}

export function serializeCourseDetail(
  row: CourseRow,
  lessons: LessonRow[],
  checkpoints: LessonCheckpointRow[] = [],
  lang?: string | null,
) {
  const sorted = [...lessons].sort((a, b) => a.position - b.position);
  const checkpointByLessonId = new Map<string, LessonCheckpointRow>();
  for (const cp of checkpoints) {
    if (cp.status === "paused" || cp.status === "active") {
      checkpointByLessonId.set(cp.lessonId, cp);
    }
  }
  const pausedLesson = sorted.find((l) => !l.completedAt && checkpointByLessonId.has(l.id));
  const currentId = pausedLesson?.id ?? sorted.find((lesson) => !lesson.completedAt)?.id;
  return {
    ...serializeCourseSummary(row, sorted),
    modeSummary: uiT(lang, "modeSpeakingAndWriting"),
    lessons: sorted.map((lesson) => {
      const cp = !lesson.completedAt ? checkpointByLessonId.get(lesson.id) : undefined;
      const status: LessonStatus = lesson.completedAt
        ? "done"
        : cp
          ? "paused"
          : lesson.id === currentId
            ? "current"
            : "upcoming";
      return {
        id: lesson.id,
        position: lesson.position,
        title: lesson.title,
        translation: lesson.translation,
        objective: lesson.objective,
        completedAt: lesson.completedAt?.toISOString() ?? null,
        status,
        checkpoint: cp
          ? {
              stage: cp.stage,
              stageNumber: cp.stageNumber,
              totalStages: cp.totalStages,
              stageLabel: cp.stageLabel,
              progressPct: cp.progressPct,
              elapsedSec: cp.elapsedSec,
              quietMode: cp.quietMode,
              updatedAt: cp.updatedAt.toISOString(),
            }
          : null,
      };
    }),
  };
}

export function serializeLessonEvaluation(
  row: LessonEvaluationRow,
  lesson: Pick<LessonRow, "id" | "courseId" | "position" | "title" | "translation">,
  totalLessons: number,
  nextLessonId: string | null,
) {
  const spokenTurnsCount = row.spokenTurnsCount ?? 0;
  const writingScore = row.writingScore ?? null;
  // Preserve `speakingScore: null` for Quiet Mode completions (`spokenTurnsCount == 0` with a writing score)
  // so clients render `—` instead of echoing the writing-based pronunciationScore fallback.
  const speakingScore =
    row.speakingScore !== null && row.speakingScore !== undefined
      ? row.speakingScore
      : spokenTurnsCount > 0 || writingScore === null
        ? row.pronunciationScore
        : null;

  return {
    id: row.id,
    lessonId: lesson.id,
    courseId: lesson.courseId,
    lessonPosition: lesson.position,
    totalLessons,
    lessonTitle: lesson.title,
    lessonTranslation: lesson.translation,
    durationSec: row.durationSec,
    pronunciationScore: row.pronunciationScore,
    speakingScore,
    writingScore,
    spokenTurnsCount,
    writtenTurnsCount: row.writtenTurnsCount ?? 0,
    partial: row.partial ?? false,
    goalsCompleted: row.goalsCompleted,
    goalsTotal: row.goalsTotal,
    fluencyLabel: row.fluencyLabel,
    coachNotes: row.coachNotes ?? [],
    phraseResults: row.phraseResults ?? [],
    nextLessonId,
    createdAt: row.createdAt.toISOString(),
  };
}

export function serializeRoleplay(row: typeof roleplay.$inferSelect) {
  return {
    id: row.id,
    title: row.title,
    scenario: row.scenario,
    userRole: row.userRole,
    aiRole: row.aiRole,
    setting: row.setting,
    language: row.language,
    level: row.level ?? "B1",
    goals: row.goals ?? [],
    category: row.category ?? "social",
    visibility: row.visibility ?? "private",
    sourceKind: row.sourceKind ?? "user",
    shareUrl: roleplayShareUrlOf(row),
    sourceRoleplayId: row.sourceRoleplayId ?? null,
    authorHandle: row.authorHandle ?? null,
    practicedCount: row.practicedCount ?? 0,
    pinned: row.pinnedAt !== null && row.pinnedAt !== undefined,
    pinnedAt: row.pinnedAt?.toISOString() ?? null,
    updatedAt: row.updatedAt.toISOString(),
  };
}

export function publicBaseUrl() {
  return (process.env.PUBLIC_BASE_URL || process.env.BETTER_AUTH_URL || "http://localhost:3000").replace(/\/+$/, "");
}

/** Public read-only link for a shared chat, or null while it's private. */
export function shareUrlOf(row: typeof conversation.$inferSelect) {
  return row.visibility === "public" && row.shareToken ? `${publicBaseUrl()}/s/${row.shareToken}` : null;
}

export function serializeConversation(row: typeof conversation.$inferSelect) {
  return {
    id: row.id,
    kind: row.kind,
    title: row.title,
    language: row.language,
    tutorId: row.tutorId ?? null,
    roleplayId: row.roleplayId,
    courseId: row.courseId,
    lessonId: row.lessonId,
    pinned: row.pinnedAt !== null,
    pinnedAt: row.pinnedAt?.toISOString() ?? null,
    visibility: row.visibility,
    shareUrl: shareUrlOf(row),
    levelCheck: row.levelCheck,
    createdAt: row.createdAt.toISOString(),
    updatedAt: row.updatedAt.toISOString(),
  };
}

type MessageRow = typeof message.$inferSelect & { attachments?: AttachmentRow[] };

export async function serializeMessage(row: MessageRow) {
  let metadata: Record<string, unknown> | null = row.metadata ? { ...row.metadata } : null;
  if (metadata && typeof metadata.voiceNote === "object" && metadata.voiceNote !== null) {
    const vn = metadata.voiceNote as Record<string, unknown>;
    const storageKey = typeof vn.storageKey === "string" ? vn.storageKey : "";
    let audioUrl: string | null = typeof vn.audioUrl === "string" ? vn.audioUrl : null;
    if (storageKey) {
      try {
        audioUrl = await presignDownload(storageKey, "voice-note.m4a");
      } catch {
        audioUrl = null;
      }
    }
    metadata = {
      ...metadata,
      voiceNote: {
        ...vn,
        audioUrl,
      },
    };
  }
  return {
    id: row.id,
    role: row.role,
    kind: row.kind,
    text: row.text,
    translation: row.translation,
    feedback: row.feedback,
    glossary: row.glossary ?? [],
    viaVoice: row.viaVoice,
    contextNote: row.contextNote,
    metadata,
    attachments: await Promise.all((row.attachments ?? []).map(serializeAttachment)),
    createdAt: row.createdAt.toISOString(),
  };
}

export function serializeMessages(rows: MessageRow[]) {
  return Promise.all(rows.map(serializeMessage));
}
