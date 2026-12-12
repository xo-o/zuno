package com.zuno.ai.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.play.core.appupdate.AppUpdateInfo as PlayAppUpdateInfo
import com.zuno.ai.BuildConfig
import com.zuno.ai.auth.SessionTokenStore
import com.zuno.ai.data.ApiException
import com.zuno.ai.data.AppLanguage
import com.zuno.ai.data.AppUpdateCheckOutcome
import com.zuno.ai.data.AppUpdateInfo
import com.zuno.ai.data.AppUpdateResolver
import com.zuno.ai.data.PlayUpdateChecker
import com.zuno.ai.data.Attachment
import com.zuno.ai.data.AttachmentFiles
import com.zuno.ai.data.AttachmentKind
import com.zuno.ai.data.AttachmentStatus
import com.zuno.ai.data.BuilderTurnMessage
import com.zuno.ai.data.MessagesOverview
import com.zuno.ai.data.CoachPrompts
import com.zuno.ai.data.ConversationKind
import com.zuno.ai.data.DiscoverRoleplay
import com.zuno.ai.data.DiscoverRoleplaysResult
import com.zuno.ai.data.DiscoverCourse
import com.zuno.ai.data.DiscoverCoursesResult
import com.zuno.ai.data.DraftStore
import com.zuno.ai.data.ExplainMessageResult
import com.zuno.ai.data.JoinLiveRoomResult
import com.zuno.ai.data.JoinPeerCallResult
import com.zuno.ai.data.LeagueOverview
import com.zuno.ai.data.LessonStageUi
import com.zuno.ai.data.LiveRoom
import com.zuno.ai.data.LiveRoomsBrowse
import com.zuno.ai.data.MaterialPart
import com.zuno.ai.data.PeerConversationThread
import com.zuno.ai.data.PeerMessage
import com.zuno.ai.data.PreparedFile
import com.zuno.ai.data.PresenceEvent
import com.zuno.ai.data.PresenceSocketClient
import com.zuno.ai.data.PrivacySettings
import com.zuno.ai.data.ProgressOverview
import com.zuno.ai.data.RoleplayDraft
import com.zuno.ai.data.RoleplaySessionTicket
import com.zuno.ai.data.RoleplayShareResult
import com.zuno.ai.data.TypingHintAnnotation
import com.zuno.ai.data.SavedDraftAttachment
import com.zuno.ai.data.StartPeerCallResult
import com.zuno.ai.data.SystemNotificationItem
import com.zuno.ai.data.VocabLibrary
import com.zuno.ai.data.VocabPhrase
import com.zuno.ai.data.VocabPreview
import com.zuno.ai.data.VoiceNoteUi
import com.zuno.ai.data.normalizeVocabPhraseKey
import com.zuno.ai.data.WordLookupResult
import com.zuno.ai.data.Conversation
import com.zuno.ai.data.ConversationThread
import com.zuno.ai.data.Message
import com.zuno.ai.data.Profile
import com.zuno.ai.data.RecentSession
import com.zuno.ai.data.Roleplay
import com.zuno.ai.data.LearningLanguage
import com.zuno.ai.data.LearningLanguages
import com.zuno.ai.data.LessonEvaluation
import com.zuno.ai.data.LessonSessionTicket
import com.zuno.ai.data.NotificationPrefs
import com.zuno.ai.data.OnboardingCompleteResult
import com.zuno.ai.data.OnboardingTurnResult
import com.zuno.ai.data.Preferences
import com.zuno.ai.data.RecommendedCourse
import com.zuno.ai.data.ReportReason
import com.zuno.ai.data.Schedule
import com.zuno.ai.data.ScheduleDraft
import com.zuno.ai.data.ScheduleTargets
import com.zuno.ai.data.CourseDetail
import com.zuno.ai.data.CourseDraft
import com.zuno.ai.data.CourseShareResult
import com.zuno.ai.data.CourseSummary
import com.zuno.ai.data.ZunoApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A list loaded from the API. [items] is null until the first successful load. */
data class Loadable<T>(val items: T? = null, val loading: Boolean = false, val error: String? = null)

/** Lifecycle of the signed-in learner's profile (`/api/me`), used as the single source of truth for post-auth routing. */
sealed interface ProfileSyncState {
    data object Idle : ProfileSyncState
    data object Loading : ProfileSyncState
    data class Ready(val profile: Profile) : ProfileSyncState
    data class Failed(val message: String) : ProfileSyncState
}

data class ChatState(
    val conversation: Conversation,
    val messages: List<Message>,
    /** Learner text sent but not yet answered — rendered as an optimistic bubble. */
    val pendingText: String? = null,
    /** Attachments sent with [pendingText], shown from their local previews until the reply lands. */
    val pendingAttachments: List<DraftAttachment> = emptyList(),
    /** Learner pronunciation voice note currently being uploaded/evaluated (AI Friend Chat only). */
    val pendingVoiceNote: VoiceNoteUi? = null,
    /** Normalized saved vocabulary phrases hydrated from backend for instant `✓ Saved` pills. */
    val savedNormalizedPhrases: Set<String> = emptySet(),
    /** True while this thread exists only in local memory (lazy draft); persisted atomically on first message, voice note, or call. */
    val isDraft: Boolean = false,
    val error: String? = null,
)

sealed interface DraftUploadState {
    data object Preparing : DraftUploadState
    data class Uploading(val progress: Float) : DraftUploadState
    /** Uploaded; the server is reading the file. */
    data object Processing : DraftUploadState
    data object Ready : DraftUploadState
    data class Failed(val reason: String) : DraftUploadState
}

/** A file or link added in the composer (or as topic material), not yet sent. */
data class DraftAttachment(
    val localId: String,
    val source: Uri,
    val name: String,
    val mimeType: String = "",
    val sizeBytes: Long = 0,
    val isImage: Boolean = false,
    /** Thumbnail until the message is sent: the local file, or a signed URL for restored drafts. */
    val preview: Uri? = null,
    val state: DraftUploadState = DraftUploadState.Preparing,
    val serverId: String? = null,
    /** Pasted article or video link; [url] is its address. */
    val isLink: Boolean = false,
    val url: String? = null,
    val pageCount: Int? = null,
    val sectionCount: Int? = null,
    /** Already sent in a chat and reused as topic material — never deleted from the server. */
    val borrowed: Boolean = false,
    internal val file: PreparedFile? = null,
)

/** Draft key for the Home composer, which has no conversation yet. */
const val HOME_DRAFT_KEY = "home"

/** Draft key for learning material on the New topic screen. */
const val TOPIC_DRAFT_KEY = "topic-new"

/** Draft key for context attachments on the New roleplay screen. */
const val ROLEPLAY_DRAFT_KEY = "roleplay-new"

data class CourseBuilderState(
    val turns: List<BuilderTurnMessage> = emptyList(),
    val draft: CourseDraft? = null,
    val sending: Boolean = false,
    val attachmentIds: List<String> = emptyList(),
    val error: String? = null,
)

data class RoleplayBuilderState(
    val turns: List<BuilderTurnMessage> = emptyList(),
    val draft: RoleplayDraft? = null,
    val sending: Boolean = false,
    val attachmentIds: List<String> = emptyList(),
    val error: String? = null,
)

/** "Found in your material" for the New topic screen. [parts] is null until analysed. */
data class MaterialAnalysis(
    val attachmentIds: List<String> = emptyList(),
    val parts: List<MaterialPart>? = null,
    val selected: Set<String> = emptySet(),
    val loading: Boolean = false,
)

class ZunoViewModel(application: Application) : AndroidViewModel(application) {

    private val tokenStore = SessionTokenStore(application)
    private val api = ZunoApi(tokenProvider = tokenStore::read, appContext = application.applicationContext)
    private val presenceSocket = PresenceSocketClient(tokenProvider = tokenStore::read, scope = viewModelScope)
    private val draftStore = DraftStore(application)

    val isPresenceConnected: StateFlow<Boolean> = presenceSocket.isConnected

    init {
        viewModelScope.launch {
            presenceSocket.events.collect { event ->
                applyPresenceEvent(event)
            }
        }
    }

    private val _profile = MutableStateFlow<Profile?>(null)
    val profile: StateFlow<Profile?> = _profile.asStateFlow()

    private val _profileSyncState = MutableStateFlow<ProfileSyncState>(ProfileSyncState.Idle)
    val profileSyncState: StateFlow<ProfileSyncState> = _profileSyncState.asStateFlow()
    private var profileJob: Job? = null

    private fun setLoadedProfile(profile: Profile) {
        _profile.value = profile
        _profileSyncState.value = ProfileSyncState.Ready(profile)
    }

    private fun updateLoadedProfile(transform: (Profile) -> Profile) {
        val current = _profile.value ?: return
        setLoadedProfile(transform(current))
    }

    private val _recent = MutableStateFlow<List<RecentSession>>(emptyList())
    val recent: StateFlow<List<RecentSession>> = _recent.asStateFlow()

    private val _courses = MutableStateFlow(Loadable<List<CourseSummary>>())
    val courses: StateFlow<Loadable<List<CourseSummary>>> = _courses.asStateFlow()

    private val _topicDetails = MutableStateFlow<Map<String, CourseDetail>>(emptyMap())
    val topicDetails: StateFlow<Map<String, CourseDetail>> = _topicDetails.asStateFlow()

    private val _lessonEvaluations = MutableStateFlow<Map<String, LessonEvaluation>>(emptyMap())
    val lessonEvaluations: StateFlow<Map<String, LessonEvaluation>> = _lessonEvaluations.asStateFlow()

    private val _savedVocabPhrases = MutableStateFlow<Set<String>>(emptySet())
    val savedVocabPhrases: StateFlow<Set<String>> = _savedVocabPhrases.asStateFlow()

    private val _roleplays = MutableStateFlow(Loadable<List<Roleplay>>())
    val roleplays: StateFlow<Loadable<List<Roleplay>>> = _roleplays.asStateFlow()

    private val _roleplayDetails = MutableStateFlow<Map<String, Roleplay>>(emptyMap())
    val roleplayDetails: StateFlow<Map<String, Roleplay>> = _roleplayDetails.asStateFlow()

    private val _discoverCourses = MutableStateFlow(Loadable<DiscoverCoursesResult>())
    val discoverCourses: StateFlow<Loadable<DiscoverCoursesResult>> = _discoverCourses.asStateFlow()

    private val _previewTopics = MutableStateFlow<Map<String, Loadable<DiscoverCourse>>>(emptyMap())
    val previewTopics: StateFlow<Map<String, Loadable<DiscoverCourse>>> = _previewTopics.asStateFlow()

    private val _discoverRoleplays = MutableStateFlow(Loadable<DiscoverRoleplaysResult>())
    val discoverRoleplays: StateFlow<Loadable<DiscoverRoleplaysResult>> = _discoverRoleplays.asStateFlow()

    private val _previewRoleplays = MutableStateFlow<Map<String, Loadable<DiscoverRoleplay>>>(emptyMap())
    val previewRoleplays: StateFlow<Map<String, Loadable<DiscoverRoleplay>>> = _previewRoleplays.asStateFlow()

    private val _courseBuilder = MutableStateFlow(CourseBuilderState())
    val courseBuilder: StateFlow<CourseBuilderState> = _courseBuilder.asStateFlow()

    private val _roleplayBuilder = MutableStateFlow(RoleplayBuilderState())
    val roleplayBuilder: StateFlow<RoleplayBuilderState> = _roleplayBuilder.asStateFlow()

    private val _chats = MutableStateFlow<Map<String, ChatState>>(emptyMap())
    val chats: StateFlow<Map<String, ChatState>> = _chats.asStateFlow()

    private val _messagesOverview = MutableStateFlow(Loadable<MessagesOverview>())
    val messagesOverview: StateFlow<Loadable<MessagesOverview>> = _messagesOverview.asStateFlow()

    private val _peerChats = MutableStateFlow<Map<String, PeerConversationThread>>(emptyMap())
    val peerChats: StateFlow<Map<String, PeerConversationThread>> = _peerChats.asStateFlow()

    private val _coachPrompts = MutableStateFlow(CoachPrompts())
    val coachPrompts: StateFlow<CoachPrompts> = _coachPrompts.asStateFlow()

    private val _vocabLibrary = MutableStateFlow(Loadable<VocabLibrary>())
    val vocabLibrary: StateFlow<Loadable<VocabLibrary>> = _vocabLibrary.asStateFlow()

    private val _liveRooms = MutableStateFlow(Loadable<LiveRoomsBrowse>())
    val liveRooms: StateFlow<Loadable<LiveRoomsBrowse>> = _liveRooms.asStateFlow()

    private val _activeLiveRoom = MutableStateFlow<LiveRoom?>(null)
    val activeLiveRoom: StateFlow<LiveRoom?> = _activeLiveRoom.asStateFlow()

    private val _progressOverview = MutableStateFlow(Loadable<ProgressOverview>())
    val progressOverview: StateFlow<Loadable<ProgressOverview>> = _progressOverview.asStateFlow()

    private val _leagueOverview = MutableStateFlow(Loadable<LeagueOverview>())
    val leagueOverview: StateFlow<Loadable<LeagueOverview>> = _leagueOverview.asStateFlow()

    private val _privacySettings = MutableStateFlow<PrivacySettings?>(null)
    val privacySettings: StateFlow<PrivacySettings?> = _privacySettings.asStateFlow()

    private val notifPrefsStore = application.getSharedPreferences(NOTIF_INBOX_PREFS, Context.MODE_PRIVATE)

    private val _appUpdateInfo = MutableStateFlow<AppUpdateInfo?>(null)
    val appUpdateInfo: StateFlow<AppUpdateInfo?> = _appUpdateInfo.asStateFlow()
    private var latestPlayUpdateInfo: PlayAppUpdateInfo? = null

    private val _readNotificationIds = MutableStateFlow<Set<String>>(
        notifPrefsStore.getStringSet(KEY_READ_IDS, emptySet()).orEmpty().toSet(),
    )
    val readNotificationIds: StateFlow<Set<String>> = _readNotificationIds.asStateFlow()

    private val _pushNotifications = MutableStateFlow<List<SystemNotificationItem>>(emptyList())
    val pushNotifications: StateFlow<List<SystemNotificationItem>> = _pushNotifications.asStateFlow()

    private val _updateSheetDismissedVersion = MutableStateFlow<Int?>(
        notifPrefsStore.getInt(KEY_DISMISSED_UPDATE_CODE, -1).takeIf { it > 0 },
    )
    val updateSheetDismissedVersion: StateFlow<Int?> = _updateSheetDismissedVersion.asStateFlow()

    /** True while a create/open request that leads to navigation is running. */
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _typingHint = MutableStateFlow<String?>(null)
    val typingHint: StateFlow<String?> = _typingHint.asStateFlow()
    private val _typingHintAnnotations = MutableStateFlow<List<TypingHintAnnotation>>(emptyList())
    val typingHintAnnotations: StateFlow<List<TypingHintAnnotation>> = _typingHintAnnotations.asStateFlow()
    private var hintJob: Job? = null
    private var lastHintedDraft: String? = null
    private var currentDraftText: String = ""

    /** Composer attachments per conversation id (or [HOME_DRAFT_KEY]). */
    private val _drafts = MutableStateFlow<Map<String, List<DraftAttachment>>>(emptyMap())
    val drafts: StateFlow<Map<String, List<DraftAttachment>>> = _drafts.asStateFlow()
    private val uploadJobs = mutableMapOf<String, Job>()
    private val transcriptSaveJobs = mutableMapOf<String, Job>()
    private val restoredDrafts = mutableSetOf<String>()

    /** Learning languages from the server; starts with the bundled copy. */
    private val _languages = MutableStateFlow(LearningLanguages.bundled)
    val languages: StateFlow<List<LearningLanguage>> = _languages.asStateFlow()

    private val _notificationPrefs = MutableStateFlow<NotificationPrefs?>(null)
    val notificationPrefs: StateFlow<NotificationPrefs?> = _notificationPrefs.asStateFlow()

    private val _schedules = MutableStateFlow(Loadable<List<Schedule>>())
    val schedules: StateFlow<Loadable<List<Schedule>>> = _schedules.asStateFlow()

    private val _scheduleTargets = MutableStateFlow(Loadable<ScheduleTargets>())
    val scheduleTargets: StateFlow<Loadable<ScheduleTargets>> = _scheduleTargets.asStateFlow()

    private val _materialAnalysis = MutableStateFlow(MaterialAnalysis())
    val materialAnalysis: StateFlow<MaterialAnalysis> = _materialAnalysis.asStateFlow()
    private var analysisJob: Job? = null

    init {
        // Ready attachments are saved with the conversation's draft, so they survive the app being closed.
        viewModelScope.launch {
            var saved = emptyMap<String, List<SavedDraftAttachment>>()
            _drafts.collect { drafts ->
                val next = drafts
                    .filterKeys { it != TOPIC_DRAFT_KEY && it != ROLEPLAY_DRAFT_KEY }
                    .mapValues { (_, list) -> list.mapNotNull { it.toSaved() } }
                (saved.keys - next.keys).forEach { draftStore.saveAttachments(it, emptyList()) }
                next.forEach { (key, list) -> if (saved[key] != list) draftStore.saveAttachments(key, list) }
                saved = next
            }
        }
    }

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    /** One-off user-facing messages (errors, confirmations). */
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionExpired: SharedFlow<Unit> = _sessionExpired.asSharedFlow()

    private val _levelAssessed = MutableSharedFlow<String>(extraBufferCapacity = 1)
    /** A level check finished with this CEFR level. */
    val levelAssessed: SharedFlow<String> = _levelAssessed.asSharedFlow()

    // ── Notifications ───────────────────────────────────────────────────────

    fun loadNotificationPrefs() = launchSafely { _notificationPrefs.value = api.notificationPrefs() }

    /** Optimistic; rolls back on failure. Always reports the device's time zone along with the change. */
    fun updateNotificationPrefs(transform: (NotificationPrefs) -> NotificationPrefs) {
        val previous = _notificationPrefs.value ?: return
        val timezone = java.util.TimeZone.getDefault().id
        val next = transform(previous).copy(timezone = timezone)
        _notificationPrefs.value = next
        val fields = buildMap<String, Any> {
            put("timezone", timezone)
            if (next.dailyReminder != previous.dailyReminder) put("dailyReminder", next.dailyReminder)
            if (next.reminderTime != previous.reminderTime) put("reminderTime", next.reminderTime)
            if (next.scheduledSessions != previous.scheduledSessions) put("scheduledSessions", next.scheduledSessions)
            if (next.progressMilestones != previous.progressMilestones) put("progressMilestones", next.progressMilestones)
            if (next.newContent != previous.newContent) put("newContent", next.newContent)
            if (next.weeklySummaryEmail != previous.weeklySummaryEmail) put("weeklySummaryEmail", next.weeklySummaryEmail)
            if (next.productNewsEmail != previous.productNewsEmail) put("productNewsEmail", next.productNewsEmail)
        }
        viewModelScope.launch {
            try {
                _notificationPrefs.value = api.updateNotificationPrefs(fields)
            } catch (e: ApiException) {
                handleAuth(e)
                _notificationPrefs.value = previous
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    // ── Scheduled sessions ──────────────────────────────────────────────────

    fun loadSchedules() {
        _schedules.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                _schedules.value = Loadable(api.schedules())
            } catch (e: ApiException) {
                handleAuth(e)
                _schedules.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun loadScheduleTargets() {
        _scheduleTargets.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                _scheduleTargets.value = Loadable(api.scheduleTargets())
            } catch (e: ApiException) {
                handleAuth(e)
                _scheduleTargets.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    /** Creates ([editingId] null) or updates a schedule, then reports the saved row. */
    fun saveSchedule(editingId: String?, draft: ScheduleDraft, onSaved: (Schedule) -> Unit) = runBusy {
        val saved = if (editingId == null) api.createSchedule(draft) else api.updateSchedule(editingId, draft)
        _schedules.update { state ->
            val others = state.items.orEmpty().filterNot { it.id == saved.id }
            state.copy(items = (others + saved).sortedWith(compareBy(nullsLast()) { it.nextRunAtMillis }))
        }
        onSaved(saved)
    }

    fun deleteSchedule(id: String, onDeleted: () -> Unit = {}) {
        val previous = _schedules.value
        _schedules.update { state -> state.copy(items = state.items?.filterNot { it.id == id }) }
        viewModelScope.launch {
            try {
                api.deleteSchedule(id)
                onDeleted()
            } catch (e: ApiException) {
                handleAuth(e)
                _schedules.value = previous
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    fun skipNextSchedule(id: String, onSkipped: (Schedule) -> Unit) = launchSafely {
        val updated = api.skipNextSchedule(id)
        _schedules.update { state ->
            state.copy(items = state.items?.map { if (it.id == id) updated else it }?.sortedWith(compareBy(nullsLast()) { it.nextRunAtMillis }))
        }
        onSkipped(updated)
    }

    fun snoozeSchedule(id: String, minutes: Int = 10) = launchSafely(silent = true) { api.snoozeSchedule(id, minutes) }

    /** Start now: opens the schedule's lesson or roleplay. */
    fun startSchedule(id: String, onOpened: (Conversation) -> Unit) = runBusy {
        val thread = api.startSchedule(id)
        cacheThread(thread)
        refreshRecent()
        onOpened(thread.conversation)
    }

    // ── Account ─────────────────────────────────────────────────────────────

    /** Change photo: [file] is a compressed JPEG. */
    fun uploadAvatar(file: java.io.File, onDone: (Boolean) -> Unit) = viewModelScope.launch {
        try {
            val url = api.uploadAvatar(file, "image/jpeg")
            updateLoadedProfile { it.copy(imageUrl = url) }
            onDone(true)
        } catch (e: ApiException) {
            handleAuth(e)
            if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            onDone(false)
        } finally {
            file.delete()
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) = runBusy {
        api.deleteAccount()
        onDeleted()
    }

    /** Loads everything the signed-in shell needs (drawer + home). */
    fun refreshAccount() {
        profileJob?.cancel()
        if (_profile.value == null) {
            _profileSyncState.value = ProfileSyncState.Loading
        }
        profileJob = viewModelScope.launch {
            val delaysMs = longArrayOf(350L, 800L)
            var attempt = 0
            while (true) {
                try {
                    setLoadedProfile(api.profile())
                    break
                } catch (e: ApiException) {
                    handleAuth(e)
                    if (e.unauthorized) break
                    if (_profile.value == null && attempt < delaysMs.size) {
                        delay(delaysMs[attempt++])
                        continue
                    }
                    if (_profile.value == null) {
                        _profileSyncState.value = ProfileSyncState.Failed(
                            e.message ?: "Check your connection and try again."
                        )
                    } else {
                        e.message?.let { _messages.tryEmit(it) }
                    }
                    break
                }
            }
        }
        refreshRecent()
        loadLanguages()
        checkForAppUpdate()
    }

    suspend fun parseOnboardingTurn(
        step: String,
        answer: String,
        chips: List<String> = emptyList(),
        targetLanguage: String? = null,
        nativeLanguage: String? = null,
    ): OnboardingTurnResult = try {
        api.parseOnboardingTurn(step, answer, chips, targetLanguage, nativeLanguage)
    } catch (e: ApiException) {
        handleAuth(e)
        throw e
    }

    suspend fun completeOnboarding(
        name: String?,
        targetLanguage: String,
        nativeLanguage: String,
        accent: String?,
        level: String,
        focus: String,
        interests: List<String>,
        goalNote: String?,
    ): OnboardingCompleteResult = try {
        val res = api.completeOnboarding(
            name = name,
            targetLanguage = targetLanguage,
            nativeLanguage = nativeLanguage,
            accent = accent,
            level = level,
            focus = focus,
            interests = interests,
            goalNote = goalNote,
        )
        setLoadedProfile(res.profile)
        cacheCourse(res.starterCourse)
        _courses.update { state ->
            val existing = state.items.orEmpty().filterNot { it.id == res.starterCourse.summary.id }
            state.copy(items = listOf(res.starterCourse.summary) + existing, loading = false, error = null)
        }
        res
    } catch (e: ApiException) {
        handleAuth(e)
        throw e
    }

    /** Creates a full 5-lesson topic from a personalized onboarding recommendation blueprint. */
    fun createCourseFromRecommendation(rec: RecommendedCourse, onCreated: (CourseDetail) -> Unit) = runBusy {
        val topic = api.createCourse(prompt = rec.prompt, recommendationId = rec.id)
        cacheCourse(topic)
        _courses.update { state ->
            val others = state.items.orEmpty().filterNot { it.id == topic.summary.id }
            state.copy(items = listOf(topic.summary) + others)
        }
        updateLoadedProfile { current ->
            current.copy(recommendedCourses = current.recommendedCourses.filterNot { it.id == rec.id })
        }
        refreshRecent()
        onCreated(topic)
    }

    fun readSessionToken(): String? = tokenStore.read()

    fun loadLanguages() = launchSafely(silent = true) {
        val list = api.languages()
        if (list.isNotEmpty()) _languages.value = list
    }

    fun refreshRecent() = launchSafely(silent = true) { _recent.value = api.recentSessions() }

    fun clear() {
        presenceSocket.disconnect()
        profileJob?.cancel()
        profileJob = null
        _profile.value = null
        _profileSyncState.value = ProfileSyncState.Idle
        _notificationPrefs.value = null
        _schedules.value = Loadable()
        _scheduleTargets.value = Loadable()
        _recent.value = emptyList()
        _courses.value = Loadable()
        _topicDetails.value = emptyMap()
        _lessonEvaluations.value = emptyMap()
        _roleplays.value = Loadable()
        _roleplayDetails.value = emptyMap()
        _discoverCourses.value = Loadable()
        _previewTopics.value = emptyMap()
        _discoverRoleplays.value = Loadable()
        _previewRoleplays.value = emptyMap()
        _courseBuilder.value = CourseBuilderState()
        _roleplayBuilder.value = RoleplayBuilderState()
        _chats.value = emptyMap()
        _messagesOverview.value = Loadable()
        _peerChats.value = emptyMap()
        _coachPrompts.value = CoachPrompts()
        _vocabLibrary.value = Loadable()
        _liveRooms.value = Loadable()
        _activeLiveRoom.value = null
        _progressOverview.value = Loadable()
        _leagueOverview.value = Loadable()
        _privacySettings.value = null
        _typingHint.value = null
        _typingHintAnnotations.value = emptyList()
        _savedVocabPhrases.value = emptySet()
        uploadJobs.values.forEach { it.cancel() }
        uploadJobs.clear()
        transcriptSaveJobs.values.forEach { it.cancel() }
        transcriptSaveJobs.clear()
        _drafts.value.values.flatten().forEach { it.file?.file?.delete() }
        _drafts.value = emptyMap()
        restoredDrafts.clear()
        draftStore.clear()
        analysisJob?.cancel()
        _materialAnalysis.value = MaterialAnalysis()
    }

    fun updateProfile(
        level: String? = null,
        name: String? = null,
        appLanguage: AppLanguage? = null,
        accent: String? = null,
        interests: List<String>? = null,
    ) {
        val fields = buildMap<String, Any> {
            level?.let { put("level", it) }
            name?.let { put("name", it) }
            appLanguage?.let { put("nativeLanguage", it.code) }
            accent?.let { put("accent", it) }
            interests?.let { put("interests", org.json.JSONArray(it)) }
        }
        if (fields.isEmpty()) return
        // Optimistic: the settings screens reflect the change right away.
        val previous = _profile.value
        updateLoadedProfile { current ->
            current.copy(
                level = level ?: current.level,
                name = name ?: current.name,
                appLanguage = appLanguage ?: current.appLanguage,
                accent = accent ?: current.accent,
                interests = interests ?: current.interests,
                levelChecked = current.levelChecked || level != null,
            )
        }
        viewModelScope.launch {
            try {
                setLoadedProfile(api.updateProfile(fields))
                if (appLanguage != null) {
                    _typingHint.value = null
                    _typingHintAnnotations.value = emptyList()
                }
            } catch (e: ApiException) {
                handleAuth(e)
                if (previous != null) setLoadedProfile(previous)
                if (!e.unauthorized && appLanguage == null) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    /** Preferences & learning goals (server-backed, read by the tutor). Optimistic with rollback. */
    fun updatePreferences(transform: (Preferences) -> Preferences) {
        val previous = _profile.value ?: return
        val rawNext = transform(previous.preferences)
        val next = if (rawNext.explanationLanguage != previous.preferences.explanationLanguage) {
            rawNext.copy(
                teachInTarget = (rawNext.explanationLanguage ?: previous.appLanguage.code) == previous.targetLanguage,
            )
        } else {
            rawNext
        }
        if (next == previous.preferences) return
        setLoadedProfile(previous.copy(preferences = next))
        val fields = buildMap<String, Any> {
            val old = previous.preferences
            if (next.tutorId != old.tutorId) put("tutorId", next.tutorId)
            if (next.tutorVoice != old.tutorVoice) put("tutorVoice", next.tutorVoice)
            if (next.teachingStyle != old.teachingStyle) put("teachingStyle", next.teachingStyle)
            if (next.strictMode != old.strictMode) put("strictMode", next.strictMode)
            if (next.handsFree != old.handsFree) put("handsFree", next.handsFree)
            if (next.suggestReplies != old.suggestReplies) put("suggestReplies", next.suggestReplies)
            if (next.showTranslations != old.showTranslations) put("showTranslations", next.showTranslations)
            if (next.explanationLanguage != old.explanationLanguage) {
                put("explanationLanguage", next.explanationLanguage ?: org.json.JSONObject.NULL)
            }
            if (next.dailyGoalMin != old.dailyGoalMin) put("dailyGoalMin", next.dailyGoalMin)
            if (next.focus != old.focus) put("focus", next.focus)
        }
        if (!next.suggestReplies) clearHint()
        if (fields.isEmpty()) return
        viewModelScope.launch {
            try {
                setLoadedProfile(api.updateProfile(fields))
            } catch (e: ApiException) {
                handleAuth(e)
                updateLoadedProfile { it.copy(preferences = previous.preferences) }
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    /**
     * Switches the learning language. The server saves the current language's level and accent and
     * restores (or starts) the new one's; chats, topics and roleplays are per language, so lists reload.
     */
    fun switchLearningLanguage(code: String, onSwitched: (com.zuno.ai.data.Profile) -> Unit) = runBusy {
        val profile = api.updateProfile(mapOf("targetLanguage" to code))
        setLoadedProfile(profile)
        _typingHint.value = null
        _typingHintAnnotations.value = emptyList()
        _savedVocabPhrases.value = emptySet()
        _courses.value = Loadable()
        _roleplays.value = Loadable()
        _discoverCourses.value = Loadable()
        _discoverRoleplays.value = Loadable()
        _messagesOverview.value = Loadable()
        _peerChats.value = emptyMap()
        _schedules.value = Loadable()
        _scheduleTargets.value = Loadable()
        refreshRecent()
        onSwitched(profile)
    }

    // ── Topics ──────────────────────────────────────────────────────────────

    fun loadCourses() {
        _courses.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                _courses.value = Loadable(api.courses())
            } catch (e: ApiException) {
                handleAuth(e)
                _courses.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    /** Creates a topic from the goal plus any learning material on the New topic screen. */
    fun createCourse(prompt: String, onCreated: (CourseDetail) -> Unit) {
        val material = _drafts.value[TOPIC_DRAFT_KEY].orEmpty()
        if (material.any { it.state != DraftUploadState.Ready }) {
            _messages.tryEmit("Wait for your material to finish uploading")
            return
        }
        val parts = _materialAnalysis.value.let { analysis ->
            analysis.parts?.map { it.label }?.filter { it in analysis.selected }.orEmpty()
        }
        runBusy {
            val topic = api.createCourse(prompt, material.mapNotNull { it.serverId }, parts)
            // The material now belongs to the topic on the server; only the local copies go.
            _drafts.update { it - TOPIC_DRAFT_KEY }
            material.forEach { it.file?.file?.delete() }
            analysisJob?.cancel()
            _materialAnalysis.value = MaterialAnalysis()
            cacheCourse(topic)
            _courses.update { state -> state.copy(items = listOf(topic.summary) + state.items.orEmpty()) }
            refreshRecent()
            onCreated(topic)
        }
    }

    /** Asks Zuno which sub-topics the (ready) learning material covers. No-op if already analysed. */
    fun analyzeMaterial(prompt: String) {
        val ids = _drafts.value[TOPIC_DRAFT_KEY].orEmpty()
            .filter { it.state == DraftUploadState.Ready }
            .mapNotNull { it.serverId }
        val current = _materialAnalysis.value
        if (ids.isEmpty()) {
            analysisJob?.cancel()
            _materialAnalysis.value = MaterialAnalysis()
            return
        }
        if (ids == current.attachmentIds) return
        analysisJob?.cancel()
        _materialAnalysis.value = current.copy(attachmentIds = ids, loading = true)
        analysisJob = viewModelScope.launch {
            try {
                val parts = api.analyzeMaterial(prompt, ids)
                // Keep the learner's choices for parts that are still there.
                val kept = current.selected.filter { label -> parts.any { it.label == label } }.toSet()
                _materialAnalysis.value = MaterialAnalysis(
                    attachmentIds = ids,
                    parts = parts,
                    selected = kept.ifEmpty { parts.filter { it.suggested }.map { it.label }.toSet() },
                )
            } catch (e: ApiException) {
                handleAuth(e)
                _materialAnalysis.value = MaterialAnalysis(attachmentIds = ids, parts = current.parts, selected = current.selected)
            }
        }
    }

    fun toggleMaterialPart(label: String) = _materialAnalysis.update { state ->
        state.copy(selected = if (label in state.selected) state.selected - label else state.selected + label)
    }

    /** Leaving New topic without creating it discards the material. */
    fun discardCourseDraft() {
        _drafts.value[TOPIC_DRAFT_KEY].orEmpty().forEach { removeAttachment(TOPIC_DRAFT_KEY, it.localId) }
        analysisJob?.cancel()
        _materialAnalysis.value = MaterialAnalysis()
        _courseBuilder.value = CourseBuilderState()
    }

    /** Resets the conversational Topic Builder (`10a`), optionally seeding an initial query. */
    fun resetCourseBuilder(initialQuery: String = "") {
        _courseBuilder.value = CourseBuilderState()
        if (initialQuery.isNotBlank()) {
            sendCourseBuilderTurn(initialQuery.trim())
        }
    }

    /** Sends one learner turn + any ready mid-chat attachments to Sofía (`10a` → `10b`). */
    fun sendCourseBuilderTurn(text: String) {
        val currentAttachments = _drafts.value[TOPIC_DRAFT_KEY].orEmpty()
        if (currentAttachments.any { it.state != DraftUploadState.Ready }) {
            _messages.tryEmit("Wait for your files to finish uploading")
            return
        }
        val trimmed = text.trim()
        if (trimmed.isEmpty() && currentAttachments.isEmpty()) return

        val effectiveText = trimmed.ifEmpty {
            "Use my attached file: ${currentAttachments.joinToString { it.name }}"
        }
        val attachmentNames = currentAttachments.map { it.name.ifBlank { "Attachment" } }
        val newServerIds = currentAttachments.mapNotNull { it.serverId }
        val allIds = (_courseBuilder.value.attachmentIds + newServerIds).distinct()

        // Consume queued composer attachments into the builder session
        _drafts.update { it - TOPIC_DRAFT_KEY }
        currentAttachments.forEach { it.file?.file?.delete() }

        val userMsg = BuilderTurnMessage(
            id = java.util.UUID.randomUUID().toString(),
            isUser = true,
            text = effectiveText,
            attachmentNames = attachmentNames,
        )
        val nextTurns = _courseBuilder.value.turns + userMsg
        _courseBuilder.update {
            it.copy(turns = nextTurns, attachmentIds = allIds, sending = true, error = null)
        }

        viewModelScope.launch {
            try {
                val wireTurns = nextTurns.map { (if (it.isUser) "user" else "assistant") to it.text }
                val res = api.courseBuilderTurn(wireTurns, allIds)
                val assistantMsg = BuilderTurnMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    isUser = false,
                    text = res.reply,
                    contextNote = res.contextNote,
                )
                _courseBuilder.update { state ->
                    state.copy(
                        turns = state.turns + assistantMsg,
                        draft = res.draft ?: state.draft,
                        sending = false,
                        error = null,
                    )
                }
            } catch (e: ApiException) {
                handleAuth(e)
                _courseBuilder.update { it.copy(sending = false, error = e.message) }
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    /** Accepts the inline `DRAFT TOPIC` card (`10b`) and creates the topic for `10c · Topic settings`. */
    fun acceptCourseDraft(draft: CourseDraft, onCreated: (CourseDetail) -> Unit) = runBusy {
        val ids = _courseBuilder.value.attachmentIds
        val created = api.createCourse(
            prompt = draft.prompt.ifBlank { draft.title },
            attachmentIds = ids,
            draft = draft,
        )
        _courseBuilder.value = CourseBuilderState()
        cacheCourse(created)
        _courses.update { state ->
            val rest = state.items.orEmpty().filterNot { it.id == created.summary.id }
            state.copy(items = listOf(created.summary) + rest)
        }
        refreshRecent()
        onCreated(created)
    }

    fun loadDiscoverCourses(category: String = "all", query: String = "", level: String = "all") {
        _discoverCourses.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                _discoverCourses.value = Loadable(api.discoverCourses(category, query, level))
            } catch (e: ApiException) {
                handleAuth(e)
                _discoverCourses.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun loadDiscoverCourse(idOrToken: String) {
        _previewTopics.update { it + (idOrToken to (it[idOrToken] ?: Loadable()).copy(loading = true, error = null)) }
        viewModelScope.launch {
            try {
                val item = api.discoverCourse(idOrToken)
                _previewTopics.update { it + (idOrToken to Loadable(item)) }
            } catch (e: ApiException) {
                handleAuth(e)
                _previewTopics.update {
                    it + (idOrToken to (it[idOrToken] ?: Loadable()).copy(loading = false, error = e.message))
                }
            }
        }
    }

    fun saveDiscoverCourse(id: String, onSaved: (CourseDetail) -> Unit) = runBusy {
        val saved = api.saveCourse(id)
        cacheCourse(saved)
        _courses.update { state ->
            val rest = state.items.orEmpty().filterNot { it.id == saved.summary.id }
            state.copy(items = listOf(saved.summary) + rest)
        }
        _previewTopics.update { map ->
            map.mapValues { (_, v) ->
                if (v.items?.id == id) Loadable(v.items.copy(alreadySaved = true, savedCourseId = saved.summary.id)) else v
            }
        }
        refreshRecent()
        onSaved(saved)
    }

    fun setCoursePinned(id: String, pinned: Boolean, onDone: (Boolean) -> Unit = {}) = launchSafely {
        val updated = api.setCoursePinned(id, pinned)
        cacheCourse(updated)
        loadCourses()
        refreshRecent()
        onDone(updated.summary.pinned)
    }

    fun updateCourse(id: String, title: String? = null, category: String? = null, onDone: (CourseDetail) -> Unit = {}) = runBusy {
        val updated = api.updateCourse(id, title = title, category = category)
        cacheCourse(updated)
        refreshRecent()
        onDone(updated)
    }

    fun setCourseShare(id: String, public: Boolean, onDone: (CourseShareResult) -> Unit = {}) = runBusy {
        val res = api.setCourseShare(id, public)
        cacheCourse(res.course)
        onDone(res)
    }

    fun reportCourse(id: String, reason: ReportReason, details: String, onDone: () -> Unit = {}) = runBusy {
        api.reportCourse(id, reason, details)
        onDone()
    }

    /** "Turn into a topic": reuses the files and links shared in a chat as material. Returns a suggested goal. */
    fun prefillTopicFromChat(conversationId: String): String {
        discardCourseDraft()
        val chat = _chats.value[conversationId] ?: return ""
        val shared = chat.messages.flatMap { it.attachments }
            .filter { it.status == AttachmentStatus.Ready }
            .takeLast(MAX_TOPIC_MATERIAL)
        if (shared.isNotEmpty()) _drafts.update { it + (TOPIC_DRAFT_KEY to shared.map { a -> a.toDraft(borrowed = true) }) }
        return chat.conversation.title.takeUnless { it == "Free Talk" }.orEmpty()
    }

    fun loadCourse(id: String) = launchSafely { cacheCourse(api.course(id)) }

    fun openCourseDetail(id: String, onLoaded: (CourseDetail) -> Unit) = runBusy {
        val detail = api.course(id)
        cacheCourse(detail)
        onLoaded(detail)
    }

    fun deleteCourse(id: String) = launchSafely {
        api.deleteCourse(id)
        _courses.update { state -> state.copy(items = state.items?.filterNot { it.id == id }) }
        _topicDetails.update { it - id }
        _previewTopics.update { map ->
            map.mapValues { (_, v) ->
                if (v.items?.savedCourseId == id) Loadable(v.items.copy(alreadySaved = false, savedCourseId = null)) else v
            }
        }
        refreshRecent()
    }

    fun resetCourse(id: String) = launchSafely {
        val resetDetail = api.resetCourse(id)
        val lessonIds = resetDetail.lessons.map { it.id }.toSet()
        cacheCourse(resetDetail)
        _lessonEvaluations.update { evals -> evals.filterKeys { it !in lessonIds } }
        _chats.update { chats -> chats.filterValues { it.conversation.courseId != id } }
        refreshRecent()
    }

    fun startLessonVoiceSession(
        lessonId: String,
        quietMode: Boolean = false,
        resume: Boolean = true,
        startFresh: Boolean = false,
        onReady: (LessonSessionTicket) -> Unit,
    ) = runBusy {
        val ticket = api.startLessonSession(
            lessonId = lessonId,
            quietMode = quietMode,
            resume = resume,
            startFresh = startFresh,
        )
        onReady(ticket)
    }

    fun saveLessonCheckpoint(
        lessonId: String,
        conversationId: String?,
        stage: LessonStageUi?,
        elapsedSec: Int,
        quietMode: Boolean,
        onSaved: () -> Unit = {},
    ) {
        viewModelScope.launch {
            runCatching {
                val updated = api.saveLessonCheckpoint(
                    lessonId = lessonId,
                    conversationId = conversationId,
                    stage = stage?.stage?.wireName ?: "teach_model",
                    stageNumber = stage?.stageNumber ?: 1,
                    totalStages = stage?.totalStages ?: 4,
                    stageLabel = stage?.stageLabel?.ifBlank { "Stage ${stage.stageNumber}" } ?: "Stage 1",
                    progressPct = stage?.progressPct ?: 0,
                    elapsedSec = elapsedSec,
                    quietMode = quietMode,
                )
                updated?.let(::cacheCourse)
            }
            onSaved()
        }
    }

    suspend fun lookupWordInSession(
        word: String,
        sentenceContext: String?,
        language: String?,
    ): WordLookupResult? = runCatching {
        api.lookupVocabWord(word = word, sentenceContext = sentenceContext, language = language)
    }.getOrNull()

    fun dismissKeyboardTip() {
        viewModelScope.launch { runCatching { api.dismissKeyboardTip() } }
    }

    fun saveLessonEvaluation(
        lessonId: String,
        conversationId: String?,
        evaluation: LessonEvaluation,
        onSaved: (LessonEvaluation) -> Unit = {},
    ) {
        // Optimistically cache immediately so 04 · Evaluation renders with zero loading flicker
        _lessonEvaluations.update { it + (lessonId to evaluation) }
        viewModelScope.launch {
            try {
                val res = api.completeLessonEvaluation(lessonId, conversationId, evaluation)
                _lessonEvaluations.update { it + (lessonId to res.evaluation) }
                res.course?.let(::cacheCourse)
                refreshRecent()
                refreshProfileStats()
                onSaved(res.evaluation)
            } catch (e: ApiException) {
                handleAuth(e)
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    fun loadLessonEvaluation(lessonId: String) = launchSafely {
        val eval = api.lessonEvaluation(lessonId)
        _lessonEvaluations.update { it + (lessonId to eval) }
    }

    fun toggleSavedVocabularyPhrase(phrase: String, source: String = "Topic session", translation: String? = null): Boolean {
        val rawClean = phrase.trim()
        val key = normalizeVocabPhraseKey(rawClean)
        if (rawClean.isEmpty() || key.isEmpty()) return false
        var added = false
        _savedVocabPhrases.update { current ->
            if (key in current) {
                added = false
                current - key
            } else {
                added = true
                current + key
            }
        }
        _chats.update { map ->
            map.mapValues { (_, state) ->
                state.copy(
                    savedNormalizedPhrases = if (added) state.savedNormalizedPhrases + key else state.savedNormalizedPhrases - key,
                )
            }
        }
        viewModelScope.launch {
            if (added) {
                runCatching {
                    api.captureVocabPhrases(listOf(Triple(rawClean, translation, source)))
                    loadVocabulary(silent = true)
                }
            } else {
                val existingId = _vocabLibrary.value.items?.phrases?.firstOrNull {
                    normalizeVocabPhraseKey(it.phrase) == key
                }?.id
                if (existingId != null) {
                    runCatching {
                        api.deleteVocabPhrase(existingId)
                        loadVocabulary(silent = true)
                    }
                }
            }
        }
        return added
    }

    fun saveAllVocabularyPhrases(phrases: List<String>, source: String = "Topic session"): Int {
        val clean = phrases.map { it.trim() }.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return 0
        val toCapture = mutableListOf<String>()
        val newKeys = mutableSetOf<String>()
        _savedVocabPhrases.update { current ->
            val next = current.toMutableSet()
            clean.forEach { p ->
                val key = normalizeVocabPhraseKey(p)
                if (key.isNotEmpty() && next.add(key)) {
                    toCapture.add(p)
                    newKeys.add(key)
                }
            }
            next
        }
        if (newKeys.isNotEmpty()) {
            _chats.update { map ->
                map.mapValues { (_, state) ->
                    state.copy(savedNormalizedPhrases = state.savedNormalizedPhrases + newKeys)
                }
            }
        }
        if (toCapture.isNotEmpty()) {
            viewModelScope.launch {
                runCatching {
                    api.captureVocabPhrases(toCapture.map { Triple(it, null, source) })
                    loadVocabulary(silent = true)
                }
            }
        }
        return toCapture.size
    }

    fun removeSavedVocabularyPhrases(phrases: List<String>) {
        val keys = phrases.map(::normalizeVocabPhraseKey).filter { it.isNotEmpty() }.toSet()
        _savedVocabPhrases.update { it - keys }
        _chats.update { map ->
            map.mapValues { (_, state) ->
                state.copy(savedNormalizedPhrases = state.savedNormalizedPhrases - keys)
            }
        }
        viewModelScope.launch {
            val library = _vocabLibrary.value.items?.phrases.orEmpty()
            keys.forEach { key ->
                library.firstOrNull { normalizeVocabPhraseKey(it.phrase) == key }?.id?.let { id ->
                    runCatching { api.deleteVocabPhrase(id) }
                }
            }
            runCatching { loadVocabulary(silent = true) }
        }
    }

    suspend fun fetchTtsPreview(
        text: String,
        language: String? = null,
        nativeLanguage: String? = null,
        defaultLanguage: String? = null,
        voiceKey: String? = null,
        slow: Boolean = false,
    ): ByteArray =
        api.ttsPreview(
            text = text,
            language = language,
            nativeLanguage = nativeLanguage,
            defaultLanguage = defaultLanguage,
            voiceKey = voiceKey,
            slow = slow,
        )

    private fun cacheCourse(course: CourseDetail) {
        _topicDetails.update { it + (course.summary.id to course) }
        _courses.update { state ->
            state.copy(items = state.items?.map { if (it.id == course.summary.id) course.summary else it })
        }
    }

    // ── Roleplays ───────────────────────────────────────────────────────────

    fun loadRoleplays() {
        _roleplays.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val list = api.roleplays()
                _roleplays.value = Loadable(list)
                _roleplayDetails.update { map -> map + list.associateBy { it.id } }
            } catch (e: ApiException) {
                handleAuth(e)
                _roleplays.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun loadRoleplay(id: String) = launchSafely {
        val rp = api.roleplay(id)
        cacheRoleplay(rp)
    }

    private fun cacheRoleplay(rp: Roleplay) {
        _roleplayDetails.update { it + (rp.id to rp) }
        _roleplays.update { state ->
            state.copy(items = state.items?.map { if (it.id == rp.id) rp else it })
        }
    }

    fun discardRoleplayDraft() {
        _drafts.value[ROLEPLAY_DRAFT_KEY].orEmpty().forEach { removeAttachment(ROLEPLAY_DRAFT_KEY, it.localId) }
        _roleplayBuilder.value = RoleplayBuilderState()
    }

    fun resetRoleplayBuilder(initialQuery: String = "") {
        _roleplayBuilder.value = RoleplayBuilderState()
        if (initialQuery.isNotBlank()) {
            sendRoleplayBuilderTurn(initialQuery.trim())
        }
    }

    fun prefillRoleplayFromChat(conversationId: String): String {
        discardRoleplayDraft()
        val chat = _chats.value[conversationId] ?: return ""
        val shared = chat.messages.flatMap { it.attachments }
            .filter { it.status == AttachmentStatus.Ready }
            .takeLast(MAX_TOPIC_MATERIAL)
        if (shared.isNotEmpty()) {
            _drafts.update { it + (ROLEPLAY_DRAFT_KEY to shared.map { a -> a.toDraft(borrowed = true) }) }
        }
        return chat.conversation.title.takeUnless { it == "Free Talk" }.orEmpty()
    }

    fun sendRoleplayBuilderTurn(text: String) {
        val currentAttachments = _drafts.value[ROLEPLAY_DRAFT_KEY].orEmpty()
        if (currentAttachments.any { it.state != DraftUploadState.Ready }) {
            _messages.tryEmit("Wait for your files to finish uploading")
            return
        }
        val trimmed = text.trim()
        if (trimmed.isEmpty() && currentAttachments.isEmpty()) return

        val effectiveText = trimmed.ifEmpty {
            "Use my attached file: ${currentAttachments.joinToString { it.name }}"
        }
        val attachmentNames = currentAttachments.map { it.name.ifBlank { "Attachment" } }
        val newServerIds = currentAttachments.mapNotNull { it.serverId }
        val allIds = (_roleplayBuilder.value.attachmentIds + newServerIds).distinct()

        _drafts.update { it - ROLEPLAY_DRAFT_KEY }
        currentAttachments.forEach { it.file?.file?.delete() }

        val userMsg = BuilderTurnMessage(
            id = java.util.UUID.randomUUID().toString(),
            isUser = true,
            text = effectiveText,
            attachmentNames = attachmentNames,
        )
        val nextTurns = _roleplayBuilder.value.turns + userMsg
        _roleplayBuilder.update {
            it.copy(turns = nextTurns, attachmentIds = allIds, sending = true, error = null)
        }

        viewModelScope.launch {
            try {
                val wireTurns = nextTurns.map { (if (it.isUser) "user" else "assistant") to it.text }
                val res = api.roleplayBuilderTurn(wireTurns, allIds)
                val assistantMsg = BuilderTurnMessage(
                    id = java.util.UUID.randomUUID().toString(),
                    isUser = false,
                    text = res.reply,
                    contextNote = res.contextNote,
                )
                _roleplayBuilder.update { state ->
                    state.copy(
                        turns = state.turns + assistantMsg,
                        draft = res.draft ?: state.draft,
                        sending = false,
                        error = null,
                    )
                }
            } catch (e: ApiException) {
                handleAuth(e)
                _roleplayBuilder.update { it.copy(sending = false, error = e.message) }
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    /** Accepts the inline `DRAFT ROLEPLAY` card (`Roleplays · 3b`) and creates the roleplay for `3c · Roleplay settings`. */
    fun acceptRoleplayDraft(draft: RoleplayDraft, onCreated: (Roleplay) -> Unit) = runBusy {
        val ids = _roleplayBuilder.value.attachmentIds
        val created = api.createRoleplayDraft(
            scenario = draft.scenario.ifBlank { draft.title },
            draft = draft,
            attachmentIds = ids,
        )
        _roleplayBuilder.value = RoleplayBuilderState()
        cacheRoleplay(created)
        _roleplays.update { state ->
            val rest = state.items.orEmpty().filterNot { it.id == created.id }
            state.copy(items = listOf(created) + rest)
        }
        refreshRecent()
        onCreated(created)
    }

    fun loadDiscoverRoleplays(category: String = "all", query: String = "", level: String = "all") {
        _discoverRoleplays.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                _discoverRoleplays.value = Loadable(api.discoverRoleplays(category, query, level))
            } catch (e: ApiException) {
                handleAuth(e)
                _discoverRoleplays.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun loadDiscoverRoleplay(idOrToken: String) {
        _previewRoleplays.update { it + (idOrToken to (it[idOrToken] ?: Loadable()).copy(loading = true, error = null)) }
        viewModelScope.launch {
            try {
                val item = api.discoverRoleplay(idOrToken)
                _previewRoleplays.update { it + (idOrToken to Loadable(item)) }
            } catch (e: ApiException) {
                handleAuth(e)
                _previewRoleplays.update {
                    it + (idOrToken to (it[idOrToken] ?: Loadable()).copy(loading = false, error = e.message))
                }
            }
        }
    }

    fun saveDiscoverRoleplay(id: String, onSaved: (Roleplay) -> Unit = {}) = runBusy {
        val saved = api.saveRoleplay(id)
        cacheRoleplay(saved)
        _roleplays.update { state ->
            val rest = state.items.orEmpty().filterNot { it.id == saved.id }
            state.copy(items = listOf(saved) + rest)
        }
        _previewRoleplays.update { map ->
            map.mapValues { (_, v) ->
                if (v.items?.id == id) Loadable(v.items.copy(alreadySaved = true, savedRoleplayId = saved.id)) else v
            }
        }
        refreshRecent()
        onSaved(saved)
    }

    fun startDiscoverRoleplay(id: String, onOpened: (Conversation) -> Unit) = runBusy {
        val saved = api.saveRoleplay(id)
        cacheRoleplay(saved)
        _roleplays.update { state ->
            val rest = state.items.orEmpty().filterNot { it.id == saved.id }
            state.copy(items = listOf(saved) + rest)
        }
        val thread = api.openRoleplay(saved.id)
        cacheThread(thread)
        refreshRecent()
        onOpened(thread.conversation)
    }

    fun setRoleplayPinned(id: String, pinned: Boolean, onDone: (Boolean) -> Unit = {}) = launchSafely {
        val updated = api.setRoleplayPinned(id, pinned)
        cacheRoleplay(updated)
        loadRoleplays()
        refreshRecent()
        onDone(updated.pinned)
    }

    fun updateRoleplay(
        id: String,
        title: String? = null,
        category: String? = null,
        userRole: String? = null,
        aiRole: String? = null,
        onDone: (Roleplay) -> Unit = {},
    ) = runBusy {
        val updated = api.updateRoleplay(
            id = id,
            title = title,
            category = category,
            userRole = userRole,
            aiRole = aiRole,
        )
        cacheRoleplay(updated)
        refreshRecent()
        onDone(updated)
    }

    fun setRoleplayShare(id: String, public: Boolean, onDone: (RoleplayShareResult) -> Unit = {}) = runBusy {
        val res = api.setRoleplayShare(id, public)
        cacheRoleplay(res.roleplay)
        onDone(res)
    }

    fun reportRoleplay(id: String, reason: ReportReason, details: String, onDone: () -> Unit = {}) = runBusy {
        api.reportRoleplay(id, reason, details)
        onDone()
    }

    fun createRoleplay(scenario: String, userRole: String, aiRole: String, onOpened: (Conversation) -> Unit) = runBusy {
        val thread = api.createRoleplay(scenario, userRole, aiRole)
        cacheThread(thread)
        loadRoleplays()
        refreshRecent()
        onOpened(thread.conversation)
    }

    fun openRoleplay(id: String, restart: Boolean = false, onOpened: (Conversation) -> Unit) = runBusy {
        val thread = if (restart) api.restartRoleplay(id) else api.openRoleplay(id)
        cacheThread(thread)
        refreshRecent()
        onOpened(thread.conversation)
    }

    fun startRoleplayVoiceSession(
        id: String,
        restart: Boolean = false,
        onReady: (RoleplaySessionTicket) -> Unit,
    ) = runBusy {
        val ticket = api.startRoleplaySession(id, restart = restart)
        cacheRoleplay(ticket.roleplay)
        _roleplays.update { state ->
            val current = state.items
            if (current == null) state
            else {
                val rest = current.filterNot { it.id == ticket.roleplay.id }
                state.copy(items = listOf(ticket.roleplay) + rest)
            }
        }
        loadConversation(ticket.conversationId)
        refreshRecent()
        onReady(ticket)
    }

    fun deleteRoleplay(id: String) = launchSafely {
        api.deleteRoleplay(id)
        _roleplays.update { state -> state.copy(items = state.items?.filterNot { it.id == id }) }
        _roleplayDetails.update { it - id }
        refreshRecent()
    }

    // ── Conversations ───────────────────────────────────────────────────────

    /**
     * Synchronously creates a local lazy-draft Free Talk or AI Friend chat (0 ms, zero network/LLM calls).
     * The conversation is persisted atomically on the server when the learner sends their first
     * message or voice note, or starts a voice/video call.
     */
    fun openDraftChat(tutorId: String? = null): String {
        val id = java.util.UUID.randomUUID().toString()
        val cachedSaved = _vocabLibrary.value.items?.phrases
            ?.map { normalizeVocabPhraseKey(it.phrase) }
            ?.toSet()
            .orEmpty()
        val draftConversation = Conversation(
            id = id,
            kind = ConversationKind.FreeTalk,
            title = "Free Talk",
            courseId = null,
            lessonId = null,
            roleplayId = null,
            createdAtMillis = System.currentTimeMillis(),
            tutorId = tutorId,
        )
        _chats.update { current ->
            current + (
                id to ChatState(
                    conversation = draftConversation,
                    messages = emptyList(),
                    savedNormalizedPhrases = cachedSaved,
                    isDraft = true,
                )
            )
        }
        // Attachments added on Home travel with a Home Free Talk draft.
        if (tutorId == null) {
            val homeDrafts = _drafts.value[HOME_DRAFT_KEY].orEmpty()
            if (homeDrafts.isNotEmpty()) {
                _drafts.update { it - HOME_DRAFT_KEY + (id to homeDrafts) }
            }
        }
        return id
    }

    /** Discards an untouched local lazy-draft chat so navigating Back leaves zero ghost threads. */
    fun discardDraftChat(conversationId: String) {
        val state = _chats.value[conversationId] ?: return
        if (!state.isDraft || state.messages.isNotEmpty() || state.pendingText != null || state.pendingVoiceNote != null) return
        _drafts.value[conversationId].orEmpty().forEach { removeAttachment(conversationId, it.localId) }
        draftStore.remove(conversationId)
        restoredDrafts.remove(conversationId)
        _chats.update { it - conversationId }
    }

    /**
     * Ensures a lazy draft conversation exists on the server before starting a live voice/video call.
     * Already-persisted chats invoke [onReady] immediately.
     */
    /** Awaits any in-flight voice transcript save for [conversationId] so follow-up text or voice turns see full context. */
    suspend fun awaitPendingTranscriptSave(conversationId: String) {
        transcriptSaveJobs[conversationId]?.join()
    }

    /** Invokes [onReady] once any in-flight voice transcript save for [conversationId] has completed. */
    fun withTranscriptSaved(conversationId: String, onReady: () -> Unit) {
        val pending = transcriptSaveJobs[conversationId]
        if (pending == null || !pending.isActive) {
            onReady()
            return
        }
        viewModelScope.launch {
            pending.join()
            onReady()
        }
    }

    fun ensureConversationPersisted(conversationId: String, onReady: () -> Unit) {
        val state = _chats.value[conversationId]
        if (state == null || !state.isDraft) {
            withTranscriptSaved(conversationId, onReady)
            return
        }
        runBusy {
            awaitPendingTranscriptSave(conversationId)
            val thread = api.createFreeTalk(
                id = conversationId,
                tutorId = state.conversation.tutorId,
            )
            updateChat(conversationId) { it.copy(conversation = thread.conversation, isDraft = false, error = null) }
            onReady()
        }
    }

    /**
     * Creates a server-backed Free Talk thread immediately (used for direct live calls & hold-to-talk
     * where LiveKit requires a persisted conversation ID right away).
     */
    fun startFreeTalk(
        firstMessage: String? = null,
        viaVoice: Boolean = false,
        tutorId: String? = null,
        onReplied: ((Boolean) -> Unit)? = null,
        onOpened: (Conversation) -> Unit,
    ) = runBusy {
        val thread = api.createFreeTalk(tutorId = tutorId)
        val id = thread.conversation.id
        cacheThread(thread)
        val homeDrafts = if (viaVoice || tutorId != null) emptyList() else _drafts.value[HOME_DRAFT_KEY].orEmpty()
        if (homeDrafts.isNotEmpty()) _drafts.update { it - HOME_DRAFT_KEY + (id to homeDrafts) }
        onOpened(thread.conversation)
        if (!firstMessage.isNullOrBlank() || homeDrafts.isNotEmpty()) send(id, firstMessage.orEmpty(), viaVoice, onReplied)
        refreshRecent()
    }

    /** Sends an inline Home reply to an existing [conversationId], carrying any Home draft attachments. */
    fun sendHomeReply(conversationId: String, text: String) {
        val homeDrafts = _drafts.value[HOME_DRAFT_KEY].orEmpty()
        if (homeDrafts.isNotEmpty()) {
            _drafts.update { drafts ->
                drafts - HOME_DRAFT_KEY + (conversationId to (homeDrafts + drafts[conversationId].orEmpty()))
            }
        }
        send(conversationId, text)
    }

    fun loadConversation(id: String) {
        if (_chats.value[id]?.isDraft == true) return
        launchSafely {
            cacheThread(api.conversation(id))
            _recent.update { list -> list.map { if (it.conversationId == id || it.id == id) it.copy(unread = false) else it } }
            _messagesOverview.update { state ->
                val current = state.items ?: return@update state
                val updated = current.conversations.map { if (it.conversationId == id) it.copy(unread = false) else it }
                state.copy(items = current.copy(conversations = updated, unreadCount = updated.count { it.unread }))
            }
        }
    }

    fun openConversationThread(id: String, onLoaded: (ConversationThread) -> Unit) = runBusy {
        val thread = api.conversation(id)
        cacheThread(thread)
        onLoaded(thread)
    }

    fun deleteConversation(id: String, onDeleted: () -> Unit) = launchSafely {
        api.deleteConversation(id)
        _drafts.value[id].orEmpty().forEach { removeAttachment(id, it.localId) }
        draftStore.remove(id)
        restoredDrafts.remove(id)
        _chats.update { it - id }
        _recent.update { list -> list.filterNot { it.id == id || it.conversationId == id } }
        _messagesOverview.update { state ->
            val current = state.items ?: return@update state
            val updated = current.conversations.filterNot { it.conversationId == id || it.id == id }
            state.copy(items = current.copy(conversations = updated, unreadCount = updated.count { it.unread }))
        }
        refreshRecent()
        onDeleted()
    }

    /** Optimistic rename of the chat title and its drawer & chats rows; rolls back on failure. */
    fun renameConversation(id: String, title: String, onRenamed: () -> Unit) {
        val previous = _chats.value[id]?.conversation ?: return
        val recentBefore = _recent.value
        val overviewBefore = _messagesOverview.value
        updateChat(id) { it.copy(conversation = it.conversation.copy(title = title)) }
        _recent.update { list -> list.map { if (it.id == id) it.copy(title = title) else it } }
        _messagesOverview.update { state ->
            val current = state.items ?: return@update state
            val updated = current.conversations.map { item ->
                if (item.conversationId == id) {
                    val oldTitle = item.conversationTitle ?: previous.title
                    val newSnippet = when {
                        oldTitle.isNotBlank() && item.snippet.startsWith("$oldTitle · ") ->
                            "$title · ${item.snippet.removePrefix("$oldTitle · ")}"
                        else -> item.snippet
                    }
                    item.copy(conversationTitle = title, snippet = newSnippet)
                } else {
                    item
                }
            }
            state.copy(items = current.copy(conversations = updated))
        }
        viewModelScope.launch {
            try {
                val updated = api.renameConversation(id, title)
                updateChat(id) { it.copy(conversation = updated) }
                onRenamed()
            } catch (e: ApiException) {
                handleAuth(e)
                updateChat(id) { it.copy(conversation = previous) }
                _recent.value = recentBefore
                _messagesOverview.value = overviewBefore
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    /** Pins (or unpins) the chat to the top of the drawer & chats list. */
    fun setPinned(id: String, pinned: Boolean, onDone: (Boolean) -> Unit) {
        val previous = _chats.value[id]?.conversation ?: return
        val overviewBefore = _messagesOverview.value
        updateChat(id) { it.copy(conversation = it.conversation.copy(pinned = pinned)) }
        _messagesOverview.update { state ->
            val current = state.items ?: return@update state
            val updated = current.conversations.map { item ->
                if (item.conversationId == id) item.copy(pinned = pinned) else item
            }
            state.copy(items = current.copy(conversations = updated))
        }
        viewModelScope.launch {
            try {
                val updated = api.setPinned(id, pinned)
                updateChat(id) { it.copy(conversation = updated) }
                refreshRecent()
                onDone(pinned)
            } catch (e: ApiException) {
                handleAuth(e)
                updateChat(id) { it.copy(conversation = previous) }
                _messagesOverview.value = overviewBefore
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    /** Only me / Public access. Returns the public link (or null) once the server confirms. */
    suspend fun setShare(id: String, public: Boolean): String? = try {
        val result = api.setShare(id, public)
        updateChat(id) { it.copy(conversation = it.conversation.copy(public = result.public, shareUrl = result.shareUrl)) }
        result.shareUrl
    } catch (e: ApiException) {
        handleAuth(e)
        if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
        throw e
    }

    fun reportConversation(id: String, reason: ReportReason, details: String, onSent: () -> Unit) = launchSafely {
        api.reportConversation(id, reason, details)
        onSent()
    }

    /** "Remind me to continue" on the server; returns the reminder id, or null when it couldn't be saved. */
    suspend fun createReminder(conversationId: String, atMillis: Long): String? = try {
        api.createReminder(conversationId, atMillis)
    } catch (e: ApiException) {
        handleAuth(e)
        null
    }

    fun cancelReminder(id: String) = launchSafely(silent = true) { api.cancelReminder(id) }

    /** "Find my level": a Free Talk where the tutor assesses the learner and sets their level. */
    fun startLevelCheck(firstMessage: String, onOpened: (Conversation) -> Unit) = runBusy {
        val thread = api.createFreeTalk(levelCheck = true)
        cacheThread(thread)
        onOpened(thread.conversation)
        send(thread.conversation.id, firstMessage)
    }

    fun send(
        conversationId: String,
        text: String,
        viaVoice: Boolean = false,
        onReplied: ((Boolean) -> Unit)? = null,
    ) {
        val current = _chats.value[conversationId]
        val attachments = _drafts.value[conversationId].orEmpty()
        if (current == null || current.pendingText != null || (text.isBlank() && attachments.isEmpty())) {
            onReplied?.invoke(false)
            return
        }
        if (attachments.any { it.state != DraftUploadState.Ready }) {
            _messages.tryEmit("Wait for your files to finish uploading")
            onReplied?.invoke(false)
            return
        }
        val wasDraft = current.isDraft
        val draftTutorId = current.conversation.tutorId
        _drafts.update { it - conversationId }
        updateChat(conversationId) { it.copy(pendingText = text, pendingAttachments = attachments, error = null) }
        clearHint()
        viewModelScope.launch {
            try {
                awaitPendingTranscriptSave(conversationId)
                val result = api.sendMessage(
                    conversationId = conversationId,
                    text = text,
                    viaVoice = viaVoice,
                    attachmentIds = attachments.mapNotNull { it.serverId },
                    createIfMissing = wasDraft,
                    tutorId = draftTutorId,
                )
                updateChat(conversationId) {
                    it.copy(
                        conversation = result.conversation,
                        messages = it.messages + result.userMessage + result.reply,
                        pendingText = null,
                        pendingAttachments = emptyList(),
                        isDraft = false,
                    )
                }
                attachments.forEach { it.file?.file?.delete() }
                onReplied?.invoke(true)
                if (result.lessonCompleted) {
                    result.conversation.courseId?.let { loadCourse(it) }
                    _messages.tryEmit("Lesson complete — nice work!")
                }
                result.levelAssessed?.let { level ->
                    updateLoadedProfile { it.copy(level = level, levelChecked = true) }
                    _levelAssessed.tryEmit(level)
                    launchSafely(silent = true) { setLoadedProfile(api.profile()) }
                }
                refreshRecent()
                if (wasDraft && !result.conversation.tutorId.isNullOrBlank()) {
                    loadMessagesOverview(silent = true)
                }
                refreshProfileStats()
            } catch (e: ApiException) {
                handleAuth(e)
                updateChat(conversationId) { it.copy(pendingText = null, pendingAttachments = emptyList(), error = e.message) }
                // Unsent files stay valid on the server, so put them back in the composer.
                if (attachments.isNotEmpty()) {
                    _drafts.update { it + (conversationId to attachments + it[conversationId].orEmpty()) }
                }
                onReplied?.invoke(false)
            }
        }
    }

    // ── Attachments ─────────────────────────────────────────────────────────

    /** How many attachments the composer (or topic/roleplay builder) for [key] can hold. */
    fun maxAttachments(key: String) =
        if (key == TOPIC_DRAFT_KEY || key == ROLEPLAY_DRAFT_KEY) MAX_TOPIC_MATERIAL else AttachmentFiles.MAX_PER_MESSAGE

    private fun limitMessage(key: String) =
        if (key == TOPIC_DRAFT_KEY || key == ROLEPLAY_DRAFT_KEY) "You can add up to $MAX_TOPIC_MATERIAL files"
        else "You can attach up to ${AttachmentFiles.MAX_PER_MESSAGE} files per message"

    /** Adds picked files to the composer for [key] and uploads them right away. */
    fun addAttachments(key: String, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val room = maxAttachments(key) - _drafts.value[key].orEmpty().size
        if (room <= 0 || uris.size > room) _messages.tryEmit(limitMessage(key))
        uris.take(room.coerceAtLeast(0)).forEach { uri ->
            val draft = DraftAttachment(localId = java.util.UUID.randomUUID().toString(), source = uri, name = "")
            _drafts.update { it + (key to it[key].orEmpty() + draft) }
            startUpload(key, draft.localId)
        }
    }

    /** Adds a pasted article or video link; the server reads it before it can be sent. */
    fun addLink(key: String, url: String) {
        val trimmed = url.trim()
        if (trimmed.isEmpty()) return
        if (_drafts.value[key].orEmpty().size >= maxAttachments(key)) {
            _messages.tryEmit(limitMessage(key))
            return
        }
        val host = runCatching { Uri.parse(if ("://" in trimmed) trimmed else "https://$trimmed").host }.getOrNull()
        val draft = DraftAttachment(
            localId = java.util.UUID.randomUUID().toString(),
            source = Uri.EMPTY,
            name = host?.removePrefix("www.") ?: trimmed,
            isLink = true,
            url = trimmed,
            state = DraftUploadState.Processing,
        )
        _drafts.update { it + (key to it[key].orEmpty() + draft) }
        startUpload(key, draft.localId)
    }

    /** Unsent composer text for [key], saved across app restarts. */
    fun draftText(key: String): String = draftStore.text(key)

    fun saveDraftText(key: String, text: String) = draftStore.saveText(key, text)

    /** Puts back the attachments saved with a conversation's draft (once per app session). */
    fun restoreDraft(key: String) {
        if (!restoredDrafts.add(key)) return
        val saved = draftStore.read(key)?.attachments.orEmpty()
        if (saved.isEmpty()) return
        viewModelScope.launch {
            val restored = saved.mapNotNull { item ->
                try {
                    // Re-fetch for a fresh signed URL and to drop files the server no longer has.
                    api.attachment(item.serverId).takeIf { it.status == AttachmentStatus.Ready }?.toDraft()
                } catch (e: ApiException) {
                    handleAuth(e)
                    null
                }
            }
            _drafts.update { drafts ->
                val current = drafts[key].orEmpty()
                val merged = (restored.filter { r -> current.none { it.serverId == r.serverId } } + current)
                    .take(maxAttachments(key))
                if (merged.isEmpty()) drafts - key else drafts + (key to merged)
            }
        }
    }

    fun retryAttachment(key: String, localId: String) {
        val draft = findDraft(key, localId) ?: return
        if (draft.state !is DraftUploadState.Failed) return
        draft.serverId?.let { id -> launchSafely(silent = true) { api.deleteAttachment(id) } }
        updateDraft(key, localId) {
            it.copy(serverId = null, state = if (it.isLink) DraftUploadState.Processing else DraftUploadState.Preparing)
        }
        startUpload(key, localId)
    }

    fun removeAttachment(key: String, localId: String) {
        val draft = findDraft(key, localId) ?: return
        uploadJobs.remove(localId)?.cancel()
        _drafts.update { drafts ->
            val remaining = drafts[key].orEmpty().filterNot { it.localId == localId }
            if (remaining.isEmpty()) drafts - key else drafts + (key to remaining)
        }
        if (!draft.borrowed) draft.serverId?.let { id -> launchSafely(silent = true) { api.deleteAttachment(id) } }
        draft.file?.file?.delete()
    }

    /** Signed links expire, so documents are opened with a freshly signed URL. */
    suspend fun attachmentUrl(id: String): String? = try {
        api.attachment(id).url
    } catch (e: ApiException) {
        handleAuth(e)
        _messages.tryEmit(e.message ?: "Couldn't open this file")
        null
    }

    private fun startUpload(key: String, localId: String) {
        uploadJobs.remove(localId)?.cancel()
        if (findDraft(key, localId)?.isLink == true) {
            uploadJobs[localId] = viewModelScope.launch { readLink(key, localId) }
            return
        }
        uploadJobs[localId] = viewModelScope.launch {
            val prepared = findDraft(key, localId)?.file ?: try {
                AttachmentFiles.prepare(getApplication(), findDraft(key, localId)?.source ?: return@launch)
            } catch (e: ApiException) {
                // Unsupported or unreadable files never make it into the composer.
                removeAttachment(key, localId)
                _messages.tryEmit(e.message ?: "Couldn't add this file")
                return@launch
            }
            updateDraft(key, localId) {
                it.copy(
                    file = prepared,
                    name = prepared.name,
                    mimeType = prepared.mimeType,
                    sizeBytes = prepared.file.length(),
                    isImage = prepared.isImage,
                    preview = if (prepared.isImage) Uri.fromFile(prepared.file) else null,
                    state = DraftUploadState.Uploading(0f),
                )
            }
            try {
                val ticket = api.createUpload(prepared)
                val id = ticket.attachment.id
                updateDraft(key, localId) { it.copy(serverId = id) }
                var lastShown = 0f
                api.uploadToStorage(ticket, prepared) { progress ->
                    if (progress - lastShown >= 0.02f || progress >= 1f) {
                        lastShown = progress
                        updateDraft(key, localId) { it.copy(state = DraftUploadState.Uploading(progress)) }
                    }
                }
                val attachment = api.completeUpload(id)
                updateDraft(key, localId) { it.copy(state = DraftUploadState.Processing) }
                finishProcessing(key, localId, attachment)
            } catch (e: ApiException) {
                handleAuth(e)
                updateDraft(key, localId) { it.copy(state = DraftUploadState.Failed(e.message ?: "Upload failed")) }
            } finally {
                if (uploadJobs[localId] === coroutineContext[Job]) uploadJobs.remove(localId)
            }
        }
    }

    private suspend fun readLink(key: String, localId: String) {
        val url = findDraft(key, localId)?.url ?: return
        try {
            val attachment = api.createLink(url)
            updateDraft(key, localId) { it.copy(serverId = attachment.id, url = attachment.url ?: url) }
            finishProcessing(key, localId, attachment)
        } catch (e: ApiException) {
            handleAuth(e)
            updateDraft(key, localId) { it.copy(state = DraftUploadState.Failed(e.message ?: "Couldn't add this link")) }
        } finally {
            if (uploadJobs[localId] === currentCoroutineContext()[Job]) uploadJobs.remove(localId)
        }
    }

    /** Polls while the server reads the file or link, then marks the draft ready (with its title) or failed. */
    private suspend fun finishProcessing(key: String, localId: String, initial: Attachment) {
        var attachment = initial
        val deadline = System.currentTimeMillis() + PROCESSING_TIMEOUT_MS
        while (attachment.status == AttachmentStatus.Processing && System.currentTimeMillis() < deadline) {
            delay(PROCESSING_POLL_MS)
            attachment = api.attachment(attachment.id)
        }
        val state = when (attachment.status) {
            AttachmentStatus.Ready -> DraftUploadState.Ready
            AttachmentStatus.Failed -> DraftUploadState.Failed(attachment.error ?: "Couldn't read this file")
            else -> DraftUploadState.Failed("Taking too long")
        }
        updateDraft(key, localId) { draft ->
            draft.copy(
                state = state,
                name = if (draft.isLink && attachment.status == AttachmentStatus.Ready) attachment.fileName else draft.name,
                pageCount = attachment.pageCount,
                sectionCount = attachment.sectionCount,
            )
        }
    }

    private fun findDraft(key: String, localId: String) = _drafts.value[key]?.firstOrNull { it.localId == localId }

    private fun updateDraft(key: String, localId: String, transform: (DraftAttachment) -> DraftAttachment) {
        _drafts.update { drafts ->
            val list = drafts[key] ?: return@update drafts
            drafts + (key to list.map { if (it.localId == localId) transform(it) else it })
        }
    }

    /**
     * Sequentially persists spoken voice turns and then the call summary for [conversationId].
     * Tracked in [transcriptSaveJobs] so an immediate follow-up text turn or resumed voice call
     * awaits completion before querying the backend for conversation history.
     */
    fun commitVoiceSession(
        conversationId: String,
        turns: List<Pair<Boolean, String>>,
        durationSec: Int,
        isVideo: Boolean,
    ) {
        if (turns.isEmpty() && durationSec <= 0) return
        val previous = transcriptSaveJobs[conversationId]
        lateinit var job: Job
        job = viewModelScope.launch {
            try {
                previous?.join()
                if (turns.isNotEmpty()) {
                    val saved = api.saveTranscript(conversationId, turns)
                    updateChat(conversationId) { it.copy(messages = it.messages + saved) }
                }
                if (durationSec > 0) {
                    val savedResult = api.saveCallSummary(conversationId, durationSec, isVideo, turns)
                    val appended = buildList {
                        add(savedResult.summaryMessage)
                        savedResult.followUpMessage?.let(::add)
                    }
                    updateChat(conversationId) { state ->
                        val nextConv = if (!savedResult.title.isNullOrBlank()) state.conversation.copy(title = savedResult.title) else state.conversation
                        state.copy(conversation = nextConv, messages = state.messages + appended)
                    }
                    // Refresh thread to pick up any server-backfilled translations on spoken assistant turns.
                    runCatching { api.conversation(conversationId) }.onSuccess { cacheThread(it) }
                }
                refreshRecent()
                loadMessagesOverview(silent = true)
                refreshProfileStats()
            } catch (e: ApiException) {
                handleAuth(e)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            } finally {
                if (transcriptSaveJobs[conversationId] === job) {
                    transcriptSaveJobs.remove(conversationId)
                }
            }
        }
        transcriptSaveJobs[conversationId] = job
    }

    /** Persists turns spoken in a live voice session so they survive in history. */
    fun saveVoiceTurns(conversationId: String, turns: List<Pair<Boolean, String>>) {
        commitVoiceSession(conversationId, turns = turns, durationSec = 0, isVideo = false)
    }

    /** Saves a call summary card with real coaching notes and reloads backfilled voice translations. */
    fun saveCallSummary(
        conversationId: String,
        durationSec: Int,
        isVideo: Boolean,
        turns: List<Pair<Boolean, String>> = emptyList(),
    ) {
        commitVoiceSession(conversationId, turns = emptyList(), durationSec = durationSec, isVideo = isVideo)
    }

    /** Uploads & evaluates a pronunciation voice note inside an AI Friend Chat (`08 · Pronunciation`). */
    fun sendVoiceNote(
        conversationId: String,
        audioFile: java.io.File,
        durationSec: Int,
        waveform: List<Float>,
        targetWord: String? = null,
        pronunciationCue: String? = null,
        onDone: (Boolean) -> Unit = {},
    ) {
        val current = _chats.value[conversationId]
        if (current == null || current.pendingVoiceNote != null) {
            runCatching { audioFile.delete() }
            onDone(false)
            return
        }
        val wasDraft = current.isDraft
        val draftTutorId = current.conversation.tutorId
        clearHint()
        updateChat(conversationId) {
            it.copy(
                pendingVoiceNote = VoiceNoteUi(
                    audioUrl = null,
                    durationSec = durationSec,
                    waveform = waveform,
                    targetWord = targetWord,
                ),
                error = null,
            )
        }
        viewModelScope.launch {
            try {
                val result = api.sendVoiceNote(
                    conversationId = conversationId,
                    audioFile = audioFile,
                    durationSec = durationSec,
                    waveform = waveform,
                    targetWord = targetWord,
                    pronunciationCue = pronunciationCue,
                    createIfMissing = wasDraft,
                    tutorId = draftTutorId,
                )
                updateChat(conversationId) {
                    it.copy(
                        conversation = result.conversation ?: it.conversation,
                        messages = it.messages + result.userMessage,
                        pendingVoiceNote = null,
                        isDraft = false,
                    )
                }
                refreshRecent()
                if (wasDraft && !draftTutorId.isNullOrBlank()) {
                    loadMessagesOverview(silent = true)
                }
                refreshProfileStats()
                onDone(true)
            } catch (e: ApiException) {
                handleAuth(e)
                updateChat(conversationId) { it.copy(pendingVoiceNote = null, error = e.message) }
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
                onDone(false)
            } finally {
                runCatching { audioFile.delete() }
            }
        }
    }

    /** Translates an AI Friend assistant message on-demand and caches it on the thread. */
    suspend fun translateMessage(conversationId: String, messageId: String): Result<String> = try {
        val translation = api.translateMessage(messageId)
        if (translation.isNotBlank()) {
            updateChat(conversationId) { state ->
                state.copy(
                    messages = state.messages.map { msg ->
                        if (msg.id == messageId) msg.copy(translation = translation) else msg
                    },
                )
            }
        }
        Result.success(translation)
    } catch (e: ApiException) {
        handleAuth(e)
        Result.failure(e)
    }

    /** Cached per-(conversationId, lastAssistantMessageId) Coach Prompts for AI Friend `Ideas` button (`09`). */
    private val aiFriendIdeasCache = mutableMapOf<String, CoachPrompts>()

    suspend fun loadAiFriendIdeas(
        conversationId: String,
        lastMessageId: String?,
        tutorId: String,
        contextLabel: String?,
        lastLine: String?,
        recentMessages: List<Pair<Boolean, String>> = emptyList(),
    ): CoachPrompts? {
        val cacheKey = "$conversationId|${lastMessageId ?: "empty"}"
        aiFriendIdeasCache[cacheKey]?.let { return it }
        return try {
            val prompts = api.coachPrompts(
                mode = "ai_friend",
                tutorId = tutorId,
                contextLabel = contextLabel,
                lastLine = lastLine,
                recentMessages = recentMessages,
            )
            if (prompts.hasAny) {
                aiFriendIdeasCache[cacheKey] = prompts
                prompts
            } else {
                null
            }
        } catch (e: ApiException) {
            handleAuth(e)
            null
        }
    }

    suspend fun fetchAiFriendSample(tutorId: String): ByteArray = api.ttsFriendSample(tutorId)

    // ── Progress, Presence & Community League ───────────────────────────────

    fun refreshProfileStats() = launchSafely(silent = true) {
        if (_profile.value != null) {
            setLoadedProfile(api.profile())
        }
    }

    fun connectPresence() {
        if (_profile.value != null) {
            presenceSocket.connect()
        }
    }

    fun disconnectPresence() {
        presenceSocket.disconnect()
    }

    fun heartbeatPresence(status: String = "online") = launchSafely(silent = true) {
        if (_profile.value != null) {
            api.heartbeatPresence(status)
        }
    }

    private fun applyPresenceEvent(event: PresenceEvent) {
        when (event) {
            PresenceEvent.Connected,
            is PresenceEvent.ChannelChanged,
            -> {
                if (_profile.value != null) {
                    loadMessagesOverview(silent = true)
                }
            }
            is PresenceEvent.LearnerOnline,
            is PresenceEvent.LearnerUpdated,
            -> {
                val incoming = when (event) {
                    is PresenceEvent.LearnerOnline -> event.learner
                    is PresenceEvent.LearnerUpdated -> event.learner
                    else -> return
                }
                _messagesOverview.update { state ->
                    val current = state.items ?: return@update state
                    val isPartner = current.partners.any { it.id == incoming.id }
                    val updatedLearner = incoming.copy(isPartner = isPartner, online = true)
                    val nextOpenSpeakers = if (updatedLearner.openToSpeak) {
                        val without = current.openSpeakers.filterNot { it.id == updatedLearner.id }
                        listOf(updatedLearner) + without
                    } else {
                        current.openSpeakers.filterNot { it.id == updatedLearner.id }
                    }
                    val nextPartners = current.partners.map { partner ->
                        if (partner.id == updatedLearner.id) updatedLearner else partner
                    }
                    val nextConvs = current.conversations.map { item ->
                        if (item.partnerId == updatedLearner.id) {
                            item.copy(openToSpeak = updatedLearner.openToSpeak)
                        } else {
                            item
                        }
                    }
                    state.copy(
                        items = current.copy(
                            onlineSpeakersCount = nextOpenSpeakers.size,
                            openSpeakers = nextOpenSpeakers,
                            partners = nextPartners,
                            conversations = nextConvs,
                        ),
                    )
                }
            }
            is PresenceEvent.LearnerOffline -> {
                _messagesOverview.update { state ->
                    val current = state.items ?: return@update state
                    val nextOpenSpeakers = current.openSpeakers.filterNot { it.id == event.userId }
                    val nextPartners = current.partners.map { partner ->
                        if (partner.id == event.userId) {
                            partner.copy(online = false, activeLabel = "Active 1m ago")
                        } else {
                            partner
                        }
                    }
                    val nextConvs = current.conversations.map { item ->
                        if (item.partnerId == event.userId) item.copy(openToSpeak = false) else item
                    }
                    state.copy(
                        items = current.copy(
                            onlineSpeakersCount = nextOpenSpeakers.size,
                            openSpeakers = nextOpenSpeakers,
                            partners = nextPartners,
                            conversations = nextConvs,
                        ),
                    )
                }
            }
        }
    }

    override fun onCleared() {
        presenceSocket.disconnect()
        super.onCleared()
    }

    fun loadProgress(silent: Boolean = false) {
        if (!silent) _progressOverview.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                _progressOverview.value = Loadable(api.progress())
            } catch (e: ApiException) {
                handleAuth(e)
                if (!silent) _progressOverview.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun loadCommunityLeague(silent: Boolean = false) {
        if (!silent) _leagueOverview.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                _leagueOverview.value = Loadable(api.communityLeague())
            } catch (e: ApiException) {
                handleAuth(e)
                if (!silent) _leagueOverview.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun markPeerChatRead(conversationId: String) {
        _messagesOverview.update { state ->
            val current = state.items ?: return@update state
            val updatedConvs = current.conversations.map { item ->
                if (item.peerConversationId == conversationId) item.copy(unread = false) else item
            }
            state.copy(items = current.copy(conversations = updatedConvs, unreadCount = updatedConvs.count { it.unread }))
        }
        launchSafely(silent = true) {
            api.markPeerChatRead(conversationId)
        }
    }

    // ── Unified Chats, Peer Messaging & 1:1 Call Rooms ──────────────────────

    fun loadMessagesOverview(silent: Boolean = false) {
        if (!silent) _messagesOverview.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                _messagesOverview.value = Loadable(api.messagesOverview())
            } catch (e: ApiException) {
                handleAuth(e)
                if (!silent) _messagesOverview.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun toggleOpenToSpeak(enabled: Boolean) {
        val previous = _messagesOverview.value.items ?: return
        _messagesOverview.update { state -> state.copy(items = state.items?.copy(openToSpeak = enabled)) }
        viewModelScope.launch {
            try {
                val updated = api.setOpenToSpeak(enabled)
                _messagesOverview.update { state -> state.copy(items = state.items?.copy(openToSpeak = updated)) }
            } catch (e: ApiException) {
                handleAuth(e)
                _messagesOverview.update { it.copy(items = previous) }
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    fun togglePartner(partnerId: String, add: Boolean, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            try {
                if (add) api.addPartner(partnerId) else api.removePartner(partnerId)
                _peerChats.update { map ->
                    map.mapValues { (_, thread) ->
                        if (thread.partner?.id == partnerId) {
                            thread.copy(partner = thread.partner.copy(isPartner = add))
                        } else thread
                    }
                }
                loadMessagesOverview(silent = true)
                onDone(add)
            } catch (e: ApiException) {
                handleAuth(e)
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    fun openPeerChat(partnerId: String, onOpened: (PeerConversationThread) -> Unit) = runBusy {
        val thread = api.openPeerChat(partnerId)
        _peerChats.update { it + (thread.conversation.id to thread) }
        loadMessagesOverview(silent = true)
        onOpened(thread)
    }

    fun loadPeerChat(conversationId: String, silent: Boolean = false) {
        viewModelScope.launch {
            try {
                val thread = api.peerChat(conversationId)
                _peerChats.update { map ->
                    val inFlight = map[conversationId]?.messages
                        ?.filter { it.id.startsWith("temp-") }
                        .orEmpty()
                    val merged = if (inFlight.isEmpty()) {
                        thread
                    } else {
                        val existingTexts = thread.messages.filter { it.isMine }.map { it.text }.toSet()
                        val remaining = inFlight.filterNot { it.text in existingTexts }
                        thread.copy(messages = thread.messages + remaining)
                    }
                    map + (conversationId to merged)
                }
            } catch (e: ApiException) {
                handleAuth(e)
                if (!silent && !e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    private val peerIdeasCache = mutableMapOf<String, CoachPrompts>()

    suspend fun loadPeerIdeas(
        conversationId: String,
        lastMessageId: String?,
        targetLanguage: String?,
        partnerName: String?,
        lastLine: String?,
        recentMessages: List<Pair<Boolean, String>> = emptyList(),
    ): CoachPrompts? {
        val cacheKey = "$conversationId|${lastMessageId ?: "empty"}"
        peerIdeasCache[cacheKey]?.let { return it }
        return try {
            val prompts = api.coachPrompts(
                mode = "peer",
                targetLanguage = targetLanguage,
                partnerName = partnerName,
                lastLine = lastLine,
                recentMessages = recentMessages,
            )
            if (prompts.hasAny) {
                peerIdeasCache[cacheKey] = prompts
                prompts
            } else {
                null
            }
        } catch (e: ApiException) {
            handleAuth(e)
            null
        }
    }

    fun sendPeerMessage(conversationId: String, text: String, onSent: () -> Unit = {}) {
        val trimmed = text.trim()
        val currentDrafts = _drafts.value[conversationId].orEmpty()
        val readyIds = currentDrafts.mapNotNull { it.serverId }
        if (trimmed.isEmpty() && readyIds.isEmpty()) return
        val tempId = "temp-${System.currentTimeMillis()}"
        val optimisticAttachments = currentDrafts.mapNotNull { draft ->
            val id = draft.serverId ?: return@mapNotNull null
            Attachment(
                id = id,
                kind = when {
                    draft.isImage -> AttachmentKind.Image
                    draft.isLink -> AttachmentKind.Link
                    else -> AttachmentKind.Document
                },
                mimeType = draft.mimeType,
                fileName = draft.name,
                sizeBytes = draft.sizeBytes,
                width = null,
                height = null,
                status = AttachmentStatus.Ready,
                error = null,
                url = draft.preview?.toString() ?: draft.url,
                pageCount = draft.pageCount,
                sectionCount = draft.sectionCount,
            )
        }
        val optimistic = PeerMessage(
            id = tempId,
            peerConversationId = conversationId,
            senderId = "me",
            isMine = true,
            kind = "text",
            text = trimmed,
            attachments = optimisticAttachments,
            callRoomId = null,
            cameraEnabled = false,
            durationSec = null,
            createdAtMillis = System.currentTimeMillis(),
        )
        if (currentDrafts.isNotEmpty()) {
            _drafts.update { it - conversationId }
        }
        _peerChats.update { map ->
            val current = map[conversationId] ?: return@update map
            map + (conversationId to current.copy(messages = current.messages + optimistic))
        }
        viewModelScope.launch {
            try {
                val saved = api.sendPeerMessage(conversationId, trimmed, readyIds)
                _peerChats.update { map ->
                    val current = map[conversationId] ?: return@update map
                    map + (conversationId to current.copy(
                        messages = current.messages.map { if (it.id == tempId) saved else it },
                    ))
                }
                loadMessagesOverview(silent = true)
                onSent()
            } catch (e: ApiException) {
                handleAuth(e)
                _peerChats.update { map ->
                    val current = map[conversationId] ?: return@update map
                    map + (conversationId to current.copy(
                        messages = current.messages.filterNot { it.id == tempId },
                    ))
                }
                if (currentDrafts.isNotEmpty()) {
                    _drafts.update { it + (conversationId to currentDrafts) }
                }
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    fun sendPeerVoiceNote(
        conversationId: String,
        audioFile: java.io.File,
        durationSec: Int,
        waveform: List<Float>,
        onSent: () -> Unit = {},
    ) {
        val tempId = "temp-vn-${System.currentTimeMillis()}"
        val optimistic = PeerMessage(
            id = tempId,
            peerConversationId = conversationId,
            senderId = "me",
            isMine = true,
            kind = "voice_note",
            text = "",
            voiceNote = VoiceNoteUi(
                audioUrl = audioFile.absolutePath,
                durationSec = durationSec.coerceAtLeast(1),
                waveform = waveform,
            ),
            callRoomId = null,
            cameraEnabled = false,
            durationSec = durationSec.coerceAtLeast(1),
            createdAtMillis = System.currentTimeMillis(),
        )
        _peerChats.update { map ->
            val current = map[conversationId] ?: return@update map
            map + (conversationId to current.copy(messages = current.messages + optimistic))
        }
        viewModelScope.launch {
            try {
                val saved = api.sendPeerVoiceNote(conversationId, audioFile, durationSec, waveform)
                _peerChats.update { map ->
                    val current = map[conversationId] ?: return@update map
                    map + (conversationId to current.copy(
                        messages = current.messages.map { if (it.id == tempId) saved else it },
                    ))
                }
                loadMessagesOverview(silent = true)
                onSent()
            } catch (e: ApiException) {
                handleAuth(e)
                _peerChats.update { map ->
                    val current = map[conversationId] ?: return@update map
                    map + (conversationId to current.copy(
                        messages = current.messages.filterNot { it.id == tempId },
                    ))
                }
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    fun translatePeerMessage(
        conversationId: String,
        messageId: String,
        onDone: (String?) -> Unit = {},
    ) {
        viewModelScope.launch {
            try {
                val translation = api.translatePeerMessage(conversationId, messageId)
                if (translation.isNotBlank()) {
                    _peerChats.update { map ->
                        val current = map[conversationId] ?: return@update map
                        map + (conversationId to current.copy(
                            messages = current.messages.map { m ->
                                if (m.id == messageId) m.copy(translation = translation) else m
                            },
                        ))
                    }
                }
                onDone(translation.ifBlank { null })
            } catch (e: ApiException) {
                handleAuth(e)
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
                onDone(null)
            }
        }
    }

    fun mutePeerChat(conversationId: String, muted: Boolean, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            try {
                val updated = api.mutePeerChat(conversationId, muted)
                _peerChats.update { map ->
                    val current = map[conversationId] ?: return@update map
                    map + (conversationId to current.copy(conversation = current.conversation.copy(muted = updated)))
                }
                onDone(updated)
            } catch (e: ApiException) {
                handleAuth(e)
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    fun reportPeerUser(
        conversationId: String,
        reason: String,
        details: String,
        alsoBlock: Boolean = false,
        onSent: (blocked: Boolean) -> Unit,
    ) = launchSafely {
        val blocked = api.reportPeerUser(conversationId, reason, details, alsoBlock)
        if (blocked) {
            _peerChats.update { it - conversationId }
            loadMessagesOverview(silent = true)
        }
        onSent(blocked)
    }

    fun deletePeerChat(conversationId: String, onDeleted: () -> Unit) = launchSafely {
        api.deletePeerChat(conversationId)
        _peerChats.update { it - conversationId }
        loadMessagesOverview(silent = true)
        onDeleted()
    }

    fun startPeerCall(conversationId: String, cameraEnabled: Boolean = false, onReady: (StartPeerCallResult) -> Unit) = runBusy {
        val result = api.startPeerCall(conversationId, cameraEnabled)
        _peerChats.update { map ->
            val current = map[conversationId] ?: return@update map
            map + (conversationId to current.copy(
                messages = current.messages + result.message,
                activeCall = result.call,
            ))
        }
        onReady(result)
    }

    fun joinPeerCall(callId: String, onReady: (JoinPeerCallResult) -> Unit) = runBusy {
        onReady(api.joinPeerCall(callId))
    }

    fun declinePeerCall(conversationId: String, callId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                api.declinePeerCall(callId)
                loadPeerChat(conversationId, silent = true)
                onDone()
            } catch (e: ApiException) {
                handleAuth(e)
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    fun pingPeerCall(callId: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                api.pingPeerCall(callId)
                onDone()
            } catch (e: ApiException) {
                handleAuth(e)
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    fun endPeerCall(callId: String, conversationId: String, durationSec: Int, isVideo: Boolean, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            try {
                api.endPeerCall(callId, durationSec, isVideo)
                loadPeerChat(conversationId, silent = true)
                loadMessagesOverview(silent = true)
                refreshProfileStats()
                onDone()
            } catch (e: ApiException) {
                handleAuth(e)
                onDone()
            }
        }
    }

    fun loadCoachPrompts(
        mode: String? = null,
        targetLanguage: String? = null,
        contextLabel: String? = null,
        partnerName: String? = null,
        lastLine: String? = null,
        tutorId: String? = null,
    ) {
        viewModelScope.launch {
            try {
                _coachPrompts.value = api.coachPrompts(
                    mode = mode,
                    targetLanguage = targetLanguage,
                    contextLabel = contextLabel,
                    partnerName = partnerName,
                    lastLine = lastLine,
                    tutorId = tutorId,
                )
            } catch (_: ApiException) {
                // Keep existing/default prompts silently
            }
        }
    }

    suspend fun explain(messageId: String): Result<String> = try {
        Result.success(api.explain(messageId))
    } catch (e: ApiException) {
        handleAuth(e)
        Result.failure(e)
    }

    suspend fun explainDetailed(messageId: String): Result<ExplainMessageResult> = try {
        Result.success(api.explainDetailed(messageId))
    } catch (e: ApiException) {
        handleAuth(e)
        Result.failure(e)
    }

    /** Debounced live tip & inline span annotations for the composer; cancels in-flight HTTP calls on edits/send. */
    fun onDraftChanged(draft: String, lastMessage: String? = null, isAiFriend: Boolean = false) {
        hintJob?.cancel()
        currentDraftText = draft
        val text = draft.trim()
        val isSubstantial = text.length >= 6 || (text.length >= 4 && text.contains(' '))
        if (!isSubstantial) {
            lastHintedDraft = null
            _typingHint.value = null
            _typingHintAnnotations.value = emptyList()
            return
        }
        // Drop stale annotations immediately if they no longer match the current draft text
        _typingHintAnnotations.update { prev ->
            prev.filter { ann ->
                ann.start >= 0 && ann.end <= draft.length &&
                    draft.substring(ann.start, ann.end).equals(ann.original, ignoreCase = true)
            }
        }
        if (text == lastHintedDraft) return
        hintJob = viewModelScope.launch {
            delay(HINT_DEBOUNCE_MS)
            try {
                val res = api.typingHint(draft, lastMessage, isAiFriend = isAiFriend)
                if (currentDraftText == draft) {
                    lastHintedDraft = text
                    _typingHint.value = res.hint
                    _typingHintAnnotations.value = res.annotations
                }
            } catch (e: ApiException) {
                handleAuth(e)
            }
        }
    }

    fun clearHint() {
        hintJob?.cancel()
        hintJob = null
        lastHintedDraft = null
        currentDraftText = ""
        _typingHint.value = null
        _typingHintAnnotations.value = emptyList()
    }

    // ── Account: Remove Photo, Privacy & Data Export ────────────────────────

    fun removeAvatar(onDone: (Boolean) -> Unit = {}) = viewModelScope.launch {
        try {
            api.deleteAvatar()
            updateLoadedProfile { it.copy(imageUrl = null) }
            onDone(true)
        } catch (e: ApiException) {
            handleAuth(e)
            if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            onDone(false)
        }
    }

    fun loadPrivacySettings() = launchSafely {
        _privacySettings.value = api.privacySettings()
    }

    fun updatePrivacySettings(
        openToSpeak: Boolean? = null,
        allowCallInvites: Boolean? = null,
        whoCanMessage: String? = null,
    ) {
        val prev = _privacySettings.value
        if (prev != null) {
            _privacySettings.value = prev.copy(
                openToSpeak = openToSpeak ?: prev.openToSpeak,
                allowCallInvites = allowCallInvites ?: prev.allowCallInvites,
                whoCanMessage = whoCanMessage ?: prev.whoCanMessage,
            )
        }
        viewModelScope.launch {
            try {
                val updated = api.updatePrivacySettings(openToSpeak, allowCallInvites, whoCanMessage)
                _privacySettings.value = updated
                if (openToSpeak != null) {
                    _messagesOverview.update { s -> s.copy(items = s.items?.copy(openToSpeak = updated.openToSpeak)) }
                }
            } catch (e: ApiException) {
                handleAuth(e)
                if (prev != null) _privacySettings.value = prev
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    fun unblockLearner(userId: String, onDone: () -> Unit = {}) = launchSafely {
        api.unblockLearner(userId)
        _privacySettings.update { prev ->
            prev?.copy(blockedLearners = prev.blockedLearners.filterNot { it.id == userId })
        }
        onDone()
    }

    fun requestDataExport(onDone: (String) -> Unit) = runBusy {
        val email = api.requestDataExport()
        onDone(email)
    }

    // ── 12 · Vocabulary SRS Library ─────────────────────────────────────────

    fun loadVocabulary(silent: Boolean = false) {
        if (!silent) _vocabLibrary.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                val lib = api.vocabulary()
                _vocabLibrary.value = Loadable(lib)
                val normalized = lib.phrases
                    .map { normalizeVocabPhraseKey(it.phrase) }
                    .filter { it.isNotEmpty() }
                    .toSet()
                _savedVocabPhrases.value = normalized
            } catch (e: ApiException) {
                handleAuth(e)
                if (!silent) _vocabLibrary.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    suspend fun previewVocabPhrase(phrase: String, contextNote: String? = null): VocabPreview? = try {
        api.previewVocabPhrase(phrase, contextNote)
    } catch (_: Exception) {
        null
    }

    fun addVocabPhrase(
        phrase: String,
        translation: String? = null,
        source: String? = null,
        contextNote: String? = null,
        onAdded: (VocabPhrase) -> Unit = {},
    ) = runBusy {
        val created = api.addVocabPhrase(phrase, translation, source, contextNote)
        val key = normalizeVocabPhraseKey(created.phrase)
        if (key.isNotEmpty()) {
            _savedVocabPhrases.update { it + key }
        }
        loadVocabulary(silent = true)
        onAdded(created)
    }

    fun updateVocabPhrase(
        id: String,
        phrase: String? = null,
        translation: String? = null,
        contextNote: String? = null,
        onUpdated: (VocabPhrase) -> Unit = {},
    ) = runBusy {
        val updated = api.updateVocabPhrase(id, phrase, translation, contextNote)
        loadVocabulary(silent = true)
        onUpdated(updated)
    }

    fun reviewVocabPhrase(id: String, passed: Boolean, onReviewed: (VocabPhrase) -> Unit = {}) {
        viewModelScope.launch {
            try {
                val updated = api.reviewVocabPhrase(id, passed)
                loadVocabulary(silent = true)
                refreshProfileStats()
                onReviewed(updated)
            } catch (e: ApiException) {
                handleAuth(e)
            }
        }
    }

    fun captureVocabPhrases(
        phrases: List<Triple<String, String?, String?>>,
        onDone: (List<VocabPhrase>) -> Unit = {},
    ) = runBusy {
        val saved = api.captureVocabPhrases(phrases)
        val normNew = (saved.map { it.phrase } + phrases.map { it.first })
            .map(::normalizeVocabPhraseKey)
            .filter { it.isNotEmpty() }
            .toSet()
        _savedVocabPhrases.update { it + normNew }
        if (normNew.isNotEmpty()) {
            _chats.update { map ->
                map.mapValues { (_, state) ->
                    state.copy(savedNormalizedPhrases = state.savedNormalizedPhrases + normNew)
                }
            }
        }
        loadVocabulary(silent = true)
        onDone(saved)
    }

    fun extractCallVocab(
        turns: List<Pair<Boolean, String>>,
        tutorName: String,
        onResult: (List<Triple<String, String, String>>) -> Unit,
    ) {
        if (turns.isEmpty()) {
            onResult(emptyList())
            return
        }
        viewModelScope.launch {
            val extracted = try {
                api.extractCallVocab(turns, tutorName)
            } catch (_: Throwable) {
                emptyList()
            }
            onResult(extracted.take(4))
        }
    }

    fun deleteVocabPhrase(id: String, onDone: () -> Unit = {}) = runBusy {
        api.deleteVocabPhrase(id)
        loadVocabulary(silent = true)
        onDone()
    }

    // ── 15 · Live Rooms ─────────────────────────────────────────────────────

    fun loadLiveRooms(silent: Boolean = false) {
        if (!silent) _liveRooms.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                _liveRooms.value = Loadable(api.liveRooms())
            } catch (e: ApiException) {
                handleAuth(e)
                if (!silent) _liveRooms.update { it.copy(loading = false, error = e.message) }
            }
        }
    }

    fun createLiveRoom(
        title: String,
        language: String,
        level: String,
        maxMembers: Int,
        visibility: String,
        onCreated: (LiveRoom) -> Unit,
    ) = runBusy {
        val created = api.createLiveRoom(title, language, level, maxMembers, visibility)
        _activeLiveRoom.value = created
        loadLiveRooms(silent = true)
        onCreated(created)
    }

    fun refreshLiveRoom(id: String) = launchSafely(silent = true) {
        _activeLiveRoom.value = api.liveRoom(id)
    }

    fun joinLiveRoom(id: String, onJoined: (JoinLiveRoomResult) -> Unit) = runBusy {
        val res = api.joinLiveRoom(id)
        _activeLiveRoom.value = res.room
        loadLiveRooms(silent = true)
        onJoined(res)
    }

    fun joinLiveRoomByCode(code: String, onJoined: (JoinLiveRoomResult) -> Unit) = runBusy {
        val res = api.joinLiveRoomByCode(code)
        _activeLiveRoom.value = res.room
        loadLiveRooms(silent = true)
        onJoined(res)
    }

    fun startLiveRoom(id: String, onStarted: (JoinLiveRoomResult) -> Unit) = runBusy {
        val res = api.startLiveRoom(id)
        _activeLiveRoom.value = res.room
        loadLiveRooms(silent = true)
        onStarted(res)
    }

    fun updateLiveRoom(id: String, visibility: String? = null, nextQuestion: Boolean = false, onDone: (LiveRoom) -> Unit = {}) = runBusy {
        val updated = api.updateLiveRoom(id, visibility, nextQuestion)
        _activeLiveRoom.value = updated
        loadLiveRooms(silent = true)
        onDone(updated)
    }

    fun pingLiveRoom(id: String) = launchSafely(silent = true) {
        api.pingLiveRoom(id)
    }

    fun leaveLiveRoom(id: String, durationSec: Int = 0, onDone: () -> Unit = {}) = launchSafely(silent = true) {
        api.leaveLiveRoom(id, durationSec)
        _activeLiveRoom.value = null
        loadLiveRooms(silent = true)
        if (durationSec > 0) refreshProfileStats()
        onDone()
    }

    fun endLiveRoom(id: String, durationSec: Int = 0, onDone: () -> Unit = {}) = launchSafely(silent = true) {
        api.endLiveRoom(id, durationSec)
        _activeLiveRoom.value = null
        loadLiveRooms(silent = true)
        if (durationSec > 0) refreshProfileStats()
        onDone()
    }

    private fun cacheThread(thread: ConversationThread) {
        _chats.update { current ->
            val existingSaved = current[thread.conversation.id]?.savedNormalizedPhrases.orEmpty()
            current + (
                thread.conversation.id to ChatState(
                    conversation = thread.conversation,
                    messages = thread.messages,
                    savedNormalizedPhrases = existingSaved + thread.savedNormalizedPhrases,
                )
            )
        }
    }

    private fun updateChat(id: String, transform: (ChatState) -> ChatState) {
        _chats.update { chats -> chats[id]?.let { chats + (id to transform(it)) } ?: chats }
    }

    // ── App Version, Updates & System Notifications Inbox ───────────────────

    fun checkForAppUpdate(onResult: ((AppUpdateCheckOutcome, AppUpdateInfo?) -> Unit)? = null) {
        viewModelScope.launch {
            val playStatus = PlayUpdateChecker.queryPlayStore(getApplication())
            val availableFromPlay = playStatus.availableVersionCode?.takeIf { playStatus.updateAvailable }
            val backendInfo = api.appUpdateStatus(
                currentVersionCode = BuildConfig.VERSION_CODE,
                currentVersionName = BuildConfig.VERSION_NAME,
                availableVersionCode = availableFromPlay,
            )
            val (outcome, resolved) = AppUpdateResolver.resolve(
                playStatus = playStatus,
                backendInfo = backendInfo,
                currentVersionCode = BuildConfig.VERSION_CODE,
                currentVersionName = BuildConfig.VERSION_NAME,
            )
            latestPlayUpdateInfo = if (playStatus.updateAvailable) playStatus.playInfo else null
            if (resolved != null) {
                _appUpdateInfo.value = resolved
            }
            onResult?.invoke(outcome, resolved)
        }
    }

    fun launchInAppUpdate(activity: Activity, required: Boolean = false): Boolean =
        PlayUpdateChecker.startInAppUpdate(activity, latestPlayUpdateInfo, required)

    fun dismissUpdateSheet(versionCode: Int) {
        _updateSheetDismissedVersion.value = versionCode
        notifPrefsStore.edit().putInt(KEY_DISMISSED_UPDATE_CODE, versionCode).apply()
    }

    fun markNotificationRead(id: String) {
        _readNotificationIds.update { prev ->
            if (id in prev) prev else (prev + id).also { next ->
                notifPrefsStore.edit().putStringSet(KEY_READ_IDS, next).apply()
            }
        }
    }

    fun markAllNotificationsRead(ids: Collection<String>) {
        if (ids.isEmpty()) return
        _readNotificationIds.update { prev ->
            (prev + ids).also { next ->
                notifPrefsStore.edit().putStringSet(KEY_READ_IDS, next).apply()
            }
        }
    }

    fun recordPushNotification(item: SystemNotificationItem) {
        _pushNotifications.update { prev ->
            listOf(item) + prev.filterNot { it.id == item.id }.take(19)
        }
    }

    // ── Plumbing ────────────────────────────────────────────────────────────

    private fun handleAuth(e: ApiException) {
        if (e.unauthorized) _sessionExpired.tryEmit(Unit)
    }

    private fun launchSafely(silent: Boolean = false, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: ApiException) {
                handleAuth(e)
                if (!silent && !e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            }
        }
    }

    private fun runBusy(block: suspend () -> Unit) {
        if (_busy.value) return
        _busy.value = true
        viewModelScope.launch {
            try {
                block()
            } catch (e: ApiException) {
                handleAuth(e)
                if (!e.unauthorized) e.message?.let { _messages.tryEmit(it) }
            } finally {
                _busy.value = false
            }
        }
    }

    private companion object {
        const val HINT_DEBOUNCE_MS = 1_200L
        const val PROCESSING_POLL_MS = 1_000L
        const val PROCESSING_TIMEOUT_MS = 120_000L
        const val NOTIF_INBOX_PREFS = "zuno_notif_inbox"
        const val KEY_READ_IDS = "read_ids"
        const val KEY_DISMISSED_UPDATE_CODE = "dismissed_update_code"
    }
}

/** Learning material for a new topic can hold more files than a single message (matches the backend). */
const val MAX_TOPIC_MATERIAL = 8

/** A server attachment shown as a ready draft (restored drafts, or chat files reused as topic material). */
private fun Attachment.toDraft(borrowed: Boolean = false) = DraftAttachment(
    localId = java.util.UUID.randomUUID().toString(),
    source = Uri.EMPTY,
    name = fileName,
    mimeType = mimeType,
    sizeBytes = sizeBytes,
    isImage = kind == AttachmentKind.Image,
    preview = if (kind == AttachmentKind.Image) url?.let(Uri::parse) else null,
    state = DraftUploadState.Ready,
    serverId = id,
    isLink = kind == AttachmentKind.Link,
    url = if (kind == AttachmentKind.Link) url else null,
    pageCount = pageCount,
    sectionCount = sectionCount,
    borrowed = borrowed,
)

private fun DraftAttachment.toSaved(): SavedDraftAttachment? {
    val id = serverId ?: return null
    if (state != DraftUploadState.Ready || borrowed) return null
    return SavedDraftAttachment(
        serverId = id,
        name = name,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        kind = when {
            isLink -> AttachmentKind.Link
            isImage -> AttachmentKind.Image
            else -> AttachmentKind.Document
        },
        url = url,
    )
}
