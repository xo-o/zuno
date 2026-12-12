import { relations } from "drizzle-orm";
import { boolean, date, index, integer, jsonb, pgTable, primaryKey, text, timestamp, uniqueIndex } from "drizzle-orm/pg-core";
import { user } from "./auth-schema.js";

export type RecommendedCourse = {
  id: string;
  title: string;
  translation: string;
  reason: string;
  prompt: string;
};

/**
 * Learning preferences. One row per user, created lazily on first read. `level` and `accent` are the
 * current target language's values (denormalised from user_language_progress for the tutor).
 */
export const userProfile = pgTable(
  "user_profile",
  {
    userId: text("user_id")
      .primaryKey()
      .references(() => user.id, { onDelete: "cascade" }),
    targetLanguage: text("target_language").default("es").notNull(),
    nativeLanguage: text("native_language").default("en").notNull(),
    level: text("level").default("B1").notNull(),
    accent: text("accent"),
    // Preferences & learning goals (Settings · Preferences / Learning)
    tutorId: text("tutor_id").default("sofia").notNull(),
    tutorVoice: text("tutor_voice").default("warm").notNull(),
    teachingStyle: text("teaching_style").default("balanced").notNull(),
    strictMode: boolean("strict_mode").default(false).notNull(),
    handsFree: boolean("hands_free").default(true).notNull(),
    suggestReplies: boolean("suggest_replies").default(true).notNull(),
    showTranslations: boolean("show_translations").default(true).notNull(),
    teachInTarget: boolean("teach_in_target").default(false).notNull(),
    /** Per-target-language teaching/explanations language code (null = match nativeLanguage). Denormalised from user_language_progress. */
    explanationLanguage: text("explanation_language"),
    dailyGoalMin: integer("daily_goal_min").default(15).notNull(),
    focus: text("focus").default("conversation").notNull(),
    interests: jsonb("interests").$type<string[]>().default([]).notNull(),
    goalNote: text("goal_note"),
    onboardingCompletedAt: timestamp("onboarding_completed_at"),
    keyboardTipDismissedAt: timestamp("keyboard_tip_dismissed_at"),
    recommendedCourses: jsonb("recommended_courses").$type<RecommendedCourse[]>(),
    openToSpeak: boolean("open_to_speak").default(true).notNull(),
    allowCallInvites: boolean("allow_call_invites").default(true).notNull(),
    whoCanMessage: text("who_can_message", { enum: ["partners", "everyone", "nobody"] }).default("partners").notNull(),
    lastSeenAt: timestamp("last_seen_at").defaultNow().notNull(),
    plan: text("plan", { enum: ["free", "pro"] }).default("free").notNull(),
    planExpiresAt: timestamp("plan_expires_at"),
    createdAt: timestamp("created_at").defaultNow().notNull(),
    updatedAt: timestamp("updated_at")
      .defaultNow()
      .$onUpdate(() => new Date())
      .notNull(),
  },
  (table) => [index("user_profile_presence_idx").on(table.targetLanguage, table.openToSpeak, table.lastSeenAt)],
);

/** Level and accent per language the learner has studied, so switching back restores them. */
export const userLanguageProgress = pgTable(
  "user_language_progress",
  {
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    language: text("language").notNull(),
    level: text("level").default("B1").notNull(),
    accent: text("accent"),
    /** Teaching/explanations language override for this target language (null = match app/native language). */
    explanationLanguage: text("explanation_language"),
    /** Null until a level check (or a manual level pick) has set the level for this language. */
    levelCheckedAt: timestamp("level_checked_at"),
    lastActiveAt: timestamp("last_active_at").defaultNow().notNull(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
    updatedAt: timestamp("updated_at")
      .defaultNow()
      .$onUpdate(() => new Date())
      .notNull(),
  },
  (table) => [primaryKey({ columns: [table.userId, table.language] })],
);

export const course = pgTable(
  "course",
  {
    id: text("id").primaryKey(),
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    prompt: text("prompt").notNull(),
    title: text("title").notNull(),
    translation: text("translation").notNull(),
    language: text("language").notNull(),
    level: text("level").default("B1").notNull(),
    category: text("category", {
      enum: ["travel", "food", "work", "daily_life", "grammar", "culture"],
    })
      .default("daily_life")
      .notNull(),
    visibility: text("visibility", { enum: ["private", "public"] }).default("private").notNull(),
    sourceKind: text("source_kind", { enum: ["user", "system", "community"] }).default("user").notNull(),
    shareToken: text("share_token").unique(),
    sourceCourseId: text("source_course_id"),
    authorHandle: text("author_handle"),
    learnersCount: integer("learners_count").default(0).notNull(),
    pinnedAt: timestamp("pinned_at"),
    publishedAt: timestamp("published_at"),
    /** Digest of the learning material the topic was built from; lesson tutors use it as context. */
    material: text("material"),
    createdAt: timestamp("created_at").defaultNow().notNull(),
    updatedAt: timestamp("updated_at")
      .defaultNow()
      .$onUpdate(() => new Date())
      .notNull(),
  },
  (table) => [
    index("course_userId_idx").on(table.userId),
    index("course_discover_idx").on(table.language, table.visibility, table.category),
  ],
);

export type LessonCurriculum = {
  targetPhrases: Array<{
    id: string;
    setupNative?: string;
    phrase: string;
    translation: string;
    focusWord: string;
    syllables: string;
    pronunciationCue: string;
    chunks: string[];
    lockInWord?: {
      target: string;
      meaningNative: string;
    };
  }>;
  dictationItems?: Array<{
    id: string;
    promptNative: string;
    audioText: string;
    translation: string;
    focusWord: string;
  }>;
  listeningChecks?: Array<{
    id: string;
    speakerRole: string;
    clipText: string;
    clipTranslation: string;
    questionNative: string;
    expectedAnswers: string[];
    keyPhrase: string;
    hintNative: string;
  }>;
  buildingBlocks: Array<{
    exerciseType?: "pattern_swap" | "cloze" | "word_order" | "register_rewrite";
    promptNative: string;
    newWord: string;
    meaning: string;
    stemHint: string;
    expectedTarget: string;
    clozeTemplate?: string;
    clozeTranslation?: string;
    options?: string[];
    tiles?: string[];
    registerOpeners?: string[];
  }>;
  recallPrompts: Array<{
    situationNative: string;
    firstWordHint: string;
    expectedTargets: string[];
  }>;
  roleplay: {
    aiRole: string;
    setting: string;
    goals: Array<{
      id: string;
      label: string;
      description: string;
      preferredModality?: "any" | "speak" | "write";
    }>;
  };
};

export type CoachNoteItem = {
  category: string;
  correction: string;
  ttsSampleText: string;
  kind: "speaking" | "writing" | "grammar" | "pronunciation";
};

export type PhraseResultItem = {
  phrase: string;
  status: "mastered" | "practice";
  modality?: "spoken" | "written" | "both";
};

export type LessonCheckpointTurn = {
  id: string;
  speaker: "agent" | "user";
  senderLabel: string;
  text: string;
  translation?: string | null;
  modality?: "spoken" | "written" | "quiet" | "audio_prompt";
  score?: number | null;
  textHidden?: boolean;
  audioDurationSec?: number | null;
  actions?: string[];
  isFinal?: boolean;
};

export type LessonCheckpointState = {
  phraseIdx?: number;
  dictationIdx?: number;
  listeningIdx?: number;
  blockIdx?: number;
  recallIdx?: number;
  completedGoalIds?: string[];
  roleplayTurns?: number;
  quietMode?: boolean;
  speakingScores?: number[];
  writingScores?: number[];
  spokenTurnsCount?: number;
  writtenTurnsCount?: number;
  phraseResults?: Record<string, { status: "mastered" | "practice"; modality: "spoken" | "written" | "both" }>;
  recastNotes?: Array<{ user_said: string; natural_recast: string; kind?: string }>;
  rescueCount?: number;
  lockInCompletedIds?: string[];
  lastSeq?: number;
};

export type RoleplayGoalItem = {
  id: string;
  label: string;
  description: string;
  samplePhrase?: string;
};

export const courseLesson = pgTable(
  "course_lesson",
  {
    id: text("id").primaryKey(),
    courseId: text("course_id")
      .notNull()
      .references(() => course.id, { onDelete: "cascade" }),
    position: integer("position").notNull(),
    title: text("title").notNull(),
    translation: text("translation").notNull(),
    objective: text("objective").notNull(),
    curriculum: jsonb("curriculum").$type<LessonCurriculum>(),
    /** Teaching/explanations language code used when `curriculum` was generated. */
    curriculumLanguage: text("curriculum_language"),
    completedAt: timestamp("completed_at"),
  },
  (table) => [uniqueIndex("course_lesson_course_position_idx").on(table.courseId, table.position)],
);

export const roleplay = pgTable(
  "roleplay",
  {
    id: text("id").primaryKey(),
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    title: text("title").notNull(),
    scenario: text("scenario").notNull(),
    userRole: text("user_role").notNull(),
    aiRole: text("ai_role").notNull(),
    setting: text("setting").notNull(),
    language: text("language").notNull(),
    level: text("level").default("B1").notNull(),
    goals: jsonb("goals").$type<RoleplayGoalItem[]>(),
    category: text("category", {
      enum: ["travel", "food", "work", "housing", "health", "social"],
    })
      .default("social")
      .notNull(),
    visibility: text("visibility", { enum: ["private", "public"] }).default("private").notNull(),
    sourceKind: text("source_kind", { enum: ["user", "system", "community"] }).default("user").notNull(),
    shareToken: text("share_token").unique(),
    sourceRoleplayId: text("source_roleplay_id"),
    authorHandle: text("author_handle"),
    practicedCount: integer("practiced_count").default(0).notNull(),
    pinnedAt: timestamp("pinned_at"),
    publishedAt: timestamp("published_at"),
    createdAt: timestamp("created_at").defaultNow().notNull(),
    updatedAt: timestamp("updated_at")
      .defaultNow()
      .$onUpdate(() => new Date())
      .notNull(),
  },
  (table) => [
    index("roleplay_userId_idx").on(table.userId),
    index("roleplay_discover_idx").on(table.language, table.visibility, table.category),
  ],
);

export const communityReport = pgTable(
  "community_report",
  {
    id: text("id").primaryKey(),
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    targetKind: text("target_kind", { enum: ["course", "roleplay"] }).notNull(),
    targetId: text("target_id").notNull(),
    reason: text("reason", {
      enum: ["wrong_correction", "wrong_language_level", "offensive", "unsafe", "other"],
    }).notNull(),
    details: text("details"),
    status: text("status").default("open").notNull(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
  },
  (table) => [index("community_report_target_idx").on(table.targetKind, table.targetId)],
);

/** A conversation thread: Free Talk, a roleplay run, or a topic lesson. */
export const conversation = pgTable(
  "conversation",
  {
    id: text("id").primaryKey(),
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    kind: text("kind", { enum: ["freetalk", "roleplay", "lesson"] }).notNull(),
    title: text("title").notNull(),
    language: text("language").notNull(),
    /** Optional per-conversation AI Friend persona (scoped to Messages; null uses profile.tutorId). */
    tutorId: text("tutor_id"),
    roleplayId: text("roleplay_id").references(() => roleplay.id, { onDelete: "cascade" }),
    courseId: text("course_id").references(() => course.id, { onDelete: "cascade" }),
    lessonId: text("lesson_id").references(() => courseLesson.id, { onDelete: "cascade" }),
    pinnedAt: timestamp("pinned_at"),
    visibility: text("visibility", { enum: ["private", "public"] }).default("private").notNull(),
    /** Public link id (/s/:token). Kept when the chat goes back to private, so re-sharing reuses the link. */
    shareToken: text("share_token").unique(),
    /** Set once the learner renames the chat, so the tutor stops auto-titling it. */
    titleEdited: boolean("title_edited").default(false).notNull(),
    /** A "Find my level" Free Talk: the tutor assesses the learner's CEFR level. */
    levelCheck: boolean("level_check").default(false).notNull(),
    unreadCount: integer("unread_count").default(0).notNull(),
    lastReadAt: timestamp("last_read_at").defaultNow().notNull(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
    updatedAt: timestamp("updated_at").defaultNow().notNull(),
  },
  (table) => [
    index("conversation_userId_updatedAt_idx").on(table.userId, table.updatedAt),
    index("conversation_lessonId_idx").on(table.lessonId),
  ],
);

export const chatReport = pgTable(
  "chat_report",
  {
    id: text("id").primaryKey(),
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    conversationId: text("conversation_id")
      .notNull()
      .references(() => conversation.id, { onDelete: "cascade" }),
    reason: text("reason", {
      enum: ["wrong_correction", "wrong_language_level", "offensive", "unsafe", "other"],
    }).notNull(),
    details: text("details"),
    status: text("status").default("open").notNull(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
  },
  (table) => [index("chat_report_conversationId_idx").on(table.conversationId)],
);

/** A signed-in app install that can receive push notifications (FCM). */
export const device = pgTable(
  "device",
  {
    id: text("id").primaryKey(),
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    platform: text("platform", { enum: ["android"] }).default("android").notNull(),
    pushToken: text("push_token").notNull().unique(),
    appLanguage: text("app_language"),
    /** IANA zone, e.g. "Europe/Madrid". */
    timezone: text("timezone"),
    lastSeenAt: timestamp("last_seen_at").defaultNow().notNull(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
    updatedAt: timestamp("updated_at")
      .defaultNow()
      .$onUpdate(() => new Date())
      .notNull(),
  },
  (table) => [index("device_userId_idx").on(table.userId)],
);

/**
 * Durable background jobs, polled with FOR UPDATE SKIP LOCKED so several backend instances can share
 * the queue. [dedupeKey] makes enqueueing idempotent (e.g. one daily reminder per user per day).
 */
export const job = pgTable(
  "job",
  {
    id: text("id").primaryKey(),
    type: text("type").notNull(),
    runAt: timestamp("run_at").notNull(),
    payload: jsonb("payload").$type<Record<string, unknown>>().default({}).notNull(),
    status: text("status", { enum: ["pending", "running", "done", "failed", "cancelled"] })
      .default("pending")
      .notNull(),
    attempts: integer("attempts").default(0).notNull(),
    lockedAt: timestamp("locked_at"),
    lastError: text("last_error"),
    dedupeKey: text("dedupe_key").unique(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
  },
  (table) => [index("job_status_runAt_idx").on(table.status, table.runAt)],
);

/** "Remind me to continue": a push that reopens the chat as the learner left it. */
export const chatReminder = pgTable(
  "chat_reminder",
  {
    id: text("id").primaryKey(),
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    conversationId: text("conversation_id")
      .notNull()
      .references(() => conversation.id, { onDelete: "cascade" }),
    remindAt: timestamp("remind_at").notNull(),
    status: text("status", { enum: ["pending", "sent", "cancelled"] }).default("pending").notNull(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
  },
  (table) => [index("chat_reminder_userId_status_idx").on(table.userId, table.status)],
);

/** Unsent composer text per conversation, so a chat reopens exactly as left on any device. */
export const conversationDraft = pgTable("conversation_draft", {
  conversationId: text("conversation_id")
    .primaryKey()
    .references(() => conversation.id, { onDelete: "cascade" }),
  text: text("text").default("").notNull(),
  attachmentIds: jsonb("attachment_ids").$type<string[]>().default([]).notNull(),
  updatedAt: timestamp("updated_at")
    .defaultNow()
    .$onUpdate(() => new Date())
    .notNull(),
});

export const notificationPrefs = pgTable("notification_prefs", {
  userId: text("user_id")
    .primaryKey()
    .references(() => user.id, { onDelete: "cascade" }),
  dailyReminder: boolean("daily_reminder").default(true).notNull(),
  /** Local time "HH:mm". */
  reminderTime: text("reminder_time").default("19:00").notNull(),
  timezone: text("timezone").default("UTC").notNull(),
  scheduledSessions: boolean("scheduled_sessions").default(true).notNull(),
  progressMilestones: boolean("progress_milestones").default(true).notNull(),
  newContent: boolean("new_content").default(false).notNull(),
  weeklySummaryEmail: boolean("weekly_summary_email").default(true).notNull(),
  productNewsEmail: boolean("product_news_email").default(false).notNull(),
  createdAt: timestamp("created_at").defaultNow().notNull(),
  updatedAt: timestamp("updated_at")
    .defaultNow()
    .$onUpdate(() => new Date())
    .notNull(),
});

/** A planned practice session (topic lesson or roleplay) with a repeat rule, evaluated in [timezone]. */
export const schedule = pgTable(
  "schedule",
  {
    id: text("id").primaryKey(),
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    targetKind: text("target_kind", { enum: ["course", "roleplay"] }).notNull(),
    courseId: text("course_id").references(() => course.id, { onDelete: "cascade" }),
    roleplayId: text("roleplay_id").references(() => roleplay.id, { onDelete: "cascade" }),
    repeat: text("repeat", { enum: ["once", "daily", "weekdays", "weekly", "monthly"] }).notNull(),
    /** Local "HH:mm". */
    timeOfDay: text("time_of_day").notNull(),
    /** Local date (once). */
    date: date("date", { mode: "string" }),
    /** 0 = Monday … 6 = Sunday (weekly). */
    weekdays: jsonb("weekdays").$type<number[]>().default([]).notNull(),
    /** 1–31, clamped to the month's last day (monthly). */
    monthDay: integer("month_day"),
    timezone: text("timezone").notNull(),
    durationMin: integer("duration_min").default(15).notNull(),
    active: boolean("active").default(true).notNull(),
    remindBeforeMin: integer("remind_before_min").default(10),
    notifyEmail: boolean("notify_email").default(false).notNull(),
    skipDates: jsonb("skip_dates").$type<string[]>().default([]).notNull(),
    /** Next occurrence; null once a one-off has run or nothing is left. */
    nextRunAt: timestamp("next_run_at"),
    language: text("language").notNull(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
    updatedAt: timestamp("updated_at")
      .defaultNow()
      .$onUpdate(() => new Date())
      .notNull(),
  },
  (table) => [index("schedule_userId_idx").on(table.userId)],
);

export type StructuredExplanation = {
  sentenceSegments: Array<{ text: string; highlight: boolean }>;
  translation: string;
  keyPhrases: Array<{ phrase: string; meaning: string }>;
  patterns: Array<{
    parts: Array<{ text: string; isSlot: boolean; muted?: boolean }>;
    explanation: string;
  }>;
};

export type ChatLearningCard =
  | {
      type: "rescue";
      targetLanguageLabel?: string;
      phrase: string;
      translation: string;
    }
  | {
      type: "clarification";
      term: string;
      meaning: string;
      usageNote: string;
      example: string;
      exampleTranslation?: string;
    }
  | {
      type: "pronunciation";
      targetWord: string;
      syllables: Array<{ text: string; stressed: boolean }>;
      cue: string;
    };

export type PracticeBridgeAction = {
  kind: "roleplay" | "course";
  label: string;
  seedPrompt: string;
};

export type TypingHintAnnotation = {
  start: number;
  end: number;
  original: string;
  suggestion: string;
  kind: "spelling" | "grammar" | "order";
  explanation: string;
};

export type CallCoachingTip = {
  segments: Array<{ text: string; highlight: boolean }>;
  explanation: string;
};

export type VoiceNoteMetadata = {
  storageKey: string;
  mimeType: string;
  durationSec: number;
  waveform: number[];
  targetWord?: string;
  score?: number;
};

export const message = pgTable(
  "message",
  {
    id: text("id").primaryKey(),
    conversationId: text("conversation_id")
      .notNull()
      .references(() => conversation.id, { onDelete: "cascade" }),
    role: text("role", { enum: ["user", "assistant"] }).notNull(),
    kind: text("kind", { enum: ["text", "call_summary", "voice_note"] }).default("text").notNull(),
    text: text("text").notNull(),
    translation: text("translation"),
    feedback: text("feedback"),
    glossary: jsonb("glossary").$type<string[]>(),
    explanation: text("explanation"),
    explanationData: jsonb("explanation_data").$type<StructuredExplanation>(),
    viaVoice: boolean("via_voice").default(false).notNull(),
    /** Short "Read menu photo · 4 items found" line shown above replies to messages with attachments. */
    contextNote: text("context_note"),
    metadata: jsonb("metadata").$type<Record<string, unknown>>(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
  },
  (table) => [index("message_conversationId_createdAt_idx").on(table.conversationId, table.createdAt)],
);

/** What Zuno read from an attachment once, reused as text context on later turns. */
export type AttachmentDigest = {
  label: string;
  summary: string;
  items: string[];
  text: string;
  pageCount?: number;
  sectionCount?: number;
};

/**
 * A file the learner uploaded to R2 (or a pasted link). Created unbound while uploading, then
 * linked to the user message (and its conversation) when sent, or to a topic as learning material.
 */
export const attachment = pgTable(
  "attachment",
  {
    id: text("id").primaryKey(),
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    conversationId: text("conversation_id").references(() => conversation.id, { onDelete: "cascade" }),
    messageId: text("message_id").references(() => message.id, { onDelete: "cascade" }),
    courseId: text("course_id").references(() => course.id, { onDelete: "cascade" }),
    kind: text("kind", { enum: ["image", "document", "link"] }).notNull(),
    mimeType: text("mime_type").notNull(),
    /** Page title for links. */
    fileName: text("file_name").notNull(),
    sizeBytes: integer("size_bytes").notNull(),
    /** Empty for links, which have nothing stored in R2. */
    storageKey: text("storage_key").notNull(),
    url: text("url"),
    width: integer("width"),
    height: integer("height"),
    status: text("status", { enum: ["pending", "processing", "ready", "failed"] })
      .default("pending")
      .notNull(),
    digest: jsonb("digest").$type<AttachmentDigest>(),
    error: text("error"),
    createdAt: timestamp("created_at").defaultNow().notNull(),
  },
  (table) => [
    index("attachment_messageId_idx").on(table.messageId),
    index("attachment_conversationId_idx").on(table.conversationId),
    index("attachment_courseId_idx").on(table.courseId),
    index("attachment_userId_status_createdAt_idx").on(table.userId, table.status, table.createdAt),
  ],
);

export const courseRelations = relations(course, ({ many }) => ({
  lessons: many(courseLesson),
}));

export const courseLessonRelations = relations(courseLesson, ({ one, many }) => ({
  course: one(course, { fields: [courseLesson.courseId], references: [course.id] }),
  evaluations: many(lessonEvaluation),
}));

export const lessonEvaluation = pgTable(
  "lesson_evaluation",
  {
    id: text("id").primaryKey(),
    sessionId: text("session_id").unique(),
    lessonId: text("lesson_id")
      .notNull()
      .references(() => courseLesson.id, { onDelete: "cascade" }),
    conversationId: text("conversation_id").references(() => conversation.id, { onDelete: "set null" }),
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    durationSec: integer("duration_sec").notNull(),
    pronunciationScore: integer("pronunciation_score").notNull(),
    speakingScore: integer("speaking_score"),
    writingScore: integer("writing_score"),
    spokenTurnsCount: integer("spoken_turns_count").default(0).notNull(),
    writtenTurnsCount: integer("written_turns_count").default(0).notNull(),
    partial: boolean("partial").default(false).notNull(),
    goalsCompleted: integer("goals_completed").notNull(),
    goalsTotal: integer("goals_total").notNull(),
    fluencyLabel: text("fluency_label", { enum: ["Developing", "Steady", "Natural", "Fluent"] }).notNull(),
    coachNotes: jsonb("coach_notes").$type<CoachNoteItem[]>().default([]).notNull(),
    phraseResults: jsonb("phrase_results").$type<PhraseResultItem[]>().default([]).notNull(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
  },
  (table) => [
    index("lesson_evaluation_lessonId_idx").on(table.lessonId, table.createdAt),
    index("lesson_evaluation_userId_idx").on(table.userId, table.createdAt),
  ],
);

export const lessonSessionCheckpoint = pgTable(
  "lesson_session_checkpoint",
  {
    id: text("id").primaryKey(),
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    lessonId: text("lesson_id")
      .notNull()
      .references(() => courseLesson.id, { onDelete: "cascade" }),
    courseId: text("course_id")
      .notNull()
      .references(() => course.id, { onDelete: "cascade" }),
    conversationId: text("conversation_id").references(() => conversation.id, { onDelete: "set null" }),
    status: text("status", { enum: ["active", "paused", "completed"] }).default("active").notNull(),
    stage: text("stage").default("teach_model").notNull(),
    stageNumber: integer("stage_number").default(1).notNull(),
    totalStages: integer("total_stages").default(4).notNull(),
    stageLabel: text("stage_label").default("Stage 1").notNull(),
    progressPct: integer("progress_pct").default(0).notNull(),
    elapsedSec: integer("elapsed_sec").default(0).notNull(),
    quietMode: boolean("quiet_mode").default(false).notNull(),
    stateSnapshot: jsonb("state_snapshot").$type<LessonCheckpointState>().default({}).notNull(),
    recentTurns: jsonb("recent_turns").$type<LessonCheckpointTurn[]>().default([]).notNull(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
    updatedAt: timestamp("updated_at")
      .defaultNow()
      .$onUpdate(() => new Date())
      .notNull(),
  },
  (table) => [
    uniqueIndex("lesson_session_checkpoint_user_lesson_idx").on(table.userId, table.lessonId),
    index("lesson_session_checkpoint_course_idx").on(table.userId, table.courseId, table.status),
  ],
);

export const lessonSessionCheckpointRelations = relations(lessonSessionCheckpoint, ({ one }) => ({
  lesson: one(courseLesson, { fields: [lessonSessionCheckpoint.lessonId], references: [courseLesson.id] }),
  course: one(course, { fields: [lessonSessionCheckpoint.courseId], references: [course.id] }),
  conversation: one(conversation, {
    fields: [lessonSessionCheckpoint.conversationId],
    references: [conversation.id],
  }),
}));

export const lessonEvaluationRelations = relations(lessonEvaluation, ({ one }) => ({
  lesson: one(courseLesson, { fields: [lessonEvaluation.lessonId], references: [courseLesson.id] }),
  conversation: one(conversation, { fields: [lessonEvaluation.conversationId], references: [conversation.id] }),
}));

export const conversationRelations = relations(conversation, ({ many, one }) => ({
  messages: many(message),
  roleplay: one(roleplay, { fields: [conversation.roleplayId], references: [roleplay.id] }),
  course: one(course, { fields: [conversation.courseId], references: [course.id] }),
  lesson: one(courseLesson, { fields: [conversation.lessonId], references: [courseLesson.id] }),
}));

export const messageRelations = relations(message, ({ one, many }) => ({
  conversation: one(conversation, { fields: [message.conversationId], references: [conversation.id] }),
  attachments: many(attachment),
}));

export const attachmentRelations = relations(attachment, ({ one }) => ({
  message: one(message, { fields: [attachment.messageId], references: [message.id] }),
}));

export const scheduleRelations = relations(schedule, ({ one }) => ({
  course: one(course, { fields: [schedule.courseId], references: [course.id] }),
  roleplay: one(roleplay, { fields: [schedule.roleplayId], references: [roleplay.id] }),
}));

export const chatReminderRelations = relations(chatReminder, ({ one }) => ({
  conversation: one(conversation, { fields: [chatReminder.conversationId], references: [conversation.id] }),
}));

// ── Unified Messages: Peer Messaging, Partners & 1:1 Call Rooms ──────────────

export const learnerPartner = pgTable(
  "learner_partner",
  {
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    partnerUserId: text("partner_user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    createdAt: timestamp("created_at").defaultNow().notNull(),
  },
  (table) => [primaryKey({ columns: [table.userId, table.partnerUserId] })],
);

export const peerConversation = pgTable(
  "peer_conversation",
  {
    id: text("id").primaryKey(),
    userAId: text("user_a_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    userBId: text("user_b_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    language: text("language").notNull(),
    mutedByUserA: boolean("muted_by_user_a").default(false).notNull(),
    mutedByUserB: boolean("muted_by_user_b").default(false).notNull(),
    deletedByUserA: boolean("deleted_by_user_a").default(false).notNull(),
    deletedByUserB: boolean("deleted_by_user_b").default(false).notNull(),
    lastMessageText: text("last_message_text"),
    lastMessageAt: timestamp("last_message_at").defaultNow().notNull(),
    unreadCountA: integer("unread_count_a").default(0).notNull(),
    unreadCountB: integer("unread_count_b").default(0).notNull(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
    updatedAt: timestamp("updated_at")
      .defaultNow()
      .$onUpdate(() => new Date())
      .notNull(),
  },
  (table) => [
    uniqueIndex("peer_conversation_pair_idx").on(table.userAId, table.userBId, table.language),
    index("peer_conversation_userA_idx").on(table.userAId, table.lastMessageAt),
    index("peer_conversation_userB_idx").on(table.userBId, table.lastMessageAt),
  ],
);

export const peerMessage = pgTable(
  "peer_message",
  {
    id: text("id").primaryKey(),
    peerConversationId: text("peer_conversation_id")
      .notNull()
      .references(() => peerConversation.id, { onDelete: "cascade" }),
    senderId: text("sender_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    kind: text("kind", { enum: ["text", "voice_note", "call_invite", "missed_invite", "call_summary"] })
      .default("text")
      .notNull(),
    text: text("text").notNull(),
    callRoomId: text("call_room_id"),
    metadata: jsonb("metadata").$type<Record<string, unknown>>(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
  },
  (table) => [index("peer_message_conv_createdAt_idx").on(table.peerConversationId, table.createdAt)],
);

export const peerCallRoom = pgTable(
  "peer_call_room",
  {
    id: text("id").primaryKey(),
    peerConversationId: text("peer_conversation_id")
      .notNull()
      .references(() => peerConversation.id, { onDelete: "cascade" }),
    hostUserId: text("host_user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    guestUserId: text("guest_user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    livekitRoom: text("livekit_room").notNull().unique(),
    status: text("status", { enum: ["waiting", "active", "ended", "declined", "missed"] })
      .default("waiting")
      .notNull(),
    cameraEnabled: boolean("camera_enabled").default(false).notNull(),
    startedAt: timestamp("started_at"),
    endedAt: timestamp("ended_at"),
    durationSec: integer("duration_sec").default(0).notNull(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
  },
  (table) => [index("peer_call_room_conv_idx").on(table.peerConversationId, table.createdAt)],
);

export const peerReport = pgTable(
  "peer_report",
  {
    id: text("id").primaryKey(),
    reporterId: text("reporter_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    reportedUserId: text("reported_user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    peerConversationId: text("peer_conversation_id").references(() => peerConversation.id, { onDelete: "set null" }),
    reason: text("reason").notNull(),
    details: text("details"),
    createdAt: timestamp("created_at").defaultNow().notNull(),
  },
  (table) => [index("peer_report_reporterId_idx").on(table.reporterId)],
);

export const peerConversationRelations = relations(peerConversation, ({ many }) => ({
  messages: many(peerMessage),
  calls: many(peerCallRoom),
}));

export const peerMessageRelations = relations(peerMessage, ({ one }) => ({
  conversation: one(peerConversation, { fields: [peerMessage.peerConversationId], references: [peerConversation.id] }),
}));

export const peerCallRoomRelations = relations(peerCallRoom, ({ one }) => ({
  conversation: one(peerConversation, { fields: [peerCallRoom.peerConversationId], references: [peerConversation.id] }),
}));

// ── Account Safety: Blocked Learners ─────────────────────────────────────────

export const blockedLearner = pgTable(
  "blocked_learner",
  {
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    blockedUserId: text("blocked_user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    createdAt: timestamp("created_at").defaultNow().notNull(),
  },
  (table) => [primaryKey({ columns: [table.userId, table.blockedUserId] })],
);

// ── 12 · Vocabulary SRS Library ──────────────────────────────────────────────

export const vocabPhrase = pgTable(
  "vocab_phrase",
  {
    id: text("id").primaryKey(),
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    language: text("language").notNull(),
    phrase: text("phrase").notNull(),
    normalizedPhrase: text("normalized_phrase"),
    translation: text("translation").notNull(),
    source: text("source").default("Added manually").notNull(),
    contextNote: text("context_note"),
    exampleSentence: text("example_sentence"),
    exampleTranslation: text("example_translation"),
    syllableStress: text("syllable_stress"),
    recallCue: text("recall_cue"),
    streak: integer("streak").default(0).notNull(),
    intervalDays: integer("interval_days").default(0).notNull(),
    bucket: text("bucket", { enum: ["due", "learning", "mastered"] }).default("due").notNull(),
    dueAt: timestamp("due_at").defaultNow().notNull(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
    updatedAt: timestamp("updated_at")
      .defaultNow()
      .$onUpdate(() => new Date())
      .notNull(),
  },
  (table) => [
    index("vocab_phrase_userId_lang_idx").on(table.userId, table.language, table.bucket),
    index("vocab_phrase_dueAt_idx").on(table.userId, table.dueAt),
    index("vocab_phrase_norm_idx").on(table.userId, table.language, table.normalizedPhrase),
  ],
);

// ── 13 · Daily Activity Ledger (Streaks, Progress, Weekly League) ────────────

export const userDailyActivity = pgTable(
  "user_daily_activity",
  {
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    /** Learner's local calendar date YYYY-MM-DD. */
    localDate: date("local_date", { mode: "string" }).notNull(),
    language: text("language").notNull(),
    spokenSec: integer("spoken_sec").default(0).notNull(),
    writtenSec: integer("written_sec").default(0).notNull(),
    messagesCount: integer("messages_count").default(0).notNull(),
    lessonsCompleted: integer("lessons_completed").default(0).notNull(),
    vocabReviewed: integer("vocab_reviewed").default(0).notNull(),
    xp: integer("xp").default(0).notNull(),
    updatedAt: timestamp("updated_at")
      .defaultNow()
      .$onUpdate(() => new Date())
      .notNull(),
  },
  (table) => [
    primaryKey({ columns: [table.userId, table.localDate, table.language] }),
    index("user_daily_activity_user_date_idx").on(table.userId, table.localDate),
    index("user_daily_activity_lang_date_xp_idx").on(table.language, table.localDate, table.xp),
  ],
);

// ── 15 · Live Rooms ──────────────────────────────────────────────────────────

export const liveRoom = pgTable(
  "live_room",
  {
    id: text("id").primaryKey(),
    /** Null for Zuno-hosted curated system rooms. */
    hostUserId: text("host_user_id").references(() => user.id, { onDelete: "cascade" }),
    title: text("title").notNull(),
    description: text("description").default("").notNull(),
    language: text("language").notNull(),
    level: text("level").default("B1").notNull(),
    maxMembers: integer("max_members").default(4).notNull(),
    visibility: text("visibility", { enum: ["public", "private"] }).default("public").notNull(),
    code: text("code").unique(),
    sourceKind: text("source_kind", { enum: ["system", "user"] }).default("user").notNull(),
    status: text("status", { enum: ["lobby", "live", "ended"] }).default("lobby").notNull(),
    livekitRoom: text("livekit_room").notNull().unique(),
    discussionPrompts: jsonb("discussion_prompts").$type<string[]>().default([]).notNull(),
    starterPhrases: jsonb("starter_phrases").$type<string[]>().default([]).notNull(),
    currentRound: integer("current_round").default(1).notNull(),
    startedAt: timestamp("started_at"),
    endedAt: timestamp("ended_at"),
    createdAt: timestamp("created_at").defaultNow().notNull(),
    updatedAt: timestamp("updated_at")
      .defaultNow()
      .$onUpdate(() => new Date())
      .notNull(),
  },
  (table) => [
    index("live_room_lang_status_idx").on(table.language, table.status),
    index("live_room_code_idx").on(table.code),
  ],
);

export const liveRoomMember = pgTable(
  "live_room_member",
  {
    roomId: text("room_id")
      .notNull()
      .references(() => liveRoom.id, { onDelete: "cascade" }),
    userId: text("user_id")
      .notNull()
      .references(() => user.id, { onDelete: "cascade" }),
    role: text("role", { enum: ["host", "member"] }).default("member").notNull(),
    ready: boolean("ready").default(true).notNull(),
    joinedAt: timestamp("joined_at").defaultNow().notNull(),
    lastSeenAt: timestamp("last_seen_at").defaultNow().notNull(),
  },
  (table) => [primaryKey({ columns: [table.roomId, table.userId] })],
);

export const betaSignups = pgTable(
  "beta_signups",
  {
    id: text("id").primaryKey(),
    email: text("email").notNull(),
    platform: text("platform", { enum: ["android", "ios"] }).notNull(),
    targetLanguage: text("target_language"),
    source: text("source"),
    status: text("status", { enum: ["pending", "active", "converted"] }).default("pending").notNull(),
    createdAt: timestamp("created_at").defaultNow().notNull(),
  },
  (table) => [uniqueIndex("beta_signups_email_platform_idx").on(table.email, table.platform)],
);
