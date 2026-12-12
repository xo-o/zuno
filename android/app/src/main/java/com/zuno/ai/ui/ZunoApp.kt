package com.zuno.ai.ui

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.text.format.DateFormat
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zuno.ai.BuildConfig
import com.zuno.ai.R
import com.zuno.ai.auth.AuthState
import com.zuno.ai.auth.AuthViewModel
import com.zuno.ai.avatar.catalog.LocalActiveTutor
import com.zuno.ai.avatar.catalog.TutorAvatarCatalog
import com.zuno.ai.avatar.model.TutorAvatarProfile
import com.zuno.ai.data.AppLanguage
import com.zuno.ai.data.AppLanguagePrefs
import com.zuno.ai.data.AppLanguageResolver
import com.zuno.ai.data.AppUpdateInfo
import com.zuno.ai.data.Attachment
import com.zuno.ai.data.AttachmentFiles
import com.zuno.ai.data.AttachmentKind
import com.zuno.ai.data.MessagesFilter
import com.zuno.ai.data.Conversation
import com.zuno.ai.data.ConversationKind
import com.zuno.ai.data.LearningLanguage
import com.zuno.ai.data.LearningLanguages
import com.zuno.ai.data.Message
import com.zuno.ai.data.RecentKind
import com.zuno.ai.data.Schedule
import com.zuno.ai.data.CourseDetail
import com.zuno.ai.data.buildSystemNotificationItems
import com.zuno.ai.data.rememberCartesiaAudioPlayer
import com.zuno.ai.model.AgentState
import com.zuno.ai.model.Speaker
import com.zuno.ai.push.CallNotification
import com.zuno.ai.push.DeepLink
import com.zuno.ai.push.OngoingCallAction
import com.zuno.ai.push.Push
import com.zuno.ai.reminders.Reminder
import com.zuno.ai.reminders.Reminders
import com.zuno.ai.ui.components.ContinueSessionUi
import com.zuno.ai.ui.components.HomeNavTab
import com.zuno.ai.ui.components.ReminderOption
import com.zuno.ai.ui.components.ZunoAttachSheet
import com.zuno.ai.ui.components.ZunoButton
import com.zuno.ai.ui.components.SharedVoiceOrbController
import com.zuno.ai.ui.components.SharedVoiceOrbLayer
import com.zuno.ai.ui.components.ZunoButtonSize
import com.zuno.ai.ui.components.ZunoButtonVariant
import com.zuno.ai.ui.components.ZunoDialog
import com.zuno.ai.ui.components.ZunoImageViewer
import com.zuno.ai.ui.components.ZunoInputDialog
import com.zuno.ai.ui.components.ZunoMenuAction
import com.zuno.ai.ui.components.ZunoPasteLinkSheet
import com.zuno.ai.ui.components.ZunoReminderSheet
import com.zuno.ai.ui.components.ZunoReportSheet
import com.zuno.ai.ui.components.ZunoShareSheet
import com.zuno.ai.ui.components.ZunoSpinner
import com.zuno.ai.ui.components.ZunoToastHost
import com.zuno.ai.ui.components.rememberToastController
import com.zuno.ai.ui.screens.AppUpdateSheet
import com.zuno.ai.ui.screens.AuthMode
import com.zuno.ai.ui.screens.AuthScreen
import com.zuno.ai.ui.screens.MessagesScreen
import com.zuno.ai.ui.screens.CommunityRoleplayPreviewScreen
import com.zuno.ai.ui.screens.CommunityScreen
import com.zuno.ai.ui.screens.CommunityCoursePreviewScreen
import com.zuno.ai.ui.screens.ExploreRoleplaysScreen
import com.zuno.ai.ui.screens.ExploreCoursesScreen
import com.zuno.ai.ui.screens.HomeCopy
import com.zuno.ai.ui.screens.HomeScreen
import com.zuno.ai.ui.screens.PeerCallScreen
import com.zuno.ai.ui.screens.PostCallSavePhrasesSheet
import com.zuno.ai.ui.screens.ProgressScreen
import com.zuno.ai.ui.screens.RequiredUpdateDialog
import com.zuno.ai.ui.screens.RoleplaySettingsScreen
import com.zuno.ai.ui.screens.SprintReviewResult
import com.zuno.ai.ui.screens.VoiceCallMode
import com.zuno.ai.ui.screens.VoiceCallStatus
import com.zuno.ai.ui.screens.VoiceModeScreen
import com.zuno.ai.ui.screens.NewRoleplayScreen
import com.zuno.ai.ui.screens.NewScheduleScreen
import com.zuno.ai.ui.screens.NewCourseScreen
import com.zuno.ai.ui.screens.OnboardingFlowScreen
import com.zuno.ai.ui.screens.OnboardingScreen
import com.zuno.ai.ui.screens.RoleplaysScreen
import com.zuno.ai.ui.screens.ScheduleActionsSheet
import com.zuno.ai.ui.screens.ScheduleFormat
import com.zuno.ai.ui.screens.ScheduledScreen
import com.zuno.ai.ui.screens.SplashScreen
import com.zuno.ai.ui.screens.CourseScreen
import com.zuno.ai.ui.screens.CourseSettingsScreen
import com.zuno.ai.ui.screens.CoursesScreen
import com.zuno.ai.ui.screens.displayName
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoCanvasBackground
import com.zuno.ai.viewmodel.HOME_DRAFT_KEY
import com.zuno.ai.viewmodel.MAX_TOPIC_MATERIAL
import com.zuno.ai.viewmodel.OnboardingViewModel
import com.zuno.ai.viewmodel.ProfileSyncState
import com.zuno.ai.viewmodel.ROLEPLAY_DRAFT_KEY
import com.zuno.ai.viewmodel.TOPIC_DRAFT_KEY
import com.zuno.ai.viewmodel.ToastEvent
import com.zuno.ai.viewmodel.ToastIcon
import com.zuno.ai.viewmodel.VoiceSessionViewModel
import com.zuno.ai.viewmodel.ZunoViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar
import java.util.Date
import java.util.Locale

sealed interface ZunoRoute {
    data object Splash : ZunoRoute
    data object Onboarding : ZunoRoute
    /** Post-auth guided onboarding (`5a`–`5f`: Target language, Voice/Chat Q&A, Path generation). */
    data object OnboardingSetup : ZunoRoute
    data class Auth(val mode: AuthMode) : ZunoRoute
    data object Home : ZunoRoute
    data object Notifications : ZunoRoute
    data class Messages(val initialFilter: MessagesFilter = MessagesFilter.All) : ZunoRoute
    data class PeerChat(val peerConversationId: String, val partnerId: String) : ZunoRoute
    data class PeerCall(val callId: String, val peerConversationId: String, val partnerId: String) : ZunoRoute
    data object Scheduled : ZunoRoute
    /** New schedule, or editing [editId], or pre-filling a target Topic/Roleplay. */
    data class NewSchedule(
        val editId: String? = null,
        val prefillTargetId: String? = null,
        val prefillIsRoleplay: Boolean = false,
    ) : ZunoRoute
    data object Courses : ZunoRoute
    data class ExploreCourses(val initialQuery: String = "") : ZunoRoute
    data class CommunityCoursePreview(val idOrToken: String) : ZunoRoute
    data object NewCourse : ZunoRoute
    data class CourseSettings(val id: String) : ZunoRoute
    data class Course(val id: String) : ZunoRoute
    data object Roleplays : ZunoRoute
    data class ExploreRoleplays(val initialQuery: String = "") : ZunoRoute
    data class CommunityRoleplayPreview(val idOrToken: String) : ZunoRoute
    data object NewRoleplay : ZunoRoute
    data class RoleplaySettings(val id: String) : ZunoRoute
    data class Chat(val conversationId: String) : ZunoRoute
    /** Live voice call for a conversation (voice mode). */
    data class Voice(
        val conversationId: String,
        val initialCaptionsOn: Boolean = false,
        val isAudioOnly: Boolean = false,
        val tutorId: String? = null,
    ) : ZunoRoute
    /** 03a–03f interactive 5-stage voice lesson. */
    data class VoiceLesson(
        val courseId: String,
        val lessonId: String,
        val conversationId: String,
        val position: Int,
        val totalLessons: Int,
    ) : ZunoRoute
    /** 04 · Lesson complete — Evaluation. */
    data class LessonEvaluation(val courseId: String, val lessonId: String) : ZunoRoute
    data object Settings : ZunoRoute
    data object SettingsPreferences : ZunoRoute
    data object SettingsExplanations : ZunoRoute
    data object SettingsTutor : ZunoRoute
    data object SettingsAppLanguage : ZunoRoute
    data object SettingsLearning : ZunoRoute
    data object SettingsLearningLanguage : ZunoRoute
    data object SettingsAccount : ZunoRoute
    data object SettingsPrivacy : ZunoRoute
    data object SettingsNotifications : ZunoRoute
    data object SettingsAbout : ZunoRoute
    data object SettingsWhatsNew : ZunoRoute
    data object Paywall : ZunoRoute
    data object WelcomeToPro : ZunoRoute
    data object Vocabulary : ZunoRoute
    data class VocabularySprint(val dueOnly: Boolean = true, val phraseIds: List<String> = emptyList()) : ZunoRoute
    data object VocabularySprintEval : ZunoRoute
    data object Progress : ZunoRoute
    data object Community : ZunoRoute
    data object LiveRooms : ZunoRoute
    data class CreateLiveRoom(val isPrivate: Boolean = false) : ZunoRoute
    data class LiveRoomLobby(val roomId: String) : ZunoRoute
    data class SystemRoomDetail(val roomId: String) : ZunoRoute
    data class ActiveLiveRoom(val roomId: String) : ZunoRoute

    /** Routes inside the signed-in shell. */
    val isSignedInShell: Boolean get() = this !is Splash && this !is Onboarding && this !is OnboardingSetup && this !is Auth
}

internal fun ZunoRoute.encode(): String = when (this) {
    ZunoRoute.Splash -> "splash"
    ZunoRoute.Onboarding -> "onboarding"
    ZunoRoute.OnboardingSetup -> "onboarding-setup"
    is ZunoRoute.Auth -> "auth:${mode.name}"
    ZunoRoute.Home -> "home"
    ZunoRoute.Notifications -> "notifications"
    is ZunoRoute.Messages -> "chats:${initialFilter.name}"
    is ZunoRoute.PeerChat -> "peer-chat:$peerConversationId:$partnerId"
    is ZunoRoute.PeerCall -> "peer-call:$callId:$peerConversationId:$partnerId"
    ZunoRoute.Scheduled -> "scheduled"
    is ZunoRoute.NewSchedule -> "new-schedule:${editId.orEmpty()}:${prefillTargetId.orEmpty()}:$prefillIsRoleplay"
    ZunoRoute.Courses -> "courses"
    is ZunoRoute.ExploreCourses -> "explore-courses:$initialQuery"
    is ZunoRoute.CommunityCoursePreview -> "course-preview:$idOrToken"
    ZunoRoute.NewCourse -> "new-course"
    is ZunoRoute.CourseSettings -> "course-settings:$id"
    is ZunoRoute.Course -> "course:$id"
    ZunoRoute.Roleplays -> "roleplays"
    is ZunoRoute.ExploreRoleplays -> "explore-roleplays:$initialQuery"
    is ZunoRoute.CommunityRoleplayPreview -> "roleplay-preview:$idOrToken"
    ZunoRoute.NewRoleplay -> "new-roleplay"
    is ZunoRoute.RoleplaySettings -> "roleplay-settings:$id"
    is ZunoRoute.Chat -> "chat:$conversationId"
    is ZunoRoute.Voice -> "voice:$conversationId:$initialCaptionsOn:$isAudioOnly:${tutorId.orEmpty()}"
    is ZunoRoute.VoiceLesson -> "voice-lesson:$courseId:$lessonId:$conversationId:$position:$totalLessons"
    is ZunoRoute.LessonEvaluation -> "lesson-eval:$courseId:$lessonId"
    ZunoRoute.Settings -> "settings"
    ZunoRoute.SettingsPreferences -> "settings:preferences"
    ZunoRoute.SettingsExplanations -> "settings:explanations"
    ZunoRoute.SettingsTutor -> "settings:tutor"
    ZunoRoute.SettingsAppLanguage -> "settings:app-language"
    ZunoRoute.SettingsLearning -> "settings:learning"
    ZunoRoute.SettingsLearningLanguage -> "settings:learning-language"
    ZunoRoute.SettingsAccount -> "settings:account"
    ZunoRoute.SettingsPrivacy -> "settings:privacy"
    ZunoRoute.SettingsNotifications -> "settings:notifications"
    ZunoRoute.SettingsAbout -> "settings:about"
    ZunoRoute.SettingsWhatsNew -> "settings:whats-new"
    ZunoRoute.Paywall -> "paywall"
    ZunoRoute.WelcomeToPro -> "welcome-to-pro"
    ZunoRoute.Vocabulary -> "vocabulary"
    is ZunoRoute.VocabularySprint -> "vocab-sprint:$dueOnly:${phraseIds.joinToString(",")}"
    ZunoRoute.VocabularySprintEval -> "vocab-sprint-eval"
    ZunoRoute.Progress -> "progress"
    ZunoRoute.Community -> "community"
    ZunoRoute.LiveRooms -> "live-rooms"
    is ZunoRoute.CreateLiveRoom -> "create-live-room:$isPrivate"
    is ZunoRoute.LiveRoomLobby -> "live-room-lobby:$roomId"
    is ZunoRoute.SystemRoomDetail -> "system-room-detail:$roomId"
    is ZunoRoute.ActiveLiveRoom -> "active-live-room:$roomId"
}

internal fun decodeRoute(value: String): ZunoRoute = when {
    value == "onboarding" -> ZunoRoute.Onboarding
    value == "onboarding-setup" -> ZunoRoute.OnboardingSetup
    value.startsWith("auth:") -> ZunoRoute.Auth(AuthMode.valueOf(value.removePrefix("auth:")))
    value == "home" -> ZunoRoute.Home
    value == "notifications" -> ZunoRoute.Notifications
    value == "messages" -> ZunoRoute.Messages()
    value.startsWith("messages:") -> ZunoRoute.Messages(
        when (val raw = value.removePrefix("messages:")) {
            "All" -> MessagesFilter.All
            "AiFriends" -> MessagesFilter.AiFriends
            "People" -> MessagesFilter.People
            else -> runCatching { MessagesFilter.valueOf(raw) }.getOrDefault(MessagesFilter.All)
        },
    )
    value.startsWith("peer-chat:") -> {
        val parts = value.removePrefix("peer-chat:").split(':')
        if (parts.size >= 2) ZunoRoute.PeerChat(parts[0], parts[1]) else ZunoRoute.Messages()
    }
    value.startsWith("peer-call:") -> {
        val parts = value.removePrefix("peer-call:").split(':')
        if (parts.size >= 3) ZunoRoute.PeerCall(parts[0], parts[1], parts[2]) else ZunoRoute.Messages()
    }
    value == "scheduled" -> ZunoRoute.Scheduled
    value.startsWith("new-schedule:") -> {
        val parts = value.removePrefix("new-schedule:").split(':')
        ZunoRoute.NewSchedule(
            editId = parts.getOrNull(0)?.ifBlank { null },
            prefillTargetId = parts.getOrNull(1)?.ifBlank { null },
            prefillIsRoleplay = parts.getOrNull(2)?.toBooleanStrictOrNull() ?: false,
        )
    }
    value == "courses" -> ZunoRoute.Courses
    value.startsWith("explore-courses:") -> ZunoRoute.ExploreCourses(value.removePrefix("explore-courses:"))
    value.startsWith("course-preview:") -> ZunoRoute.CommunityCoursePreview(value.removePrefix("course-preview:"))
    value == "new-course" -> ZunoRoute.NewCourse
    value.startsWith("course-settings:") -> ZunoRoute.CourseSettings(value.removePrefix("course-settings:"))
    value.startsWith("course:") -> ZunoRoute.Course(value.removePrefix("course:"))
    value == "roleplays" -> ZunoRoute.Roleplays
    value.startsWith("explore-roleplays:") -> ZunoRoute.ExploreRoleplays(value.removePrefix("explore-roleplays:"))
    value.startsWith("roleplay-preview:") -> ZunoRoute.CommunityRoleplayPreview(value.removePrefix("roleplay-preview:"))
    value == "new-roleplay" -> ZunoRoute.NewRoleplay
    value.startsWith("roleplay-settings:") -> ZunoRoute.RoleplaySettings(value.removePrefix("roleplay-settings:"))
    value.startsWith("chat:") -> ZunoRoute.Chat(value.removePrefix("chat:"))
    value.startsWith("voice-lesson:") -> {
        val parts = value.removePrefix("voice-lesson:").split(':')
        if (parts.size >= 5) {
            ZunoRoute.VoiceLesson(
                courseId = parts[0],
                lessonId = parts[1],
                conversationId = parts[2],
                position = parts[3].toIntOrNull() ?: 1,
                totalLessons = parts[4].toIntOrNull() ?: 5,
            )
        } else {
            ZunoRoute.Courses
        }
    }
    value.startsWith("lesson-eval:") -> {
        val parts = value.removePrefix("lesson-eval:").split(':')
        if (parts.size >= 2) ZunoRoute.LessonEvaluation(parts[0], parts[1]) else ZunoRoute.Courses
    }
    value.startsWith("voice:") -> {
        val parts = value.removePrefix("voice:").split(':')
        ZunoRoute.Voice(
            conversationId = parts[0],
            initialCaptionsOn = parts.getOrNull(1)?.toBooleanStrictOrNull() ?: false,
            isAudioOnly = parts.getOrNull(2)?.toBooleanStrictOrNull() ?: false,
            tutorId = parts.getOrNull(3)?.takeIf { it.isNotBlank() },
        )
    }
    value == "settings" -> ZunoRoute.Settings
    value == "settings:preferences" -> ZunoRoute.SettingsPreferences
    value == "settings:explanations" -> ZunoRoute.SettingsExplanations
    value == "settings:tutor" -> ZunoRoute.SettingsTutor
    value == "settings:app-language" -> ZunoRoute.SettingsAppLanguage
    value == "settings:learning" -> ZunoRoute.SettingsLearning
    value == "settings:learning-language" -> ZunoRoute.SettingsLearningLanguage
    value == "settings:account" -> ZunoRoute.SettingsAccount
    value == "settings:privacy" -> ZunoRoute.SettingsPrivacy
    value == "settings:notifications" -> ZunoRoute.SettingsNotifications
    value == "settings:about" -> ZunoRoute.SettingsAbout
    value == "settings:whats-new" -> ZunoRoute.SettingsWhatsNew
    value == "paywall" -> ZunoRoute.Paywall
    value == "welcome-to-pro" -> ZunoRoute.WelcomeToPro
    value == "vocabulary" -> ZunoRoute.Vocabulary
    value.startsWith("vocab-sprint:") -> {
        val parts = value.removePrefix("vocab-sprint:").split(':')
        ZunoRoute.VocabularySprint(
            dueOnly = parts.getOrNull(0)?.toBooleanStrictOrNull() ?: true,
            phraseIds = parts.getOrNull(1)?.split(',')?.filter { it.isNotBlank() }.orEmpty(),
        )
    }
    value == "vocab-sprint-eval" -> ZunoRoute.VocabularySprintEval
    value == "progress" -> ZunoRoute.Progress
    value == "community" -> ZunoRoute.Community
    value == "live-rooms" -> ZunoRoute.LiveRooms
    value.startsWith("create-live-room:") -> ZunoRoute.CreateLiveRoom(value.removePrefix("create-live-room:").toBooleanStrictOrNull() ?: false)
    value.startsWith("live-room-lobby:") -> ZunoRoute.LiveRoomLobby(value.removePrefix("live-room-lobby:"))
    value.startsWith("system-room-detail:") -> ZunoRoute.SystemRoomDetail(value.removePrefix("system-room-detail:"))
    value.startsWith("active-live-room:") -> ZunoRoute.ActiveLiveRoom(value.removePrefix("active-live-room:"))
    else -> ZunoRoute.Splash
}

private val BackStackSaver = listSaver<SnapshotStateList<ZunoRoute>, String>(
    save = { stack -> stack.map { it.encode() } },
    restore = { saved -> mutableStateListOf<ZunoRoute>().apply { addAll(saved.map(::decodeRoute)) } },
)

private const val PREFS = "zuno_prefs"
private const val KEY_MIC_ASKED = "mic_permission_asked"
private const val KEY_MESSAGES_NOTIF_ASKED = "messages_notif_permission_asked"
private const val KEY_CALL_NOTIF_ASKED = "call_notif_permission_asked"

private const val TERMS_URL = "https://heyzuno.app/terms"
private const val PRIVACY_URL = "https://heyzuno.app/privacy"
private const val SUPPORT_EMAIL = "support@heyzuno.app"

/** Why the app is signing out, so the Sign in screen can say so. */
private enum class SignOutReason { User, Expired, Deleted }

/**
 * Pure route-gate resolution for signed-in users.
 *
 * Guarantees [ZunoRoute.Home] is never emitted while [profileSync] is still loading, idle,
 * or failed, or when `profile.onboardingCompleted == false`.
 */
internal fun resolveAuthGateRoute(
    currentRoute: ZunoRoute?,
    splashDone: Boolean,
    authState: AuthState,
    profileSync: ProfileSyncState,
): ZunoRoute? {
    if (authState !is AuthState.SignedIn) return null
    if (currentRoute == ZunoRoute.Splash && !splashDone) return null
    val readyProfile = (profileSync as? ProfileSyncState.Ready)?.profile ?: return null
    return if (!readyProfile.onboardingCompleted) {
        if (currentRoute != ZunoRoute.OnboardingSetup) ZunoRoute.OnboardingSetup else null
    } else if (currentRoute == ZunoRoute.Splash || currentRoute == ZunoRoute.Onboarding || currentRoute is ZunoRoute.Auth) {
        ZunoRoute.Home
    } else {
        null
    }
}

/**
 * Root of the Zuno UI: navigation between screens, the side drawer, and the bridges to the
 * app API ([ZunoViewModel]) and the LiveKit voice session ([VoiceSessionViewModel]).
 */
@Composable
fun ZunoApp(
    viewModel: VoiceSessionViewModel,
    authViewModel: AuthViewModel,
    zunoViewModel: ZunoViewModel,
    runWithVoicePermissions: (() -> Unit) -> Unit,
    /** Where a notification tap should go; set back to null once handled. */
    deepLink: MutableStateFlow<DeepLink?>,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backStack = rememberSaveable(saver = BackStackSaver) { mutableStateListOf<ZunoRoute>(ZunoRoute.Splash) }
    val route = backStack.last()

    val authState by authViewModel.authState.collectAsStateWithLifecycle()
    val authForm by authViewModel.form.collectAsStateWithLifecycle()

    val profile by zunoViewModel.profile.collectAsStateWithLifecycle()
    val profileSync by zunoViewModel.profileSyncState.collectAsStateWithLifecycle()
    val onboardingViewModel: OnboardingViewModel = viewModel()
    var splashDone by rememberSaveable { mutableStateOf(false) }
    val recent by zunoViewModel.recent.collectAsStateWithLifecycle()
    val courses by zunoViewModel.courses.collectAsStateWithLifecycle()
    val topicDetails by zunoViewModel.topicDetails.collectAsStateWithLifecycle()
    val lessonEvaluations by zunoViewModel.lessonEvaluations.collectAsStateWithLifecycle()
    val savedVocabPhrases by zunoViewModel.savedVocabPhrases.collectAsStateWithLifecycle()
    val roleplays by zunoViewModel.roleplays.collectAsStateWithLifecycle()
    val roleplayDetails by zunoViewModel.roleplayDetails.collectAsStateWithLifecycle()
    val discoverCourses by zunoViewModel.discoverCourses.collectAsStateWithLifecycle()
    val previewTopics by zunoViewModel.previewTopics.collectAsStateWithLifecycle()
    val discoverRoleplays by zunoViewModel.discoverRoleplays.collectAsStateWithLifecycle()
    val previewRoleplays by zunoViewModel.previewRoleplays.collectAsStateWithLifecycle()
    val courseBuilder by zunoViewModel.courseBuilder.collectAsStateWithLifecycle()
    val roleplayBuilder by zunoViewModel.roleplayBuilder.collectAsStateWithLifecycle()
    val chats by zunoViewModel.chats.collectAsStateWithLifecycle()
    val messagesOverview by zunoViewModel.messagesOverview.collectAsStateWithLifecycle()
    val peerChats by zunoViewModel.peerChats.collectAsStateWithLifecycle()
    val coachPrompts by zunoViewModel.coachPrompts.collectAsStateWithLifecycle()
    val vocabLibrary by zunoViewModel.vocabLibrary.collectAsStateWithLifecycle()
    val liveRooms by zunoViewModel.liveRooms.collectAsStateWithLifecycle()
    val activeLiveRoom by zunoViewModel.activeLiveRoom.collectAsStateWithLifecycle()
    val progressOverview by zunoViewModel.progressOverview.collectAsStateWithLifecycle()
    val leagueOverview by zunoViewModel.leagueOverview.collectAsStateWithLifecycle()
    val privacySettings by zunoViewModel.privacySettings.collectAsStateWithLifecycle()
    var lastSprintResults by remember { mutableStateOf<List<SprintReviewResult>>(emptyList()) }
    var postCallCapture by remember { mutableStateOf<Pair<String, List<Triple<String, String, String>>>?>(null) }
    val busy by zunoViewModel.busy.collectAsStateWithLifecycle()
    val typingHint by zunoViewModel.typingHint.collectAsStateWithLifecycle()
    val typingHintAnnotations by zunoViewModel.typingHintAnnotations.collectAsStateWithLifecycle()
    val drafts by zunoViewModel.drafts.collectAsStateWithLifecycle()
    val materialAnalysis by zunoViewModel.materialAnalysis.collectAsStateWithLifecycle()
    val languages by zunoViewModel.languages.collectAsStateWithLifecycle()
    val notificationPrefs by zunoViewModel.notificationPrefs.collectAsStateWithLifecycle()
    val schedules by zunoViewModel.schedules.collectAsStateWithLifecycle()
    val scheduleTargets by zunoViewModel.scheduleTargets.collectAsStateWithLifecycle()
    val appUpdateInfo by zunoViewModel.appUpdateInfo.collectAsStateWithLifecycle()
    val readNotificationIds by zunoViewModel.readNotificationIds.collectAsStateWithLifecycle()
    val pushNotifications by zunoViewModel.pushNotifications.collectAsStateWithLifecycle()
    val updateSheetDismissedVersion by zunoViewModel.updateSheetDismissedVersion.collectAsStateWithLifecycle()
    val pendingLink by deepLink.collectAsStateWithLifecycle()

    val language: LearningLanguage = profile?.language ?: LearningLanguages.Spanish
    val tts = rememberCartesiaAudioPlayer(zunoViewModel::fetchTtsPreview)
    val ttsSpeaking by tts.isSpeaking.collectAsStateWithLifecycle()
    val preferences = profile?.preferences
    val activeTutor = remember(preferences?.tutorId, preferences?.tutorVoice) {
        TutorAvatarCatalog.resolve(
            tutorId = preferences?.tutorId,
            voicePreset = preferences?.tutorVoice,
        )
    }
    DisposableEffect(tts, viewModel) {
        tts.setAvatarSpeechSink(viewModel.avatarSpeechSink)
        onDispose { tts.setAvatarSpeechSink(null) }
    }

    val languagePrefs = remember(context) { AppLanguagePrefs(context) }
    val initialResolvedLanguage = remember(languagePrefs) {
        val deviceLang = AppLanguage.fromDeviceLocale(context) ?: AppLanguage.English
        AppLanguageResolver.resolveInitial(
            appCompatTag = AppCompatDelegate.getApplicationLocales().toLanguageTags(),
            storedMode = languagePrefs.mode,
            storedCode = languagePrefs.savedLanguageCode,
            deviceLanguage = deviceLang,
        )
    }

    var matchDeviceLanguage by rememberSaveable {
        mutableStateOf(initialResolvedLanguage.matchDevice)
    }

    var appLanguage by rememberSaveable {
        mutableStateOf(initialResolvedLanguage.language)
    }

    LaunchedEffect(initialResolvedLanguage) {
        if (initialResolvedLanguage.shouldPersistExplicit) {
            languagePrefs.saveExplicit(initialResolvedLanguage.language)
        }
        if (initialResolvedLanguage.shouldSyncAppCompat) {
            val desiredTag = initialResolvedLanguage.language.bcp47
            if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != desiredTag) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(desiredTag))
            }
        }
    }

    LaunchedEffect(profile?.appLanguage) {
        val serverLang = profile?.appLanguage ?: return@LaunchedEffect
        val deviceLang = AppLanguage.fromDeviceLocale(context) ?: AppLanguage.English
        val resolved = AppLanguageResolver.resolveOnProfileLoaded(
            currentLanguage = appLanguage,
            currentMatchDevice = matchDeviceLanguage,
            storedMode = languagePrefs.mode,
            serverLanguage = serverLang,
            deviceLanguage = deviceLang,
        )
        if (resolved.language != appLanguage || resolved.matchDevice != matchDeviceLanguage) {
            appLanguage = resolved.language
            matchDeviceLanguage = resolved.matchDevice
        }
        if (resolved.shouldPersistExplicit) {
            languagePrefs.saveExplicit(resolved.language)
            val appCtx = context.applicationContext
            Push.ensureChannels(appCtx)
            CallNotification.ensureChannel(appCtx)
            Reminders.ensureChannel(appCtx)
        }
        if (resolved.shouldSyncAppCompat) {
            val desiredTag = resolved.language.bcp47
            if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != desiredTag) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(desiredTag))
            }
        }
    }

    val localizedContext = remember(context, appLanguage) {
        val locale = Locale.forLanguageTag(appLanguage.bcp47)
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        context.createConfigurationContext(config)
    }

    val systemNotifications = remember(
        profile,
        messagesOverview.items,
        liveRooms.items,
        schedules.items,
        appUpdateInfo,
        pushNotifications,
        readNotificationIds,
        localizedContext,
    ) {
        buildSystemNotificationItems(
            profile = profile,
            messagesOverview = messagesOverview.items,
            liveRooms = liveRooms.items,
            schedules = schedules.items.orEmpty(),
            appUpdateInfo = appUpdateInfo,
            pushNotifications = pushNotifications,
            readIds = readNotificationIds,
            context = localizedContext,
        )
    }
    val unreadNotificationsCount = systemNotifications.count { it.unread }

    val appLayoutDirection = remember(localizedContext) {
        if (localizedContext.resources.configuration.layoutDirection == android.view.View.LAYOUT_DIRECTION_RTL) {
            LayoutDirection.Rtl
        } else {
            LayoutDirection.Ltr
        }
    }

    /** A string in the app language, for callbacks outside composition (toasts, intents). */
    fun str(@StringRes id: Int, vararg args: Any): String = localizedContext.getString(id, *args)

    fun selectAppLanguage(newLanguage: AppLanguage) {
        languagePrefs.saveExplicit(newLanguage)
        matchDeviceLanguage = false
        appLanguage = newLanguage
        val appCtx = context.applicationContext
        Push.ensureChannels(appCtx)
        CallNotification.ensureChannel(appCtx)
        Reminders.ensureChannel(appCtx)
        zunoViewModel.updateProfile(appLanguage = newLanguage)
        if (authState is AuthState.SignedIn) {
            scope.launch { Push.register(appCtx, newLanguage.code) }
        }
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(newLanguage.bcp47))
    }

    fun toggleMatchDeviceLanguage(enabled: Boolean) {
        matchDeviceLanguage = enabled
        val appCtx = context.applicationContext
        if (enabled) {
            languagePrefs.saveMatchDevice()
            val deviceLang = AppLanguage.fromDeviceLocale(context) ?: AppLanguage.English
            appLanguage = deviceLang
            Push.ensureChannels(appCtx)
            CallNotification.ensureChannel(appCtx)
            Reminders.ensureChannel(appCtx)
            zunoViewModel.updateProfile(appLanguage = deviceLang)
            if (authState is AuthState.SignedIn) {
                scope.launch { Push.register(appCtx, deviceLang.code) }
            }
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
        } else {
            languagePrefs.saveExplicit(appLanguage)
            Push.ensureChannels(appCtx)
            CallNotification.ensureChannel(appCtx)
            Reminders.ensureChannel(appCtx)
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(appLanguage.bcp47))
        }
    }

    fun navigate(to: ZunoRoute, clearStack: Boolean = false) {
        if (clearStack) backStack.clear()
        if (backStack.lastOrNull() != to) backStack.add(to)
    }

    fun replace(to: ZunoRoute) {
        backStack.removeAt(backStack.lastIndex)
        backStack.add(to)
    }

    /** Top-level sections sit directly above Home, so Back returns there. */
    fun openSection(section: ZunoRoute) {
        backStack.clear()
        backStack.add(ZunoRoute.Home)
        backStack.add(section)
    }

    fun pop() {
        if (backStack.size > 1) {
            val popped = backStack.removeAt(backStack.lastIndex)
            if (popped is ZunoRoute.Chat) zunoViewModel.discardDraftChat(popped.conversationId)
        } else if ((profileSync as? ProfileSyncState.Ready)?.profile?.onboardingCompleted == true) {
            navigate(ZunoRoute.Home, clearStack = true)
        }
    }

    var homeInitialExplore by rememberSaveable { mutableStateOf(false) }
    fun openHome(explore: Boolean = false) {
        homeInitialExplore = explore
        navigate(ZunoRoute.Home, clearStack = true)
    }

    // ── Toasts (one app-level host, so they survive navigation) ─────────────
    val toasts = rememberToastController()
    fun toast(message: String, icon: ToastIcon = ToastIcon.Alert) = toasts.show(ToastEvent(message, icon))
    fun comingSoon(feature: String) = toast(str(R.string.common_coming_soon, feature), ToastIcon.Alert)

    LaunchedEffect(Unit) { zunoViewModel.messages.collect { toast(it) } }

    // Foreground real-time WebSocket presence (instant online/offline + live People updates)
    // with automatic HTTP heartbeat fallback while the socket is disconnected.
    val lifecycleOwner = LocalLifecycleOwner.current
    val signedInReady = profile != null
    LaunchedEffect(signedInReady, lifecycleOwner) {
        if (!signedInReady) {
            zunoViewModel.disconnectPresence()
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            zunoViewModel.connectPresence()
            try {
                while (true) {
                    if (!zunoViewModel.isPresenceConnected.value) {
                        zunoViewModel.heartbeatPresence("online")
                    }
                    kotlinx.coroutines.delay(45_000)
                }
            } finally {
                zunoViewModel.disconnectPresence()
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (profile != null) {
            zunoViewModel.connectPresence()
            zunoViewModel.refreshProfileStats()
            zunoViewModel.loadMessagesOverview(silent = true)
            zunoViewModel.loadLiveRooms(silent = true)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        if (profile != null) {
            zunoViewModel.disconnectPresence()
            zunoViewModel.heartbeatPresence("away")
        }
    }
    LaunchedEffect(signedInReady) {
        if (!signedInReady) return@LaunchedEffect
        Push.peerEvents.collect {
            zunoViewModel.loadMessagesOverview(silent = true)
        }
    }

    var signOutReason by remember { mutableStateOf<SignOutReason?>(null) }
    LaunchedEffect(Unit) {
        zunoViewModel.sessionExpired.collect {
            if (authViewModel.authState.value is AuthState.SignedIn) {
                signOutReason = SignOutReason.Expired
                authViewModel.signOut()
            }
        }
    }
    LaunchedEffect(Unit) {
        zunoViewModel.levelAssessed.collect { level -> toasts.show(ToastEvent(str(R.string.level_check_done, level), ToastIcon.Check)) }
    }

    // ── Live voice & video session (chat, peer calls & 03g lessons) ─────────
    val agentState by viewModel.agentState.collectAsStateWithLifecycle()
    val voiceMessages by viewModel.messages.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
    val isQuietMode by viewModel.isQuietMode.collectAsStateWithLifecycle()
    val isCameraOn by viewModel.isCameraEnabled.collectAsStateWithLifecycle()
    val isSpeakerOn by viewModel.isSpeakerOn.collectAsStateWithLifecycle()
    val localVideoTrack by viewModel.localVideoTrack.collectAsStateWithLifecycle()
    val remoteVideoTrack by viewModel.remoteVideoTrack.collectAsStateWithLifecycle()
    val partnerJoined by viewModel.partnerJoined.collectAsStateWithLifecycle()
    val activeSpeaker by viewModel.activeSpeaker.collectAsStateWithLifecycle()
    val voiceError by viewModel.errorMessage.collectAsStateWithLifecycle()
    val lessonStage by viewModel.lessonStage.collectAsStateWithLifecycle()
    val lessonTurns by viewModel.lessonTurns.collectAsStateWithLifecycle()
    val pronunciationEval by viewModel.pronunciationEval.collectAsStateWithLifecycle()
    val rescuePayload by viewModel.rescuePayload.collectAsStateWithLifecycle()
    var voiceConversationId by rememberSaveable { mutableStateOf<String?>(null) }
    var activePeerCallId by rememberSaveable { mutableStateOf<String?>(null) }
    var activeLiveRoomId by rememberSaveable { mutableStateOf<String?>(null) }
    var voiceMessageStart by rememberSaveable { mutableIntStateOf(0) }
    /** The call was started from the Home orb in a brand-new conversation. */
    var voiceFromHome by rememberSaveable { mutableStateOf<String?>(null) }
    /** A Home call that ended before anyone spoke; its empty conversation is deleted. */
    var discardedVoice by remember { mutableStateOf<String?>(null) }
    var callStartedAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var callUsedVideo by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isCameraOn) {
        if (isCameraOn) callUsedVideo = true
    }

    LaunchedEffect(voiceError) {
        val message = voiceError
        if ((voiceConversationId != null || activePeerCallId != null) && !message.isNullOrBlank()) {
            toast(message)
            voiceConversationId = null
            activePeerCallId = null
        }
    }

    fun cameraGranted() =
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun resolveVoiceTutor(conversationId: String?, routeTutorId: String? = null): TutorAvatarProfile {
        val id = routeTutorId?.takeIf { it.isNotBlank() }
            ?: conversationId?.let { chats[it]?.conversation?.tutorId }
        return id?.let { TutorAvatarCatalog.resolve(it) } ?: activeTutor
    }

    /**
     * Starts a live LiveKit voice/video call with the tutor for [conversationId] and opens voice mode.
     * The tutor gets the conversation so far, so a call from a chat picks up where it left off.
     */
    fun startVoice(
        conversationId: String,
        speakLastReply: Boolean = false,
        enableCamera: Boolean = false,
        initialCaptionsOn: Boolean = false,
        isAudioOnly: Boolean = false,
        tutorId: String? = null,
    ) {
        runWithVoicePermissions {
            tts.stop()
            if (voiceConversationId != null) {
                viewModel.disconnect()
                voiceConversationId = null
            }
            voiceMessageStart = viewModel.messages.value.size
            voiceConversationId = conversationId
            callStartedAt = null
            callUsedVideo = enableCamera
            val resolvedTutorId = tutorId ?: chats[conversationId]?.conversation?.tutorId
            val threadLanguage = chats[conversationId]?.conversation?.language ?: language.code
            zunoViewModel.loadCoachPrompts(
                mode = if (!resolvedTutorId.isNullOrBlank() && !isAudioOnly) "ai_friend" else "freetalk",
                targetLanguage = threadLanguage,
                contextLabel = chats[conversationId]?.conversation?.title,
                tutorId = resolvedTutorId,
            )
            navigate(
                ZunoRoute.Voice(
                    conversationId = conversationId,
                    initialCaptionsOn = initialCaptionsOn,
                    isAudioOnly = isAudioOnly,
                    tutorId = resolvedTutorId,
                ),
            )
            if (viewModel.agentState.value == AgentState.DISCONNECTED) {
                zunoViewModel.withTranscriptSaved(conversationId) {
                    if (voiceConversationId == conversationId && viewModel.agentState.value == AgentState.DISCONNECTED) {
                        viewModel.connect(
                            sessionToken = authViewModel.sessionToken,
                            onSessionExpired = authViewModel::signOut,
                            conversationId = conversationId,
                            language = threadLanguage,
                            speakLastReply = speakLastReply,
                            enableCamera = enableCamera,
                        )
                    }
                }
            }
        }
    }

    fun endVoice(commit: Boolean = true) {
        val conversationId = voiceConversationId ?: return
        val started = callStartedAt
        val durationSec = if (started != null) ((System.currentTimeMillis() - started) / 1000L).toInt().coerceAtLeast(1) else 0
        val wasVideo = callUsedVideo || isCameraOn
        val spokenTurns = viewModel.messages.value.drop(voiceMessageStart)
            .filter { it.isFinal && it.text.isNotBlank() }
        if (commit) {
            val spoken = spokenTurns.map { (it.speaker == Speaker.USER) to it.text }
            val hasMessages = !chats[conversationId]?.messages.isNullOrEmpty()
            val emptyHomeCall = spoken.isEmpty() && voiceFromHome == conversationId && !hasMessages
            if (emptyHomeCall) {
                discardedVoice = conversationId
                zunoViewModel.deleteConversation(conversationId) {}
            } else if (spoken.isEmpty() && !hasMessages) {
                discardedVoice = conversationId
            } else {
                zunoViewModel.commitVoiceSession(
                    conversationId = conversationId,
                    turns = spoken,
                    durationSec = durationSec,
                    isVideo = wasVideo,
                )
                if (spoken.isNotEmpty() && durationSec >= 10) {
                    val durLabel = "%02d:%02d".format(durationSec / 60, durationSec % 60)
                    val callTutorName = resolveVoiceTutor(conversationId).displayName
                    zunoViewModel.extractCallVocab(
                        turns = spoken,
                        tutorName = callTutorName,
                    ) { candidates ->
                        if (candidates.isNotEmpty()) {
                            postCallCapture = durLabel to candidates
                        }
                    }
                }
            }
        }
        viewModel.disconnect()
        voiceConversationId = null
        voiceFromHome = null
        callStartedAt = null
        callUsedVideo = false
        CallNotification.cancel(context)
    }

    LaunchedEffect(Unit) {
        CallNotification.actions.collect { action ->
            when (action) {
                OngoingCallAction.ToggleMute -> viewModel.toggleMute()
                OngoingCallAction.ToggleSpeaker -> viewModel.toggleSpeaker()
                OngoingCallAction.End -> {
                    when {
                        voiceConversationId != null -> endVoice()
                        activeLiveRoomId != null -> {
                            val rid = activeLiveRoomId
                            viewModel.disconnect()
                            activeLiveRoomId = null
                            callStartedAt = null
                            if (rid != null) zunoViewModel.leaveLiveRoom(rid)
                            if (route is ZunoRoute.ActiveLiveRoom) pop()
                        }
                        activePeerCallId != null -> {
                            viewModel.disconnect()
                            activePeerCallId = null
                            callStartedAt = null
                            if (route is ZunoRoute.PeerCall) pop()
                        }
                    }
                }
            }
        }
    }

    /** Voice mode closes into the conversation's transcript (or Home, for a discarded empty call). */
    fun leaveVoice(conversationId: String) {
        val below = backStack.getOrNull(backStack.lastIndex - 1)
        when {
            discardedVoice == conversationId -> {
                discardedVoice = null
                pop()
            }
            below == ZunoRoute.Chat(conversationId) -> pop()
            else -> replace(ZunoRoute.Chat(conversationId))
        }
    }

    // A call that drops after connecting (network, agent left) ends the voice session.
    var callWasLive by remember { mutableStateOf(false) }
    LaunchedEffect(agentState) {
        when (agentState) {
            AgentState.CONNECTING -> Unit
            AgentState.DISCONNECTED -> {
                if (callWasLive && voiceConversationId != null) {
                    val inLesson = backStack.lastOrNull() is ZunoRoute.VoiceLesson
                    if (inLesson && viewModel.hasConnectionLost.value) {
                        // Keep VoiceLesson open so user can tap Reconnect without losing state
                    } else {
                        toast(str(R.string.voice_call_ended), ToastIcon.Check)
                        endVoice(commit = !inLesson)
                    }
                }
                callWasLive = false
            }
            else -> {
                callWasLive = true
                if (voiceConversationId != null && callStartedAt == null) callStartedAt = System.currentTimeMillis()
            }
        }
    }

    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    // ── Notifications permission (Android 13+), asked at the first relevant action ──
    var afterNotificationPermission by remember { mutableStateOf<(() -> Unit)?>(null) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        afterNotificationPermission?.invoke()
        afterNotificationPermission = null
    }

    fun withNotificationPermission(action: () -> Unit) {
        if (!Reminders.canNotify(context) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            afterNotificationPermission = action
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    // `16 · Ongoing Call & System`: sync persistent call notification (prompting once if needed)
    LaunchedEffect(voiceConversationId, activePeerCallId, activeLiveRoomId, isMuted, isSpeakerOn, agentState, appLanguage) {
        val hasCall = voiceConversationId != null || activePeerCallId != null || activeLiveRoomId != null
        if (!hasCall) {
            CallNotification.cancel(context)
            return@LaunchedEffect
        }
        val statusLabel = when {
            isMuted -> localizedContext.getString(R.string.ongoing_call_status_muted)
            agentState == AgentState.SPEAKING -> localizedContext.getString(R.string.ongoing_call_status_speaking)
            agentState == AgentState.THINKING -> localizedContext.getString(R.string.ongoing_call_status_thinking)
            agentState == AgentState.CONNECTING -> localizedContext.getString(R.string.ongoing_call_status_connecting)
            agentState == AgentState.LISTENING -> localizedContext.getString(R.string.ongoing_call_status_listening)
            else -> null
        }
        val voiceConv = voiceConversationId?.let { chats[it]?.conversation }
        val isHomeFreeTalkCall = voiceConversationId != null && (
            voiceFromHome == voiceConversationId ||
                (route as? ZunoRoute.Voice)?.isAudioOnly == true ||
                (voiceConv?.kind == ConversationKind.FreeTalk && voiceConv.tutorId.isNullOrBlank())
            )
        val voiceTutor = resolveVoiceTutor(voiceConversationId, (route as? ZunoRoute.Voice)?.tutorId)
        val activePeerPartner = (route as? ZunoRoute.PeerCall)?.let { peerChats[it.peerConversationId]?.partner }
        val baseTitle = when {
            activeLiveRoomId != null -> activeLiveRoom?.title ?: localizedContext.getString(R.string.app_banner_live_room)
            activePeerCallId != null -> activePeerPartner?.name ?: localizedContext.getString(R.string.app_banner_peer_call)
            isHomeFreeTalkCall -> localizedContext.getString(R.string.app_banner_zuno_free_talk)
            else -> localizedContext.getString(R.string.app_banner_zuno_tutor, voiceTutor.displayName)
        }
        val baseSubtitle = when {
            isMuted -> localizedContext.getString(R.string.ongoing_call_muted_sub)
            activeLiveRoomId != null -> localizedContext.getString(
                R.string.app_banner_live_room_sub,
                language.displayName(localizedContext, appLanguage),
                profile?.level ?: "B1",
            )
            activePeerCallId != null -> localizedContext.getString(
                R.string.app_banner_voice_practice_sub,
                language.displayName(localizedContext, appLanguage),
            )
            else -> "${language.displayName(localizedContext, appLanguage)} ${profile?.level ?: "B1"}"
        }
        fun postCallNotification() {
            CallNotification.show(
                context = localizedContext,
                title = baseTitle,
                subtitle = baseSubtitle,
                statusLabel = statusLabel,
                isMuted = isMuted,
                isSpeakerOn = isSpeakerOn,
                startedAtMillis = callStartedAt,
            )
        }
        if (!Reminders.canNotify(context) && !prefs.getBoolean(KEY_CALL_NOTIF_ASKED, false)) {
            prefs.edit { putBoolean(KEY_CALL_NOTIF_ASKED, true) }
            withNotificationPermission { postCallNotification() }
        } else {
            postCallNotification()
        }
    }

    // ── Active peer-chat tracking & foreground push refresh ─────────────────
    LaunchedEffect(route) {
        val activePeerId = when (route) {
            is ZunoRoute.PeerChat -> route.peerConversationId
            is ZunoRoute.PeerCall -> route.peerConversationId
            else -> null
        }
        Push.setActivePeerConversation(activePeerId)
        if (activePeerId != null) {
            Push.clearPeerNotifications(context, activePeerId)
        }
    }

    LaunchedEffect(authState) {
        if (authState !is AuthState.SignedIn) return@LaunchedEffect
        Push.peerEvents.collect { event ->
            zunoViewModel.loadMessagesOverview(silent = true)
            val current = backStack.lastOrNull()
            if (current is ZunoRoute.PeerChat && current.peerConversationId == event.peerConversationId) {
                zunoViewModel.loadPeerChat(event.peerConversationId, silent = true)
            }
        }
    }

    // ── Auth transitions & Onboarding gate ──────────────────────────────────
    LaunchedEffect(authState) {
        val current = backStack.last()
        when (authState) {
            is AuthState.SignedIn -> {
                zunoViewModel.refreshAccount()
                scope.launch { Push.register(context.applicationContext, appLanguage.code) }
            }
            AuthState.SignedOut -> {
                if (voiceConversationId != null) endVoice(commit = false)
                viewModel.disconnect()
                zunoViewModel.clear()
                onboardingViewModel.reset()
                Reminders.clearAll(context)
                if (current.isSignedInShell || current == ZunoRoute.OnboardingSetup) {
                    navigate(ZunoRoute.Auth(AuthMode.SignIn), clearStack = true)
                    when (signOutReason) {
                        SignOutReason.User -> toasts.show(ToastEvent(str(R.string.signed_out_toast), ToastIcon.SignOut, atTop = true))
                        SignOutReason.Expired -> toasts.show(ToastEvent(str(R.string.session_expired_toast), ToastIcon.SignOut, atTop = true))
                        SignOutReason.Deleted -> toasts.show(ToastEvent(str(R.string.account_deleted_toast), ToastIcon.Trash, atTop = true))
                        null -> Unit
                    }
                }
                signOutReason = null
            }
        }
    }

    LaunchedEffect(authState, profileSync, splashDone, route) {
        val destination = resolveAuthGateRoute(
            currentRoute = route,
            splashDone = splashDone,
            authState = authState,
            profileSync = profileSync,
        ) ?: return@LaunchedEffect
        when (destination) {
            ZunoRoute.OnboardingSetup -> {
                val readyProfile = (profileSync as ProfileSyncState.Ready).profile
                val deviceSupported = AppLanguage.fromDeviceLocale(context) != null
                val initialAppLang = if (!matchDeviceLanguage) appLanguage
                    else AppLanguage.fromDeviceLocale(context) ?: readyProfile.appLanguage
                val skipUserLanguage = deviceSupported || !matchDeviceLanguage
                onboardingViewModel.reset(
                    initialLanguageCode = readyProfile.targetLanguage,
                    initialAppLanguage = initialAppLang,
                    initialAccentId = readyProfile.accent,
                    skipUserLanguage = skipUserLanguage,
                )
                navigate(ZunoRoute.OnboardingSetup, clearStack = true)
                authViewModel.onAuthFlowCompleted()
            }
            ZunoRoute.Home -> {
                navigate(ZunoRoute.Home, clearStack = true)
                authViewModel.onAuthFlowCompleted()
            }
            else -> navigate(destination, clearStack = true)
        }
    }

    // A magic link can fail while the user isn't on the auth screen (e.g. an expired link opened from email).
    LaunchedEffect(authForm.error) {
        val error = authForm.error
        if (error != null && backStack.last() !is ZunoRoute.Auth) {
            toast(error)
            authViewModel.clearError()
        }
    }

    BackHandler(enabled = backStack.size > 1) {
        if (route is ZunoRoute.Chat) {
            if (voiceConversationId == route.conversationId) endVoice()
            zunoViewModel.discardDraftChat(route.conversationId)
        }
        backStack.removeAt(backStack.lastIndex)
    }

    // ── Camera permission for LiveKit video calls ───────────────────────────
    var afterCameraGranted by remember { mutableStateOf<(() -> Unit)?>(null) }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = afterCameraGranted
        afterCameraGranted = null
        if (granted) action?.invoke() else toast(str(R.string.app_banner_camera_permission_needed))
    }
    fun withCameraPermission(action: () -> Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            action()
        } else {
            afterCameraGranted = action
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // ── Microphone: in-app "Allow microphone access?" dialog before the system prompt ──
    fun micGranted() = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    var showMicDialog by rememberSaveable { mutableStateOf(false) }
    /** What to do once the mic is allowed (start the call that asked for it). */
    var afterMicGranted by remember { mutableStateOf<(() -> Unit)?>(null) }
    var afterMicDeclined by remember { mutableStateOf<(() -> Unit)?>(null) }
    var micSentToSettings by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (micSentToSettings) {
            micSentToSettings = false
            val action = afterMicGranted
            val declined = afterMicDeclined
            afterMicGranted = null
            afterMicDeclined = null
            if (micGranted()) action?.invoke() else declined?.invoke()
        }
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        prefs.edit { putBoolean(KEY_MIC_ASKED, true) }
        val action = afterMicGranted
        val declined = afterMicDeclined
        afterMicGranted = null
        afterMicDeclined = null
        if (granted) action?.invoke() else declined?.invoke()
    }

    fun requestMicrophone() {
        val activity = context.findActivity()
        val canAsk = !prefs.getBoolean(KEY_MIC_ASKED, false) ||
            (activity != null && ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.RECORD_AUDIO))
        if (canAsk) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            // Denied for good: only Settings can turn the mic back on.
            micSentToSettings = true
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun withMicrophoneOrFallback(onDeclined: (() -> Unit)?, action: () -> Unit) {
        if (micGranted()) {
            action()
        } else {
            afterMicGranted = action
            afterMicDeclined = onDeclined
            showMicDialog = true
        }
    }

    /** Runs [action] now if the mic is allowed, otherwise after the user allows it from the dialog. */
    fun withMicrophone(action: () -> Unit) {
        withMicrophoneOrFallback(onDeclined = null, action = action)
    }

    /**
     * Starts or resumes a Speaking & Writing Topic session (`POST /api/lessons/:id/session`).
     * If microphone permission is declined, seamlessly launches in Quiet Mode (text replies, Sofía speaks aloud).
     */
    fun startLessonVoice(
        courseId: String,
        lessonId: String,
        replaceCurrent: Boolean = false,
        quietMode: Boolean = false,
        resume: Boolean = true,
        startFresh: Boolean = false,
        onMicDeclined: (() -> Unit)? = null,
    ) {
        fun launchSession(effectiveQuiet: Boolean) {
            tts.stop()
            if (voiceConversationId != null) {
                viewModel.disconnect()
                voiceConversationId = null
            }
            zunoViewModel.startLessonVoiceSession(
                lessonId = lessonId,
                quietMode = effectiveQuiet,
                resume = resume,
                startFresh = startFresh,
            ) { ticket ->
                voiceMessageStart = viewModel.messages.value.size
                voiceConversationId = ticket.conversationId
                callStartedAt = System.currentTimeMillis() - (ticket.checkpoint?.elapsedSec ?: 0) * 1000L
                val dest = ZunoRoute.VoiceLesson(
                    courseId = courseId,
                    lessonId = ticket.lessonId,
                    conversationId = ticket.conversationId,
                    position = ticket.position,
                    totalLessons = ticket.totalLessons,
                )
                if (replaceCurrent) replace(dest) else navigate(dest)
                viewModel.connectLesson(ticket, startMuted = effectiveQuiet || ticket.quietMode)
            }
        }

        if (quietMode) {
            launchSession(effectiveQuiet = true)
            return
        }

        withMicrophoneOrFallback(
            onDeclined = {
                if (onMicDeclined != null) {
                    onMicDeclined()
                } else {
                    launchSession(effectiveQuiet = true)
                }
            },
        ) {
            runWithVoicePermissions {
                launchSession(effectiveQuiet = false)
            }
        }
    }

    fun openChat(conversationId: String) = navigate(ZunoRoute.Chat(conversationId))

    /**
     * Starts a live dynamic Roleplay voice session (`POST /api/roleplays/:id/session`) directly in
     * avatar voice mode with 3 practice goals + rescue actions, falling back to text chat if mic is declined.
     */
    fun startRoleplayVoice(
        roleplayId: String,
        restart: Boolean = false,
        replaceCurrent: Boolean = false,
    ) {
        withMicrophoneOrFallback(
            onDeclined = {
                zunoViewModel.openRoleplay(roleplayId, restart = restart) { conv ->
                    if (replaceCurrent) replace(ZunoRoute.Chat(conv.id)) else openChat(conv.id)
                }
            },
        ) {
            runWithVoicePermissions {
                tts.stop()
                if (voiceConversationId != null) {
                    viewModel.disconnect()
                    voiceConversationId = null
                }
                zunoViewModel.startRoleplayVoiceSession(roleplayId, restart = restart) { ticket ->
                    voiceMessageStart = viewModel.messages.value.size
                    voiceConversationId = ticket.conversationId
                    callStartedAt = null
                    callUsedVideo = false
                    val dest = ZunoRoute.Voice(ticket.conversationId, initialCaptionsOn = true)
                    if (replaceCurrent) replace(dest) else navigate(dest)
                    viewModel.connectRoleplay(ticket)
                }
            }
        }
    }

    fun startFreeTalk(text: String?) {
        if (voiceConversationId != null) endVoice()
        val hasHomeDrafts = drafts[HOME_DRAFT_KEY].orEmpty().isNotEmpty()
        val id = zunoViewModel.openDraftChat(tutorId = null)
        openChat(id)
        if (!text.isNullOrBlank() || hasHomeDrafts) {
            zunoViewModel.send(id, text.orEmpty())
        }
    }

    /**
     * Opens a new AI Friend text chat instantaneously (0 ms lazy draft, zero network/LLM wait).
     * AI Friends never send an unsolicited first message; persistence happens atomically on the
     * learner's first message, voice note, or call.
     */
    fun startAiFriendChat(tutorId: String, topicStarter: String? = null) {
        if (voiceConversationId != null) endVoice()
        val id = zunoViewModel.openDraftChat(tutorId = tutorId)
        openChat(id)
        if (!topicStarter.isNullOrBlank()) {
            val prompt = str(R.string.aifriend_topic_starter_prompt, topicStarter.trim())
            zunoViewModel.send(id, prompt)
        }
    }

    /** Starts a live voice or video call with a specific Chats AI Friend. */
    fun startAiFriendCall(tutorId: String, enableCamera: Boolean = false) {
        val launchCall: (Boolean) -> Unit = { cameraOn ->
            withMicrophone {
                if (voiceConversationId != null) endVoice()
                zunoViewModel.startFreeTalk(viaVoice = true, tutorId = tutorId) { conversation ->
                    startVoice(
                        conversation.id,
                        enableCamera = cameraOn,
                        initialCaptionsOn = false,
                        isAudioOnly = false,
                        tutorId = tutorId,
                    )
                }
            }
        }
        if (enableCamera) {
            withCameraPermission { launchCall(true) }
        } else {
            launchCall(false)
        }
    }

    /** Home orb / drawer New chat: a new Free Talk that opens straight into a live call; the tutor greets first. */
    fun startHomeCall(enableCamera: Boolean = false) {
        if (voiceConversationId != null) endVoice()
        zunoViewModel.startFreeTalk(viaVoice = true) { conversation ->
            voiceFromHome = conversation.id
            startVoice(
                conversation.id,
                enableCamera = enableCamera,
                initialCaptionsOn = false,
                isAudioOnly = !enableCamera,
            )
        }
    }

    /** Hold-to-talk on Home monochrome orb: opens a Free Talk voice call (no captions by default) and replies aloud to [spoken]. */
    fun startHomeCallWithSpoken(spoken: String) {
        withMicrophoneOrFallback(onDeclined = { startFreeTalk(spoken) }) {
            if (voiceConversationId != null) endVoice()
            var pendingConversationId: String? = null
            zunoViewModel.startFreeTalk(
                firstMessage = spoken,
                viaVoice = true,
                onReplied = { ok ->
                    val targetId = pendingConversationId ?: return@startFreeTalk
                    if (backStack.lastOrNull() == ZunoRoute.Home) {
                        voiceFromHome = targetId
                        startVoice(
                            conversationId = targetId,
                            speakLastReply = ok,
                            enableCamera = false,
                            initialCaptionsOn = false,
                            isAudioOnly = true,
                        )
                    }
                },
            ) { conversation ->
                pendingConversationId = conversation.id
            }
        }
    }

    /** Starts a new Free Talk directly in voice/video mode, falling back to text chat if mic is declined. */
    fun startFreeTalkVoiceOrChat() {
        withMicrophoneOrFallback(onDeclined = { startFreeTalk(null) }) {
            startHomeCall()
        }
    }

    fun shouldRestoreVideo(messages: List<Message>): Boolean =
        messages.lastOrNull { it.kind == "call_summary" }?.callIsVideo == true && cameraGranted()

    /** Resumes an existing conversation directly in voice/video mode (restoring video if the last call used it). */
    fun resumeConversationVoice(conversationId: String) {
        withMicrophoneOrFallback(onDeclined = { openChat(conversationId) }) {
            if (voiceConversationId != null) endVoice()
            fun launchFor(conv: Conversation, messages: List<Message>) {
                val isHomeFreeTalk = conv.kind == ConversationKind.FreeTalk &&
                    conv.tutorId.isNullOrBlank() &&
                    !conv.levelCheck
                if (isHomeFreeTalk) voiceFromHome = conversationId
                val captionsDefault = conv.kind == ConversationKind.Lesson || conv.kind == ConversationKind.Roleplay
                startVoice(
                    conversationId,
                    enableCamera = !isHomeFreeTalk && shouldRestoreVideo(messages),
                    initialCaptionsOn = captionsDefault,
                    isAudioOnly = isHomeFreeTalk,
                    tutorId = if (isHomeFreeTalk) null else conv.tutorId,
                )
            }
            val cached = chats[conversationId]
            if (cached != null) {
                launchFor(cached.conversation, cached.messages)
            } else {
                zunoViewModel.openConversationThread(conversationId) { thread ->
                    launchFor(thread.conversation, thread.messages)
                }
            }
        }
    }

    /** Resumes a topic from the sidebar directly into its next unfinished lesson in voice/video mode. */
    fun resumeCourseVoice(courseId: String) {
        fun launchNextOrDetail(detail: CourseDetail) {
            val next = detail.nextLesson
            if (next != null) {
                startLessonVoice(courseId, next.id)
            } else {
                navigate(ZunoRoute.Course(courseId))
            }
        }
        val cached = topicDetails[courseId]
        if (cached != null) {
            launchNextOrDetail(cached)
        } else {
            zunoViewModel.openCourseDetail(courseId, ::launchNextOrDetail)
        }
    }

    /** "Find my level": a short Free Talk where the tutor assesses the learner. */
    fun startLevelCheck() {
        if (voiceConversationId != null) endVoice()
        zunoViewModel.startLevelCheck(str(R.string.level_check_first_message)) { openChat(it.id) }
    }

    fun requestChatsNotificationsOnce() {
        if (!Reminders.canNotify(context) && !prefs.getBoolean(KEY_MESSAGES_NOTIF_ASKED, false)) {
            prefs.edit { putBoolean(KEY_MESSAGES_NOTIF_ASKED, true) }
            withNotificationPermission {}
        }
    }

    fun joinPeerCallRoom(peerConversationId: String, partnerId: String, callId: String) {
        withMicrophone {
            runWithVoicePermissions {
                tts.stop()
                zunoViewModel.joinPeerCall(callId) { joined ->
                    if (joined.call.status != "waiting" && joined.call.status != "active") {
                        zunoViewModel.loadPeerChat(peerConversationId, silent = true)
                        return@joinPeerCall
                    }
                    activePeerCallId = joined.call.id
                    voiceMessageStart = 0
                    callStartedAt = System.currentTimeMillis()
                    callUsedVideo = false
                    zunoViewModel.loadCoachPrompts(
                        mode = "peer",
                        targetLanguage = language.code,
                        partnerName = peerChats[peerConversationId]?.partner?.name,
                    )
                    viewModel.connectPeerCall(joined.livekit, enableCamera = false)
                    navigate(ZunoRoute.PeerCall(joined.call.id, peerConversationId, partnerId))
                }
            }
        }
    }

    // ── Deep links from notifications ───────────────────────────────────────
    LaunchedEffect(pendingLink, authState, profileSync, route) {
        val link = pendingLink ?: return@LaunchedEffect
        val readyProfile = (profileSync as? ProfileSyncState.Ready)?.profile ?: return@LaunchedEffect
        if (authState !is AuthState.SignedIn || !readyProfile.onboardingCompleted || route == ZunoRoute.Splash || route == ZunoRoute.OnboardingSetup) return@LaunchedEffect
        deepLink.value = null
        when (link) {
            is DeepLink.Chat -> {
                if (voiceConversationId != null && voiceConversationId != link.conversationId) endVoice()
                backStack.clear()
                backStack.add(ZunoRoute.Home)
                backStack.add(ZunoRoute.Chat(link.conversationId))
            }
            is DeepLink.Schedule -> {
                if (voiceConversationId != null) endVoice()
                zunoViewModel.startSchedule(link.scheduleId) { conversation ->
                    backStack.clear()
                    backStack.add(ZunoRoute.Home)
                    backStack.add(ZunoRoute.Scheduled)
                    if (conversation.kind == ConversationKind.Lesson && conversation.courseId != null && conversation.lessonId != null) {
                        backStack.add(ZunoRoute.Course(conversation.courseId))
                        startLessonVoice(conversation.courseId, conversation.lessonId)
                    } else {
                        backStack.add(ZunoRoute.Chat(conversation.id))
                    }
                }
            }
            is DeepLink.Course -> {
                backStack.clear()
                backStack.add(ZunoRoute.Home)
                backStack.add(ZunoRoute.Course(link.courseId))
            }
            is DeepLink.CoursePreview -> {
                backStack.clear()
                backStack.add(ZunoRoute.Home)
                backStack.add(ZunoRoute.Courses)
                backStack.add(ZunoRoute.CommunityCoursePreview(link.idOrToken))
            }
            is DeepLink.RoleplayPreview -> {
                backStack.clear()
                backStack.add(ZunoRoute.Home)
                backStack.add(ZunoRoute.Roleplays)
                backStack.add(ZunoRoute.CommunityRoleplayPreview(link.idOrToken))
            }
            is DeepLink.PeerChat -> {
                Push.clearPeerNotifications(context, link.peerConversationId)
                if (voiceConversationId != null) endVoice()
                backStack.clear()
                backStack.add(ZunoRoute.Home)
                backStack.add(ZunoRoute.Messages())
                backStack.add(ZunoRoute.PeerChat(link.peerConversationId, link.partnerId))
                zunoViewModel.loadPeerChat(link.peerConversationId, silent = true)
                if (link.joinCall && !link.callId.isNullOrBlank()) {
                    joinPeerCallRoom(link.peerConversationId, link.partnerId, link.callId)
                }
            }
        }
    }

    // ── Attachments: + sheet, pickers, links, viewer ────────────────────────
    /** Draft key (conversation id, Home or topic material) the + sheet adds files to. */
    var attachTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var pickerTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var linkTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var viewing by remember { mutableStateOf<Attachment?>(null) }

    fun roomFor(key: String) = (zunoViewModel.maxAttachments(key) - drafts[key].orEmpty().size).coerceAtLeast(0)

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(AttachmentFiles.MAX_PER_MESSAGE),
    ) { uris -> pickerTarget?.let { zunoViewModel.addAttachments(it, uris) } }
    val materialPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_TOPIC_MATERIAL),
    ) { uris -> pickerTarget?.let { zunoViewModel.addAttachments(it, uris) } }
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        pickerTarget?.let { zunoViewModel.addAttachments(it, uris) }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = cameraUri
        if (saved && uri != null) pickerTarget?.let { zunoViewModel.addAttachments(it, listOf(uri)) }
    }

    fun limitMessage(key: String) =
        if (key == TOPIC_DRAFT_KEY || key == ROLEPLAY_DRAFT_KEY) str(R.string.attach_limit_material, MAX_TOPIC_MATERIAL)
        else str(R.string.attach_limit_message, AttachmentFiles.MAX_PER_MESSAGE)

    fun openAttachmentSheet(key: String) {
        if (roomFor(key) == 0) toast(limitMessage(key)) else attachTarget = key
    }

    /** Runs a picker for [key] directly (the topic Upload Area has its own source buttons). */
    fun launchPicker(key: String, action: (String) -> Unit) {
        if (roomFor(key) == 0) {
            toast(limitMessage(key))
            return
        }
        pickerTarget = key
        try {
            action(key)
        } catch (_: android.content.ActivityNotFoundException) {
            toast(str(R.string.error_no_app))
        }
    }

    fun pick(action: (String) -> Unit) {
        val key = attachTarget ?: return
        attachTarget = null
        launchPicker(key, action)
    }

    fun launchCamera(key: String) = launchPicker(key) {
        val uri = AttachmentFiles.newCameraUri(context)
        cameraUri = uri
        camera.launch(uri)
    }

    fun launchPhotos(key: String) = launchPicker(key) {
        val request = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        if (key == TOPIC_DRAFT_KEY || key == ROLEPLAY_DRAFT_KEY) materialPhotoPicker.launch(request) else photoPicker.launch(request)
    }

    fun launchFiles(key: String) = launchPicker(key) { documentPicker.launch(AttachmentFiles.documentMimeTypes) }

    fun openUrl(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: android.content.ActivityNotFoundException) {
            toast(str(R.string.error_no_app_link))
        }
    }

    fun openPlayStoreForUpdate(storeUrl: String = AppUpdateInfo.PLAY_STORE_HTTPS_URL) {
        val activity = context as? android.app.Activity
        val isRequired = appUpdateInfo?.required == true
        if (activity != null && appUpdateInfo?.hasUpdate == true && zunoViewModel.launchInAppUpdate(activity, isRequired)) {
            return
        }
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppUpdateInfo.PLAY_STORE_MARKET_URL)))
        } catch (_: android.content.ActivityNotFoundException) {
            openUrl(storeUrl)
        }
    }

    fun openAttachment(attachment: Attachment) {
        when (attachment.kind) {
            AttachmentKind.Image -> viewing = attachment
            AttachmentKind.Link -> attachment.url?.let(::openUrl)
            AttachmentKind.Document -> scope.launch {
                val url = zunoViewModel.attachmentUrl(attachment.id) ?: return@launch
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: android.content.ActivityNotFoundException) {
                    toast(str(R.string.error_no_app_file))
                }
            }
        }
    }

    // ── "Remind me to continue" ─────────────────────────────────────────────
    var reminderTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var customReminder by remember { mutableStateOf<ReminderOption?>(null) }

    fun confirmReminder(reminder: Reminder, summary: String) {
        scope.launch {
            // Server first (push, survives reinstall and other devices); the on-device alarm is the
            // offline fallback when push isn't available.
            val serverId = if (Push.isAvailable) zunoViewModel.createReminder(reminder.conversationId, reminder.atMillis) else null
            if (serverId == null) Reminders.schedule(context, reminder) else Reminders.cancel(context, reminder.conversationId)
            if (!Reminders.canNotify(context)) toast(str(R.string.reminder_enable_notifications))
            toasts.show(
                ToastEvent(
                    message = str(R.string.reminder_set_toast, summary),
                    icon = ToastIcon.Check,
                    actionLabel = str(R.string.common_undo),
                    onAction = {
                        if (serverId != null) zunoViewModel.cancelReminder(serverId)
                        Reminders.cancel(context, reminder.conversationId)
                    },
                ),
            )
        }
    }

    fun setReminder(conversationId: String, option: ReminderOption) {
        val chat = chats[conversationId]
        val reminder = Reminder(
            conversationId = conversationId,
            title = chat?.conversation?.title?.ifBlank { null } ?: str(R.string.reminder_your_chat),
            lastLine = chat?.messages?.lastOrNull { !it.isUser }?.text.orEmpty(),
            atMillis = option.atMillis,
        )
        withNotificationPermission { confirmReminder(reminder, option.summary) }
    }

    fun pickReminderTime() {
        val now = Calendar.getInstance()
        TimePickerDialog(
            context,
            { _, hour, minute -> customReminder = customReminderOption(localizedContext, hour, minute) },
            now.get(Calendar.HOUR_OF_DAY),
            now.get(Calendar.MINUTE),
            DateFormat.is24HourFormat(context),
        ).show()
    }

    // ── Chat actions: rename, pin, share, report, delete ────────────────────
    var renameTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var shareTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var shareBusy by remember { mutableStateOf(false) }
    var reportTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var deleteTarget by rememberSaveable { mutableStateOf<String?>(null) }

    fun deleteChat(conversationId: String) {
        if (voiceConversationId == conversationId) endVoice(commit = false)
        zunoViewModel.deleteConversation(conversationId) {
            Reminders.cancel(context, conversationId)
            navigate(ZunoRoute.Home, clearStack = true)
            toasts.show(ToastEvent(str(R.string.chat_deleted_toast), ToastIcon.Trash))
        }
    }

    fun shareLink(url: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
        try {
            context.startActivity(Intent.createChooser(send, str(R.string.share_title)))
        } catch (_: android.content.ActivityNotFoundException) {
            toast(str(R.string.error_no_app))
        }
    }

    fun copyLink(url: String) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(ClipData.newPlainText(str(R.string.share_title), url))
        toasts.show(ToastEvent(str(R.string.share_link_copied), ToastIcon.Link))
    }

    // ── New topic & New roleplay builders ───────────────────────────────────
    var topicShareTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var roleplayShareTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var topicReportTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var roleplayReportTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var topicDeleteTarget by rememberSaveable { mutableStateOf<String?>(null) }
    var roleplayDeleteTarget by rememberSaveable { mutableStateOf<String?>(null) }

    fun openNewCourse(initialQuery: String = "") {
        zunoViewModel.resetCourseBuilder(initialQuery)
        navigate(ZunoRoute.NewCourse)
    }

    fun leaveNewCourse() {
        zunoViewModel.discardCourseDraft()
        pop()
    }

    fun openNewRoleplay(initialQuery: String = "") {
        zunoViewModel.resetRoleplayBuilder(initialQuery)
        navigate(ZunoRoute.NewRoleplay)
    }

    fun leaveNewRoleplay() {
        zunoViewModel.discardRoleplayDraft()
        pop()
    }

    fun handleSectionNavTab(tab: HomeNavTab) {
        when (tab) {
            HomeNavTab.Home -> openHome(explore = false)
            HomeNavTab.Learn -> if (route != ZunoRoute.Courses) openSection(ZunoRoute.Courses)
            HomeNavTab.Zuno -> withMicrophone(::startHomeCall)
            HomeNavTab.Messages -> openSection(ZunoRoute.Messages())
            HomeNavTab.More -> openHome(explore = true)
        }
    }

    @Composable
    fun courseMenu(summary: com.zuno.ai.data.CourseSummary, closeDetailOnDelete: Boolean = false): List<ZunoMenuAction> = buildList {
        add(
            ZunoMenuAction(stringResource(R.string.courses_menu_start_next), icon = R.drawable.zuno_ic_t_play_circle) {
                val detail = topicDetails[summary.id]
                if (detail != null) {
                    val target = detail.nextLesson ?: detail.lessons.firstOrNull()
                    if (target != null) startLessonVoice(summary.id, target.id)
                } else {
                    navigate(ZunoRoute.Course(summary.id))
                }
            },
        )
        add(
            ZunoMenuAction(stringResource(R.string.courses_menu_schedule), icon = R.drawable.zuno_ic_t_calendar) {
                navigate(ZunoRoute.NewSchedule(prefillTargetId = summary.id, prefillIsRoleplay = false))
            },
        )
        add(
            ZunoMenuAction(
                stringResource(if (summary.pinned) R.string.chat_menu_unpin else R.string.chat_menu_pin),
                icon = if (summary.pinned) R.drawable.zuno_ic_t_pin_off else R.drawable.zuno_ic_t_pin,
            ) {
                zunoViewModel.setCoursePinned(summary.id, !summary.pinned) { pinned ->
                    toasts.show(
                        ToastEvent(str(if (pinned) R.string.chat_pinned_toast else R.string.chat_unpinned_toast), ToastIcon.Pin),
                    )
                }
            },
        )
        // Share is strictly gated by visibility ("public") or saved community/system items.
        if (summary.isPublic || !summary.isUserOwned) {
            add(
                ZunoMenuAction(stringResource(R.string.chat_menu_share), icon = R.drawable.zuno_ic_t_share) {
                    if (summary.isUserOwned) {
                        topicShareTarget = summary.id
                    } else {
                        summary.effectiveShareUrl?.let(::shareLink)
                    }
                },
            )
        }
        if (summary.isUserOwned) {
            add(
                ZunoMenuAction(stringResource(R.string.courses_menu_settings), icon = R.drawable.zuno_ic_t_settings) {
                    navigate(ZunoRoute.CourseSettings(summary.id))
                },
            )
        } else {
            add(
                ZunoMenuAction(stringResource(R.string.chat_menu_report), icon = R.drawable.zuno_ic_t_flag) {
                    topicReportTarget = summary.sourceCourseId ?: summary.id
                },
            )
        }
        add(
            ZunoMenuAction(
                stringResource(if (summary.isUserOwned) R.string.common_delete else R.string.courses_menu_remove),
                icon = R.drawable.zuno_ic_t_trash,
                destructive = true,
                dividerBefore = true,
            ) {
                if (closeDetailOnDelete) {
                    zunoViewModel.deleteCourse(summary.id)
                    pop()
                } else {
                    topicDeleteTarget = summary.id
                }
            },
        )
    }

    @Composable
    fun roleplayMenu(rp: com.zuno.ai.data.Roleplay): List<ZunoMenuAction> = buildList {
        add(
            ZunoMenuAction(stringResource(R.string.roleplays_menu_start_over), icon = R.drawable.zuno_ic_t_rotate_ccw) {
                startRoleplayVoice(rp.id, restart = true)
            },
        )
        add(
            ZunoMenuAction(stringResource(R.string.messages_action_chat), icon = R.drawable.zuno_ic_t_message_circle) {
                zunoViewModel.openRoleplay(rp.id) { openChat(it.id) }
            },
        )
        add(
            ZunoMenuAction(stringResource(R.string.courses_menu_schedule), icon = R.drawable.zuno_ic_t_clock) {
                navigate(ZunoRoute.NewSchedule(prefillTargetId = rp.id, prefillIsRoleplay = true))
            },
        )
        add(
            ZunoMenuAction(
                stringResource(if (rp.pinned) R.string.chat_menu_unpin else R.string.chat_menu_pin),
                icon = if (rp.pinned) R.drawable.zuno_ic_t_pin_off else R.drawable.zuno_ic_t_pin,
            ) {
                zunoViewModel.setRoleplayPinned(rp.id, !rp.pinned) { pinned ->
                    toasts.show(
                        ToastEvent(str(if (pinned) R.string.chat_pinned_toast else R.string.chat_unpinned_toast), ToastIcon.Pin),
                    )
                }
            },
        )
        if (rp.isPublic || !rp.isUserOwned) {
            add(
                ZunoMenuAction(stringResource(R.string.chat_menu_share), icon = R.drawable.zuno_ic_t_share) {
                    if (rp.isUserOwned) {
                        roleplayShareTarget = rp.id
                    } else {
                        rp.effectiveShareUrl?.let(::shareLink)
                    }
                },
            )
        }
        if (rp.isUserOwned) {
            add(
                ZunoMenuAction(stringResource(R.string.roleplays_menu_settings), icon = R.drawable.zuno_ic_t_settings) {
                    navigate(ZunoRoute.RoleplaySettings(rp.id))
                },
            )
        } else {
            add(
                ZunoMenuAction(stringResource(R.string.chat_menu_report), icon = R.drawable.zuno_ic_t_flag) {
                    roleplayReportTarget = rp.sourceRoleplayId ?: rp.id
                },
            )
        }
        add(
            ZunoMenuAction(
                stringResource(if (rp.isUserOwned) R.string.common_delete else R.string.courses_menu_remove),
                icon = R.drawable.zuno_ic_t_trash,
                destructive = true,
                dividerBefore = true,
            ) {
                roleplayDeleteTarget = rp.id
            },
        )
    }

    // ── Scheduled sessions ──────────────────────────────────────────────────
    var scheduleSheet by rememberSaveable { mutableStateOf<String?>(null) }
    var scheduleDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var highlightSchedule by remember { mutableStateOf<String?>(null) }

    fun startScheduled(schedule: Schedule) {
        if (voiceConversationId != null) endVoice()
        zunoViewModel.startSchedule(schedule.id) { conversation ->
            when {
                conversation.kind == ConversationKind.Lesson && conversation.courseId != null && conversation.lessonId != null ->
                    startLessonVoice(conversation.courseId, conversation.lessonId)
                conversation.kind == ConversationKind.Roleplay && conversation.roleplayId != null ->
                    startRoleplayVoice(conversation.roleplayId)
                else ->
                    openChat(conversation.id)
            }
        }
    }

    // ── Settings: sign out, account ─────────────────────────────────────────
    var confirmSignOut by rememberSaveable { mutableStateOf(false) }
    var confirmDeleteAccount by rememberSaveable { mutableStateOf(false) }
    var uploadingPhoto by remember { mutableStateOf(false) }
    var avatarCameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    fun uploadAvatarUri(uri: Uri) {
        uploadingPhoto = true
        scope.launch {
            val file = withContext(Dispatchers.IO) { compressAvatar(context, uri) }
            if (file == null) {
                uploadingPhoto = false
                toast(str(R.string.account_photo_unreadable))
                return@launch
            }
            zunoViewModel.uploadAvatar(file) { ok ->
                uploadingPhoto = false
                if (ok) toasts.show(ToastEvent(str(R.string.account_photo_updated), ToastIcon.Check))
            }
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) uploadAvatarUri(uri)
    }

    val avatarCamera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = avatarCameraUri
        if (saved && uri != null) uploadAvatarUri(uri)
    }

    fun launchAvatarCamera() {
        withCameraPermission {
            val uri = AttachmentFiles.newCameraUri(context)
            avatarCameraUri = uri
            runCatching { avatarCamera.launch(uri) }
                .onFailure { toast(str(R.string.error_no_app)) }
        }
    }

    fun contactSupport() {
        val body = str(
            R.string.support_email_body,
            BuildConfig.VERSION_NAME,
            "${Build.MANUFACTURER} ${Build.MODEL}",
            Build.VERSION.RELEASE,
        )
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(SUPPORT_EMAIL))
            .putExtra(Intent.EXTRA_SUBJECT, str(R.string.support_email_subject))
            .putExtra(Intent.EXTRA_TEXT, body)
        try {
            context.startActivity(intent)
        } catch (_: android.content.ActivityNotFoundException) {
            toast(str(R.string.support_no_email_app, SUPPORT_EMAIL))
        }
    }

    // ── Grammar explanations ────────────────────────────────────────────────
    var explanation by remember { mutableStateOf<ExplanationState?>(null) }
    fun explain(message: Message) {
        explanation = ExplanationState(message.text, null)
        scope.launch {
            val result = zunoViewModel.explain(message.id)
            explanation = explanation?.takeIf { it.source == message.text }?.copy(
                text = result.getOrElse { it.message ?: str(R.string.explain_failed) },
                loaded = true,
            )
        }
    }

    /** The conversation's overflow menu, shared by the chat and its voice mode. */
    @Composable
    fun conversationMenu(conversationId: String): List<ZunoMenuAction> {
        val chatState = chats[conversationId]
        if (chatState?.isDraft == true) return emptyList()
        val conversation = chatState?.conversation
        val inVoice = voiceConversationId == conversationId
        return buildList {
            if (conversation != null) {
                add(ZunoMenuAction(stringResource(R.string.chat_menu_rename), icon = R.drawable.zuno_ic_t_pencil) {
                    renameTarget = conversationId
                })
                add(
                    ZunoMenuAction(
                        stringResource(if (conversation.pinned) R.string.chat_menu_unpin else R.string.chat_menu_pin),
                        icon = if (conversation.pinned) R.drawable.zuno_ic_t_pin_off else R.drawable.zuno_ic_t_pin,
                    ) {
                        zunoViewModel.setPinned(conversationId, !conversation.pinned) { pinned ->
                            toasts.show(
                                ToastEvent(str(if (pinned) R.string.chat_pinned_toast else R.string.chat_unpinned_toast), ToastIcon.Pin),
                            )
                        }
                    },
                )
                add(ZunoMenuAction(stringResource(R.string.chat_menu_share), icon = R.drawable.zuno_ic_t_share) {
                    shareTarget = conversationId
                })
                add(ZunoMenuAction(stringResource(R.string.chat_menu_report), icon = R.drawable.zuno_ic_t_flag) {
                    reportTarget = conversationId
                })
                add(
                    ZunoMenuAction(
                        stringResource(R.string.chat_menu_turn_into_course),
                        icon = R.drawable.zuno_ic_t_book_open,
                        dividerBefore = true,
                    ) {
                        if (inVoice) endVoice()
                        val seed = zunoViewModel.prefillTopicFromChat(conversationId)
                        openNewCourse(seed)
                    },
                )
                add(
                    ZunoMenuAction(
                        stringResource(R.string.chat_menu_turn_into_roleplay),
                        icon = R.drawable.zuno_ic_t_sparkles,
                    ) {
                        if (inVoice) endVoice()
                        val seed = zunoViewModel.prefillRoleplayFromChat(conversationId)
                        openNewRoleplay(seed)
                    },
                )
            }
            if (conversation?.kind == ConversationKind.Lesson && conversation.courseId != null) {
                add(ZunoMenuAction(stringResource(R.string.chat_menu_back_to_course), icon = R.drawable.zuno_ic_t_arrow_right) {
                    navigate(ZunoRoute.Course(conversation.courseId))
                })
            }
            if (conversation?.kind == ConversationKind.Roleplay && conversation.roleplayId != null) {
                add(ZunoMenuAction(stringResource(R.string.chat_menu_start_over), icon = R.drawable.zuno_ic_t_rotate_ccw) {
                    if (inVoice) {
                        endVoice()
                        startRoleplayVoice(conversation.roleplayId, restart = true, replaceCurrent = true)
                    } else {
                        zunoViewModel.openRoleplay(conversation.roleplayId, restart = true) { replace(ZunoRoute.Chat(it.id)) }
                    }
                })
            }
            add(
                ZunoMenuAction(
                    stringResource(R.string.chat_menu_delete),
                    icon = R.drawable.zuno_ic_t_trash,
                    destructive = true,
                    dividerBefore = true,
                ) { deleteTarget = conversationId },
            )
        }
    }

    val sharedOrbController = remember { SharedVoiceOrbController() }
    val routeTransition = updateTransition(targetState = route, label = "zunoRoute")
    fun isOrbCapableRoute(target: ZunoRoute): Boolean = when (target) {
        ZunoRoute.Home -> true
        is ZunoRoute.Voice -> {
            val voiceConv = chats[target.conversationId]?.conversation
            target.isAudioOnly ||
                (voiceFromHome != null && voiceFromHome == target.conversationId) ||
                (voiceConv?.kind == ConversationKind.FreeTalk && voiceConv.tutorId.isNullOrBlank() && !voiceConv.levelCheck)
        }
        else -> false
    }
    val keepPersistentOrbMounted =
        isOrbCapableRoute(routeTransition.currentState) || isOrbCapableRoute(routeTransition.targetState)

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration,
        LocalLayoutDirection provides appLayoutDirection,
        LocalActiveTutor provides activeTutor,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            SharedVoiceOrbLayer(
                controller = sharedOrbController,
                mounted = keepPersistentOrbMounted,
                modifier = Modifier.fillMaxSize(),
            )
            routeTransition.AnimatedContent(
                transitionSpec = {
                    if ((initialState is ZunoRoute.Home && targetState is ZunoRoute.Voice) ||
                        (initialState is ZunoRoute.Voice && targetState is ZunoRoute.Home)
                    ) {
                        fadeIn(tween(durationMillis = 320)) togetherWith fadeOut(tween(durationMillis = 260))
                    } else {
                        fadeIn() togetherWith fadeOut()
                    }
                },
                contentKey = { it.encode() },
            ) { screen ->
            val screenModifier = Modifier.fillMaxSize()
            when (screen) {
                ZunoRoute.Splash -> {
                    val failed = (profileSync as? ProfileSyncState.Failed)
                    if (splashDone && authState is AuthState.SignedIn && failed != null) {
                        AccountGateHoldScreen(
                            failedMessage = failed.message,
                            onRetry = zunoViewModel::refreshAccount,
                            onSignOut = { confirmSignOut = true },
                            modifier = screenModifier,
                        )
                    } else {
                        SplashScreen(
                            onFinished = {
                                splashDone = true
                                if (authViewModel.authState.value !is AuthState.SignedIn) {
                                    replace(ZunoRoute.Onboarding)
                                }
                            },
                            modifier = screenModifier,
                        )
                    }
                }

                ZunoRoute.Onboarding -> OnboardingScreen(
                    onGetStarted = { navigate(ZunoRoute.Auth(AuthMode.SignUp)) },
                    onOpenTerms = { openUrl(TERMS_URL) },
                    onOpenPrivacy = { openUrl(PRIVACY_URL) },
                    appLanguage = appLanguage,
                    onSelectAppLanguage = { chosen ->
                        languagePrefs.saveExplicit(chosen)
                        matchDeviceLanguage = false
                        appLanguage = chosen
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(chosen.bcp47))
                    },
                    modifier = screenModifier,
                )

                ZunoRoute.OnboardingSetup -> OnboardingFlowScreen(
                    onboardingViewModel = onboardingViewModel,
                    languages = languages,
                    appLanguage = appLanguage,
                    busy = busy,
                    onSelectAppLanguage = { newLang -> appLanguage = newLang },
                    onConfirmAppLanguage = { newLang ->
                        languagePrefs.saveExplicit(newLang)
                        matchDeviceLanguage = false
                        appLanguage = newLang
                        zunoViewModel.updateProfile(appLanguage = newLang)
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(newLang.bcp47))
                    },
                    onParseTurn = zunoViewModel::parseOnboardingTurn,
                    onCompleteOnboarding = zunoViewModel::completeOnboarding,
                    onStartLesson = { starterCourse, chosenLesson ->
                        val desiredTag = appLanguage.bcp47
                        if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != desiredTag) {
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(desiredTag))
                        }
                        val targetLesson = chosenLesson ?: starterCourse.nextLesson ?: starterCourse.lessons.firstOrNull()
                        backStack.clear()
                        backStack.add(ZunoRoute.Home)
                        backStack.add(ZunoRoute.Course(starterCourse.summary.id))
                        if (targetLesson != null) {
                            startLessonVoice(starterCourse.summary.id, targetLesson.id)
                        }
                    },
                    onGoHome = {
                        val desiredTag = appLanguage.bcp47
                        if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != desiredTag) {
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(desiredTag))
                        }
                        navigate(ZunoRoute.Home, clearStack = true)
                    },
                    onExitOnboarding = {
                        confirmSignOut = true
                    },
                    onError = { message -> toast(message) },
                    modifier = screenModifier,
                )

                is ZunoRoute.Auth -> {
                    val failed = (profileSync as? ProfileSyncState.Failed)
                    if (authState is AuthState.SignedIn && failed != null) {
                        AccountGateHoldScreen(
                            failedMessage = failed.message,
                            onRetry = zunoViewModel::refreshAccount,
                            onSignOut = { confirmSignOut = true },
                            modifier = screenModifier,
                        )
                    } else {
                        AuthScreen(
                            mode = screen.mode,
                            onBack = {
                                authViewModel.clearError()
                                if (backStack.size > 1) pop() else replace(ZunoRoute.Onboarding)
                            },
                            onSubmit = { email -> authViewModel.sendMagicLink(email) },
                            onContinueWithGoogle = { authViewModel.signInWithGoogle(context) },
                            onSwitchMode = {
                                authViewModel.clearError()
                                val other = if (screen.mode == AuthMode.SignIn) AuthMode.SignUp else AuthMode.SignIn
                                replace(ZunoRoute.Auth(other))
                            },
                            isBusy = authForm.isBusy,
                            isGoogleBusy = authForm.isGoogleBusy,
                            isCompletingSignIn = authForm.isCompletingSignIn || (authState is AuthState.SignedIn),
                            linkSentTo = authForm.linkSentTo,
                            errorMessage = authForm.error,
                            onUseDifferentEmail = { authViewModel.clearMagicLinkSent() },
                            modifier = screenModifier,
                        )
                    }
                }

                ZunoRoute.Home -> {
                    val readyProfile = (profileSync as? ProfileSyncState.Ready)?.profile
                    if (readyProfile == null || !readyProfile.onboardingCompleted) {
                        AccountGateHoldScreen(
                            failedMessage = (profileSync as? ProfileSyncState.Failed)?.message,
                            onRetry = zunoViewModel::refreshAccount,
                            onSignOut = { confirmSignOut = true },
                            modifier = screenModifier,
                        )
                    } else {
                    LaunchedEffect(Unit) {
                        if (messagesOverview.items == null) zunoViewModel.loadMessagesOverview(silent = true)
                        if (vocabLibrary.items == null) zunoViewModel.loadVocabulary()
                        if (liveRooms.items == null) zunoViewModel.loadLiveRooms()
                        if (schedules.items == null) zunoViewModel.loadSchedules()
                    }
                    val latestChatSession = recent.firstOrNull {
                        it.kind == RecentKind.FreeTalk || it.conversationId != null
                    }
                    val latestConversationId = latestChatSession?.let { it.conversationId ?: it.id }
                    LaunchedEffect(latestConversationId) {
                        if (latestConversationId != null && chats[latestConversationId] == null) {
                            zunoViewModel.loadConversation(latestConversationId)
                        }
                    }
                    val latestThread = latestConversationId?.let { chats[it] }
                    val continueSession = if (latestChatSession != null && latestConversationId != null) {
                        val langLabel = language.displayName(appLanguage)
                        val lvl = readyProfile.level
                        val title = latestThread?.conversation?.title?.ifBlank { null } ?: latestChatSession.title
                        val rel = latestThread?.conversation?.createdAtMillis?.let { createdAt ->
                            DateUtils.getRelativeTimeSpanString(
                                createdAt,
                                System.currentTimeMillis(),
                                DateUtils.MINUTE_IN_MILLIS,
                            ).toString()
                        } ?: latestChatSession.meta
                        ContinueSessionUi(
                            conversationId = latestConversationId,
                            title = title,
                            subtitle = "$langLabel $lvl · $rel",
                        )
                    } else {
                        null
                    }
                    val streakDays = readyProfile.stats.streakDays
                    val dailyMinutesDone = readyProfile.stats.dailyMinutesDone
                    val dailyTargetMin = preferences?.dailyGoalMin ?: 15
                    val currentLevel = readyProfile.level
                    val leagueRank = readyProfile.stats.leagueRank
                    val unreadMessagesCount = messagesOverview.items?.unreadCount ?: 0
                    val partnersOnline = messagesOverview.items?.onlineSpeakersCount ?: 0
                    val vocabDueCount = vocabLibrary.items?.counts?.due ?: 0
                    val activeLiveRoomsCount = liveRooms.items?.activeRoomsCount ?: 0
                    val nextSchedule = schedules.items?.filter { it.active }?.minByOrNull { it.nextRunAtMillis ?: Long.MAX_VALUE }
                    val scheduledTimeLabel = nextSchedule?.let { ScheduleFormat.time(localizedContext, it.timeOfDay) }

                    HomeScreen(
                        copy = HomeCopy.forLanguage(language, readyProfile.firstName, readyProfile.accent, localizedContext),
                        userName = readyProfile.displayName,
                        userInitial = readyProfile.displayName.take(1).uppercase().ifBlank { "Z" },
                        userImage = readyProfile.imageUrl,
                        streakDays = streakDays,
                        dailyGoalMinutesDone = dailyMinutesDone,
                        dailyGoalTargetMinutes = dailyTargetMin,
                        level = currentLevel,
                        showUpgrade = !readyProfile.isPro,
                        continueSession = continueSession,
                        recentSessions = recent,
                        vocabDueCount = vocabDueCount,
                        nextRoleplayTitle = roleplays.items?.firstOrNull()?.title,
                        unreadMessagesCount = unreadMessagesCount,
                        unreadNotificationsCount = unreadNotificationsCount,
                        activeLiveRoomsCount = activeLiveRoomsCount,
                        partnersOnlineCount = partnersOnline,
                        scheduledTimeLabel = scheduledTimeLabel,
                        leagueRank = leagueRank,
                        micGranted = ::micGranted,
                        onRequestMicForTalk = { onGranted -> withMicrophone(onGranted) },
                        onStreakClick = { openSection(ZunoRoute.Progress) },
                        onLanguageClick = { navigate(ZunoRoute.SettingsLearningLanguage) },
                        onAvatarClick = { navigate(ZunoRoute.Settings) },
                        onNotificationsClick = { navigate(ZunoRoute.Notifications) },
                        onDailyGoalContinue = {
                            val firstTopic = recent.firstOrNull { it.kind == RecentKind.Course }
                            when {
                                firstTopic != null -> resumeCourseVoice(firstTopic.id)
                                latestConversationId != null -> resumeConversationVoice(latestConversationId)
                                else -> openSection(ZunoRoute.Courses)
                            }
                        },
                        onOpenCourses = { openSection(ZunoRoute.Courses) },
                        onOpenMessages = { openSection(ZunoRoute.Messages()) },
                        onOpenPartners = { openSection(ZunoRoute.Community) },
                        onOpenLiveRooms = { openSection(ZunoRoute.LiveRooms) },
                        onOpenVocabulary = { openSection(ZunoRoute.Vocabulary) },
                        onOpenProgress = { openSection(ZunoRoute.Progress) },
                        onOpenRoleplays = { openSection(ZunoRoute.Roleplays) },
                        onOpenScheduled = { openSection(ZunoRoute.Scheduled) },
                        onOpenSettings = { navigate(ZunoRoute.Settings) },
                        onStartHomeVoice = { startFreeTalkVoiceOrChat() },
                        onStartFreeTalk = { startFreeTalk(null) },
                        onStartFreeTalkWithText = { spoken -> startHomeCallWithSpoken(spoken) },
                        onNewChat = { startFreeTalkVoiceOrChat() },
                        onOpenConversation = { id ->
                            if (latestChatSession?.kind == RecentKind.Roleplay) {
                                startRoleplayVoice(latestChatSession.id)
                            } else {
                                resumeConversationVoice(id)
                            }
                        },
                        onOpenRecentSession = { session ->
                            when (session.kind) {
                                RecentKind.Course -> resumeCourseVoice(session.id)
                                RecentKind.Roleplay -> startRoleplayVoice(session.id)
                                RecentKind.FreeTalk -> openChat(session.conversationId ?: session.id)
                            }
                        },
                        onUpgrade = { navigate(ZunoRoute.Paywall) },
                        onComingSoon = ::comingSoon,
                        ongoingCallBanner = null,
                        sharedOrbController = sharedOrbController,
                        isOrbOwner = route == ZunoRoute.Home,
                        modifier = screenModifier,
                    )
                    }
                }

                ZunoRoute.Notifications,
                ZunoRoute.Settings,
                ZunoRoute.SettingsPreferences,
                ZunoRoute.SettingsExplanations,
                ZunoRoute.SettingsTutor,
                ZunoRoute.SettingsAppLanguage,
                ZunoRoute.SettingsLearning,
                ZunoRoute.SettingsLearningLanguage,
                ZunoRoute.SettingsAccount,
                ZunoRoute.SettingsPrivacy,
                ZunoRoute.SettingsNotifications,
                ZunoRoute.SettingsAbout,
                ZunoRoute.SettingsWhatsNew,
                ZunoRoute.Paywall,
                ZunoRoute.WelcomeToPro,
                -> SettingsAndNotificationsRouteHost(
                    screen = screen,
                    context = context,
                    localizedContext = localizedContext,
                    zunoViewModel = zunoViewModel,
                    profile = profile,
                    languages = languages,
                    language = language,
                    appLanguage = appLanguage,
                    activeTutor = activeTutor,
                    tts = tts,
                    toasts = toasts,
                    busy = busy,
                    uploadingPhoto = uploadingPhoto,
                    systemNotifications = systemNotifications,
                    appUpdateInfo = appUpdateInfo,
                    hasLoadedSchedules = schedules.items != null,
                    hasActiveVoice = voiceConversationId != null,
                    canReturnBackAfterLangSwitch = backStack.lastOrNull() == ZunoRoute.SettingsLearningLanguage,
                    endVoice = ::endVoice,
                    matchDeviceLanguage = matchDeviceLanguage,
                    selectAppLanguage = ::selectAppLanguage,
                    toggleMatchDeviceLanguage = ::toggleMatchDeviceLanguage,
                    startLevelCheck = ::startLevelCheck,
                    onPickPhoto = { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onTakePhoto = ::launchAvatarCamera,
                    onContactSupport = ::contactSupport,
                    onSignOut = { confirmSignOut = true },
                    onDeleteAccount = { confirmDeleteAccount = true },
                    withNotificationPermission = ::withNotificationPermission,
                    openPlayStoreForUpdate = ::openPlayStoreForUpdate,
                    openTerms = { openUrl(TERMS_URL) },
                    openPrivacy = { openUrl(PRIVACY_URL) },
                    str = { resId, args -> localizedContext.getString(resId, *args) },
                    navigate = ::navigate,
                    navigateHomeClear = { navigate(ZunoRoute.Home, clearStack = true) },
                    replace = ::replace,
                    openSection = ::openSection,
                    pop = ::pop,
                    modifier = screenModifier,
                )

                is ZunoRoute.Messages -> {
                    LaunchedEffect(lifecycleOwner) {
                        zunoViewModel.loadMessagesOverview()
                        requestChatsNotificationsOnce()
                        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                            while (true) {
                                kotlinx.coroutines.delay(5_000)
                                // When the presence WebSocket is connected, online/offline deltas arrive in real time.
                                if (!zunoViewModel.isPresenceConnected.value) {
                                    zunoViewModel.loadMessagesOverview(silent = true)
                                }
                            }
                        }
                    }
                    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
                        zunoViewModel.loadMessagesOverview(silent = true)
                    }
                    val isPreviewingVoice by tts.isSpeaking.collectAsStateWithLifecycle()
                    MessagesScreen(
                        overview = messagesOverview,
                        initialFilter = screen.initialFilter,
                        onRetry = { zunoViewModel.loadMessagesOverview() },
                        onOpenAiConversation = ::openChat,
                        onStartAiFriendChat = { tutorId -> startAiFriendChat(tutorId) },
                        onStartAiFriendChatWithTopic = { tutorId, topic -> startAiFriendChat(tutorId, topic) },
                        onPreviewAiFriendVoice = { tutorId ->
                            val cacheKey = "$tutorId|${language.code}|${profile?.accent.orEmpty()}|${profile?.level ?: "B1"}"
                            tts.playCachedAudio(
                                cacheKey = cacheKey,
                                fetchBytes = { zunoViewModel.fetchAiFriendSample(tutorId) },
                            )
                        },
                        isPreviewingVoice = isPreviewingVoice,
                        onStartAiFriendCall = ::startAiFriendCall,
                        onOpenPeerChat = { partner ->
                            zunoViewModel.openPeerChat(partner.id) { thread ->
                                navigate(ZunoRoute.PeerChat(thread.conversation.id, partner.id))
                            }
                        },
                        onInvitePeerToTalk = { partner ->
                            withMicrophone {
                                runWithVoicePermissions {
                                    tts.stop()
                                    zunoViewModel.openPeerChat(partner.id) { thread ->
                                        zunoViewModel.startPeerCall(thread.conversation.id) { started ->
                                            activePeerCallId = started.call.id
                                            voiceMessageStart = 0
                                            callStartedAt = System.currentTimeMillis()
                                            callUsedVideo = false
                                            zunoViewModel.loadCoachPrompts(
                                                mode = "peer",
                                                targetLanguage = language.code,
                                                partnerName = partner.name,
                                            )
                                            viewModel.connectPeerCall(started.livekit, enableCamera = false)
                                            navigate(ZunoRoute.PeerCall(started.call.id, thread.conversation.id, partner.id))
                                        }
                                    }
                                }
                            }
                        },
                        onTogglePartner = { partner, add ->
                            zunoViewModel.togglePartner(partner.id, add) { added ->
                                toasts.show(
                                    ToastEvent(
                                        message = str(
                                            if (added) R.string.member_partner_added_toast else R.string.member_partner_removed_toast,
                                            partner.name,
                                        ),
                                        icon = ToastIcon.Check,
                                        actionLabel = str(R.string.common_undo),
                                        onAction = { zunoViewModel.togglePartner(partner.id, !added) },
                                    ),
                                )
                            }
                        },
                        onNavigateTab = { tab ->
                            when (tab) {
                                HomeNavTab.Home -> openHome(explore = false)
                                HomeNavTab.Learn -> openSection(ZunoRoute.Courses)
                                HomeNavTab.Zuno -> withMicrophone(::startHomeCall)
                                HomeNavTab.Messages -> Unit
                                HomeNavTab.More -> openHome(explore = true)
                            }
                        },
                        onBack = ::pop,
                        modifier = screenModifier,
                    )
                }

                is ZunoRoute.PeerChat -> {
                    val thread = peerChats[screen.peerConversationId]
                    PeerChatRouteContainer(
                        peerConversationId = screen.peerConversationId,
                        partnerId = screen.partnerId,
                        thread = thread,
                        drafts = drafts[screen.peerConversationId].orEmpty(),
                        language = language,
                        appLanguage = appLanguage,
                        activeTutorId = activeTutor.id,
                        zunoViewModel = zunoViewModel,
                        tts = tts,
                        toasts = toasts,
                        localizedContext = localizedContext,
                        withMicrophone = ::withMicrophone,
                        onRequestMessagesNotificationsOnce = ::requestChatsNotificationsOnce,
                        onAttach = { openAttachmentSheet(screen.peerConversationId) },
                        onOpenAttachment = ::openAttachment,
                        onStartCall = {
                            withMicrophone {
                                runWithVoicePermissions {
                                    tts.stop()
                                    zunoViewModel.startPeerCall(screen.peerConversationId) { started ->
                                        activePeerCallId = started.call.id
                                        voiceMessageStart = 0
                                        callStartedAt = System.currentTimeMillis()
                                        callUsedVideo = false
                                        zunoViewModel.loadCoachPrompts(
                                            mode = "peer",
                                            targetLanguage = language.code,
                                            partnerName = thread?.partner?.name,
                                        )
                                        viewModel.connectPeerCall(started.livekit, enableCamera = false)
                                        navigate(ZunoRoute.PeerCall(started.call.id, screen.peerConversationId, screen.partnerId))
                                    }
                                }
                            }
                        },
                        onJoinCall = { callId ->
                            joinPeerCallRoom(screen.peerConversationId, screen.partnerId, callId)
                        },
                        onBack = ::pop,
                        modifier = screenModifier,
                    )
                }

                is ZunoRoute.PeerCall -> {
                    val thread = peerChats[screen.peerConversationId]
                    LaunchedEffect(screen.peerConversationId) {
                        if (thread == null) zunoViewModel.loadPeerChat(screen.peerConversationId)
                    }
                    val status = voiceCallStatus(agentState, isMuted)
                    val peerTurns = voiceMessages.drop(voiceMessageStart)
                    val partnerLine = peerTurns.lastOrNull { it.speaker == Speaker.AGENT }?.text
                    val userName = profile?.firstName?.ifBlank { null } ?: profile?.displayName.orEmpty().ifBlank { str(R.string.chat_sender_you) }
                    val userInitial = userName.take(1).uppercase()
                    PeerCallScreen(
                        partner = thread?.partner,
                        userName = userName,
                        userInitial = userInitial,
                        userImageUrl = profile?.imageUrl,
                        languageName = language.displayName(appLanguage),
                        userLevel = profile?.level ?: "B1",
                        partnerJoined = partnerJoined,
                        status = status,
                        audioLevel = {
                            when (status) {
                                VoiceCallStatus.Speaking -> viewModel.agentAudioLevel.value
                                VoiceCallStatus.Listening -> maxOf(viewModel.userAudioLevel.value, LISTENING_LEVEL_FLOOR)
                                else -> 0f
                            }
                        },
                        startedAtMillis = callStartedAt,
                        partnerLine = partnerLine,
                        turns = peerTurns,
                        isMuted = isMuted,
                        isCameraOn = isCameraOn,
                        isSpeakerOn = isSpeakerOn,
                        room = viewModel.activeRoom,
                        localVideoTrack = localVideoTrack,
                        remoteVideoTrack = remoteVideoTrack,
                        coachPrompts = coachPrompts,
                        menu = if (!partnerJoined) {
                            listOf(
                                ZunoMenuAction(
                                    label = str(R.string.call_ping_partner, thread?.partner?.shortName ?: str(R.string.peer_ui_partner_fallback)),
                                    icon = R.drawable.zuno_ic_t_bell_off,
                                    onClick = {
                                        viewModel.sendPingPartner()
                                        zunoViewModel.pingPeerCall(screen.callId) {
                                            toasts.show(
                                                ToastEvent(
                                                    str(R.string.call_ping_sent_toast, thread?.partner?.shortName ?: str(R.string.peer_ui_partner_fallback)),
                                                    ToastIcon.Check,
                                                ),
                                            )
                                        }
                                    },
                                ),
                            )
                        } else {
                            emptyList()
                        },
                        onToggleMute = { viewModel.toggleMute() },
                        onToggleCamera = {
                            if (isCameraOn) {
                                viewModel.toggleCamera(false)
                            } else {
                                withCameraPermission { viewModel.toggleCamera(true) }
                            }
                        },
                        onToggleSpeaker = { viewModel.toggleSpeaker() },
                        onEndCall = { durationSec ->
                            val wasVideo = callUsedVideo || isCameraOn
                            viewModel.disconnect()
                            activePeerCallId = null
                            callStartedAt = null
                            callUsedVideo = false
                            zunoViewModel.endPeerCall(screen.callId, screen.peerConversationId, durationSec, wasVideo) {
                                pop()
                            }
                        },
                        onPingPartner = {
                            viewModel.sendPingPartner()
                            zunoViewModel.pingPeerCall(screen.callId) {
                                toasts.show(ToastEvent(str(R.string.call_ping_sent_toast, thread?.partner?.shortName ?: str(R.string.peer_ui_partner_fallback)), ToastIcon.Check))
                            }
                        },
                        onTranslate = { comingSoon(str(R.string.voice_chip_translate)) },
                        onSlowReplay = { line ->
                            tts.speak(
                                text = line,
                                language = language.code,
                                nativeLanguage = appLanguage.code,
                                voiceKey = activeTutor.id,
                                slow = true,
                            )
                        },
                        onSpeakCoachPhrase = { phrase ->
                            tts.speak(
                                text = phrase,
                                language = language.code,
                                nativeLanguage = appLanguage.code,
                                voiceKey = activeTutor.id,
                            )
                        },
                        userAudioLevel = { viewModel.userAudioLevel.value },
                        activeSpeaker = activeSpeaker,
                        hasError = !voiceError.isNullOrBlank(),
                        modifier = screenModifier,
                    )
                }

                ZunoRoute.Scheduled -> {
                    LaunchedEffect(Unit) { zunoViewModel.loadSchedules() }
                    ScheduledScreen(
                        schedules = schedules,
                        highlightId = highlightSchedule,
                        onBack = ::pop,
                        onRetry = zunoViewModel::loadSchedules,
                        onCreate = { navigate(ZunoRoute.NewSchedule()) },
                        onOpen = { scheduleSheet = it.id },
                        onStart = ::startScheduled,
                        modifier = screenModifier,
                    )
                }

                is ZunoRoute.NewSchedule -> {
                    LaunchedEffect(Unit) { zunoViewModel.loadScheduleTargets() }
                    val editing = screen.editId?.let { id -> schedules.items?.firstOrNull { it.id == id } }
                    NewScheduleScreen(
                        targets = scheduleTargets,
                        editing = editing,
                        busy = busy,
                        prefillTargetId = screen.prefillTargetId,
                        prefillIsRoleplay = screen.prefillIsRoleplay,
                        onBack = ::pop,
                        onRetry = zunoViewModel::loadScheduleTargets,
                        onSave = { draft ->
                            withNotificationPermission {
                                zunoViewModel.saveSchedule(screen.editId, draft) { saved ->
                                    highlightSchedule = saved.id
                                    if (backStack.lastOrNull() is ZunoRoute.NewSchedule) pop()
                                    if (backStack.lastOrNull() != ZunoRoute.Scheduled) navigate(ZunoRoute.Scheduled)
                                    val phrase = ScheduleFormat.phrase(localizedContext, saved)
                                    toasts.show(
                                        if (screen.editId == null) {
                                            ToastEvent(
                                                message = str(R.string.schedule_added_toast, phrase),
                                                icon = ToastIcon.Check,
                                                actionLabel = str(R.string.common_undo),
                                                onAction = { zunoViewModel.deleteSchedule(saved.id) },
                                            )
                                        } else {
                                            ToastEvent(str(R.string.schedule_updated_toast, phrase), ToastIcon.Check)
                                        },
                                    )
                                }
                            }
                        },
                        modifier = screenModifier,
                    )
                }

                ZunoRoute.Courses -> {
                    LaunchedEffect(Unit) {
                        zunoViewModel.loadCourses()
                        if (discoverCourses.items == null) zunoViewModel.loadDiscoverCourses()
                    }
                    val discoverItems = remember(discoverCourses.items) {
                        val res = discoverCourses.items
                        if (res == null) emptyList() else res.official + res.community
                    }
                    val itemMenus = courses.items.orEmpty().associate { summary ->
                        summary.id to courseMenu(summary)
                    }
                    CoursesScreen(
                        courses = courses.items,
                        loading = courses.loading,
                        error = courses.error,
                        discoverPreview = discoverItems,
                        menuForTopic = { itemMenus[it.id].orEmpty() },
                        onRetry = {
                            zunoViewModel.loadCourses()
                            zunoViewModel.loadDiscoverCourses()
                        },
                        onOpen = { navigate(ZunoRoute.Course(it)) },
                        onCreate = { openNewCourse("") },
                        onExplore = { q -> navigate(ZunoRoute.ExploreCourses(q)) },
                        onOpenPreview = { id -> navigate(ZunoRoute.CommunityCoursePreview(id)) },
                        onNavTabSelected = ::handleSectionNavTab,
                        onBack = ::pop,
                        recommendedCourses = profile?.recommendedCourses.orEmpty(),
                        busy = busy,
                        onSelectRecommended = { rec ->
                            zunoViewModel.createCourseFromRecommendation(rec) { created ->
                                navigate(ZunoRoute.Course(created.summary.id))
                            }
                        },
                        modifier = screenModifier,
                    )
                }

                is ZunoRoute.ExploreCourses -> {
                    ExploreCoursesScreen(
                        discover = discoverCourses,
                        initialQuery = screen.initialQuery,
                        languageName = language.displayName(appLanguage),
                        onBack = ::pop,
                        onFilterChanged = { cat, q -> zunoViewModel.loadDiscoverCourses(cat, q) },
                        onOpenPreview = { item -> navigate(ZunoRoute.CommunityCoursePreview(item.id)) },
                        onCreateFromQuery = { q -> openNewCourse(q) },
                        modifier = screenModifier,
                    )
                }

                is ZunoRoute.CommunityCoursePreview -> {
                    LaunchedEffect(screen.idOrToken) { zunoViewModel.loadDiscoverCourse(screen.idOrToken) }
                    val previewState = previewTopics[screen.idOrToken] ?: com.zuno.ai.viewmodel.Loadable(loading = true)
                    CommunityCoursePreviewScreen(
                        preview = previewState,
                        busy = busy,
                        onBack = ::pop,
                        onRetry = { zunoViewModel.loadDiscoverCourse(screen.idOrToken) },
                        onAddOrOpen = { item ->
                            if (item.alreadySaved && item.savedCourseId != null) {
                                val firstLessonId = topicDetails[item.savedCourseId]?.lessons?.firstOrNull()?.id
                                if (firstLessonId != null) {
                                    startLessonVoice(item.savedCourseId, firstLessonId)
                                } else {
                                    replace(ZunoRoute.Course(item.savedCourseId))
                                }
                            } else {
                                zunoViewModel.saveDiscoverCourse(item.id) { saved ->
                                    toasts.show(
                                        ToastEvent(
                                            message = str(R.string.course_saved_toast),
                                            icon = ToastIcon.Check,
                                            actionLabel = str(R.string.common_undo),
                                            onAction = { zunoViewModel.deleteCourse(saved.summary.id) },
                                        ),
                                    )
                                }
                            }
                        },
                        onShare = { item -> item.shareUrl?.let(::shareLink) },
                        onReport = { item -> topicReportTarget = item.id },
                        onCopyLink = { item -> item.shareUrl?.let(::copyLink) },
                        modifier = screenModifier,
                    )
                }

                ZunoRoute.NewCourse -> {
                    BackHandler(enabled = true) { leaveNewCourse() }
                    NewCourseScreen(
                        builder = courseBuilder,
                        firstName = profile?.firstName?.ifBlank { null },
                        busy = busy,
                        attachments = drafts[TOPIC_DRAFT_KEY].orEmpty(),
                        onBack = ::leaveNewCourse,
                        onSendTurn = zunoViewModel::sendCourseBuilderTurn,
                        onAcceptDraft = { draft ->
                            zunoViewModel.acceptCourseDraft(draft) { created ->
                                replace(ZunoRoute.CourseSettings(created.summary.id))
                            }
                        },
                        onAttach = { openAttachmentSheet(TOPIC_DRAFT_KEY) },
                        onRemoveAttachment = { zunoViewModel.removeAttachment(TOPIC_DRAFT_KEY, it.localId) },
                        onRetryAttachment = { zunoViewModel.retryAttachment(TOPIC_DRAFT_KEY, it.localId) },
                        nativeLanguageBcp47 = appLanguage.bcp47,
                        onRequestMicPermission = { onGranted -> withMicrophone(onGranted) },
                        modifier = screenModifier,
                    )
                }

                is ZunoRoute.CourseSettings -> {
                    val detail = topicDetails[screen.id]
                    LaunchedEffect(screen.id) {
                        if (detail == null) zunoViewModel.loadCourse(screen.id)
                    }
                    CourseSettingsScreen(
                        course = detail,
                        languageName = language.displayName(appLanguage),
                        level = profile?.level ?: "B1",
                        busy = busy,
                        onBack = {
                            if (backStack.getOrNull(backStack.lastIndex - 1) == ZunoRoute.Course(screen.id)) {
                                pop()
                            } else {
                                replace(ZunoRoute.Course(screen.id))
                            }
                        },
                        onSelectPublic = { public -> zunoViewModel.setCourseShare(screen.id, public) },
                        onShare = ::shareLink,
                        onCopyLink = ::copyLink,
                        onPrimaryAction = { topic ->
                            if (topic.summary.status == com.zuno.ai.data.CourseStatus.NotStarted) {
                                val firstLesson = topic.lessons.firstOrNull()
                                replace(ZunoRoute.Course(screen.id))
                                if (firstLesson != null) startLessonVoice(screen.id, firstLesson.id)
                            } else {
                                replace(ZunoRoute.Course(screen.id))
                            }
                        },
                        onUpdateTitle = { title -> zunoViewModel.updateCourse(screen.id, title = title) },
                        onUpdateCategory = { cat -> zunoViewModel.updateCourse(screen.id, category = cat) },
                        onOpenLearning = { navigate(ZunoRoute.SettingsLearning) },
                        onDelete = { topicDeleteTarget = screen.id },
                        modifier = screenModifier,
                    )
                }

                is ZunoRoute.Course -> {
                    LaunchedEffect(screen.id) { zunoViewModel.loadCourse(screen.id) }
                    val detail = topicDetails[screen.id]
                    val menu = detail?.let { courseMenu(it.summary, closeDetailOnDelete = true) }.orEmpty()
                    CourseScreen(
                        course = detail,
                        busy = busy,
                        menu = menu,
                        onBack = ::pop,
                        onRetry = { zunoViewModel.loadCourse(screen.id) },
                        onStartLesson = { lesson -> startLessonVoice(screen.id, lesson.id) },
                        onOpenEvaluation = { lesson -> navigate(ZunoRoute.LessonEvaluation(screen.id, lesson.id)) },
                        modifier = screenModifier,
                    )
                }

                ZunoRoute.Roleplays -> {
                    LaunchedEffect(Unit) {
                        zunoViewModel.loadRoleplays()
                        if (discoverRoleplays.items == null) zunoViewModel.loadDiscoverRoleplays()
                    }
                    val discoverItems = remember(discoverRoleplays.items) {
                        val res = discoverRoleplays.items
                        if (res == null) emptyList() else res.official + res.community
                    }
                    val itemMenus = roleplays.items.orEmpty().associate { rp ->
                        rp.id to roleplayMenu(rp)
                    }
                    RoleplaysScreen(
                        roleplays = roleplays.items,
                        loading = roleplays.loading,
                        error = roleplays.error,
                        discoverPreview = discoverItems,
                        menuForRoleplay = { itemMenus[it.id].orEmpty() },
                        onRetry = {
                            zunoViewModel.loadRoleplays()
                            zunoViewModel.loadDiscoverRoleplays()
                        },
                        onOpen = { id -> startRoleplayVoice(id) },
                        onCreate = { openNewRoleplay("") },
                        onExplore = { q -> navigate(ZunoRoute.ExploreRoleplays(q)) },
                        onOpenPreview = { id -> navigate(ZunoRoute.CommunityRoleplayPreview(id)) },
                        onNavTabSelected = ::handleSectionNavTab,
                        onBack = ::pop,
                        modifier = screenModifier,
                    )
                }

                is ZunoRoute.ExploreRoleplays -> {
                    ExploreRoleplaysScreen(
                        discover = discoverRoleplays,
                        initialQuery = screen.initialQuery,
                        onBack = ::pop,
                        onFilterChanged = { cat, q -> zunoViewModel.loadDiscoverRoleplays(cat, q) },
                        onOpenPreview = { item -> navigate(ZunoRoute.CommunityRoleplayPreview(item.id)) },
                        onCreateFromQuery = { q -> openNewRoleplay(q) },
                        modifier = screenModifier,
                    )
                }

                is ZunoRoute.CommunityRoleplayPreview -> {
                    LaunchedEffect(screen.idOrToken) { zunoViewModel.loadDiscoverRoleplay(screen.idOrToken) }
                    val previewState = previewRoleplays[screen.idOrToken] ?: com.zuno.ai.viewmodel.Loadable(loading = true)
                    CommunityRoleplayPreviewScreen(
                        preview = previewState,
                        languageName = language.displayName(appLanguage),
                        busy = busy,
                        onBack = ::pop,
                        onRetry = { zunoViewModel.loadDiscoverRoleplay(screen.idOrToken) },
                        onStartLive = { item ->
                            startRoleplayVoice(item.savedRoleplayId ?: item.id, replaceCurrent = true)
                        },
                        onSave = { item ->
                            zunoViewModel.saveDiscoverRoleplay(item.id) {
                                toasts.show(ToastEvent(str(R.string.roleplay_saved_toast), ToastIcon.Check))
                            }
                        },
                        onShare = { item -> item.shareUrl?.let(::shareLink) },
                        onReport = { item -> roleplayReportTarget = item.id },
                        onCopyLink = { item -> item.shareUrl?.let(::copyLink) },
                        modifier = screenModifier,
                    )
                }

                ZunoRoute.NewRoleplay -> {
                    BackHandler(enabled = true) { leaveNewRoleplay() }
                    NewRoleplayScreen(
                        builder = roleplayBuilder,
                        firstName = profile?.firstName?.ifBlank { null },
                        busy = busy,
                        attachments = drafts[ROLEPLAY_DRAFT_KEY].orEmpty(),
                        onBack = ::leaveNewRoleplay,
                        onSendTurn = zunoViewModel::sendRoleplayBuilderTurn,
                        onAcceptDraft = { draft ->
                            zunoViewModel.acceptRoleplayDraft(draft) { created ->
                                replace(ZunoRoute.RoleplaySettings(created.id))
                            }
                        },
                        onAttach = { openAttachmentSheet(ROLEPLAY_DRAFT_KEY) },
                        onRemoveAttachment = { zunoViewModel.removeAttachment(ROLEPLAY_DRAFT_KEY, it.localId) },
                        onRetryAttachment = { zunoViewModel.retryAttachment(ROLEPLAY_DRAFT_KEY, it.localId) },
                        modifier = screenModifier,
                    )
                }

                is ZunoRoute.RoleplaySettings -> {
                    val rp = roleplayDetails[screen.id] ?: roleplays.items?.firstOrNull { it.id == screen.id }
                    LaunchedEffect(screen.id) {
                        if (rp == null) zunoViewModel.loadRoleplay(screen.id)
                    }
                    RoleplaySettingsScreen(
                        roleplay = rp,
                        languageName = language.displayName(appLanguage),
                        level = profile?.level ?: "B1",
                        busy = busy,
                        onBack = ::pop,
                        onSelectPublic = { public -> zunoViewModel.setRoleplayShare(screen.id, public) },
                        onShare = ::shareLink,
                        onCopyLink = ::copyLink,
                        onStartLive = { current ->
                            startRoleplayVoice(current.id, replaceCurrent = true)
                        },
                        onUpdateTitle = { title -> zunoViewModel.updateRoleplay(screen.id, title = title) },
                        onUpdateCategory = { cat -> zunoViewModel.updateRoleplay(screen.id, category = cat) },
                        onUpdateUserRole = { role -> zunoViewModel.updateRoleplay(screen.id, userRole = role) },
                        onUpdateAiRole = { role -> zunoViewModel.updateRoleplay(screen.id, aiRole = role) },
                        onDelete = { roleplayDeleteTarget = screen.id },
                        modifier = screenModifier,
                    )
                }

                is ZunoRoute.Chat -> {
                    ChatRouteHost(
                        conversationId = screen.conversationId,
                        chat = chats[screen.conversationId],
                        drafts = drafts[screen.conversationId].orEmpty(),
                        typingHint = typingHint,
                        typingHintAnnotations = typingHintAnnotations,
                        menu = conversationMenu(screen.conversationId),
                        zunoViewModel = zunoViewModel,
                        tts = tts,
                        toasts = toasts,
                        localizedContext = localizedContext,
                        language = language,
                        appLanguage = appLanguage,
                        profile = profile,
                        preferences = preferences,
                        activeTutor = activeTutor,
                        sessionLabelOf = { conv -> sessionLabel(localizedContext, conv) },
                        withMicrophone = ::withMicrophone,
                        onStartVoice = { initialCaptionsOn, isAudioOnly, tutorId ->
                            if (isAudioOnly) voiceFromHome = screen.conversationId
                            startVoice(
                                screen.conversationId,
                                initialCaptionsOn = initialCaptionsOn,
                                isAudioOnly = isAudioOnly,
                                tutorId = tutorId,
                            )
                        },
                        onSelectPracticeBridge = { action ->
                            if (action.kind == "course") {
                                openNewCourse(action.seedPrompt)
                            } else {
                                openNewRoleplay(action.seedPrompt)
                            }
                        },
                        onBack = ::pop,
                        onLegacyExplain = ::explain,
                        onAttach = { openAttachmentSheet(screen.conversationId) },
                        onOpenAttachment = ::openAttachment,
                        onToast = ::toast,
                        modifier = screenModifier,
                    )
                }

                is ZunoRoute.Voice -> {
                    val inVoice = voiceConversationId == screen.conversationId
                    LaunchedEffect(Unit) {
                        // Restored after the process died: the call is gone, so is voice mode.
                        if (inVoice && viewModel.agentState.value == AgentState.DISCONNECTED) voiceConversationId = null
                    }
                    LaunchedEffect(inVoice) {
                        if (!inVoice && backStack.lastOrNull() == screen) leaveVoice(screen.conversationId)
                    }
                    val status = voiceCallStatus(agentState, isMuted)
                    val recentTurns = if (inVoice) voiceMessages.drop(voiceMessageStart) else emptyList()
                    val voiceConv = chats[screen.conversationId]?.conversation
                    val convKind = voiceConv?.kind
                    val callTutor = resolveVoiceTutor(screen.conversationId, screen.tutorId)
                    val isHomeAudioCall = screen.isAudioOnly ||
                        voiceFromHome == screen.conversationId ||
                        (voiceConv?.kind == ConversationKind.FreeTalk && voiceConv.tutorId.isNullOrBlank() && !voiceConv.levelCheck)
                    val lastFinalAgentTurn = recentTurns.lastOrNull { it.speaker == Speaker.AGENT && it.isFinal && it.text.isNotBlank() }
                    LaunchedEffect(inVoice, lastFinalAgentTurn?.id) {
                        val latest = lastFinalAgentTurn ?: return@LaunchedEffect
                        if (!inVoice) return@LaunchedEffect
                        zunoViewModel.loadCoachPrompts(
                            mode = if (!isHomeAudioCall) "ai_friend" else "freetalk",
                            targetLanguage = language.code,
                            contextLabel = chats[screen.conversationId]?.conversation?.title,
                            lastLine = latest.text,
                            tutorId = if (!isHomeAudioCall) callTutor.id else null,
                        )
                    }
                    val sessionKindLabel = stringResource(
                        when (convKind) {
                            ConversationKind.Roleplay -> R.string.session_kind_roleplay
                            ConversationKind.Lesson -> R.string.session_kind_lesson
                            else -> R.string.session_kind_free_talk
                        },
                    )
                    val langLevelLabel = "${language.displayName(appLanguage)} ${profile?.level ?: "B1"}"
                    val userName = profile?.firstName?.ifBlank { null } ?: profile?.displayName.orEmpty().ifBlank { str(R.string.chat_sender_you) }
                    val userInitial = userName.take(1).uppercase()
                    VoiceModeScreen(
                        status = status,
                        level = {
                            when (status) {
                                VoiceCallStatus.Speaking -> viewModel.agentAudioLevel.value
                                VoiceCallStatus.Listening -> maxOf(viewModel.userAudioLevel.value, LISTENING_LEVEL_FLOOR)
                                else -> 0f
                            }
                        },
                        startedAtMillis = callStartedAt.takeIf { inVoice },
                        tutorLine = recentTurns.lastOrNull { it.speaker == Speaker.AGENT }?.text,
                        userLine = recentTurns.lastOrNull()?.takeIf { it.speaker == Speaker.USER }?.text,
                        turns = recentTurns,
                        isMuted = isMuted,
                        isQuietMode = isQuietMode,
                        menu = buildList {
                            if (!isHomeAudioCall) {
                                add(
                                    ZunoMenuAction(
                                        label = str(if (isQuietMode) R.string.route_ui_switch_to_voice else R.string.route_ui_quiet_mode_type),
                                        icon = if (isQuietMode) R.drawable.zuno_ic_t_mic else R.drawable.zuno_ic_keyboard,
                                        onClick = { viewModel.setQuietMode(!isQuietMode) },
                                    ),
                                )
                            }
                            val baseMenu = conversationMenu(screen.conversationId)
                            baseMenu.forEachIndexed { idx, action ->
                                add(if (idx == 0 && !isHomeAudioCall) action.copy(dividerBefore = true) else action)
                            }
                        },
                        lessonStage = lessonStage,
                        lessonTurns = lessonTurns,
                        pronunciationEval = pronunciationEval,
                        rescuePayload = rescuePayload,
                        savedVocabPhrases = savedVocabPhrases,
                        targetLanguageName = language.displayName(appLanguage),
                        onLessonAction = { action, payload -> viewModel.sendLessonAction(action, payload) },
                        onSendTextTurn = { text, source -> viewModel.sendTextTurn(text, source) },
                        onToggleQuietMode = { quiet -> viewModel.setQuietMode(quiet) },
                        onLookupWord = { word, sentence ->
                            zunoViewModel.lookupWordInSession(word, sentence, language.code)
                        },
                        onSaveLookupWord = { word, translation ->
                            val sourceLabel = if (isHomeAudioCall) str(R.string.app_banner_zuno_free_talk) else callTutor.displayName
                            val added = zunoViewModel.toggleSavedVocabularyPhrase(
                                phrase = word,
                                source = sourceLabel,
                                translation = translation,
                            )
                            if (added) {
                                toasts.show(
                                    ToastEvent(
                                        localizedContext.getString(R.string.chat_glossary_saved_toast, word),
                                        ToastIcon.Check,
                                    ),
                                )
                            }
                        },
                        onPlayLocalSample = { sample, slow ->
                            viewModel.setMicPausedForAudioPreview(true)
                            tts.speak(
                                text = sample,
                                language = language.code,
                                nativeLanguage = appLanguage.code,
                                voiceKey = callTutor.id,
                                slow = slow,
                                onFinished = { viewModel.setMicPausedForAudioPreview(false) },
                            )
                        },
                        sessionKindLabel = sessionKindLabel,
                        languageLevelLabel = langLevelLabel,
                        learnerLevel = profile?.level ?: "B1",
                        initialCaptionsOn = screen.initialCaptionsOn,
                        isAudioOnly = isHomeAudioCall,
                        callMode = if (isHomeAudioCall) VoiceCallMode.HomeAudioOnly else VoiceCallMode.AiFriendCall,
                        userName = userName,
                        userInitial = userInitial,
                        userImageUrl = profile?.imageUrl,
                        isCameraOn = isCameraOn,
                        isSpeakerOn = isSpeakerOn,
                        room = viewModel.activeRoom,
                        localVideoTrack = localVideoTrack,
                        tutor = callTutor,
                        avatarSpeechSink = viewModel.avatarSpeechSink,
                        coachPrompts = coachPrompts,
                        onMinimize = null,
                        onToggleCamera = {
                            if (isCameraOn) {
                                viewModel.toggleCamera(false)
                            } else {
                                withCameraPermission { viewModel.toggleCamera(true) }
                            }
                        },
                        onToggleSpeaker = { viewModel.toggleSpeaker() },
                        onSpeakCoachPhrase = { phrase ->
                            viewModel.setMicPausedForAudioPreview(true)
                            tts.speak(
                                text = phrase,
                                language = language.code,
                                nativeLanguage = appLanguage.code,
                                voiceKey = callTutor.id,
                                onFinished = { viewModel.setMicPausedForAudioPreview(false) },
                            )
                        },
                        onTranslate = { line -> viewModel.sendLessonAction("translate", line) },
                        onTranslateTurn = { turnId, line -> viewModel.sendTranslateAction(turnId, line) },
                        onSlowReplay = { line ->
                            if (inVoice) {
                                viewModel.sendLessonAction("listen_slow", line)
                            } else {
                                val isFreeTalkVoice = (convKind == null || convKind == ConversationKind.FreeTalk) &&
                                    preferences?.teachInTarget != true
                                tts.speak(
                                    text = line,
                                    language = language.code,
                                    nativeLanguage = appLanguage.code,
                                    defaultLanguage = appLanguage.code.takeIf { isFreeTalkVoice },
                                    voiceKey = callTutor.id,
                                    slow = true,
                                )
                            }
                        },
                        onSwitchTopic = {
                            if (inVoice) endVoice()
                            openSection(ZunoRoute.Courses)
                        },
                        onEnd = {
                            if (inVoice) endVoice() else leaveVoice(screen.conversationId)
                        },
                        onInterrupt = { viewModel.interrupt() },
                        onToggleMute = { viewModel.toggleMute() },
                        userAudioLevel = { viewModel.userAudioLevel.value },
                        activeSpeaker = activeSpeaker,
                        hasError = !voiceError.isNullOrBlank(),
                        sharedOrbController = if (isHomeAudioCall) sharedOrbController else null,
                        isOrbOwner = route == screen,
                        modifier = screenModifier,
                    )
                }

                is ZunoRoute.VoiceLesson -> VoiceLessonRouteHost(
                    screen = screen,
                    viewModel = viewModel,
                    zunoViewModel = zunoViewModel,
                    tts = tts,
                    toasts = toasts,
                    profile = profile,
                    language = language,
                    appLanguage = appLanguage,
                    activeTutor = activeTutor,
                    voiceConversationId = voiceConversationId,
                    voiceMessageStart = voiceMessageStart,
                    callStartedAt = callStartedAt,
                    isCurrentTop = backStack.lastOrNull() == screen,
                    onClearVoiceSession = {
                        voiceConversationId = null
                        callStartedAt = null
                    },
                    onEndVoice = { commit -> endVoice(commit = commit) },
                    onReconnectLesson = { quiet ->
                        startLessonVoice(
                            courseId = screen.courseId,
                            lessonId = screen.lessonId,
                            replaceCurrent = true,
                            quietMode = quiet,
                            resume = true,
                        )
                    },
                    onReplaceWithEvaluation = {
                        replace(ZunoRoute.LessonEvaluation(screen.courseId, screen.lessonId))
                    },
                    onPop = { pop() },
                    modifier = screenModifier,
                )

                is ZunoRoute.LessonEvaluation -> LessonEvaluationRouteHost(
                    screen = screen,
                    zunoViewModel = zunoViewModel,
                    tts = tts,
                    toasts = toasts,
                    context = context,
                    language = language,
                    appLanguage = appLanguage,
                    activeTutor = activeTutor,
                    busy = busy,
                    onStartNextLesson = { nextLessonId ->
                        startLessonVoice(screen.courseId, nextLessonId, replaceCurrent = true)
                    },
                    onPracticeLesson = { resume, startFresh ->
                        startLessonVoice(
                            courseId = screen.courseId,
                            lessonId = screen.lessonId,
                            replaceCurrent = true,
                            resume = resume,
                            startFresh = startFresh,
                        )
                    },
                    onBackToCourse = {
                        val prev = backStack.getOrNull(backStack.lastIndex - 1)
                        if (prev == ZunoRoute.Course(screen.courseId)) {
                            pop()
                        } else {
                            replace(ZunoRoute.Course(screen.courseId))
                        }
                    },
                    modifier = screenModifier,
                )

                ZunoRoute.Vocabulary,
                is ZunoRoute.VocabularySprint,
                ZunoRoute.VocabularySprintEval,
                -> VocabularyRouteHost(
                    screen = screen,
                    zunoViewModel = zunoViewModel,
                    language = language,
                    appLanguage = appLanguage,
                    profile = profile,
                    activeTutor = activeTutor,
                    tts = tts,
                    toasts = toasts,
                    lastSprintResults = lastSprintResults,
                    onUpdateSprintResults = { lastSprintResults = it },
                    str = { resId, args -> str(resId, *args) },
                    navigate = ::navigate,
                    replace = ::replace,
                    openSection = ::openSection,
                    startFreeTalk = ::startFreeTalk,
                    pop = ::pop,
                    modifier = screenModifier,
                )

                ZunoRoute.Progress -> {
                    LaunchedEffect(Unit) { zunoViewModel.loadProgress() }
                    ProgressScreen(
                        languageName = language.displayName(appLanguage),
                        level = profile?.level ?: "B1",
                        streakDays = profile?.stats?.streakDays ?: 0,
                        progress = progressOverview,
                        onRetry = { zunoViewModel.loadProgress() },
                        onBack = ::pop,
                        onStartDrill = { withMicrophone(::startHomeCall) },
                        onLogGoal = { goal ->
                            when (goal.id) {
                                "vocab" -> navigate(ZunoRoute.Vocabulary)
                                "lessons" -> navigate(ZunoRoute.Courses)
                                else -> withMicrophone(::startHomeCall)
                            }
                        },
                        modifier = screenModifier,
                    )
                }

                ZunoRoute.Community -> {
                    LaunchedEffect(Unit) {
                        zunoViewModel.loadMessagesOverview(silent = true)
                        zunoViewModel.loadCommunityLeague()
                    }
                    val overview = messagesOverview.items
                    val userInitial = profile?.displayName?.take(1)?.uppercase()?.ifBlank { "Z" } ?: "Z"
                    CommunityScreen(
                        userName = profile?.displayName.orEmpty(),
                        userInitial = userInitial,
                        userImageUrl = profile?.imageUrl,
                        languageName = language.displayName(appLanguage),
                        level = profile?.level ?: "B1",
                        openToSpeak = overview?.openToSpeak ?: true,
                        partners = overview?.partners.orEmpty(),
                        onlineLearners = overview?.openSpeakers.orEmpty(),
                        league = leagueOverview,
                        onRetryLeague = { zunoViewModel.loadCommunityLeague() },
                        onToggleOpenToSpeak = { enabled ->
                            if (enabled) requestChatsNotificationsOnce()
                            zunoViewModel.toggleOpenToSpeak(enabled)
                        },
                        onTalkToPartner = { partner ->
                            zunoViewModel.openPeerChat(partner.id) { thread ->
                                navigate(ZunoRoute.PeerChat(thread.conversation.id, partner.id))
                            }
                        },
                        onInviteToTalk = { partner ->
                            withMicrophone {
                                runWithVoicePermissions {
                                    tts.stop()
                                    zunoViewModel.openPeerChat(partner.id) { thread ->
                                        zunoViewModel.startPeerCall(thread.conversation.id) { started ->
                                            activePeerCallId = started.call.id
                                            voiceMessageStart = 0
                                            callStartedAt = System.currentTimeMillis()
                                            callUsedVideo = false
                                            zunoViewModel.loadCoachPrompts(
                                                mode = "peer",
                                                targetLanguage = language.code,
                                                partnerName = partner.name,
                                            )
                                            viewModel.connectPeerCall(started.livekit, enableCamera = false)
                                            navigate(ZunoRoute.PeerCall(started.call.id, thread.conversation.id, partner.id))
                                        }
                                    }
                                }
                            }
                        },
                        onTogglePartner = { partner, add ->
                            zunoViewModel.togglePartner(partner.id, add) { added ->
                                toasts.show(
                                    ToastEvent(
                                        message = str(
                                            if (added) R.string.member_partner_added_toast else R.string.member_partner_removed_toast,
                                            partner.name,
                                        ),
                                        icon = ToastIcon.Check,
                                        actionLabel = str(R.string.common_undo),
                                        onAction = { zunoViewModel.togglePartner(partner.id, !added) },
                                    ),
                                )
                            }
                        },
                        onInviteClick = { openSection(ZunoRoute.Messages(MessagesFilter.People)) },
                        onOpenMessages = { openSection(ZunoRoute.Messages(MessagesFilter.People)) },
                        onBack = ::pop,
                        modifier = screenModifier,
                    )
                }

                ZunoRoute.LiveRooms,
                is ZunoRoute.CreateLiveRoom,
                is ZunoRoute.LiveRoomLobby,
                is ZunoRoute.SystemRoomDetail,
                is ZunoRoute.ActiveLiveRoom,
                -> LiveRoomsRouteHost(
                    screen = screen,
                    context = context,
                    zunoViewModel = zunoViewModel,
                    voiceViewModel = viewModel,
                    languages = languages,
                    language = language,
                    appLanguage = appLanguage,
                    profile = profile,
                    activeTutor = activeTutor,
                    tts = tts,
                    toasts = toasts,
                    busy = busy,
                    callStartedAt = callStartedAt,
                    voiceMessages = voiceMessages,
                    voiceMessageStart = voiceMessageStart,
                    isMuted = isMuted,
                    isCameraOn = isCameraOn,
                    isSpeakerOn = isSpeakerOn,
                    onSetActiveRoom = { roomId, startedAt ->
                        activeLiveRoomId = roomId
                        if (roomId != null) voiceMessageStart = 0
                        callStartedAt = startedAt
                    },
                    withMicrophone = ::withMicrophone,
                    runWithVoicePermissions = runWithVoicePermissions,
                    withCameraPermission = ::withCameraPermission,
                    startHomeCall = ::startHomeCall,
                    shareLink = ::shareLink,
                    navigate = ::navigate,
                    replace = ::replace,
                    pop = ::pop,
                    modifier = screenModifier,
                )
            }
            }
        }

    attachTarget?.let { key ->
        // Conversations get "Remind me to continue"; Home and builder drafts have no chat to come back to yet.
        val isConversation = key != HOME_DRAFT_KEY && key != TOPIC_DRAFT_KEY && key != ROLEPLAY_DRAFT_KEY
        ZunoAttachSheet(
            title = stringResource(
                if (key == TOPIC_DRAFT_KEY || key == ROLEPLAY_DRAFT_KEY) R.string.attach_title_material
                else R.string.attach_title_chat,
            ),
            onDismiss = { attachTarget = null },
            onCamera = { pick(::launchCamera) },
            onPhotos = { pick(::launchPhotos) },
            onFiles = { pick(::launchFiles) },
            onPasteLink = {
                attachTarget = null
                linkTarget = key
            },
            onRemind = if (isConversation) {
                {
                    attachTarget = null
                    customReminder = null
                    reminderTarget = key
                }
            } else {
                null
            },
        )
    }

    postCallCapture?.let { (durationLabel, candidates) ->
        PostCallSavePhrasesSheet(
            durationLabel = durationLabel,
            candidates = candidates,
            onSpeakPhrase = { phrase ->
                tts.speak(
                    text = phrase,
                    language = language.code,
                    nativeLanguage = appLanguage.code,
                    voiceKey = activeTutor.id,
                )
            },
            onSaveSelected = { picked ->
                postCallCapture = null
                zunoViewModel.captureVocabPhrases(
                    picked.map { (p, m, tag) -> Triple(p, m.takeIf { it.isNotBlank() }, tag) },
                ) { saved ->
                    toasts.show(ToastEvent(str(R.string.vocab_capture_saved_toast, saved.size), ToastIcon.Check))
                }
            },
            onDismiss = { postCallCapture = null },
        )
    }

    linkTarget?.let { key ->
        ZunoPasteLinkSheet(
            onDismiss = { linkTarget = null },
            onAdd = { url ->
                linkTarget = null
                zunoViewModel.addLink(key, url)
            },
        )
    }

    reminderTarget?.let { conversationId ->
        ZunoReminderSheet(
            options = remember(conversationId) { reminderOptions(localizedContext) },
            custom = customReminder,
            onPickTime = ::pickReminderTime,
            onDismiss = { reminderTarget = null },
            onSet = { option ->
                reminderTarget = null
                setReminder(conversationId, option)
            },
        )
    }

    renameTarget?.let { id ->
        val current = chats[id]?.conversation
        if (current == null) {
            renameTarget = null
        } else {
            ZunoInputDialog(
                title = stringResource(R.string.chat_rename_title),
                initialValue = current.title,
                confirmLabel = stringResource(R.string.common_save),
                onConfirm = { title ->
                    renameTarget = null
                    zunoViewModel.renameConversation(id, title) {
                        toasts.show(ToastEvent(str(R.string.chat_renamed_toast), ToastIcon.Check))
                    }
                },
                onDismiss = { renameTarget = null },
            )
        }
    }

    shareTarget?.let { id ->
        val current = chats[id]?.conversation
        ZunoShareSheet(
            isPublic = current?.public == true,
            shareUrl = current?.shareUrl,
            busy = shareBusy,
            onSelectPublic = { public ->
                shareBusy = true
                scope.launch {
                    runCatching { zunoViewModel.setShare(id, public) }
                    shareBusy = false
                }
            },
            onShare = { current?.shareUrl?.let(::shareLink) },
            onCopyLink = { current?.shareUrl?.let(::copyLink) },
            onDismiss = { shareTarget = null },
        )
    }

    reportTarget?.let { id ->
        ZunoReportSheet(
            busy = busy,
            onSubmit = { reason, details ->
                zunoViewModel.reportConversation(id, reason, details) {
                    reportTarget = null
                    toasts.show(ToastEvent(str(R.string.report_sent_toast), ToastIcon.Check))
                }
            },
            onDismiss = { reportTarget = null },
        )
    }

    topicShareTarget?.let { id ->
        val summary = topicDetails[id]?.summary ?: courses.items?.firstOrNull { it.id == id }
        val displayUrl = summary?.shareUrl?.removePrefix("https://")?.removePrefix("http://")
        val linkSub = if (displayUrl != null) {
            if ((summary.learnersCount) > 0) {
                "$displayUrl · ${str(R.string.courses_learners_count, summary.learnersCount)}"
            } else {
                displayUrl
            }
        } else {
            null
        }
        ZunoShareSheet(
            title = stringResource(R.string.courses_share_sheet_title),
            onlyMeDescription = stringResource(R.string.courses_settings_only_me_desc),
            publicTitle = stringResource(R.string.courses_settings_public_title),
            publicDescription = stringResource(R.string.courses_settings_public_desc),
            linkSubtitle = linkSub,
            isPublic = summary?.isPublic == true,
            shareUrl = summary?.shareUrl,
            busy = busy,
            onSelectPublic = { public -> zunoViewModel.setCourseShare(id, public) },
            onShare = { summary?.shareUrl?.let(::shareLink) },
            onCopyLink = { summary?.shareUrl?.let(::copyLink) },
            onDismiss = { topicShareTarget = null },
        )
    }

    roleplayShareTarget?.let { id ->
        val rp = roleplayDetails[id] ?: roleplays.items?.firstOrNull { it.id == id }
        val displayUrl = rp?.shareUrl?.removePrefix("https://")?.removePrefix("http://")
        val linkSub = if (displayUrl != null) {
            if ((rp.practicedCount) > 0) {
                "$displayUrl · ${str(R.string.roleplays_practiced_count, rp.practicedCount)}"
            } else {
                displayUrl
            }
        } else {
            null
        }
        ZunoShareSheet(
            title = stringResource(R.string.roleplays_share_sheet_title),
            onlyMeDescription = stringResource(R.string.courses_settings_only_me_desc),
            publicTitle = stringResource(R.string.courses_settings_public_title),
            publicDescription = stringResource(R.string.courses_settings_public_desc),
            linkSubtitle = linkSub,
            isPublic = rp?.isPublic == true,
            shareUrl = rp?.shareUrl,
            busy = busy,
            onSelectPublic = { public -> zunoViewModel.setRoleplayShare(id, public) },
            onShare = { rp?.shareUrl?.let(::shareLink) },
            onCopyLink = { rp?.shareUrl?.let(::copyLink) },
            onDismiss = { roleplayShareTarget = null },
        )
    }

    topicReportTarget?.let { id ->
        ZunoReportSheet(
            busy = busy,
            onSubmit = { reason, details ->
                zunoViewModel.reportCourse(id, reason, details) {
                    topicReportTarget = null
                    toasts.show(ToastEvent(str(R.string.report_sent_toast), ToastIcon.Check))
                }
            },
            onDismiss = { topicReportTarget = null },
        )
    }

    roleplayReportTarget?.let { id ->
        ZunoReportSheet(
            busy = busy,
            onSubmit = { reason, details ->
                zunoViewModel.reportRoleplay(id, reason, details) {
                    roleplayReportTarget = null
                    toasts.show(ToastEvent(str(R.string.report_sent_toast), ToastIcon.Check))
                }
            },
            onDismiss = { roleplayReportTarget = null },
        )
    }

    topicDeleteTarget?.let { id ->
        val summary = courses.items?.firstOrNull { it.id == id } ?: topicDetails[id]?.summary
        val actionLabel = stringResource(if (summary?.isUserOwned != false) R.string.common_delete else R.string.courses_menu_remove)
        ZunoDialog(
            title = "$actionLabel “${summary?.title.orEmpty()}”?",
            body = stringResource(R.string.chat_delete_body, summary?.title.orEmpty()),
            confirmLabel = actionLabel,
            destructive = true,
            onConfirm = {
                topicDeleteTarget = null
                zunoViewModel.deleteCourse(id)
                if (route is ZunoRoute.CourseSettings || route is ZunoRoute.Course) {
                    openSection(ZunoRoute.Courses)
                }
            },
            onDismiss = { topicDeleteTarget = null },
        )
    }

    roleplayDeleteTarget?.let { id ->
        val rp = roleplays.items?.firstOrNull { it.id == id } ?: roleplayDetails[id]
        val actionLabel = stringResource(if (rp?.isUserOwned != false) R.string.common_delete else R.string.courses_menu_remove)
        ZunoDialog(
            title = "$actionLabel “${rp?.title.orEmpty()}”?",
            body = stringResource(R.string.chat_delete_body, rp?.title.orEmpty()),
            confirmLabel = actionLabel,
            destructive = true,
            onConfirm = {
                roleplayDeleteTarget = null
                zunoViewModel.deleteRoleplay(id)
                if (route is ZunoRoute.RoleplaySettings) {
                    openSection(ZunoRoute.Roleplays)
                }
            },
            onDismiss = { roleplayDeleteTarget = null },
        )
    }

    if (showMicDialog) {
        ZunoDialog(
            title = stringResource(R.string.mic_dialog_title),
            body = stringResource(R.string.mic_dialog_body),
            confirmLabel = stringResource(R.string.mic_dialog_allow),
            dismissLabel = stringResource(R.string.common_not_now),
            onConfirm = {
                showMicDialog = false
                requestMicrophone()
            },
            onDismiss = {
                showMicDialog = false
                val declined = afterMicDeclined
                afterMicGranted = null
                afterMicDeclined = null
                declined?.invoke()
            },
        )
    }

    deleteTarget?.let { id ->
        val title = chats[id]?.conversation?.title.orEmpty()
        ZunoDialog(
            title = stringResource(R.string.chat_delete_title),
            body = stringResource(R.string.chat_delete_body, title),
            confirmLabel = stringResource(R.string.common_delete),
            destructive = true,
            onConfirm = {
                deleteTarget = null
                deleteChat(id)
            },
            onDismiss = { deleteTarget = null },
        )
    }

    scheduleSheet?.let { id ->
        val schedule = schedules.items?.firstOrNull { it.id == id }
        if (schedule == null) {
            scheduleSheet = null
        } else {
            ScheduleActionsSheet(
                schedule = schedule,
                onDismiss = { scheduleSheet = null },
                onStart = {
                    scheduleSheet = null
                    startScheduled(schedule)
                },
                onEdit = {
                    scheduleSheet = null
                    navigate(ZunoRoute.NewSchedule(schedule.id))
                },
                onSkip = {
                    scheduleSheet = null
                    zunoViewModel.skipNextSchedule(schedule.id) { updated ->
                        val next = updated.nextRunAtMillis
                        toasts.show(
                            ToastEvent(
                                if (next != null) {
                                    str(R.string.schedule_skipped_toast, ScheduleFormat.date(localizedContext, ScheduleFormat.localDate(next)))
                                } else {
                                    str(R.string.schedule_skipped_done_toast)
                                },
                                ToastIcon.Calendar,
                            ),
                        )
                    }
                },
                onDelete = {
                    scheduleSheet = null
                    scheduleDelete = schedule.id
                },
            )
        }
    }

    scheduleDelete?.let { id ->
        val title = schedules.items?.firstOrNull { it.id == id }?.title.orEmpty()
        ZunoDialog(
            title = stringResource(R.string.schedule_delete_title),
            body = stringResource(R.string.schedule_delete_body, title),
            confirmLabel = stringResource(R.string.common_delete),
            destructive = true,
            onConfirm = {
                scheduleDelete = null
                zunoViewModel.deleteSchedule(id) { toasts.show(ToastEvent(str(R.string.schedule_deleted_toast), ToastIcon.Trash)) }
            },
            onDismiss = { scheduleDelete = null },
        )
    }

    if (confirmSignOut) {
        ZunoDialog(
            title = stringResource(R.string.signout_title),
            body = stringResource(R.string.signout_body),
            confirmLabel = stringResource(R.string.settings_sign_out),
            destructive = true,
            onConfirm = {
                confirmSignOut = false
                signOutReason = SignOutReason.User
                authViewModel.signOut()
            },
            onDismiss = { confirmSignOut = false },
        )
    }

    if (confirmDeleteAccount) {
        ZunoDialog(
            title = stringResource(R.string.account_delete_title),
            body = stringResource(R.string.account_delete_body),
            confirmLabel = stringResource(R.string.common_delete),
            destructive = true,
            confirmLoading = busy,
            onConfirm = {
                zunoViewModel.deleteAccount {
                    confirmDeleteAccount = false
                    signOutReason = SignOutReason.Deleted
                    authViewModel.forgetSession()
                }
            },
            onDismiss = { confirmDeleteAccount = false },
        )
    }

    val activeUpdate = appUpdateInfo?.takeIf { it.hasUpdate }
    if (activeUpdate != null && route.isSignedInShell) {
        if (activeUpdate.required && route !is ZunoRoute.SettingsWhatsNew) {
            RequiredUpdateDialog(
                currentVersion = BuildConfig.VERSION_NAME,
                latestVersion = activeUpdate.latestVersion,
                onWhatsNew = { navigate(ZunoRoute.SettingsWhatsNew) },
                onUpdateNow = { openPlayStoreForUpdate(activeUpdate.storeUrl) },
            )
        } else if (!activeUpdate.required && route is ZunoRoute.Home && updateSheetDismissedVersion != activeUpdate.latestVersionCode) {
            AppUpdateSheet(
                update = activeUpdate,
                onUpdateNow = { openPlayStoreForUpdate(activeUpdate.storeUrl) },
                onDismiss = { zunoViewModel.dismissUpdateSheet(activeUpdate.latestVersionCode) },
            )
        }
    }

    viewing?.let { ZunoImageViewer(it, onDismiss = { viewing = null }) }

    explanation?.let { state ->
        ZunoDialog(
            title = stringResource(R.string.explain_title),
            confirmLabel = stringResource(R.string.common_got_it),
            onConfirm = { explanation = null },
            onDismiss = { explanation = null },
            showDismiss = false,
        ) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(ZunoSpace.s4)) {
                Text(
                    if (state.loaded) state.text.orEmpty() else stringResource(R.string.explain_thinking),
                    style = ZunoType.BodySmall,
                    color = ZunoColors.TextSecondary,
                )
            }
        }
    }

    ZunoToastHost(toasts)
    }
}

/** Live call → voice mode status. The mic stays open between turns, so an idle call still listens to the user. */
private fun voiceCallStatus(agentState: AgentState, isMuted: Boolean): VoiceCallStatus = when (agentState) {
    AgentState.DISCONNECTED, AgentState.CONNECTING -> VoiceCallStatus.Connecting
    AgentState.THINKING -> VoiceCallStatus.Thinking
    AgentState.SPEAKING -> VoiceCallStatus.Speaking
    AgentState.IDLE, AgentState.LISTENING -> if (isMuted) VoiceCallStatus.Muted else VoiceCallStatus.Listening
}

/** Keeps the listening orb gently alive while the learner is silent. */
private const val LISTENING_LEVEL_FLOOR = 0.12f

/** "New Free Talk · Just now", "Roleplay · 3 hours ago", … */
private fun sessionLabel(context: Context, conversation: Conversation): String {
    val age = System.currentTimeMillis() - conversation.createdAtMillis
    val kind = context.getString(
        when {
            conversation.levelCheck -> R.string.session_kind_level_check
            conversation.kind == ConversationKind.Roleplay -> R.string.session_kind_roleplay
            conversation.kind == ConversationKind.Lesson -> R.string.session_kind_lesson
            else -> R.string.session_kind_free_talk
        },
    )
    if (age < 5 * DateUtils.MINUTE_IN_MILLIS) return context.getString(R.string.session_label_new, kind)
    val relative = DateUtils.getRelativeTimeSpanString(
        conversation.createdAtMillis,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    )
    return "$kind · $relative"
}

/** The learning language's name in the app language, outside composition. */
internal fun LearningLanguage.displayName(context: Context, appLanguage: AppLanguage): String {
    val locale = Locale.forLanguageTag(appLanguage.bcp47)
    return Locale.forLanguageTag(code).getDisplayLanguage(locale)
        .takeIf { it.isNotBlank() && it != code }
        ?.replaceFirstChar { if (it.isLowerCase()) it.titlecase(locale) else it.toString() }
        ?: englishName
}

private data class ExplanationState(val source: String, val text: String?, val loaded: Boolean = false)

private fun timeLabel(context: Context, millis: Long): String = DateFormat.getTimeFormat(context).format(Date(millis))

private fun atTime(dayOffset: Int, hour: Int, minute: Int = 0): Long = Calendar.getInstance().apply {
    add(Calendar.DAY_OF_YEAR, dayOffset)
    set(Calendar.HOUR_OF_DAY, hour)
    set(Calendar.MINUTE, minute)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

/** Quick reminder times: in an hour, tonight at 9 (while it's at least an hour away) and tomorrow at 8. */
private fun reminderOptions(context: Context): List<ReminderOption> {
    val now = System.currentTimeMillis()
    val tonight = atTime(0, 21)
    val tomorrow = atTime(1, 8)
    return buildList {
        val inAnHour = context.getString(R.string.reminder_in_one_hour)
        add(ReminderOption(inAnHour, inAnHour, now + DateUtils.HOUR_IN_MILLIS))
        if (tonight - now >= DateUtils.HOUR_IN_MILLIS) {
            val time = timeLabel(context, tonight)
            add(ReminderOption(context.getString(R.string.reminder_tonight_chip, time), context.getString(R.string.reminder_tonight, time), tonight, isTonight = true))
        }
        val time = timeLabel(context, tomorrow)
        add(ReminderOption(context.getString(R.string.reminder_tomorrow_chip, time), context.getString(R.string.reminder_tomorrow, time), tomorrow))
    }
}

/** The next [hour]:[minute] — today if it's still ahead, otherwise tomorrow. */
private fun customReminderOption(context: Context, hour: Int, minute: Int): ReminderOption {
    val today = atTime(0, hour, minute)
    val isToday = today > System.currentTimeMillis()
    val at = if (isToday) today else atTime(1, hour, minute)
    val time = timeLabel(context, at)
    return if (isToday) {
        ReminderOption(context.getString(R.string.reminder_today_chip, time), context.getString(R.string.reminder_today, time), at, icon = R.drawable.zuno_ic_clock_small)
    } else {
        ReminderOption(context.getString(R.string.reminder_tomorrow_chip, time), context.getString(R.string.reminder_tomorrow, time), at, icon = R.drawable.zuno_ic_clock_small)
    }
}

/** Reads, downsizes (max 1024px) and re-encodes a picked photo as JPEG for the avatar upload. */
private fun compressAvatar(context: Context, uri: Uri): File? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    val largest = maxOf(bounds.outWidth, bounds.outHeight).takeIf { it > 0 } ?: return null
    var sample = 1
    while (largest / (sample * 2) >= 1024) sample *= 2
    val decoded = context.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: return null
    val scale = 1024f / maxOf(decoded.width, decoded.height)
    val bitmap = if (scale < 1f) {
        Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt(), (decoded.height * scale).toInt(), true)
    } else {
        decoded
    }
    // Centre-crop to a square so the round avatar isn't distorted.
    val side = minOf(bitmap.width, bitmap.height)
    val square = Bitmap.createBitmap(bitmap, (bitmap.width - side) / 2, (bitmap.height - side) / 2, side, side)
    val file = File(context.cacheDir, "avatar-${System.currentTimeMillis()}.jpg")
    file.outputStream().use { square.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    file
}.getOrNull()

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/**
 * Calm dark-canvas hold/retry surface shown whenever the user is signed in but `/api/me` has not
 * resolved yet (or failed transiently), preventing any flash of [HomeScreen] before onboarding state is known.
 */
@Composable
private fun AccountGateHoldScreen(
    failedMessage: String?,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = ZunoSpace.s32),
        contentAlignment = Alignment.Center,
    ) {
        if (failedMessage == null) {
            ZunoSpinner(size = 24.dp, color = ZunoColors.TextPrimary)
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
            ) {
                Text(
                    text = stringResource(R.string.auth_account_load_error_title),
                    style = ZunoType.TitleMedium,
                    color = ZunoColors.TextPrimary,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = failedMessage.ifBlank { stringResource(R.string.auth_account_load_error_body) },
                    style = ZunoType.BodySmall,
                    color = ZunoColors.TextSecondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(ZunoSpace.s8))
                ZunoButton(
                    label = stringResource(R.string.common_try_again),
                    onClick = onRetry,
                    size = ZunoButtonSize.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
                ZunoButton(
                    label = stringResource(R.string.settings_sign_out),
                    onClick = onSignOut,
                    variant = ZunoButtonVariant.Ghost,
                    size = ZunoButtonSize.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
