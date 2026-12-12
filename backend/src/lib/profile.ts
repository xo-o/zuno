import { and, desc, eq, sql } from "drizzle-orm";
import { conversation, roleplay, course, userLanguageProgress, userProfile, type RecommendedCourse } from "../db/app-schema.js";
import { db } from "../db/index.js";
import {
  defaultAccent,
  isAccentOf,
  isAppLanguageCode,
  isLanguageCode,
  LEVELS,
  type AppLanguageCode,
  type LanguageCode,
  type Level,
} from "./languages.js";
import { resolveTutor, TUTOR_IDS, TUTOR_VOICES, type TutorId, type TutorVoice } from "./voices.js";

export { TUTOR_IDS, TUTOR_VOICES, type TutorId, type TutorVoice };
export const TEACHING_STYLES = ["balanced", "gentle", "immersive"] as const;
export const FOCUSES = ["conversation", "travel", "work", "exams", "culture"] as const;
export const DAILY_GOALS = [5, 10, 15, 20, 30] as const;

export type TeachingStyle = (typeof TEACHING_STYLES)[number];
export type Focus = (typeof FOCUSES)[number];

export type Preferences = {
  tutorId: TutorId;
  tutorVoice: TutorVoice;
  teachingStyle: TeachingStyle;
  strictMode: boolean;
  handsFree: boolean;
  suggestReplies: boolean;
  showTranslations: boolean;
  /** Derived from `resolveExplanationLanguage(profile) === profile.targetLanguage`. */
  teachInTarget: boolean;
  /** Per-target-language teaching/explanations language code, or `null` to match `nativeLanguage`. */
  explanationLanguage: LanguageCode | null;
  dailyGoalMin: number;
  focus: Focus;
};

/** Single source of truth for the active teaching/explanations language code. */
export function resolveExplanationLanguage(
  profile: Pick<LearnerProfile, "nativeLanguage" | "explanationLanguage">,
): LanguageCode {
  return profile.explanationLanguage ?? profile.nativeLanguage;
}

/** True when explanations/teaching happen in the target language itself (Immersion). */
export function isImmersionMode(
  profile: Pick<LearnerProfile, "targetLanguage" | "nativeLanguage" | "explanationLanguage">,
): boolean {
  return resolveExplanationLanguage(profile) === profile.targetLanguage;
}

export type LearnerProfile = Preferences & {
  targetLanguage: LanguageCode;
  nativeLanguage: AppLanguageCode;
  level: Level;
  accent: string;
  /** False until the level for the current language has been checked or picked. */
  levelChecked: boolean;
  interests: string[];
  goalNote: string | null;
  onboardingCompleted: boolean;
  onboardingCompletedAt: string | null;
  keyboardTipDismissed: boolean;
  recommendedCourses: RecommendedCourse[];
  plan: "free" | "pro";
  planExpiresAt: string | null;
};

type ProfileRow = typeof userProfile.$inferSelect;

function oneOf<T extends string>(values: readonly T[], value: string, fallback: T): T {
  return (values as readonly string[]).includes(value) ? (value as T) : fallback;
}

function normalize(row: ProfileRow, levelChecked: boolean): LearnerProfile {
  const targetLanguage = isLanguageCode(row.targetLanguage) ? row.targetLanguage : "es";
  const nativeLanguage = isAppLanguageCode(row.nativeLanguage) ? row.nativeLanguage : "en";
  const explanationLanguage =
    row.explanationLanguage && isLanguageCode(row.explanationLanguage) ? row.explanationLanguage : null;
  const resolvedTutor = resolveTutor(row.tutorId, row.tutorVoice);
  return {
    targetLanguage,
    nativeLanguage,
    level: oneOf(LEVELS, row.level, "B1"),
    accent: row.accent && isAccentOf(targetLanguage, row.accent) ? row.accent : defaultAccent(targetLanguage),
    levelChecked,
    tutorId: resolvedTutor.id,
    tutorVoice: resolvedTutor.voicePreset,
    teachingStyle: oneOf(TEACHING_STYLES, row.teachingStyle, "balanced"),
    strictMode: row.strictMode,
    handsFree: row.handsFree,
    suggestReplies: row.suggestReplies,
    showTranslations: row.showTranslations,
    teachInTarget: (explanationLanguage ?? nativeLanguage) === targetLanguage,
    explanationLanguage,
    dailyGoalMin: row.dailyGoalMin,
    focus: oneOf(FOCUSES, row.focus, "conversation"),
    interests: Array.isArray(row.interests) ? row.interests : [],
    goalNote: row.goalNote || null,
    onboardingCompleted: row.onboardingCompletedAt !== null,
    onboardingCompletedAt: row.onboardingCompletedAt?.toISOString() ?? null,
    keyboardTipDismissed: row.keyboardTipDismissedAt !== null && row.keyboardTipDismissedAt !== undefined,
    recommendedCourses: Array.isArray(row.recommendedCourses) ? row.recommendedCourses : [],
    plan: row.plan === "pro" && (!row.planExpiresAt || row.planExpiresAt > new Date()) ? "pro" : "free",
    planExpiresAt: row.planExpiresAt?.toISOString() ?? null,
  };
}

async function loadRow(userId: string): Promise<ProfileRow> {
  const existing = await db.query.userProfile.findFirst({ where: eq(userProfile.userId, userId) });
  if (existing) {
    if (existing.onboardingCompletedAt === null) {
      // Accounts created before onboarding existed already have conversations, topics, or roleplays.
      const [hasConv, hasCourse, hasRoleplay] = await Promise.all([
        db.query.conversation.findFirst({ where: eq(conversation.userId, userId), columns: { id: true } }),
        db.query.course.findFirst({ where: eq(course.userId, userId), columns: { id: true } }),
        db.query.roleplay.findFirst({ where: eq(roleplay.userId, userId), columns: { id: true } }),
      ]);
      if (hasConv || hasCourse || hasRoleplay) {
        const completedAt = existing.createdAt ?? new Date();
        const [updated] = await db
          .update(userProfile)
          .set({ onboardingCompletedAt: completedAt })
          .where(eq(userProfile.userId, userId))
          .returning();
        if (updated) return updated;
      }
    }
    return existing;
  }
  await db.insert(userProfile).values({ userId }).onConflictDoNothing();
  return (await db.query.userProfile.findFirst({ where: eq(userProfile.userId, userId) }))!;
}

/**
 * Progress row for the profile's current language. Profiles created before per-language progress
 * existed are backfilled here, counting their level as already checked.
 */
async function currentProgress(row: ProfileRow) {
  const existing = await db.query.userLanguageProgress.findFirst({
    where: and(eq(userLanguageProgress.userId, row.userId), eq(userLanguageProgress.language, row.targetLanguage)),
  });
  if (existing) return existing;
  const [created] = await db
    .insert(userLanguageProgress)
    .values({
      userId: row.userId,
      language: row.targetLanguage,
      level: row.level,
      accent: row.accent,
      explanationLanguage: row.explanationLanguage ?? null,
      levelCheckedAt: new Date(),
    })
    .onConflictDoNothing()
    .returning();
  return (
    created ??
    (await db.query.userLanguageProgress.findFirst({
      where: and(eq(userLanguageProgress.userId, row.userId), eq(userLanguageProgress.language, row.targetLanguage)),
    }))!
  );
}

/** Returns the learner's profile, creating the default (Spanish · B1) on first access. */
export async function getProfile(userId: string): Promise<LearnerProfile> {
  const [row, allProgress] = await Promise.all([
    loadRow(userId),
    db.query.userLanguageProgress.findMany({ where: eq(userLanguageProgress.userId, userId) }),
  ]);
  const existing = allProgress.find((p) => p.language === row.targetLanguage);
  const progress = existing ?? (await currentProgress(row));
  return normalize(row, progress.levelCheckedAt !== null);
}

/**
 * Returns the learner's profile scoped to a specific conversation [language], resolving that
 * language's own stored CEFR level, accent, and levelChecked state from `user_language_progress`.
 */
export async function getProfileForLanguage(userId: string, language: string): Promise<LearnerProfile> {
  const [row, allProgress] = await Promise.all([
    loadRow(userId),
    db.query.userLanguageProgress.findMany({ where: eq(userLanguageProgress.userId, userId) }),
  ]);
  const targetProgress = allProgress.find((p) => p.language === row.targetLanguage) ?? (await currentProgress(row));
  const profile = normalize(row, targetProgress.levelCheckedAt !== null);
  if (!isLanguageCode(language) || language === profile.targetLanguage) {
    return profile;
  }
  const progress = allProgress.find((p) => p.language === language);
  const scopedExplanation =
    progress?.explanationLanguage && isLanguageCode(progress.explanationLanguage)
      ? progress.explanationLanguage
      : null;
  return {
    ...profile,
    targetLanguage: language,
    level: progress ? oneOf(LEVELS, progress.level, "B1") : "B1",
    accent:
      progress?.accent && isAccentOf(language, progress.accent)
        ? progress.accent
        : defaultAccent(language),
    explanationLanguage: scopedExplanation,
    teachInTarget: (scopedExplanation ?? profile.nativeLanguage) === language,
    levelChecked: progress ? progress.levelCheckedAt !== null : false,
  };
}

export type ProfilePatch = Partial<Preferences> & {
  targetLanguage?: LanguageCode;
  nativeLanguage?: AppLanguageCode;
  level?: Level;
  accent?: string;
  interests?: string[];
  goalNote?: string | null;
  onboardingCompletedAt?: Date | null;
  keyboardTipDismissed?: boolean;
  recommendedCourses?: RecommendedCourse[];
  /** The level came from a level check (or an explicit pick), so the language counts as checked. */
  markLevelChecked?: boolean;
};

export class InvalidAccentError extends Error {}

/**
 * Applies a profile change. Switching the target language stores the old language's level, accent,
 * and explanationLanguage, and restores the new one's (or starts it unchecked at B1 with its
 * default accent and Match-app-language explanations).
 */
export async function updateProfile(userId: string, patch: ProfilePatch): Promise<LearnerProfile> {
  const row = await loadRow(userId);
  await currentProgress(row);
  const {
    targetLanguage,
    level,
    accent,
    explanationLanguage,
    teachInTarget: _ignoredTeachInTarget,
    markLevelChecked,
    interests,
    goalNote,
    onboardingCompletedAt,
    keyboardTipDismissed,
    recommendedCourses,
    ...rest
  } = patch;

  const language = targetLanguage ?? (isLanguageCode(row.targetLanguage) ? row.targetLanguage : "es");
  const effectiveNative = rest.nativeLanguage ?? (isAppLanguageCode(row.nativeLanguage) ? row.nativeLanguage : "en");
  if (accent !== undefined && !isAccentOf(language, accent)) throw new InvalidAccentError("Unknown accent for this language");

  const values: Partial<typeof userProfile.$inferInsert> = { ...rest };
  if (patch.tutorId !== undefined || patch.tutorVoice !== undefined) {
    const nextTutor = resolveTutor(patch.tutorId, patch.tutorVoice);
    values.tutorId = nextTutor.id;
    values.tutorVoice = nextTutor.voicePreset;
  }
  if (interests !== undefined) values.interests = interests;
  if (goalNote !== undefined) values.goalNote = goalNote;
  if (onboardingCompletedAt !== undefined) values.onboardingCompletedAt = onboardingCompletedAt;
  if (keyboardTipDismissed !== undefined) {
    values.keyboardTipDismissedAt = keyboardTipDismissed ? new Date() : null;
  }
  if (recommendedCourses !== undefined) values.recommendedCourses = recommendedCourses;

  let activeExplanation: LanguageCode | null =
    row.explanationLanguage && isLanguageCode(row.explanationLanguage) ? row.explanationLanguage : null;

  if (targetLanguage && targetLanguage !== row.targetLanguage) {
    if (onboardingCompletedAt && row.onboardingCompletedAt === null) {
      // Fresh onboarding switching away from the default "es": drop the untouched placeholder progress row.
      await db
        .delete(userLanguageProgress)
        .where(and(eq(userLanguageProgress.userId, userId), eq(userLanguageProgress.language, row.targetLanguage)));
    } else {
      // Remember where the learner left the previous language (level, accent, and per-target explanationLanguage).
      await db
        .update(userLanguageProgress)
        .set({
          level: row.level,
          accent: row.accent,
          explanationLanguage: row.explanationLanguage ?? null,
          lastActiveAt: sql`now()`,
        })
        .where(and(eq(userLanguageProgress.userId, userId), eq(userLanguageProgress.language, row.targetLanguage)));
    }
    await db
      .insert(userLanguageProgress)
      .values({ userId, language: targetLanguage, level: "B1", accent: defaultAccent(targetLanguage), explanationLanguage: null })
      .onConflictDoNothing();
    const next = (await db.query.userLanguageProgress.findFirst({
      where: and(eq(userLanguageProgress.userId, userId), eq(userLanguageProgress.language, targetLanguage)),
    }))!;
    activeExplanation =
      next.explanationLanguage && isLanguageCode(next.explanationLanguage) ? next.explanationLanguage : null;
    values.targetLanguage = targetLanguage;
    values.level = next.level;
    values.accent = next.accent ?? defaultAccent(targetLanguage);
    values.explanationLanguage = activeExplanation;
    values.teachInTarget = (activeExplanation ?? effectiveNative) === targetLanguage;
    if (recommendedCourses === undefined) {
      values.recommendedCourses = [];
    }
    await db
      .update(userLanguageProgress)
      .set({ lastActiveAt: sql`now()` })
      .where(and(eq(userLanguageProgress.userId, userId), eq(userLanguageProgress.language, targetLanguage)));
  }

  if (level) values.level = level;
  if (accent !== undefined) values.accent = accent;
  if (explanationLanguage !== undefined) {
    activeExplanation = explanationLanguage;
    values.explanationLanguage = explanationLanguage;
    values.teachInTarget = (explanationLanguage ?? effectiveNative) === language;
  } else if (rest.nativeLanguage !== undefined) {
    values.teachInTarget = (activeExplanation ?? effectiveNative) === language;
  }

  if (Object.keys(values).length) {
    await db.update(userProfile).set(values).where(eq(userProfile.userId, userId));
  }

  // Write level, accent, and explanationLanguage through to the current language's progress.
  if (level || accent !== undefined || explanationLanguage !== undefined || markLevelChecked) {
    await db
      .update(userLanguageProgress)
      .set({
        ...(level && { level }),
        ...(accent !== undefined && { accent }),
        ...(explanationLanguage !== undefined && { explanationLanguage }),
        ...((markLevelChecked || level) && { levelCheckedAt: sql`coalesce(${userLanguageProgress.levelCheckedAt}, now())` }),
      })
      .where(and(eq(userLanguageProgress.userId, userId), eq(userLanguageProgress.language, language)));
  }

  return getProfile(userId);
}

/** Every language the learner has studied, most recent first. */
export async function languageProgress(userId: string, current: LearnerProfile) {
  const rows = await db.query.userLanguageProgress.findMany({
    where: eq(userLanguageProgress.userId, userId),
    orderBy: [desc(userLanguageProgress.lastActiveAt)],
  });
  return rows
    .filter((row) => isLanguageCode(row.language))
    .map((row) => {
      const isCurrent = row.language === current.targetLanguage;
      const rowExplanation =
        row.explanationLanguage && isLanguageCode(row.explanationLanguage) ? row.explanationLanguage : null;
      return {
        language: row.language,
        level: isCurrent ? current.level : row.level,
        accent: isCurrent ? current.accent : (row.accent ?? defaultAccent(row.language as LanguageCode)),
        explanationLanguage: isCurrent ? current.explanationLanguage : rowExplanation,
        levelChecked: isCurrent ? current.levelChecked : row.levelCheckedAt !== null,
        lastActiveAt: row.lastActiveAt.toISOString(),
      };
    });
}
