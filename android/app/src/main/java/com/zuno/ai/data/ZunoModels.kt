package com.zuno.ai.data

import androidx.annotation.StringRes
import com.zuno.ai.R
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.time.Instant
import java.util.Locale

/**
 * UI & default explanation language ("App language" in Settings · 4 & Onboarding · 5a).
 * Top 20 most widely used world languages supported by ElevenLabs multilingual voices.
 * [nativeLabel] is the endonym shown as the row title; [englishName] is the fallback label.
 */
enum class AppLanguage(
    val code: String,
    val bcp47: String,
    val nativeLabel: String,
    val englishName: String,
    @param:StringRes val subtitleRes: Int? = null,
) {
    English("en", "en-US", "English", "English (US)", R.string.settings_lang_en_us),
    Spanish("es", "es", "Español", "Spanish", R.string.settings_lang_es),
    French("fr", "fr", "Français", "French", R.string.settings_lang_fr),
    German("de", "de", "Deutsch", "German", R.string.settings_lang_de),
    Japanese("ja", "ja", "日本語", "Japanese"),
    Chinese("zh", "zh-CN", "中文", "Mandarin"),
    Korean("ko", "ko", "한국어", "Korean"),
    Arabic("ar", "ar", "العربية", "Arabic"),
    Portuguese("pt", "pt-BR", "Português", "Portuguese (Brazil)", R.string.settings_lang_pt_br),
    Italian("it", "it", "Italiano", "Italian", R.string.settings_lang_it),
    Hindi("hi", "hi", "हिन्दी", "Hindi"),
    Russian("ru", "ru", "Русский", "Russian"),
    Turkish("tr", "tr", "Türkçe", "Turkish"),
    Vietnamese("vi", "vi", "Tiếng Việt", "Vietnamese"),
    Indonesian("id", "id", "Bahasa Indonesia", "Indonesian"),
    Polish("pl", "pl", "Polski", "Polish", R.string.settings_lang_pl),
    Dutch("nl", "nl", "Nederlands", "Dutch", R.string.settings_lang_nl),
    Tagalog("tl", "fil", "Tagalog", "Tagalog"),
    Ukrainian("uk", "uk", "Українська", "Ukrainian"),
    Swedish("sv", "sv", "Svenska", "Swedish");

    /** Short uppercase code for the Welcome language pill (e.g. "EN", "ES"). */
    val shortCode: String get() = code.uppercase(Locale.ROOT)

    /** Localized display name in [inLanguage] (falls back to [englishName]). */
    fun displayName(inLanguage: AppLanguage): String {
        val displayLocale = Locale.forLanguageTag(inLanguage.bcp47)
        val raw = Locale.forLanguageTag(bcp47).getDisplayLanguage(displayLocale)
        return raw.takeIf { it.isNotBlank() && !it.equals(code, ignoreCase = true) }
            ?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(displayLocale) else it.toString() }
            ?: englishName
    }

    /** Matches native label, English name, localized name, or ISO code (case/diacritic insensitive). */
    fun matches(query: String, inLanguage: AppLanguage = English): Boolean {
        val q = fold(query.trim())
        if (q.isEmpty()) return true
        return fold(nativeLabel).contains(q) ||
            fold(englishName).contains(q) ||
            fold(displayName(inLanguage)).contains(q) ||
            code.equals(q, ignoreCase = true)
    }

    companion object {
        private fun fold(value: String): String =
            Normalizer.normalize(value, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase(Locale.ROOT)

        fun fromCodeOrNull(code: String?): AppLanguage? {
            if (code.isNullOrBlank()) return null
            val primary = code.lowercase(Locale.ROOT).substringBefore('-').substringBefore('_')
            val normalized = when (primary) {
                "fil" -> "tl"
                "in" -> "id"
                else -> primary
            }
            return entries.firstOrNull { it.code == normalized }
        }

        fun fromCode(code: String?): AppLanguage = fromCodeOrNull(code) ?: English

        /**
         * Reads the true OS system locale (unaffected by in-app `Locale.setDefault(...)` or
         * Android 13+ per-app `AppCompatDelegate.setApplicationLocales(...)` overrides).
         */
        fun systemLocale(context: android.content.Context? = null): Locale {
            if (context != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                val sys = runCatching {
                    context.getSystemService(android.app.LocaleManager::class.java)?.systemLocales
                }.getOrNull()
                if (sys != null && !sys.isEmpty) return sys[0]
            }
            return runCatching {
                android.content.res.Resources.getSystem()?.configuration?.locales?.takeIf { !it.isEmpty }?.get(0)
            }.getOrNull() ?: Locale.getDefault()
        }

        fun fromDeviceLocale(
            context: android.content.Context? = null,
            locale: Locale = systemLocale(context),
        ): AppLanguage? = fromCodeOrNull(locale.language)
    }
}

val Levels = listOf("A1", "A2", "B1", "B2", "C1", "C2")

val TutorIds = listOf("sofia", "valeria", "claire", "mateo", "lucas", "ethan")
val TutorVoices = listOf("warm", "calm", "crisp", "energetic", "steady", "casual")
val TeachingStyles = listOf("balanced", "gentle", "immersive")
val Focuses = listOf("conversation", "travel", "work", "exams", "culture")
val DailyGoals = listOf(5, 10, 15, 20, 30)

data class RecommendedCourse(
    val id: String,
    val title: String,
    val translation: String,
    val reason: String,
    val prompt: String,
)

/** Settings · Preferences and learning goals; read by the tutor on the server. */
data class Preferences(
    val tutorId: String = "sofia",
    val tutorVoice: String = "warm",
    val teachingStyle: String = "balanced",
    val strictMode: Boolean = false,
    val handsFree: Boolean = true,
    val suggestReplies: Boolean = true,
    val showTranslations: Boolean = true,
    val teachInTarget: Boolean = false,
    /**
     * Per-target-language explanation override (`Settings · 3b · Explanations`):
     * - `null` = Match app language (default)
     * - `targetLanguage.code` = Immersion (`teachInTarget = true`)
     * - any other supported language code = Custom explanation language
     */
    val explanationLanguage: String? = null,
    val dailyGoalMin: Int = 15,
    val focus: String = "conversation",
)

/** Where the learner is in a language they've studied (restored when switching back). */
data class LanguageProgress(val language: String, val level: String, val accent: String?, val levelChecked: Boolean)

/** Real practice summary stats returned by `GET /api/me`. */
data class UserStatsSummary(
    val streakDays: Int = 0,
    val dailyMinutesDone: Int = 0,
    val activeDaysTotal: Int = 0,
    val weeklyXp: Int = 0,
    val leagueRank: Int? = null,
)

data class Profile(
    val name: String,
    val email: String,
    /** Learning language code ("es", "ja", …); see [LearningLanguages]. */
    val targetLanguage: String,
    val level: String,
    val appLanguage: AppLanguage = AppLanguage.English,
    val accent: String? = null,
    /** False until the level for the current language was checked or picked. */
    val levelChecked: Boolean = true,
    val onboardingCompleted: Boolean = true,
    val interests: List<String> = emptyList(),
    val goalNote: String? = null,
    val recommendedCourses: List<RecommendedCourse> = emptyList(),
    val preferences: Preferences = Preferences(),
    val plan: String = "free",
    /** Profile photo (a short-lived signed URL for uploaded photos, or the Google picture). */
    val imageUrl: String? = null,
    val providers: List<String> = emptyList(),
    val languages: List<LanguageProgress> = emptyList(),
    val stats: UserStatsSummary = UserStatsSummary(),
) {
    /** Empty when the account has no name (e.g. magic-link sign-ups), so greetings can omit it. */
    val firstName: String get() = name.trim().substringBefore(' ')
    val displayName: String get() = name.trim().ifBlank { email.substringBefore('@') }
    val language: LearningLanguage get() = LearningLanguages.find(targetLanguage)
    val detail: String get() = "${language.englishName} · $level"
    fun detail(context: android.content.Context): String = "${language.displayName(context)} · $level"
    val isPro: Boolean get() = plan == "pro"
    val signedInWithGoogle: Boolean get() = "google" in providers
}

data class NotificationPrefs(
    val dailyReminder: Boolean = true,
    /** Local "HH:mm". */
    val reminderTime: String = "19:00",
    val timezone: String = "UTC",
    val scheduledSessions: Boolean = true,
    val progressMilestones: Boolean = true,
    val newContent: Boolean = false,
    val weeklySummaryEmail: Boolean = true,
    val productNewsEmail: Boolean = false,
)

enum class CourseStatus { NotStarted, InProgress, Completed }

enum class LessonState { Done, Paused, Current, Upcoming }

data class LessonCheckpointUi(
    val stage: String,
    val stageNumber: Int,
    val totalStages: Int = 4,
    val stageLabel: String = "Stage $stageNumber",
    val progressPct: Int = 0,
    val elapsedSec: Int = 0,
    val quietMode: Boolean = false,
)

data class CourseSummary(
    val id: String,
    val title: String,
    val translation: String,
    val totalLessons: Int,
    val completedLessons: Int,
    val estimatedMinutesLeft: Int,
    val progress: Int,
    val status: CourseStatus,
    val language: String = "es",
    val category: String = "daily_life",
    val visibility: String = "private",
    val sourceKind: String = "user",
    val shareUrl: String? = null,
    val sourceCourseId: String? = null,
    val authorHandle: String? = null,
    val learnersCount: Int = 0,
    val pinned: Boolean = false,
) {
    val isPublic: Boolean get() = visibility == "public"
    val isUserOwned: Boolean get() = sourceKind == "user"
    val effectiveShareUrl: String?
        get() = shareUrl ?: if (!isUserOwned && sourceCourseId != null) "https://api.heyzuno.app/c/$sourceCourseId" else null
}

data class CourseLesson(
    val id: String,
    val position: Int,
    val title: String,
    val translation: String,
    val objective: String,
    val state: LessonState,
    val checkpoint: LessonCheckpointUi? = null,
)

data class CourseDetail(
    val summary: CourseSummary,
    val lessons: List<CourseLesson>,
    val modeSummary: String = "Speaking & Writing",
) {
    val nextLesson: CourseLesson?
        get() = lessons.firstOrNull { it.state == LessonState.Paused }
            ?: lessons.firstOrNull { it.state == LessonState.Current }
}

data class OnboardingTurnResult(
    val step: String,
    val valid: Boolean,
    val name: String = "",
    val level: String = "B1",
    val focus: String = "conversation",
    val interests: List<String> = emptyList(),
    val goalNote: String = "",
    val correctedName: String? = null,
    val retryPrompt: String? = null,
)

data class OnboardingCompleteResult(
    val profile: Profile,
    val starterCourse: CourseDetail,
    val recommendedCourses: List<RecommendedCourse>,
    val pathSubtitle: String,
)

data class OnboardingVoiceTurnEvent(
    val step: String,
    val transcript: String,
    val name: String = "",
    val level: String = "",
    val focus: String = "conversation",
    val interests: List<String> = emptyList(),
    val goalNote: String = "",
    val nextStep: String = "",
    val nextPrompt: String = "",
)

// ── Hybrid Course Session (Speaking & Writing) & Evaluation Models ────────────

enum class LessonStageKind(val wireName: String) {
    TeachModel("teach_model"),
    ShadowDrill("shadow_drill"),
    Dictation("dictation"),
    ListeningCheck("listening_check"),
    LockIn("lock_in"),
    BuildingBlocks("building_blocks"),
    RegisterRewrite("register_rewrite"),
    QuickRepair("quick_repair"),
    ActiveRecall("active_recall"),
    Roleplay("roleplay");

    companion object {
        fun fromWire(value: String?): LessonStageKind =
            entries.firstOrNull { it.wireName == value } ?: TeachModel
    }
}

data class LessonPillUi(
    val icon: String,
    val role: String,
    val goal: String,
    val contextNote: String = "",
)

data class LessonComposerSpec(
    val visible: Boolean = false,
    val autoFocus: Boolean = false,
    val placeholder: String = "",
    val submitLabel: String = "Send",
    val starterChips: List<String> = emptyList(),
)

sealed interface LessonCardUi {
    data class TeachCard(
        val setupPrompt: String,
        val phrase: String,
        val translation: String,
        val focusWord: String,
        val syllables: String,
        val cue: String,
        val chunks: List<String>,
        val goalLabel: String = "",
    ) : LessonCardUi

    data class ScaffoldCard(
        val prompt: String,
        val newWord: String,
        val meaning: String,
        val stemHint: String,
    ) : LessonCardUi

    data class DictationCard(
        val prompt: String,
        val placeholder: String,
        val audioDurationSec: Float = 4f,
    ) : LessonCardUi

    data class ListeningCheckCard(
        val speakerRole: String,
        val question: String,
        val placeholder: String,
        val audioDurationSec: Float = 5f,
    ) : LessonCardUi

    data class LockInCard(
        val meaningNative: String,
        val prompt: String,
        val placeholder: String,
    ) : LessonCardUi

    data class ClozeCard(
        val prompt: String,
        val template: String,
        val translation: String,
        val options: List<String>,
    ) : LessonCardUi

    data class WordOrderCard(
        val prompt: String,
        val template: String,
        val tiles: List<String>,
    ) : LessonCardUi

    data class RegisterRewriteCard(
        val prompt: String,
        val openers: List<String>,
    ) : LessonCardUi

    data class QuickRepairCard(
        val ruleBadge: String,
        val explanation: String,
        val fixPhrase: String,
    ) : LessonCardUi

    data class TransitionCard(
        val title: String,
        val badge: String,
        val prompt: String = "",
        val primaryAction: String = "",
        val primaryLabel: String = "",
        val primaryIcon: String = "mic",
        val secondaryAction: String = "",
        val secondaryLabel: String = "",
        val secondaryIcon: String = "volume",
        val chips: List<String> = emptyList(),
    ) : LessonCardUi
}

data class RecallPromptUi(
    val eyebrow: String,
    val cue: String,
    val blankLengths: List<Int> = emptyList(),
)

data class RoleplayGoalUi(
    val id: String,
    val index: Int,
    val label: String,
    val description: String,
    val samplePhrase: String = "",
    val preferredModality: String = "any",
    val completed: Boolean = false,
    val current: Boolean = false,
)

data class FeedbackBannerUi(
    val text: String,
    val tone: String = "positive", // "positive" | "tip" | "warning"
)

data class LessonTurnUi(
    val id: String,
    val isUser: Boolean,
    val senderLabel: String,
    val text: String,
    val translation: String? = null,
    val actions: List<String> = emptyList(),
    val isFinal: Boolean = true,
    val modality: String = "spoken", // "spoken" | "written" | "quiet" | "audio_prompt"
    val score: Int? = null,
    val textHidden: Boolean = false,
    val audioDurationSec: Float? = null,
    val wordLookupEnabled: Boolean = false,
    val feedbackBanner: FeedbackBannerUi? = null,
)

data class LessonStageUi(
    val stage: LessonStageKind,
    val pill: LessonPillUi,
    val card: LessonCardUi?,
    val recallPrompt: RecallPromptUi?,
    val rescueChips: List<String>,
    val roleplayGoals: List<RoleplayGoalUi> = emptyList(),
    val seq: Int = 0,
    val stageNumber: Int = 1,
    val totalStages: Int = 4,
    val stageLabel: String = "",
    val progressPct: Int = 0,
    val inputMode: String = "speak_or_type", // "speak_or_type" | "write_required" | "quiet"
    val quietMode: Boolean = false,
    val composer: LessonComposerSpec? = null,
    val quickReplies: List<String> = emptyList(),
)

data class PronunciationEvalUi(
    val score: Int,
    val passed: Boolean,
    val focusWord: String,
    val feedbackText: String,
    val showChunks: Boolean,
)

data class WritingDiffSpan(
    val text: String,
    val status: String, // "ok" | "diacritic" | "missing"
)

data class WritingEvalUi(
    val score: Int,
    val passed: Boolean,
    val diacriticOnly: Boolean,
    val polishedText: String,
    val feedbackText: String,
    val diffs: List<WritingDiffSpan> = emptyList(),
    val showKeyboardTip: Boolean = false,
)

data class AudioAlertUi(
    val kind: String,
    val message: String,
    val actions: List<String> = emptyList(),
)

data class LessonCheckpointAckUi(
    val stage: String,
    val stageNumber: Int,
    val totalStages: Int,
    val stageLabel: String,
    val progressPct: Int,
    val summaryText: String,
)

data class WordLookupExample(
    val sentence: String,
    val translation: String,
)

data class WordLookupResult(
    val word: String,
    val lemma: String,
    val partOfSpeech: String,
    val translation: String,
    val grammarNote: String = "",
    val inflectionNote: String = "",
    val exampleSentence: String,
    val exampleTranslation: String,
    val moreExamples: List<WordLookupExample> = emptyList(),
    val syllableStress: String,
    val alreadySaved: Boolean,
    val savedVocabId: String? = null,
)

data class RescuePayloadUi(
    val action: String,
    val text: String,
    val turnId: String? = null,
    val phrase: String = "",
    val translation: String = "",
    val syllables: String = "",
    val focusWord: String = "",
    val stressLabel: String = "",
)

data class LessonSessionTicket(
    val sessionId: String = "",
    val token: String,
    val url: String,
    val room: String,
    val conversationId: String,
    val courseId: String,
    val lessonId: String,
    val position: Int,
    val totalLessons: Int,
    val lessonTitle: String,
    val lessonTranslation: String,
    val quietMode: Boolean = false,
    val keyboardTipDismissed: Boolean = false,
    val checkpoint: LessonCheckpointUi? = null,
)

data class RoleplaySessionTicket(
    val token: String,
    val url: String,
    val room: String,
    val conversationId: String,
    val roleplayId: String,
    val roleplay: Roleplay,
    val goals: List<RoleplayGoalUi> = emptyList(),
)

data class CoachNote(
    val category: String,
    val correction: String,
    val ttsSampleText: String,
    val kind: String, // "speaking" | "writing" | "grammar" | "pronunciation"
)

data class PhraseResult(
    val phrase: String,
    val status: String, // "mastered" | "practice"
    val modality: String? = null, // "spoken" | "written" | "both"
) {
    val isMastered: Boolean get() = status != "practice"
}

data class LessonEvaluation(
    val id: String = "",
    val sessionId: String? = null,
    val lessonId: String,
    val courseId: String = "",
    val lessonPosition: Int = 1,
    val totalLessons: Int = 5,
    val lessonTitle: String = "",
    val lessonTranslation: String = "",
    val durationSec: Int,
    val pronunciationScore: Int,
    val speakingScore: Int? = null,
    val writingScore: Int? = null,
    val spokenTurnsCount: Int = 0,
    val writtenTurnsCount: Int = 0,
    val partial: Boolean = false,
    val goalsCompleted: Int,
    val goalsTotal: Int,
    val fluencyLabel: String,
    val coachNotes: List<CoachNote>,
    val phraseResults: List<PhraseResult>,
    val nextLessonId: String? = null,
)

data class CompleteLessonResult(
    val evaluation: LessonEvaluation,
    val course: CourseDetail?,
    val nextLessonId: String?,
)

data class Roleplay(
    val id: String,
    val title: String,
    val scenario: String,
    val userRole: String,
    val aiRole: String,
    val setting: String = "",
    val language: String = "es",
    val category: String = "social",
    val visibility: String = "private",
    val sourceKind: String = "user",
    val shareUrl: String? = null,
    val sourceRoleplayId: String? = null,
    val authorHandle: String? = null,
    val practicedCount: Int = 0,
    val pinned: Boolean = false,
) {
    val isPublic: Boolean get() = visibility == "public"
    val isUserOwned: Boolean get() = sourceKind == "user"
    val effectiveShareUrl: String?
        get() = shareUrl ?: if (!isUserOwned && sourceRoleplayId != null) "https://api.heyzuno.app/r/$sourceRoleplayId" else null
}

// ── 03 · Topics & 04 · Roleplays Discovery, Preview & Chat Builder Models ───

data class DiscoverCourseLesson(
    val position: Int,
    val title: String,
    val translation: String,
    val objective: String,
    val estimatedMinutes: Int = 5,
)

data class DiscoverCourse(
    val id: String,
    val title: String,
    val translation: String,
    val language: String,
    val category: String,
    val sourceKind: String, // "system" | "community"
    val authorHandle: String?,
    val level: String,
    val learnersCount: Int,
    val totalLessons: Int,
    val shareUrl: String?,
    val alreadySaved: Boolean,
    val savedCourseId: String? = null,
    val lessons: List<DiscoverCourseLesson> = emptyList(),
) {
    val isOfficial: Boolean get() = sourceKind == "system"
}

data class DiscoverCoursesResult(
    val official: List<DiscoverCourse>,
    val community: List<DiscoverCourse>,
)

data class DiscoverRoleplay(
    val id: String,
    val title: String,
    val scenario: String,
    val userRole: String,
    val aiRole: String,
    val setting: String,
    val language: String,
    val category: String,
    val sourceKind: String, // "system" | "community"
    val authorHandle: String?,
    val level: String,
    val practicedCount: Int,
    val shareUrl: String?,
    val alreadySaved: Boolean,
    val savedRoleplayId: String? = null,
) {
    val isOfficial: Boolean get() = sourceKind == "system"
}

data class DiscoverRoleplaysResult(
    val official: List<DiscoverRoleplay>,
    val community: List<DiscoverRoleplay>,
)

data class CourseDraftLesson(
    val title: String,
    val translation: String,
    val objective: String,
)

data class CourseDraft(
    val title: String,
    val translation: String,
    val category: String,
    val prompt: String,
    val lessons: List<CourseDraftLesson>,
)

data class CourseBuilderTurnResult(
    val reply: String,
    val ready: Boolean,
    val draft: CourseDraft?,
    val contextNote: String?,
)

data class RoleplayDraft(
    val title: String,
    val scenario: String,
    val userRole: String,
    val aiRole: String,
    val setting: String,
    val category: String,
)

data class RoleplayBuilderTurnResult(
    val reply: String,
    val ready: Boolean,
    val draft: RoleplayDraft?,
    val contextNote: String?,
)

data class BuilderTurnMessage(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val attachmentNames: List<String> = emptyList(),
    val contextNote: String? = null,
)

data class CourseShareResult(
    val public: Boolean,
    val shareUrl: String?,
    val learnersCount: Int,
    val course: CourseDetail,
)

data class RoleplayShareResult(
    val public: Boolean,
    val shareUrl: String?,
    val practicedCount: Int,
    val roleplay: Roleplay,
)

enum class ConversationKind { FreeTalk, Roleplay, Lesson }

data class Conversation(
    val id: String,
    val kind: ConversationKind,
    val title: String,
    val courseId: String?,
    val lessonId: String?,
    val roleplayId: String?,
    val createdAtMillis: Long,
    val pinned: Boolean = false,
    val public: Boolean = false,
    val shareUrl: String? = null,
    val levelCheck: Boolean = false,
    val tutorId: String? = null,
    val language: String? = null,
)

data class ShareResult(val public: Boolean, val shareUrl: String?)

enum class ReportReason(val code: String) {
    WrongCorrection("wrong_correction"),
    WrongLanguageLevel("wrong_language_level"),
    Offensive("offensive"),
    Unsafe("unsafe"),
    Other("other"),
}

enum class AttachmentKind { Image, Document, Link }

enum class AttachmentStatus { Pending, Processing, Ready, Failed }

/**
 * A file stored on the server, or a shared link. For files [url] is a short-lived signed link — cache
 * images by [id], not by URL. For links it is the page or video address and [fileName] is its title.
 */
data class Attachment(
    val id: String,
    val kind: AttachmentKind,
    val mimeType: String,
    val fileName: String,
    val sizeBytes: Long,
    val width: Int?,
    val height: Int?,
    val status: AttachmentStatus,
    val error: String?,
    val url: String?,
    val pageCount: Int? = null,
    val sectionCount: Int? = null,
)

/** A sub-topic Zuno found in learning material ("Found in your material"). */
data class MaterialPart(val label: String, val suggested: Boolean)

data class CallNotePhrase(
    val phrase: String,
    val translation: String,
)

data class SuggestedReply(
    val phrase: String,
    val translation: String,
)

data class PronunciationSyllable(
    val text: String,
    val stressed: Boolean = false,
)

sealed interface ChatLearningCard {
    data class Rescue(
        val targetLanguageLabel: String,
        val phrase: String,
        val translation: String,
    ) : ChatLearningCard

    data class Clarification(
        val term: String,
        val meaning: String,
        val usageNote: String,
        val example: String,
        val exampleTranslation: String = "",
    ) : ChatLearningCard

    data class Pronunciation(
        val targetWord: String,
        val syllables: List<PronunciationSyllable>,
        val cue: String,
    ) : ChatLearningCard
}

data class PracticeBridgeAction(
    val kind: String, // "roleplay" | "topic"
    val label: String,
    val seedPrompt: String,
)

data class TypingHintAnnotation(
    val start: Int,
    val end: Int,
    val original: String,
    val suggestion: String,
    val kind: String, // "spelling" | "grammar" | "order"
    val explanation: String,
)

data class TypingHintResult(
    val hint: String? = null,
    val annotations: List<TypingHintAnnotation> = emptyList(),
)

data class VoiceNoteUi(
    val audioUrl: String?,
    val durationSec: Int,
    val waveform: List<Float>,
    val targetWord: String? = null,
    val score: Int? = null,
)

data class ExplainSentenceSegment(
    val text: String,
    val highlight: Boolean,
)

data class ExplainKeyPhrase(
    val phrase: String,
    val meaning: String,
    val alreadySaved: Boolean = false,
)

data class ExplainPatternPart(
    val text: String,
    val isSlot: Boolean,
    val muted: Boolean = false,
)

data class ExplainPattern(
    val parts: List<ExplainPatternPart>,
    val explanation: String,
)

data class StructuredExplanation(
    val sentenceSegments: List<ExplainSentenceSegment>,
    val translation: String,
    val keyPhrases: List<ExplainKeyPhrase>,
    val patterns: List<ExplainPattern>,
)

data class ExplainMessageResult(
    val explanation: String,
    val structured: StructuredExplanation? = null,
)

data class CallSummarySaveResult(
    val summaryMessage: Message,
    val followUpMessage: Message? = null,
    val title: String? = null,
)

data class VoiceNoteUploadResult(
    val userMessage: Message,
    val score: Int = 0,
    val passed: Boolean = false,
    val conversation: Conversation? = null,
)

/** Matches backend `normalizeVocabPhrase` for instant saved-state hydration on AI Friend cards. */
fun normalizeVocabPhraseKey(raw: String): String =
    raw
        .replace(Regex("^[\\s“”\"«»'‘’`¿¡.,!?;:()\\[\\]]+|[\\s“”\"«»'‘’`.,!?;:()\\[\\]]+$"), "")
        .replace(Regex("\\s+"), " ")
        .trim()
        .lowercase()

data class CallCoachingTip(
    val segments: List<ExplainSentenceSegment>,
    val explanation: String,
)

data class Message(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val translation: String?,
    val feedback: String?,
    val glossary: List<String>,
    val attachments: List<Attachment> = emptyList(),
    /** "Read menu photo · 4 items found" — what the tutor read from the learner's attachments. */
    val contextNote: String? = null,
    val kind: String = "text",
    val callDurationSec: Int? = null,
    val callIsVideo: Boolean = false,
    val callIsFreeTalk: Boolean = false,
    val callTipsCount: Int = 0,
    val callCoachingTips: List<CallCoachingTip> = emptyList(),
    val callPhrases: List<CallNotePhrase> = emptyList(),
    val suggestedReplies: List<SuggestedReply> = emptyList(),
    /** "praise" | "correction" | "none". */
    val feedbackKind: String = "none",
    /** Structured learning card under assistant reply (Pronunciation, Rescue, Clarification). */
    val learningCard: ChatLearningCard? = null,
    /** Recorded learner pronunciation voice note. */
    val voiceNote: VoiceNoteUi? = null,
    /** Free Talk Smart Hub escalation actions (Start Roleplay / Turn into Topic). */
    val practiceBridge: List<PracticeBridgeAction> = emptyList(),
)

/** A presigned R2 upload for a newly created attachment. */
data class UploadTicket(val attachment: Attachment, val uploadUrl: String)

data class ConversationThread(
    val conversation: Conversation,
    val messages: List<Message>,
    val savedNormalizedPhrases: Set<String> = emptySet(),
)

data class SendResult(
    val conversation: Conversation,
    val userMessage: Message,
    val reply: Message,
    val lessonCompleted: Boolean,
    /** Set when a level check finished: the learner's new CEFR level. */
    val levelAssessed: String? = null,
)

enum class RecentKind { FreeTalk, Course, Roleplay }

data class RecentSession(
    val id: String,
    val kind: RecentKind,
    val title: String,
    val meta: String,
    val pinned: Boolean = false,
    val unread: Boolean = false,
    /** The pinned conversation behind a topic or roleplay row. */
    val conversationId: String? = null,
)

enum class ScheduleRepeat(val code: String) {
    Once("once"), Daily("daily"), Weekdays("weekdays"), Weekly("weekly"), Monthly("monthly");

    companion object {
        fun fromCode(code: String?) = entries.firstOrNull { it.code == code } ?: Daily
    }
}

/** A planned practice session. [weekdays] use 0 = Monday … 6 = Sunday. */
data class Schedule(
    val id: String,
    val isRoleplay: Boolean,
    val courseId: String?,
    val roleplayId: String?,
    val title: String,
    /** "Course · Lesson 2" / "You: Customer · Zuno: Barista" */
    val meta: String,
    val repeat: ScheduleRepeat,
    val timeOfDay: String,
    val date: String?,
    val weekdays: List<Int>,
    val monthDay: Int?,
    val timezone: String,
    val durationMin: Int,
    val active: Boolean,
    val remindBeforeMin: Int?,
    val notifyEmail: Boolean,
    val nextRunAtMillis: Long?,
)

data class ScheduleCourse(
    val id: String,
    val title: String,
    val totalLessons: Int,
    val nextLessonPosition: Int?,
    val completed: Boolean,
    val durationMin: Int,
)

data class ScheduleRoleplay(val id: String, val title: String, val userRole: String, val aiRole: String, val durationMin: Int)

data class ScheduleTargets(val courses: List<ScheduleCourse>, val roleplays: List<ScheduleRoleplay>)

/** Body for creating or editing a schedule. */
data class ScheduleDraft(
    val isRoleplay: Boolean,
    val targetId: String,
    val repeat: ScheduleRepeat,
    val timeOfDay: String,
    val date: String?,
    val weekdays: List<Int>,
    val monthDay: Int?,
    val timezone: String,
    val durationMin: Int,
    val active: Boolean,
    val remindBeforeMin: Int?,
    val notifyEmail: Boolean,
)

// ── JSON mapping ────────────────────────────────────────────────────────────

private fun JSONObject.optStringOrNull(key: String): String? =
    if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() }

private fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

internal fun JSONObject.toRecommendedCourse() = RecommendedCourse(
    id = optString("id"),
    title = optString("title"),
    translation = optString("translation"),
    reason = optString("reason"),
    prompt = optString("prompt"),
)

internal fun JSONObject.toOnboardingTurnResult() = OnboardingTurnResult(
    step = optString("step"),
    valid = optBoolean("valid", true),
    name = optString("name"),
    level = optString("level", "B1"),
    focus = optString("focus", "conversation"),
    interests = optJSONArray("interests")?.let { arr -> List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() } }.orEmpty(),
    goalNote = optString("goalNote"),
    correctedName = optStringOrNull("correctedName")?.takeIf { it.isNotBlank() },
    retryPrompt = optStringOrNull("retryPrompt"),
)

internal fun JSONObject.toOnboardingCompleteResult(): OnboardingCompleteResult {
    val parsedProfile = toProfile()
    val recs = optJSONArray("recommendedCourses")?.objects()?.map { it.toRecommendedCourse() } ?: parsedProfile.recommendedCourses
    return OnboardingCompleteResult(
        profile = parsedProfile.copy(recommendedCourses = recs),
        starterCourse = getJSONObject("starterCourse").toCourseDetail(),
        recommendedCourses = recs,
        pathSubtitle = optString("pathSubtitle"),
    )
}

internal fun JSONObject.toOnboardingVoiceTurnEvent() = OnboardingVoiceTurnEvent(
    step = optString("step"),
    transcript = optString("transcript"),
    name = optString("name"),
    level = optString("level"),
    focus = optString("focus", "conversation"),
    interests = optJSONArray("interests")?.let { arr -> List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() } }.orEmpty(),
    goalNote = optString("goalNote"),
    nextStep = optString("nextStep"),
    nextPrompt = optString("nextPrompt"),
)

internal fun JSONObject.toProfile(): Profile {
    val user = getJSONObject("user")
    val profile = getJSONObject("profile")
    return Profile(
        name = user.optString("name"),
        email = user.optString("email"),
        targetLanguage = profile.optString("targetLanguage", "es"),
        level = profile.optString("level", "B1"),
        appLanguage = AppLanguage.fromCode(profile.optString("nativeLanguage", "en")),
        accent = profile.optStringOrNull("accent"),
        levelChecked = profile.optBoolean("levelChecked", true),
        onboardingCompleted = profile.optBoolean("onboardingCompleted", false),
        interests = profile.optJSONArray("interests")?.let { arr -> List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() } }.orEmpty(),
        goalNote = profile.optStringOrNull("goalNote"),
        recommendedCourses = profile.optJSONArray("recommendedCourses")?.objects()?.map { it.toRecommendedCourse() }.orEmpty(),
        preferences = run {
            val rawVoice = profile.optString("tutorVoice", "warm")
            val fallbackId = when (rawVoice) {
                "calm" -> "valeria"
                "crisp" -> "claire"
                "energetic" -> "mateo"
                "steady" -> "lucas"
                "casual" -> "ethan"
                else -> "sofia"
            }
            val rawId = profile.optString("tutorId", fallbackId).ifBlank { fallbackId }
            val teachInTarget = profile.optBoolean("teachInTarget", false)
            val explanationLanguage = profile.optStringOrNull("explanationLanguage")
            Preferences(
                tutorId = if (rawId == "elena") "sofia" else rawId,
                tutorVoice = rawVoice,
                teachingStyle = profile.optString("teachingStyle", "balanced"),
                strictMode = profile.optBoolean("strictMode", false),
                handsFree = profile.optBoolean("handsFree", true),
                suggestReplies = profile.optBoolean("suggestReplies", true),
                showTranslations = profile.optBoolean("showTranslations", true),
                teachInTarget = teachInTarget,
                explanationLanguage = explanationLanguage,
                dailyGoalMin = profile.optInt("dailyGoalMin", 15),
                focus = profile.optString("focus", "conversation"),
            )
        },
        plan = profile.optString("plan", "free"),
        imageUrl = user.optStringOrNull("image"),
        providers = optJSONArray("providers")?.let { array -> List(array.length()) { array.getString(it) } }.orEmpty(),
        languages = optJSONArray("languages")?.objects()?.map {
            LanguageProgress(it.optString("language"), it.optString("level", "B1"), it.optStringOrNull("accent"), it.optBoolean("levelChecked"))
        }.orEmpty(),
        stats = optJSONObject("stats")?.let { s ->
            UserStatsSummary(
                streakDays = s.optInt("streakDays", 0),
                dailyMinutesDone = s.optInt("dailyMinutesDone", 0),
                activeDaysTotal = s.optInt("activeDaysTotal", 0),
                weeklyXp = s.optInt("weeklyXp", 0),
                leagueRank = if (s.isNull("leagueRank") || !s.has("leagueRank")) null else s.optInt("leagueRank").takeIf { it > 0 },
            )
        } ?: UserStatsSummary(),
    )
}

internal fun JSONObject.toNotificationPrefs() = NotificationPrefs(
    dailyReminder = optBoolean("dailyReminder", true),
    reminderTime = optString("reminderTime", "19:00"),
    timezone = optString("timezone", "UTC"),
    scheduledSessions = optBoolean("scheduledSessions", true),
    progressMilestones = optBoolean("progressMilestones", true),
    newContent = optBoolean("newContent", false),
    weeklySummaryEmail = optBoolean("weeklySummaryEmail", true),
    productNewsEmail = optBoolean("productNewsEmail", false),
)

internal fun JSONObject.toLearningLanguage() = LearningLanguage(
    code = getString("code"),
    englishName = optString("englishName"),
    nativeName = optString("nativeName"),
    accents = optJSONArray("accents")?.objects()?.map { Accent(it.optString("id"), it.optString("label")) }.orEmpty(),
    rtl = optBoolean("rtl"),
)

private fun parseInstant(value: String?): Long? =
    value?.takeIf { it.isNotBlank() && it != "null" }?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }

internal fun JSONObject.toSchedule() = Schedule(
    id = getString("id"),
    isRoleplay = optString("targetKind") == "roleplay",
    courseId = optStringOrNull("courseId"),
    roleplayId = optStringOrNull("roleplayId"),
    title = optString("title"),
    meta = optString("meta"),
    repeat = ScheduleRepeat.fromCode(optString("repeat")),
    timeOfDay = optString("timeOfDay", "09:00"),
    date = optStringOrNull("date"),
    weekdays = optJSONArray("weekdays")?.let { array -> List(array.length()) { array.getInt(it) } }.orEmpty(),
    monthDay = if (isNull("monthDay")) null else optInt("monthDay"),
    timezone = optString("timezone", "UTC"),
    durationMin = optInt("durationMin", 15),
    active = optBoolean("active", true),
    remindBeforeMin = if (isNull("remindBeforeMin")) null else optInt("remindBeforeMin"),
    notifyEmail = optBoolean("notifyEmail"),
    nextRunAtMillis = if (isNull("nextRunAt")) null else parseInstant(optString("nextRunAt")),
)

internal fun JSONObject.toScheduleTargets() = ScheduleTargets(
    courses = getJSONArray("courses").objects().map {
        val next = it.optJSONObject("nextLesson")
        ScheduleCourse(
            id = it.getString("id"),
            title = it.optString("title"),
            totalLessons = it.optInt("totalLessons", 5),
            nextLessonPosition = next?.optInt("position"),
            completed = it.optBoolean("completed"),
            durationMin = it.optInt("durationMin", 15),
        )
    },
    roleplays = getJSONArray("roleplays").objects().map {
        ScheduleRoleplay(it.getString("id"), it.optString("title"), it.optString("userRole"), it.optString("aiRole"), it.optInt("durationMin", 10))
    },
)

internal fun JSONObject.toCourseSummary(): CourseSummary {
    val total = optInt("totalLessons")
    val completed = optInt("completedLessons")
    return CourseSummary(
        id = getString("id"),
        title = optString("title"),
        translation = optString("translation"),
        totalLessons = total,
        completedLessons = completed,
        estimatedMinutesLeft = if (has("estimatedMinutesLeft")) optInt("estimatedMinutesLeft") else (total - completed).coerceAtLeast(0) * 5,
        progress = optInt("progress"),
        status = when (optString("status")) {
            "completed" -> CourseStatus.Completed
            "in_progress" -> CourseStatus.InProgress
            else -> CourseStatus.NotStarted
        },
        language = optString("language", "es"),
        category = optString("category", "daily_life"),
        visibility = optString("visibility", "private"),
        sourceKind = optString("sourceKind", "user"),
        shareUrl = optStringOrNull("shareUrl"),
        sourceCourseId = optStringOrNull("sourceCourseId"),
        authorHandle = optStringOrNull("authorHandle"),
        learnersCount = optInt("learnersCount", 0),
        pinned = optBoolean("pinned", false),
    )
}

internal fun JSONObject.toLessonCheckpointUi() = LessonCheckpointUi(
    stage = optString("stage", "teach_model"),
    stageNumber = optInt("stageNumber", 1),
    totalStages = optInt("totalStages", 4).coerceAtLeast(1),
    stageLabel = optString("stageLabel").ifBlank { "Stage ${optInt("stageNumber", 1)}" },
    progressPct = optInt("progressPct", 0).coerceIn(0, 100),
    elapsedSec = optInt("elapsedSec", 0).coerceAtLeast(0),
    quietMode = optBoolean("quietMode", false),
)

internal fun JSONObject.toCourseDetail() = CourseDetail(
    summary = toCourseSummary(),
    modeSummary = optString("modeSummary").ifBlank { "Speaking & Writing" },
    lessons = getJSONArray("lessons").objects().map {
        val cpObj = it.optJSONObject("checkpoint")
        CourseLesson(
            id = it.getString("id"),
            position = it.optInt("position"),
            title = it.optString("title"),
            translation = it.optString("translation"),
            objective = it.optString("objective"),
            state = when (it.optString("status")) {
                "done" -> LessonState.Done
                "paused" -> LessonState.Paused
                "current" -> LessonState.Current
                else -> LessonState.Upcoming
            },
            checkpoint = cpObj?.toLessonCheckpointUi(),
        )
    },
)

internal fun JSONObject.toRoleplay() = Roleplay(
    id = getString("id"),
    title = optString("title"),
    scenario = optString("scenario"),
    userRole = optString("userRole"),
    aiRole = optString("aiRole"),
    setting = optString("setting", ""),
    language = optString("language", "es"),
    category = optString("category", "social"),
    visibility = optString("visibility", "private"),
    sourceKind = optString("sourceKind", "user"),
    shareUrl = optStringOrNull("shareUrl"),
    sourceRoleplayId = optStringOrNull("sourceRoleplayId"),
    authorHandle = optStringOrNull("authorHandle"),
    practicedCount = optInt("practicedCount", 0),
    pinned = optBoolean("pinned", false),
)

internal fun JSONObject.toDiscoverCourse() = DiscoverCourse(
    id = getString("id"),
    title = optString("title"),
    translation = optString("translation"),
    language = optString("language", "es"),
    category = optString("category", "daily_life"),
    sourceKind = optString("sourceKind", "community"),
    authorHandle = optStringOrNull("authorHandle"),
    level = optString("level", "B1"),
    learnersCount = optInt("learnersCount", 0),
    totalLessons = optInt("totalLessons", 5),
    shareUrl = optStringOrNull("shareUrl"),
    alreadySaved = optBoolean("alreadySaved", false),
    savedCourseId = optStringOrNull("savedCourseId"),
    lessons = optJSONArray("lessons")?.objects()?.map {
        DiscoverCourseLesson(
            position = it.optInt("position"),
            title = it.optString("title"),
            translation = it.optString("translation"),
            objective = it.optString("objective"),
            estimatedMinutes = it.optInt("estimatedMinutes", if (it.optInt("position", 1) % 3 == 1) 4 else 5),
        )
    }.orEmpty(),
)

internal fun JSONObject.toDiscoverRoleplay() = DiscoverRoleplay(
    id = getString("id"),
    title = optString("title"),
    scenario = optString("scenario"),
    userRole = optString("userRole"),
    aiRole = optString("aiRole"),
    setting = optString("setting", ""),
    language = optString("language", "es"),
    category = optString("category", "social"),
    sourceKind = optString("sourceKind", "community"),
    authorHandle = optStringOrNull("authorHandle"),
    level = optString("level", "B1"),
    practicedCount = optInt("practicedCount", 0),
    shareUrl = optStringOrNull("shareUrl"),
    alreadySaved = optBoolean("alreadySaved", false),
    savedRoleplayId = optStringOrNull("savedRoleplayId"),
)

internal fun JSONObject.toCourseBuilderTurnResult() = CourseBuilderTurnResult(
    reply = optString("reply"),
    ready = optBoolean("ready", false),
    draft = optJSONObject("draft")?.let { d ->
        CourseDraft(
            title = d.optString("title"),
            translation = d.optString("translation"),
            category = d.optString("category", "daily_life"),
            prompt = d.optString("prompt", d.optString("title")),
            lessons = d.optJSONArray("lessons")?.objects()?.map { l ->
                CourseDraftLesson(
                    title = l.optString("title"),
                    translation = l.optString("translation"),
                    objective = l.optString("objective"),
                )
            }.orEmpty(),
        )
    },
    contextNote = optStringOrNull("contextNote"),
)

internal fun JSONObject.toRoleplayBuilderTurnResult() = RoleplayBuilderTurnResult(
    reply = optString("reply"),
    ready = optBoolean("ready", false),
    draft = optJSONObject("draft")?.let { d ->
        RoleplayDraft(
            title = d.optString("title"),
            scenario = d.optString("scenario"),
            userRole = d.optString("userRole"),
            aiRole = d.optString("aiRole"),
            setting = d.optString("setting"),
            category = d.optString("category", "social"),
        )
    },
    contextNote = optStringOrNull("contextNote"),
)

internal fun CourseDraft.toJson(): JSONObject = JSONObject()
    .put("title", title)
    .put("translation", translation)
    .put("category", category)
    .put("prompt", prompt)
    .put(
        "lessons",
        org.json.JSONArray().apply {
            lessons.forEach { l ->
                put(
                    JSONObject()
                        .put("title", l.title)
                        .put("translation", l.translation)
                        .put("objective", l.objective),
                )
            }
        },
    )

internal fun RoleplayDraft.toJson(): JSONObject = JSONObject()
    .put("title", title)
    .put("scenario", scenario)
    .put("userRole", userRole)
    .put("aiRole", aiRole)
    .put("setting", setting)
    .put("category", category)

internal fun JSONObject.toConversation() = Conversation(
    id = getString("id"),
    kind = when (optString("kind")) {
        "roleplay" -> ConversationKind.Roleplay
        "lesson" -> ConversationKind.Lesson
        else -> ConversationKind.FreeTalk
    },
    title = optString("title"),
    courseId = optStringOrNull("courseId"),
    lessonId = optStringOrNull("lessonId"),
    roleplayId = optStringOrNull("roleplayId"),
    createdAtMillis = runCatching { Instant.parse(optString("createdAt")).toEpochMilli() }.getOrDefault(System.currentTimeMillis()),
    pinned = optBoolean("pinned"),
    public = optString("visibility") == "public",
    shareUrl = optStringOrNull("shareUrl"),
    levelCheck = optBoolean("levelCheck"),
    tutorId = optStringOrNull("tutorId"),
    language = optStringOrNull("language"),
)

internal fun JSONObject.toAttachment() = Attachment(
    id = getString("id"),
    kind = when (optString("kind")) {
        "image" -> AttachmentKind.Image
        "link" -> AttachmentKind.Link
        else -> AttachmentKind.Document
    },
    mimeType = optString("mimeType"),
    fileName = optString("fileName"),
    sizeBytes = optLong("sizeBytes"),
    width = if (isNull("width")) null else optInt("width"),
    height = if (isNull("height")) null else optInt("height"),
    status = when (optString("status")) {
        "ready" -> AttachmentStatus.Ready
        "processing" -> AttachmentStatus.Processing
        "failed" -> AttachmentStatus.Failed
        else -> AttachmentStatus.Pending
    },
    error = optStringOrNull("error"),
    url = optStringOrNull("url"),
    pageCount = if (isNull("pageCount")) null else optInt("pageCount").takeIf { it > 0 },
    sectionCount = if (isNull("sectionCount")) null else optInt("sectionCount").takeIf { it > 0 },
)

internal fun JSONObject.toUploadTicket() = UploadTicket(
    attachment = getJSONObject("attachment").toAttachment(),
    uploadUrl = getString("uploadUrl"),
)

internal fun JSONObject.toChatLearningCard(): ChatLearningCard? {
    val type = optString("type").trim()
    return when (type) {
        "rescue" -> {
            val phrase = optString("phrase").trim()
            if (phrase.isBlank()) null
            else ChatLearningCard.Rescue(
                targetLanguageLabel = optString("targetLanguageLabel").trim(),
                phrase = phrase,
                translation = optString("translation").trim(),
            )
        }
        "clarification" -> {
            val term = optString("term").trim()
            val meaning = optString("meaning").trim()
            if (term.isBlank() || meaning.isBlank()) null
            else ChatLearningCard.Clarification(
                term = term,
                meaning = meaning,
                usageNote = optString("usageNote").trim(),
                example = optString("example").trim(),
                exampleTranslation = optString("exampleTranslation").trim(),
            )
        }
        "pronunciation" -> {
            val word = optString("targetWord").trim()
            val syllables = optJSONArray("syllables")?.objects()?.mapNotNull { s ->
                val txt = s.optString("text").trim()
                if (txt.isNotBlank()) PronunciationSyllable(txt, s.optBoolean("stressed", false)) else null
            }.orEmpty()
            val cue = optString("cue").trim()
            if (word.isBlank() && syllables.isEmpty()) null
            else ChatLearningCard.Pronunciation(
                targetWord = word,
                syllables = syllables,
                cue = cue,
            )
        }
        else -> null
    }
}

internal fun JSONObject.toTypingHintResult(): TypingHintResult {
    val hint = if (isNull("hint")) null else optString("hint").takeIf(String::isNotBlank)
    val annotations = optJSONArray("annotations")?.objects()?.mapNotNull { obj ->
        val start = obj.optInt("start", -1)
        val end = obj.optInt("end", -1)
        val original = obj.optString("original").trim()
        val suggestion = obj.optString("suggestion").trim()
        if (start < 0 || end <= start || original.isBlank() || suggestion.isBlank()) null
        else TypingHintAnnotation(
            start = start,
            end = end,
            original = original,
            suggestion = suggestion,
            kind = obj.optString("kind", "spelling").trim().ifBlank { "spelling" },
            explanation = obj.optString("explanation").trim(),
        )
    }.orEmpty()
    return TypingHintResult(hint = hint, annotations = annotations)
}

internal fun JSONObject.toVoiceNoteUi(): VoiceNoteUi? {
    val durationSec = optInt("durationSec", 0).coerceAtLeast(1)
    val barsArr = optJSONArray("waveform")
    val waveform = if (barsArr != null) {
        List(barsArr.length()) { barsArr.optDouble(it, 0.3).toFloat().coerceIn(0.08f, 1f) }
    } else {
        emptyList()
    }
    return VoiceNoteUi(
        audioUrl = optStringOrNull("audioUrl"),
        durationSec = durationSec,
        waveform = waveform,
        targetWord = optStringOrNull("targetWord"),
        score = if (has("score") && !isNull("score")) optInt("score") else null,
    )
}

internal fun JSONObject.toStructuredExplanation(): StructuredExplanation? {
    val segments = optJSONArray("sentenceSegments")?.objects()?.mapNotNull { s ->
        val text = s.optString("text")
        if (text.isNotEmpty()) ExplainSentenceSegment(text, s.optBoolean("highlight", false)) else null
    }.orEmpty()
    if (segments.isEmpty()) return null
    val keyPhrases = optJSONArray("keyPhrases")?.objects()?.mapNotNull { kp ->
        val phrase = kp.optString("phrase").trim()
        val meaning = kp.optString("meaning").trim()
        if (phrase.isNotBlank()) ExplainKeyPhrase(phrase, meaning, kp.optBoolean("alreadySaved", false)) else null
    }.orEmpty()
    val patterns = optJSONArray("patterns")?.objects()?.mapNotNull { p ->
        val parts = p.optJSONArray("parts")?.objects()?.mapNotNull { part ->
            val t = part.optString("text").trim()
            if (t.isNotBlank()) ExplainPatternPart(t, part.optBoolean("isSlot", false), part.optBoolean("muted", false)) else null
        }.orEmpty()
        val explanation = p.optString("explanation").trim()
        if (parts.isNotEmpty()) ExplainPattern(parts, explanation) else null
    }.orEmpty()
    return StructuredExplanation(
        sentenceSegments = segments,
        translation = optString("translation").trim(),
        keyPhrases = keyPhrases,
        patterns = patterns,
    )
}

internal fun JSONObject.toMessage(): Message {
    val glossary = optJSONArray("glossary")
    val meta = optJSONObject("metadata")
    val coachingTips = meta?.optJSONArray("coachingTips")?.let { arr ->
        List(arr.length()) { idx ->
            val obj = arr.optJSONObject(idx) ?: return@List null
            val segs = obj.optJSONArray("segments")?.objects()?.mapNotNull { seg ->
                val t = seg.optString("text").trim()
                if (t.isNotBlank()) ExplainSentenceSegment(t, seg.optBoolean("highlight", false)) else null
            }.orEmpty()
            val exp = obj.optString("explanation").trim()
            if (segs.isNotEmpty() && exp.isNotBlank()) CallCoachingTip(segs, exp) else null
        }.filterNotNull()
    }.orEmpty()
    val callPhrases = meta?.optJSONArray("phrases")?.objects()?.mapNotNull { obj ->
        val p = obj.optString("phrase").trim()
        val tr = obj.optString("translation").trim()
        if (p.isNotBlank()) CallNotePhrase(p, tr) else null
    }.orEmpty()
    val suggestedReplies = meta?.optJSONArray("suggestedReplies")?.objects()?.mapNotNull { obj ->
        val p = obj.optString("phrase").trim()
        val tr = obj.optString("translation").trim()
        if (p.isNotBlank()) SuggestedReply(p, tr) else null
    }.orEmpty()
    val feedbackKind = meta?.optString("feedbackKind")?.takeIf { it.isNotBlank() }
        ?: if (!optStringOrNull("feedback").isNullOrBlank()) "praise" else "none"
    val learningCard = meta?.optJSONObject("learningCard")?.toChatLearningCard()
    val voiceNote = meta?.optJSONObject("voiceNote")?.toVoiceNoteUi()
    val practiceBridge = meta?.optJSONArray("practiceBridge")?.objects()?.mapNotNull { obj ->
        val kind = obj.optString("kind").trim()
        val label = obj.optString("label").trim()
        val seedPrompt = obj.optString("seedPrompt").trim()
        if ((kind == "roleplay" || kind == "course") && label.isNotBlank() && seedPrompt.isNotBlank()) {
            PracticeBridgeAction(kind = kind, label = label, seedPrompt = seedPrompt)
        } else null
    }.orEmpty()
    return Message(
        id = getString("id"),
        isUser = optString("role") == "user",
        text = optString("text"),
        translation = optStringOrNull("translation"),
        feedback = optStringOrNull("feedback"),
        glossary = if (glossary == null) emptyList() else List(glossary.length()) { glossary.getString(it) },
        attachments = optJSONArray("attachments")?.objects()?.map { it.toAttachment() }.orEmpty(),
        contextNote = optStringOrNull("contextNote"),
        kind = optString("kind", "text"),
        callDurationSec = meta?.let { if (it.has("durationSec")) it.optInt("durationSec") else null },
        callIsVideo = meta?.optBoolean("isVideo", false) ?: false,
        callIsFreeTalk = meta?.optBoolean("isFreeTalk", false) ?: false,
        callTipsCount = meta?.optInt("tipsCount", coachingTips.size) ?: coachingTips.size,
        callCoachingTips = coachingTips,
        callPhrases = callPhrases,
        suggestedReplies = suggestedReplies,
        feedbackKind = feedbackKind,
        learningCard = learningCard,
        voiceNote = voiceNote,
        practiceBridge = practiceBridge,
    )
}

internal fun JSONObject.toThread(): ConversationThread {
    val savedArr = optJSONArray("savedNormalizedPhrases")
    val saved = if (savedArr != null) {
        buildSet {
            for (i in 0 until savedArr.length()) {
                savedArr.optString(i).trim().takeIf { it.isNotEmpty() }?.let(::add)
            }
        }
    } else {
        emptySet()
    }
    return ConversationThread(
        conversation = getJSONObject("conversation").toConversation(),
        messages = getJSONArray("messages").objects().map { it.toMessage() },
        savedNormalizedPhrases = saved,
    )
}

internal fun JSONObject.toSendResult() = SendResult(
    conversation = getJSONObject("conversation").toConversation(),
    userMessage = getJSONObject("userMessage").toMessage(),
    reply = getJSONObject("reply").toMessage(),
    lessonCompleted = optBoolean("lessonCompleted"),
    levelAssessed = optStringOrNull("levelAssessed"),
)

internal fun JSONObject.toRecentSession() = RecentSession(
    id = getString("id"),
    kind = when (optString("kind")) {
        "course" -> RecentKind.Course
        "roleplay" -> RecentKind.Roleplay
        else -> RecentKind.FreeTalk
    },
    title = optString("title"),
    meta = optString("meta"),
    pinned = optBoolean("pinned"),
    unread = optBoolean("unread", false),
    conversationId = optStringOrNull("conversationId"),
)

internal fun JSONObject.listOf(key: String): List<JSONObject> = getJSONArray(key).objects()

internal fun JSONObject.toLessonSessionTicket() = LessonSessionTicket(
    sessionId = optString("sessionId"),
    token = getString("token"),
    url = getString("url"),
    room = getString("room"),
    conversationId = getString("conversationId"),
    courseId = getString("courseId"),
    lessonId = getString("lessonId"),
    position = optInt("position", 1),
    totalLessons = optInt("totalLessons", 5),
    lessonTitle = optString("lessonTitle"),
    lessonTranslation = optString("lessonTranslation"),
    quietMode = optBoolean("quietMode", false),
    keyboardTipDismissed = optBoolean("keyboardTipDismissed", false),
    checkpoint = optJSONObject("checkpoint")?.toLessonCheckpointUi(),
)

internal fun JSONObject.toRoleplaySessionTicket(): RoleplaySessionTicket {
    val rp = getJSONObject("roleplay").toRoleplay()
    val goals = optJSONArray("goals")?.objects()?.mapIndexed { idx, g ->
        RoleplayGoalUi(
            id = g.optString("id", "goal_${idx + 1}"),
            index = g.optInt("index", idx + 1),
            label = g.optString("label"),
            description = g.optString("description"),
            samplePhrase = g.optString("samplePhrase"),
            completed = false,
            current = idx == 0,
        )
    }.orEmpty()
    return RoleplaySessionTicket(
        token = getString("token"),
        url = getString("url"),
        room = getString("room"),
        conversationId = getString("conversationId"),
        roleplayId = optString("roleplayId").ifBlank { rp.id },
        roleplay = rp,
        goals = goals,
    )
}

internal fun JSONObject.toLessonStageUi(): LessonStageUi {
    val pillObj = optJSONObject("pill") ?: JSONObject()
    val cardObj = optJSONObject("card")
    val card: LessonCardUi? = when (cardObj?.optString("kind")) {
        "teach_card" -> LessonCardUi.TeachCard(
            setupPrompt = cardObj.optString("setupPrompt"),
            phrase = cardObj.optString("phrase"),
            translation = cardObj.optString("translation"),
            focusWord = cardObj.optString("focusWord"),
            syllables = cardObj.optString("syllables"),
            cue = cardObj.optString("cue"),
            chunks = cardObj.optJSONArray("chunks")?.let { arr -> List(arr.length()) { arr.getString(it) } }.orEmpty(),
            goalLabel = cardObj.optString("goalLabel"),
        )
        "scaffold_card" -> LessonCardUi.ScaffoldCard(
            prompt = cardObj.optString("prompt"),
            newWord = cardObj.optString("newWord"),
            meaning = cardObj.optString("meaning"),
            stemHint = cardObj.optString("stemHint"),
        )
        "dictation_card" -> LessonCardUi.DictationCard(
            prompt = cardObj.optString("prompt"),
            placeholder = cardObj.optString("placeholder", "Type what you heard…"),
            audioDurationSec = cardObj.optDouble("audioDurationSec", 4.0).toFloat(),
        )
        "listening_check_card" -> LessonCardUi.ListeningCheckCard(
            speakerRole = cardObj.optString("speakerRole", "Speaker"),
            question = cardObj.optString("question"),
            placeholder = cardObj.optString("placeholder", "Type your answer…"),
            audioDurationSec = cardObj.optDouble("audioDurationSec", 5.0).toFloat(),
        )
        "lock_in_card" -> LessonCardUi.LockInCard(
            meaningNative = cardObj.optString("meaningNative"),
            prompt = cardObj.optString("prompt"),
            placeholder = cardObj.optString("placeholder", "Type from memory…"),
        )
        "cloze_card" -> LessonCardUi.ClozeCard(
            prompt = cardObj.optString("prompt"),
            template = cardObj.optString("template"),
            translation = cardObj.optString("translation"),
            options = cardObj.optJSONArray("options")?.let { arr -> List(arr.length()) { arr.optString(it) } }.orEmpty(),
        )
        "word_order_card" -> LessonCardUi.WordOrderCard(
            prompt = cardObj.optString("prompt"),
            template = cardObj.optString("template"),
            tiles = cardObj.optJSONArray("tiles")?.let { arr -> List(arr.length()) { arr.optString(it) } }.orEmpty(),
        )
        "register_rewrite_card" -> LessonCardUi.RegisterRewriteCard(
            prompt = cardObj.optString("prompt"),
            openers = cardObj.optJSONArray("openers")?.let { arr -> List(arr.length()) { arr.optString(it) } }.orEmpty(),
        )
        "quick_repair_card" -> LessonCardUi.QuickRepairCard(
            ruleBadge = cardObj.optString("ruleBadge"),
            explanation = cardObj.optString("explanation"),
            fixPhrase = cardObj.optString("fixPhrase"),
        )
        "transition_card" -> LessonCardUi.TransitionCard(
            title = cardObj.optString("title"),
            badge = cardObj.optString("badge"),
            prompt = cardObj.optString("prompt"),
            primaryAction = cardObj.optString("primaryAction"),
            primaryLabel = cardObj.optString("primaryLabel"),
            primaryIcon = cardObj.optString("primaryIcon", "mic"),
            secondaryAction = cardObj.optString("secondaryAction"),
            secondaryLabel = cardObj.optString("secondaryLabel"),
            secondaryIcon = cardObj.optString("secondaryIcon", "volume"),
            chips = cardObj.optJSONArray("chips")?.let { arr -> List(arr.length()) { arr.optString(it) } }.orEmpty(),
        )
        else -> null
    }
    val recallObj = optJSONObject("recallPrompt")
    val recallPrompt = recallObj?.let {
        val blanks = it.optJSONArray("blankLengths")?.let { arr ->
            List(arr.length()) { idx -> arr.optInt(idx, 5) }
        }.orEmpty()
        RecallPromptUi(
            eyebrow = it.optString("eyebrow", "Speak or type from memory"),
            cue = it.optString("cue"),
            blankLengths = blanks,
        )
    }
    val composerObj = optJSONObject("composer")
    val composer = composerObj?.let {
        LessonComposerSpec(
            visible = it.optBoolean("visible", false),
            autoFocus = it.optBoolean("autoFocus", false),
            placeholder = it.optString("placeholder"),
            submitLabel = it.optString("submitLabel", "Send"),
            starterChips = it.optJSONArray("starterChips")?.let { arr -> List(arr.length()) { i -> arr.optString(i) } }.orEmpty(),
        )
    }
    val chips = optJSONArray("rescueChips")?.let { arr -> List(arr.length()) { arr.getString(it) } }.orEmpty()
    val goals = optJSONArray("roleplayGoals")?.objects()?.mapIndexed { idx, g ->
        RoleplayGoalUi(
            id = g.optString("id", "goal_${idx + 1}"),
            index = g.optInt("index", idx + 1),
            label = g.optString("label"),
            description = g.optString("description"),
            samplePhrase = g.optString("samplePhrase"),
            preferredModality = g.optString("preferredModality", "any"),
            completed = g.optBoolean("completed", false),
            current = g.optBoolean("current", idx == 0),
        )
    }.orEmpty()
    return LessonStageUi(
        stage = LessonStageKind.fromWire(optString("stage")),
        pill = LessonPillUi(
            icon = pillObj.optString("icon", "book-open"),
            role = pillObj.optString("role", "Learn"),
            goal = pillObj.optString("goal"),
            contextNote = pillObj.optString("contextNote"),
        ),
        card = card,
        recallPrompt = recallPrompt,
        rescueChips = chips,
        roleplayGoals = goals,
        seq = optInt("seq", 0),
        stageNumber = optInt("stageNumber", 1),
        totalStages = optInt("totalStages", 4).coerceAtLeast(1),
        stageLabel = optString("stageLabel"),
        progressPct = optInt("progressPct", 0),
        inputMode = optString("inputMode", "speak_or_type"),
        quietMode = optBoolean("quietMode", false),
        composer = composer,
        quickReplies = optJSONArray("quickReplies")?.let { arr ->
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        }.orEmpty(),
    )
}

internal fun JSONObject.toLessonTurnUi(): LessonTurnUi {
    val actions = optJSONArray("actions")?.let { arr -> List(arr.length()) { arr.optString(it) } }.orEmpty()
    val speakerStr = optString("speaker", "agent")
    val fbObj = optJSONObject("feedbackBanner")
    val fb = fbObj?.optString("text")?.takeIf { it.isNotBlank() }?.let {
        FeedbackBannerUi(text = it, tone = fbObj.optString("tone", "positive"))
    }
    return LessonTurnUi(
        id = optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
        isUser = speakerStr == "user",
        senderLabel = optString("senderLabel").ifBlank { if (speakerStr == "user") "You" else "Zuno" },
        text = optString("text"),
        translation = optStringOrNull("translation"),
        actions = actions,
        isFinal = optBoolean("isFinal", true),
        modality = optString("modality", "spoken"),
        score = if (has("score") && !isNull("score")) optInt("score") else null,
        textHidden = optBoolean("textHidden", false),
        audioDurationSec = if (has("audioDurationSec") && !isNull("audioDurationSec")) optDouble("audioDurationSec").toFloat() else null,
        wordLookupEnabled = optBoolean("wordLookupEnabled", speakerStr != "user"),
        feedbackBanner = fb,
    )
}

internal fun JSONObject.toPronunciationEvalUi() = PronunciationEvalUi(
    score = optInt("score", 0),
    passed = optBoolean("passed", false),
    focusWord = optString("focusWord"),
    feedbackText = optString("feedbackText"),
    showChunks = optBoolean("showChunks", false),
)

internal fun JSONObject.toWritingEvalUi(): WritingEvalUi {
    val diffs = optJSONArray("diffs")?.objects()?.map {
        WritingDiffSpan(text = it.optString("text"), status = it.optString("status", "ok"))
    }.orEmpty()
    return WritingEvalUi(
        score = optInt("score", 0),
        passed = optBoolean("passed", false),
        diacriticOnly = optBoolean("diacriticOnly", false),
        polishedText = optString("polishedText"),
        feedbackText = optString("feedbackText"),
        diffs = diffs,
        showKeyboardTip = optBoolean("showKeyboardTip", false),
    )
}

internal fun JSONObject.toAudioAlertUi() = AudioAlertUi(
    kind = optString("kind", "noise_detected"),
    message = optString("message"),
    actions = optJSONArray("actions")?.let { arr -> List(arr.length()) { arr.optString(it) } }.orEmpty(),
)

internal fun JSONObject.toLessonCheckpointAckUi() = LessonCheckpointAckUi(
    stage = optString("stage"),
    stageNumber = optInt("stageNumber", 1),
    totalStages = optInt("totalStages", 4),
    stageLabel = optString("stageLabel"),
    progressPct = optInt("progressPct", 0),
    summaryText = optString("summaryText"),
)

internal fun JSONObject.toWordLookupResult() = WordLookupResult(
    word = optString("word"),
    lemma = optString("lemma"),
    partOfSpeech = optString("partOfSpeech"),
    translation = optString("translation"),
    grammarNote = optString("grammarNote"),
    inflectionNote = optString("inflectionNote"),
    exampleSentence = optString("exampleSentence"),
    exampleTranslation = optString("exampleTranslation"),
    moreExamples = optJSONArray("moreExamples")?.objects()?.mapNotNull { ex ->
        val s = ex.optString("sentence").trim()
        val t = ex.optString("translation").trim()
        if (s.isNotBlank()) WordLookupExample(s, t) else null
    }.orEmpty(),
    syllableStress = optString("syllableStress"),
    alreadySaved = optBoolean("alreadySaved", false),
    savedVocabId = optStringOrNull("savedVocabId"),
)

internal fun JSONObject.toRescuePayloadUi() = RescuePayloadUi(
    action = optString("action"),
    text = optString("text"),
    turnId = optStringOrNull("turnId"),
    phrase = optString("phrase"),
    translation = optString("translation"),
    syllables = optString("syllables"),
    focusWord = optString("focusWord"),
    stressLabel = optString("stressLabel"),
)

internal fun JSONObject.toLessonEvaluation(fallbackLessonId: String = ""): LessonEvaluation {
    val notes = optJSONArray("coachNotes")?.objects()?.map {
        CoachNote(
            category = it.optString("category"),
            correction = it.optString("correction"),
            ttsSampleText = it.optString("ttsSampleText"),
            kind = it.optString("kind", "speaking"),
        )
    }.orEmpty()
    val phrases = optJSONArray("phraseResults")?.objects()?.map {
        PhraseResult(
            phrase = it.optString("phrase"),
            status = it.optString("status", "mastered"),
            modality = it.optStringOrNull("modality"),
        )
    }.orEmpty()
    val pronScore = optInt("pronunciationScore", 90)
    val speaking = if (has("speakingScore") && !isNull("speakingScore")) optInt("speakingScore") else null
    val writing = if (has("writingScore") && !isNull("writingScore")) optInt("writingScore") else null
    return LessonEvaluation(
        id = optString("id"),
        sessionId = optStringOrNull("sessionId"),
        lessonId = optString("lessonId").ifBlank { fallbackLessonId },
        courseId = optString("courseId"),
        lessonPosition = optInt("lessonPosition", 1),
        totalLessons = optInt("totalLessons", 5),
        lessonTitle = optString("lessonTitle"),
        lessonTranslation = optString("lessonTranslation"),
        durationSec = optInt("durationSec", 300),
        pronunciationScore = pronScore,
        speakingScore = speaking,
        writingScore = writing,
        spokenTurnsCount = optInt("spokenTurnsCount", 0),
        writtenTurnsCount = optInt("writtenTurnsCount", 0),
        partial = optBoolean("partial", false),
        goalsCompleted = optInt("goalsCompleted", 5),
        goalsTotal = optInt("goalsTotal", 5).coerceAtLeast(1),
        fluencyLabel = optString("fluencyLabel", "Natural"),
        coachNotes = notes,
        phraseResults = phrases,
        nextLessonId = optStringOrNull("nextLessonId"),
    )
}

internal fun LessonEvaluation.toRequestBody(conversationId: String?): JSONObject {
    val notesArr = JSONArray().apply {
        coachNotes.forEach { n ->
            put(
                JSONObject()
                    .put("category", n.category)
                    .put("correction", n.correction)
                    .put("ttsSampleText", n.ttsSampleText)
                    .put("kind", n.kind),
            )
        }
    }
    val phrasesArr = JSONArray().apply {
        phraseResults.forEach { p ->
            put(
                JSONObject().apply {
                    put("phrase", p.phrase)
                    put("status", p.status)
                    p.modality?.let { put("modality", it) }
                },
            )
        }
    }
    return JSONObject().apply {
        sessionId?.takeIf { it.isNotBlank() }?.let { put("sessionId", it) }
        conversationId?.let { put("conversationId", it) }
        put("durationSec", durationSec.coerceAtLeast(1))
        put("pronunciationScore", pronunciationScore.coerceIn(0, 100))
        speakingScore?.let { put("speakingScore", it.coerceIn(0, 100)) }
        writingScore?.let { put("writingScore", it.coerceIn(0, 100)) }
        put("spokenTurnsCount", spokenTurnsCount.coerceAtLeast(0))
        put("writtenTurnsCount", writtenTurnsCount.coerceAtLeast(0))
        put("partial", partial)
        put("goalsCompleted", goalsCompleted.coerceAtLeast(0))
        put("goalsTotal", goalsTotal.coerceAtLeast(1))
        put("fluencyLabel", fluencyLabel)
        put("coachNotes", notesArr)
        put("phraseResults", phrasesArr)
    }
}

// ── Unified Messages, Peer Messaging & 1:1 Call Rooms ───────────────────────

enum class MessagesFilter { All, AiFriends, People }

data class PeerLearner(
    val id: String,
    val name: String,
    val shortName: String,
    val initial: String,
    val imageUrl: String?,
    val language: String,
    val languageName: String,
    val level: String,
    val nativeLanguage: String,
    val streakDays: Int,
    val sessionsCount: Int,
    val interests: List<String>,
    val openToSpeak: Boolean,
    val online: Boolean = false,
    val isPartner: Boolean,
    val activeLabel: String,
    val isSeeded: Boolean = false,
)

enum class UnifiedChatKind { Ai, Peer }

data class UnifiedChatItem(
    val id: String,
    val kind: UnifiedChatKind,
    val conversationId: String?,
    val peerConversationId: String?,
    val partnerId: String?,
    val tutorId: String? = null,
    val conversationTitle: String? = null,
    val title: String,
    val badge: String?,
    val isVoice: Boolean,
    val openToSpeak: Boolean,
    val snippet: String,
    val unread: Boolean,
    val pinned: Boolean,
    val updatedAtMillis: Long,
    val avatarInitial: String,
    val avatarUrl: String?,
)

data class MessagesOverview(
    val openToSpeak: Boolean,
    val language: String,
    val languageName: String,
    val level: String,
    val unreadCount: Int = 0,
    val onlineSpeakersCount: Int = 0,
    val openSpeakers: List<PeerLearner>,
    val partners: List<PeerLearner>,
    val conversations: List<UnifiedChatItem>,
)

data class PeerMessage(
    val id: String,
    val peerConversationId: String,
    val senderId: String,
    val isMine: Boolean,
    val kind: String, // "text" | "voice_note" | "call_invite" | "missed_invite" | "call_summary"
    val text: String,
    val translation: String? = null,
    val attachments: List<Attachment> = emptyList(),
    val voiceNote: VoiceNoteUi? = null,
    val callRoomId: String?,
    val cameraEnabled: Boolean,
    val durationSec: Int?,
    val isVideo: Boolean = false,
    val createdAtMillis: Long,
)

data class PeerCallRoom(
    val id: String,
    val peerConversationId: String,
    val hostUserId: String,
    val guestUserId: String,
    val livekitRoom: String,
    val status: String, // "waiting" | "active" | "ended" | "declined" | "missed"
    val cameraEnabled: Boolean,
    val startedAtMillis: Long?,
    val durationSec: Int,
)

data class PeerConversationMeta(
    val id: String,
    val language: String,
    val muted: Boolean,
    val partnerId: String,
)

data class PeerConversationThread(
    val conversation: PeerConversationMeta,
    val partner: PeerLearner?,
    val messages: List<PeerMessage>,
    val activeCall: PeerCallRoom?,
)

data class LivekitTicket(
    val token: String,
    val url: String,
    val room: String,
    val identity: String,
)

data class StartPeerCallResult(
    val call: PeerCallRoom,
    val livekit: LivekitTicket,
    val message: PeerMessage,
)

data class JoinPeerCallResult(
    val call: PeerCallRoom,
    val livekit: LivekitTicket,
)

data class CoachPromptItem(
    val phrase: String,
    val translation: String,
)

data class CoachPrompts(
    val answers: List<CoachPromptItem> = emptyList(),
    val followUps: List<CoachPromptItem> = emptyList(),
    val questions: List<CoachPromptItem> = emptyList(),
) {
    val hasAny: Boolean
        get() = answers.isNotEmpty() || followUps.isNotEmpty() || questions.isNotEmpty()
}

internal fun JSONObject.toPeerLearner() = PeerLearner(
    id = getString("id"),
    name = optString("name"),
    shortName = optString("shortName"),
    initial = optString("initial", "L"),
    imageUrl = optStringOrNull("image"),
    language = optString("language", "es"),
    languageName = optString("languageName", "Spanish"),
    level = optString("level", "B1"),
    nativeLanguage = optString("nativeLanguage", "English"),
    streakDays = optInt("streakDays", 0),
    sessionsCount = optInt("sessionsCount", 0),
    interests = optJSONArray("interests")?.let { arr -> List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() } }.orEmpty(),
    openToSpeak = optBoolean("openToSpeak", false),
    online = optBoolean("online", false),
    isPartner = optBoolean("isPartner", false),
    activeLabel = optString("activeLabel"),
    isSeeded = optBoolean("isSeeded", false),
)

internal fun JSONObject.toUnifiedChatItem() = UnifiedChatItem(
    id = getString("id"),
    kind = if (optString("kind") == "peer") UnifiedChatKind.Peer else UnifiedChatKind.Ai,
    conversationId = optStringOrNull("conversationId"),
    peerConversationId = optStringOrNull("peerConversationId"),
    partnerId = optStringOrNull("partnerId"),
    tutorId = optStringOrNull("tutorId"),
    conversationTitle = optStringOrNull("conversationTitle"),
    title = optString("title"),
    badge = optStringOrNull("badge"),
    isVoice = optBoolean("isVoice", false),
    openToSpeak = optBoolean("openToSpeak", false),
    snippet = optString("snippet"),
    unread = optBoolean("unread", false),
    pinned = optBoolean("pinned", false),
    updatedAtMillis = parseInstant(optString("updatedAt")) ?: System.currentTimeMillis(),
    avatarInitial = optString("avatarInitial", "Z"),
    avatarUrl = optStringOrNull("avatarUrl"),
)

internal fun JSONObject.toMessagesOverview(): MessagesOverview {
    val speakers = optJSONArray("openSpeakers")?.objects()?.map { it.toPeerLearner() }.orEmpty()
    val convs = optJSONArray("conversations")?.objects()?.map { it.toUnifiedChatItem() }.orEmpty()
    return MessagesOverview(
        openToSpeak = optBoolean("openToSpeak", true),
        language = optString("language", "es"),
        languageName = optString("languageName", "Spanish"),
        level = optString("level", "B1"),
        unreadCount = if (has("unreadCount")) optInt("unreadCount", 0) else convs.count { it.unread },
        onlineSpeakersCount = if (has("onlineSpeakersCount")) optInt("onlineSpeakersCount", 0) else speakers.size,
        openSpeakers = speakers,
        partners = optJSONArray("partners")?.objects()?.map { it.toPeerLearner() }.orEmpty(),
        conversations = convs,
    )
}

internal fun JSONObject.toPeerMessage(): PeerMessage {
    val meta = optJSONObject("metadata")
    val vnObj = optJSONObject("voiceNote")
    val voiceNote = vnObj?.let { obj ->
        val bars = obj.optJSONArray("waveform")?.let { arr ->
            List(arr.length()) { arr.optDouble(it, 0.25).toFloat().coerceIn(0.05f, 1f) }
        }.orEmpty()
        VoiceNoteUi(
            audioUrl = obj.optStringOrNull("audioUrl"),
            durationSec = obj.optInt("durationSec", 1).coerceAtLeast(1),
            waveform = bars,
        )
    }
    val attachments = optJSONArray("attachments")?.objects()?.map { it.toAttachment() }.orEmpty()
    return PeerMessage(
        id = getString("id"),
        peerConversationId = optString("peerConversationId"),
        senderId = optString("senderId"),
        isMine = optBoolean("isMine", false),
        kind = optString("kind", "text"),
        text = optString("text"),
        translation = optStringOrNull("translation"),
        attachments = attachments,
        voiceNote = voiceNote,
        callRoomId = optStringOrNull("callRoomId"),
        cameraEnabled = meta?.optBoolean("cameraEnabled", false) ?: false,
        durationSec = meta?.let { if (it.has("durationSec")) it.optInt("durationSec") else null },
        isVideo = meta?.optBoolean("isVideo", false) ?: false,
        createdAtMillis = parseInstant(optString("createdAt")) ?: System.currentTimeMillis(),
    )
}

internal fun JSONObject.toPeerCallRoom() = PeerCallRoom(
    id = getString("id"),
    peerConversationId = optString("peerConversationId"),
    hostUserId = optString("hostUserId"),
    guestUserId = optString("guestUserId"),
    livekitRoom = optString("livekitRoom"),
    status = optString("status", "waiting"),
    cameraEnabled = optBoolean("cameraEnabled", false),
    startedAtMillis = parseInstant(optStringOrNull("startedAt")),
    durationSec = optInt("durationSec", 0),
)

internal fun JSONObject.toPeerConversationThread(): PeerConversationThread {
    val convObj = getJSONObject("conversation")
    return PeerConversationThread(
        conversation = PeerConversationMeta(
            id = convObj.getString("id"),
            language = convObj.optString("language", "es"),
            muted = convObj.optBoolean("muted", false),
            partnerId = convObj.optString("partnerId"),
        ),
        partner = optJSONObject("partner")?.toPeerLearner(),
        messages = optJSONArray("messages")?.objects()?.map { it.toPeerMessage() }.orEmpty(),
        activeCall = optJSONObject("activeCall")?.toPeerCallRoom(),
    )
}

internal fun JSONObject.toLivekitTicket() = LivekitTicket(
    token = getString("token"),
    url = getString("url"),
    room = getString("room"),
    identity = optString("identity"),
)

internal fun JSONObject.toStartPeerCallResult() = StartPeerCallResult(
    call = getJSONObject("call").toPeerCallRoom(),
    livekit = getJSONObject("livekit").toLivekitTicket(),
    message = getJSONObject("message").toPeerMessage(),
)

internal fun JSONObject.toJoinPeerCallResult() = JoinPeerCallResult(
    call = getJSONObject("call").toPeerCallRoom(),
    livekit = getJSONObject("livekit").toLivekitTicket(),
)

internal fun JSONObject.toCoachPrompts(): CoachPrompts {
    fun list(key: String) = optJSONArray(key)?.objects()?.map {
        CoachPromptItem(it.optString("phrase"), it.optString("translation"))
    }.orEmpty()
    return CoachPrompts(
        answers = list("answers"),
        followUps = list("followUps"),
        questions = list("questions"),
    )
}

// ── 10 · Account Privacy & Blocked Learners ─────────────────────────────────

data class BlockedLearner(val id: String, val name: String)

data class PrivacySettings(
    val openToSpeak: Boolean = true,
    val allowCallInvites: Boolean = true,
    val whoCanMessage: String = "partners", // "partners" | "everyone" | "nobody"
    val blockedLearners: List<BlockedLearner> = emptyList(),
)

internal fun JSONObject.toPrivacySettings() = PrivacySettings(
    openToSpeak = optBoolean("openToSpeak", true),
    allowCallInvites = optBoolean("allowCallInvites", true),
    whoCanMessage = optString("whoCanMessage", "partners"),
    blockedLearners = optJSONArray("blockedLearners")?.objects()?.map {
        BlockedLearner(it.getString("id"), it.optString("name"))
    }.orEmpty(),
)

// ── 12 · Vocabulary SRS Library ─────────────────────────────────────────────

enum class VocabBucket(val wire: String) {
    Due("due"),
    Learning("learning"),
    Mastered("mastered");

    companion object {
        fun fromWire(value: String?) = entries.firstOrNull { it.wire == value } ?: Due
    }
}

data class VocabPhrase(
    val id: String,
    val language: String = "es",
    val phrase: String,
    val translation: String,
    val source: String,
    val contextNote: String? = null,
    val exampleSentence: String? = null,
    val exampleTranslation: String? = null,
    val syllableStress: String? = null,
    val recallCue: String? = null,
    val streak: Int = 0,
    val intervalDays: Int = 0,
    val intervalLabel: String = "Due now",
    val bucket: VocabBucket = VocabBucket.Due,
    val dueNow: Boolean = true,
)

data class VocabCounts(
    val due: Int = 0,
    val learning: Int = 0,
    val mastered: Int = 0,
    val total: Int = 0,
)

data class VocabLibrary(
    val phrases: List<VocabPhrase>,
    val counts: VocabCounts,
)

data class VocabPreview(
    val translation: String,
    val exampleSentence: String,
    val exampleTranslation: String,
    val syllableStress: String,
    val recallCue: String,
)

internal fun JSONObject.toVocabPhrase() = VocabPhrase(
    id = getString("id"),
    language = optString("language", "es"),
    phrase = optString("phrase"),
    translation = optString("translation"),
    source = optString("source", "Added manually"),
    contextNote = optStringOrNull("contextNote"),
    exampleSentence = optStringOrNull("exampleSentence"),
    exampleTranslation = optStringOrNull("exampleTranslation"),
    syllableStress = optStringOrNull("syllableStress"),
    recallCue = optStringOrNull("recallCue"),
    streak = optInt("streak", 0),
    intervalDays = optInt("intervalDays", 0),
    intervalLabel = optString("intervalLabel", "Due now"),
    bucket = VocabBucket.fromWire(optString("bucket")),
    dueNow = optBoolean("dueNow", true),
)

internal fun JSONObject.toVocabLibrary(): VocabLibrary {
    val phrases = optJSONArray("phrases")?.objects()?.map { it.toVocabPhrase() }.orEmpty()
    val c = optJSONObject("counts")
    val counts = VocabCounts(
        due = c?.optInt("due", phrases.count { it.dueNow }) ?: phrases.count { it.dueNow },
        learning = c?.optInt("learning", phrases.count { !it.dueNow && it.bucket == VocabBucket.Learning }) ?: 0,
        mastered = c?.optInt("mastered", phrases.count { !it.dueNow && it.bucket == VocabBucket.Mastered }) ?: 0,
        total = c?.optInt("total", phrases.size) ?: phrases.size,
    )
    return VocabLibrary(phrases = phrases, counts = counts)
}

internal fun JSONObject.toVocabPreview() = VocabPreview(
    translation = optString("translation"),
    exampleSentence = optString("exampleSentence"),
    exampleTranslation = optString("exampleTranslation"),
    syllableStress = optString("syllableStress"),
    recallCue = optString("recallCue"),
)

// ── 15 · Live Rooms ─────────────────────────────────────────────────────────

data class LiveRoomMember(
    val id: String,
    val name: String,
    val initial: String,
    val imageUrl: String? = null,
    val isHost: Boolean = false,
    val ready: Boolean = true,
    val isYou: Boolean = false,
)

data class LiveRoom(
    val id: String,
    val title: String,
    val description: String = "",
    val language: String = "es",
    val level: String = "B1",
    val maxMembers: Int = 4,
    val visibility: String = "public",
    val code: String? = null,
    val sourceKind: String = "user", // "system" | "user"
    val status: String = "lobby", // "lobby" | "live" | "ended"
    val hostUserId: String = "",
    val hostName: String = "Zuno",
    val isHost: Boolean = false,
    val discussionPrompts: List<String> = emptyList(),
    val starterPhrases: List<String> = emptyList(),
    val currentRound: Int = 1,
    val members: List<LiveRoomMember> = emptyList(),
) {
    val isSystem: Boolean get() = sourceKind == "system"
    val isPublic: Boolean get() = visibility == "public"
    val isLive: Boolean get() = status == "live"
    val hasActiveParticipants: Boolean get() = isLive && members.isNotEmpty()
}

data class LiveRoomsBrowse(
    val featured: LiveRoom?,
    val rooms: List<LiveRoom>,
    val activeRoomsCount: Int = 0,
)

data class JoinLiveRoomResult(
    val room: LiveRoom,
    val livekit: LivekitTicket?,
)

internal fun JSONObject.toLiveRoomMember() = LiveRoomMember(
    id = getString("id"),
    name = optString("name"),
    initial = optString("initial", "Z"),
    imageUrl = optStringOrNull("imageUrl"),
    isHost = optBoolean("isHost", false),
    ready = optBoolean("ready", true),
    isYou = optBoolean("isYou", false),
)

internal fun JSONObject.toLiveRoom() = LiveRoom(
    id = getString("id"),
    title = optString("title"),
    description = optString("description"),
    language = optString("language", "es"),
    level = optString("level", "B1"),
    maxMembers = optInt("maxMembers", 4),
    visibility = optString("visibility", "public"),
    code = optStringOrNull("code"),
    sourceKind = optString("sourceKind", "user"),
    status = optString("status", "lobby"),
    hostUserId = optString("hostUserId"),
    hostName = optString("hostName", "Zuno"),
    isHost = optBoolean("isHost", false),
    discussionPrompts = optJSONArray("discussionPrompts")?.let { arr ->
        List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
    }.orEmpty(),
    starterPhrases = optJSONArray("starterPhrases")?.let { arr ->
        List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
    }.orEmpty(),
    currentRound = optInt("currentRound", 1),
    members = optJSONArray("members")?.objects()?.map { it.toLiveRoomMember() }.orEmpty(),
)

internal fun JSONObject.toLiveRoomsBrowse(): LiveRoomsBrowse {
    val featured = optJSONObject("featured")?.toLiveRoom()
    val rooms = optJSONArray("rooms")?.objects()?.map { it.toLiveRoom() }.orEmpty()
    val computedActive = (if (featured?.hasActiveParticipants == true) 1 else 0) + rooms.count { it.hasActiveParticipants }
    return LiveRoomsBrowse(
        featured = featured,
        rooms = rooms,
        activeRoomsCount = if (has("activeRoomsCount")) optInt("activeRoomsCount", computedActive) else computedActive,
    )
}

internal fun JSONObject.toJoinLiveRoomResult() = JoinLiveRoomResult(
    room = getJSONObject("room").toLiveRoom(),
    livekit = optJSONObject("livekit")?.toLivekitTicket(),
)

// ── 13 · Progress & 14 · Community League ───────────────────────────────────

data class ProgressDailyGoal(
    val id: String,
    val title: String,
    val current: Int,
    val target: Int,
    val unit: String = "",
) {
    val progress: Float get() = if (target <= 0) 0f else (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    val valueLabel: String get() = "$current / $target$unit"
}

data class SkillBreakdown(
    val hasData: Boolean = false,
    val pronunciation: Int = 0,
    val listening: Int = 0,
    val vocabulary: Int = 0,
    val fluency: Int = 0,
    val grammar: Int = 0,
    val wordStress: Int = 0,
    val focusArea: String? = null,
    val focusScore: Int? = null,
)

data class WeeklyBarDay(
    val dayLabel: String,
    val date: String,
    val minutes: Int,
    val xp: Int,
    val isToday: Boolean = false,
)

data class HeatmapDay(
    val date: String,
    val level: Int,
    val minutes: Int,
)

data class ProgressOverview(
    val language: String,
    val level: String,
    val cefrProgressPercent: Int,
    val streakDays: Int,
    val totalSpokenMinutes: Int,
    val wordsCount: Int,
    val hoursUntilReset: Int,
    val dailyGoals: List<ProgressDailyGoal>,
    val skills: SkillBreakdown,
    val weeklyXp: Int,
    val avgMinutesPerDay: Int,
    val weeklyBars: List<WeeklyBarDay>,
    val activeDaysLast12Weeks: Int,
    val heatmapMonths: List<String>,
    val heatmapDays: List<HeatmapDay>,
)

data class LeagueStanding(
    val rank: Int,
    val userId: String,
    val name: String,
    val initial: String,
    val imageUrl: String?,
    val minutesSpoken: Int,
    val xp: Int,
    val isYou: Boolean = false,
)

data class LeagueOverview(
    val language: String,
    val weekStartDate: String,
    val resetsAtMillis: Long?,
    val myRank: Int?,
    val myXp: Int,
    val myMinutesSpoken: Int,
    val totalParticipants: Int,
    val standings: List<LeagueStanding>,
)

internal fun JSONObject.toProgressOverview(): ProgressOverview {
    val skillsObj = optJSONObject("skills")
    return ProgressOverview(
        language = optString("language", "es"),
        level = optString("level", "B1"),
        cefrProgressPercent = optInt("cefrProgressPercent", 0),
        streakDays = optInt("streakDays", 0),
        totalSpokenMinutes = optInt("totalSpokenMinutes", 0),
        wordsCount = optInt("wordsCount", 0),
        hoursUntilReset = optInt("hoursUntilReset", 24),
        dailyGoals = optJSONArray("dailyGoals")?.objects()?.map {
            ProgressDailyGoal(
                id = it.optString("id"),
                title = it.optString("title"),
                current = it.optInt("current", 0),
                target = it.optInt("target", 1),
                unit = it.optString("unit"),
            )
        }.orEmpty(),
        skills = if (skillsObj != null) {
            SkillBreakdown(
                hasData = skillsObj.optBoolean("hasData", false),
                pronunciation = skillsObj.optInt("pronunciation", 0),
                listening = skillsObj.optInt("listening", 0),
                vocabulary = skillsObj.optInt("vocabulary", 0),
                fluency = skillsObj.optInt("fluency", 0),
                grammar = skillsObj.optInt("grammar", 0),
                wordStress = skillsObj.optInt("wordStress", 0),
                focusArea = skillsObj.optStringOrNull("focusArea"),
                focusScore = if (skillsObj.isNull("focusScore") || !skillsObj.has("focusScore")) null else skillsObj.optInt("focusScore"),
            )
        } else SkillBreakdown(),
        weeklyXp = optInt("weeklyXp", 0),
        avgMinutesPerDay = optInt("avgMinutesPerDay", 0),
        weeklyBars = optJSONArray("weeklyBars")?.objects()?.map {
            WeeklyBarDay(
                dayLabel = it.optString("dayLabel"),
                date = it.optString("date"),
                minutes = it.optInt("minutes", 0),
                xp = it.optInt("xp", 0),
                isToday = it.optBoolean("isToday", false),
            )
        }.orEmpty(),
        activeDaysLast12Weeks = optInt("activeDaysLast12Weeks", 0),
        heatmapMonths = optJSONArray("heatmapMonths")?.let { arr -> List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() } }.orEmpty(),
        heatmapDays = optJSONArray("heatmapDays")?.objects()?.map {
            HeatmapDay(
                date = it.optString("date"),
                level = it.optInt("level", 0),
                minutes = it.optInt("minutes", 0),
            )
        }.orEmpty(),
    )
}

internal fun JSONObject.toLeagueOverview() = LeagueOverview(
    language = optString("language", "es"),
    weekStartDate = optString("weekStartDate"),
    resetsAtMillis = parseInstant(optStringOrNull("resetsAt")),
    myRank = if (isNull("myRank") || !has("myRank")) null else optInt("myRank").takeIf { it > 0 },
    myXp = optInt("myXp", 0),
    myMinutesSpoken = optInt("myMinutesSpoken", 0),
    totalParticipants = optInt("totalParticipants", 0),
    standings = optJSONArray("standings")?.objects()?.map {
        LeagueStanding(
            rank = it.optInt("rank", 0),
            userId = it.optString("userId"),
            name = it.optString("name"),
            initial = it.optString("initial", "L"),
            imageUrl = it.optStringOrNull("imageUrl"),
            minutesSpoken = it.optInt("minutesSpoken", 0),
            xp = it.optInt("xp", 0),
            isYou = it.optBoolean("isYou", false),
        )
    }.orEmpty(),
)
