package com.zuno.ai.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zuno.ai.BuildConfig
import com.zuno.ai.R
import com.zuno.ai.avatar.catalog.TutorAvatarCatalog
import com.zuno.ai.avatar.model.TutorAvatarProfile
import com.zuno.ai.data.AppLanguage
import com.zuno.ai.data.AppUpdateCheckOutcome
import com.zuno.ai.data.AppUpdateInfo
import com.zuno.ai.data.Attachment
import com.zuno.ai.data.CartesiaAudioPlayer
import com.zuno.ai.data.MessagesFilter
import com.zuno.ai.data.CoachPrompts
import com.zuno.ai.data.Conversation
import com.zuno.ai.data.ConversationKind
import com.zuno.ai.data.LearningLanguage
import com.zuno.ai.data.LearningLanguages
import com.zuno.ai.data.Message
import com.zuno.ai.data.PracticeBridgeAction
import com.zuno.ai.data.Preferences
import com.zuno.ai.data.Profile
import com.zuno.ai.data.StructuredExplanation
import com.zuno.ai.data.SystemNotificationItem
import com.zuno.ai.data.SystemNotificationKind
import com.zuno.ai.data.TypingHintAnnotation
import com.zuno.ai.data.VoiceNoteRecorder
import com.zuno.ai.model.AgentState
import com.zuno.ai.model.ChatMessage
import com.zuno.ai.model.Speaker
import com.zuno.ai.push.CallNotification
import com.zuno.ai.ui.components.AiFriendExplainSheet
import com.zuno.ai.ui.components.ToastController
import com.zuno.ai.ui.components.ZunoMenuAction
import com.zuno.ai.ui.components.ZunoSpinner
import com.zuno.ai.ui.screens.ActiveLiveRoomScreen
import com.zuno.ai.ui.screens.ActiveWordLookupUi
import com.zuno.ai.ui.screens.ChatScreen
import com.zuno.ai.ui.screens.CreateLiveRoomScreen
import com.zuno.ai.ui.screens.LessonEvaluationScreen
import com.zuno.ai.ui.screens.LiveRoomLobbyScreen
import com.zuno.ai.ui.screens.LiveRoomsScreen
import com.zuno.ai.ui.screens.NotificationsScreen
import com.zuno.ai.ui.screens.PaywallScreen
import com.zuno.ai.ui.screens.SettingsAboutScreen
import com.zuno.ai.ui.screens.SettingsAccountScreen
import com.zuno.ai.ui.screens.SettingsAppLanguageScreen
import com.zuno.ai.ui.screens.SettingsExplanationsScreen
import com.zuno.ai.ui.screens.SettingsLearningLanguageScreen
import com.zuno.ai.ui.screens.SettingsLearningScreen
import com.zuno.ai.ui.screens.SettingsNotificationsScreen
import com.zuno.ai.ui.screens.SettingsOverviewScreen
import com.zuno.ai.ui.screens.SettingsPreferencesScreen
import com.zuno.ai.ui.screens.SettingsPrivacyScreen
import com.zuno.ai.ui.screens.SettingsTutorScreen
import com.zuno.ai.ui.screens.SettingsWhatsNewScreen
import com.zuno.ai.ui.screens.SprintEvaluationScreen
import com.zuno.ai.ui.screens.SprintReviewResult
import com.zuno.ai.ui.screens.SystemRoomDetailScreen
import com.zuno.ai.ui.screens.VocabularyScreen
import com.zuno.ai.ui.screens.VocabularySprintScreen
import com.zuno.ai.ui.screens.VoiceCallMode
import com.zuno.ai.ui.screens.VoiceCallStatus
import com.zuno.ai.ui.screens.VoiceModeScreen
import com.zuno.ai.ui.screens.WelcomeToProScreen
import com.zuno.ai.ui.screens.displayName
import com.zuno.ai.ui.theme.zunoCanvasBackground
import com.zuno.ai.viewmodel.ChatState
import com.zuno.ai.viewmodel.DraftAttachment
import com.zuno.ai.viewmodel.ToastEvent
import com.zuno.ai.viewmodel.ToastIcon
import com.zuno.ai.viewmodel.VoiceSessionViewModel
import com.zuno.ai.viewmodel.ZunoViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun VocabularyRouteHost(
    screen: ZunoRoute,
    zunoViewModel: ZunoViewModel,
    language: LearningLanguage,
    appLanguage: AppLanguage,
    profile: Profile?,
    activeTutor: TutorAvatarProfile,
    tts: CartesiaAudioPlayer,
    toasts: ToastController,
    lastSprintResults: List<SprintReviewResult>,
    onUpdateSprintResults: (List<SprintReviewResult>) -> Unit,
    str: (Int, Array<Any>) -> String,
    navigate: (ZunoRoute) -> Unit,
    replace: (ZunoRoute) -> Unit,
    openSection: (ZunoRoute) -> Unit,
    startFreeTalk: (String?) -> Unit,
    pop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vocabLibrary by zunoViewModel.vocabLibrary.collectAsStateWithLifecycle()
    val savedVocabPhrases by zunoViewModel.savedVocabPhrases.collectAsStateWithLifecycle()

    when (screen) {
        ZunoRoute.Vocabulary -> {
            LaunchedEffect(Unit) { zunoViewModel.loadVocabulary() }
            VocabularyScreen(
                languageName = language.displayName(appLanguage),
                level = profile?.level ?: "B1",
                onBack = pop,
                onStartVoiceSprint = { navigate(ZunoRoute.VocabularySprint(dueOnly = true)) },
                onSpeakPhrase = { phrase ->
                    tts.speak(
                        text = phrase,
                        language = language.code,
                        nativeLanguage = appLanguage.code,
                        voiceKey = activeTutor.id,
                    )
                },
                onSlowSpeakPhrase = { phrase ->
                    tts.speak(
                        text = phrase,
                        language = language.code,
                        nativeLanguage = appLanguage.code,
                        voiceKey = activeTutor.id,
                        slow = true,
                    )
                },
                extraSavedPhrases = savedVocabPhrases,
                library = vocabLibrary,
                onPreviewPhrase = zunoViewModel::previewVocabPhrase,
                onAddPhrase = { phrase, translation, contextNote ->
                    zunoViewModel.addVocabPhrase(phrase, translation, str(R.string.vocab_ui_added_manually, emptyArray()), contextNote) {
                        toasts.show(ToastEvent(str(R.string.vocab_added_toast, arrayOf(phrase)), ToastIcon.Check))
                    }
                },
                onUpdatePhrase = { id, phrase, translation, contextNote ->
                    zunoViewModel.updateVocabPhrase(id, phrase, translation, contextNote) {
                        toasts.show(ToastEvent(str(R.string.vocab_updated_toast, emptyArray()), ToastIcon.Check))
                    }
                },
                onDeletePhrase = { id ->
                    zunoViewModel.deleteVocabPhrase(id) {
                        toasts.show(ToastEvent(str(R.string.vocab_removed_toast, emptyArray()), ToastIcon.Trash))
                    }
                },
                onPracticePhrase = { item ->
                    navigate(ZunoRoute.VocabularySprint(dueOnly = false, phraseIds = listOf(item.id)))
                },
                onStartChatWithZuno = { startFreeTalk(null) },
                onOpenCourses = { openSection(ZunoRoute.Courses) },
                modifier = modifier,
            )
        }

        is ZunoRoute.VocabularySprint -> {
            val all = vocabLibrary.items?.phrases.orEmpty()
            val deck = remember(all, screen) {
                when {
                    screen.phraseIds.isNotEmpty() -> all.filter { it.id in screen.phraseIds }
                    screen.dueOnly -> all.filter { it.dueNow }.ifEmpty { all }
                    else -> all
                }
            }
            val isSpeaking by tts.isSpeaking.collectAsStateWithLifecycle()
            VocabularySprintScreen(
                phrases = deck,
                languageName = language.displayName(appLanguage),
                tutor = activeTutor,
                isSpeaking = isSpeaking,
                onSpeakPhrase = { phrase ->
                    tts.speak(
                        text = phrase,
                        language = language.code,
                        nativeLanguage = appLanguage.code,
                        voiceKey = activeTutor.id,
                    )
                },
                onSlowSpeakPhrase = { phrase ->
                    tts.speak(
                        text = phrase,
                        language = language.code,
                        nativeLanguage = appLanguage.code,
                        voiceKey = activeTutor.id,
                        slow = true,
                    )
                },
                onReviewPhrase = { phraseId, passed ->
                    if (vocabLibrary.items != null) {
                        zunoViewModel.reviewVocabPhrase(phraseId, passed)
                    }
                },
                onFinishSprint = { sprintResults ->
                    onUpdateSprintResults(sprintResults)
                    replace(ZunoRoute.VocabularySprintEval)
                },
                onBack = pop,
                modifier = modifier,
            )
        }

        ZunoRoute.VocabularySprintEval -> SprintEvaluationScreen(
            results = lastSprintResults,
            onSpeakPhrase = { phrase ->
                tts.speak(
                    text = phrase,
                    language = language.code,
                    nativeLanguage = appLanguage.code,
                    voiceKey = activeTutor.id,
                )
            },
            onPracticeMissed = {
                val missedIds = lastSprintResults.filterNot { it.passed }.map { it.phrase.id }
                replace(ZunoRoute.VocabularySprint(dueOnly = false, phraseIds = missedIds))
            },
            onBackToVocabulary = pop,
            modifier = modifier,
        )

        else -> Unit
    }
}

@Composable
internal fun LiveRoomsRouteHost(
    screen: ZunoRoute,
    context: Context,
    zunoViewModel: ZunoViewModel,
    voiceViewModel: VoiceSessionViewModel,
    languages: List<LearningLanguage>,
    language: LearningLanguage,
    appLanguage: AppLanguage,
    profile: Profile?,
    activeTutor: TutorAvatarProfile,
    tts: CartesiaAudioPlayer,
    toasts: ToastController,
    busy: Boolean,
    callStartedAt: Long?,
    voiceMessages: List<ChatMessage>,
    voiceMessageStart: Int,
    isMuted: Boolean,
    isCameraOn: Boolean,
    isSpeakerOn: Boolean,
    onSetActiveRoom: (roomId: String?, startedAt: Long?) -> Unit,
    withMicrophone: (() -> Unit) -> Unit,
    runWithVoicePermissions: (() -> Unit) -> Unit,
    withCameraPermission: (() -> Unit) -> Unit,
    startHomeCall: () -> Unit,
    shareLink: (String) -> Unit,
    navigate: (ZunoRoute) -> Unit,
    replace: (ZunoRoute) -> Unit,
    pop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val liveRooms by zunoViewModel.liveRooms.collectAsStateWithLifecycle()
    val activeLiveRoom by zunoViewModel.activeLiveRoom.collectAsStateWithLifecycle()
    val localVideoTrack by voiceViewModel.localVideoTrack.collectAsStateWithLifecycle()
    val agentState by voiceViewModel.agentState.collectAsStateWithLifecycle()
    val activeSpeaker by voiceViewModel.activeSpeaker.collectAsStateWithLifecycle()
    val voiceError by voiceViewModel.errorMessage.collectAsStateWithLifecycle()

    when (screen) {
        ZunoRoute.LiveRooms -> {
            LaunchedEffect(Unit) { zunoViewModel.loadLiveRooms() }
            LiveRoomsScreen(
                languageName = language.displayName(appLanguage),
                level = profile?.level ?: "B1",
                browse = liveRooms,
                onRetry = { zunoViewModel.loadLiveRooms() },
                busy = busy,
                onBack = pop,
                onJoinRoom = { roomTitle ->
                    toasts.show(ToastEvent(context.getString(R.string.route_ui_joining_room, roomTitle), ToastIcon.Check))
                    withMicrophone(startHomeCall)
                },
                onCreateRoom = { navigate(ZunoRoute.CreateLiveRoom(isPrivate = false)) },
                onOpenRoom = { room ->
                    if (room.isSystem && !room.isHost) {
                        navigate(ZunoRoute.SystemRoomDetail(room.id))
                    } else {
                        zunoViewModel.joinLiveRoom(room.id) { joined ->
                            if (joined.room.isLive && joined.livekit != null) {
                                withMicrophone {
                                    runWithVoicePermissions {
                                        onSetActiveRoom(joined.room.id, System.currentTimeMillis())
                                        voiceViewModel.connectPeerCall(joined.livekit, enableCamera = false)
                                        navigate(ZunoRoute.ActiveLiveRoom(joined.room.id))
                                    }
                                }
                            } else {
                                navigate(ZunoRoute.LiveRoomLobby(joined.room.id))
                            }
                        }
                    }
                },
                onJoinByCode = { code ->
                    zunoViewModel.joinLiveRoomByCode(code) { joined ->
                        if (joined.room.isLive && joined.livekit != null) {
                            withMicrophone {
                                runWithVoicePermissions {
                                    onSetActiveRoom(joined.room.id, System.currentTimeMillis())
                                    voiceViewModel.connectPeerCall(joined.livekit, enableCamera = false)
                                    navigate(ZunoRoute.ActiveLiveRoom(joined.room.id))
                                }
                            }
                        } else {
                            navigate(ZunoRoute.LiveRoomLobby(joined.room.id))
                        }
                    }
                },
                onCreatePrivateRoom = { navigate(ZunoRoute.CreateLiveRoom(isPrivate = true)) },
                modifier = modifier,
            )
        }

        is ZunoRoute.CreateLiveRoom -> CreateLiveRoomScreen(
            languages = languages,
            defaultLanguage = language,
            defaultLevel = profile?.level ?: "B1",
            initialPrivate = screen.isPrivate,
            busy = busy,
            onBack = pop,
            onCreate = { title, langCode, lvl, maxMembers, vis ->
                zunoViewModel.createLiveRoom(title, langCode, lvl, maxMembers, vis) { created ->
                    replace(ZunoRoute.LiveRoomLobby(created.id))
                }
            },
            modifier = modifier,
        )

        is ZunoRoute.LiveRoomLobby -> {
            LaunchedEffect(screen.roomId) {
                var ticks = 0
                while (true) {
                    if (ticks % 5 == 0) zunoViewModel.pingLiveRoom(screen.roomId)
                    zunoViewModel.refreshLiveRoom(screen.roomId)
                    ticks++
                    delay(3_000)
                }
            }
            val roomObj = activeLiveRoom?.takeIf { it.id == screen.roomId }
                ?: liveRooms.items?.rooms?.firstOrNull { it.id == screen.roomId }
                ?: liveRooms.items?.featured?.takeIf { it.id == screen.roomId }
            if (roomObj != null) {
                LiveRoomLobbyScreen(
                    room = roomObj,
                    languageName = LearningLanguages.find(roomObj.language, languages).displayName(appLanguage),
                    busy = busy,
                    onBack = pop,
                    onInvite = {
                        val inviteText = roomObj.code?.let { context.getString(R.string.route_ui_invite_room_code, it) }
                            ?: context.getString(R.string.route_ui_invite_room_title, roomObj.title)
                        shareLink(inviteText)
                    },
                    onStartRoom = {
                        withMicrophone {
                            runWithVoicePermissions {
                                zunoViewModel.startLiveRoom(roomObj.id) { started ->
                                    onSetActiveRoom(started.room.id, System.currentTimeMillis())
                                    started.livekit?.let { voiceViewModel.connectPeerCall(it, enableCamera = false) }
                                    replace(ZunoRoute.ActiveLiveRoom(started.room.id))
                                }
                            }
                        }
                    },
                    onLeaveLobby = {
                        zunoViewModel.leaveLiveRoom(roomObj.id) { pop() }
                    },
                    modifier = modifier,
                )
            } else {
                Box(Modifier.fillMaxSize().zunoCanvasBackground(), contentAlignment = Alignment.Center) {
                    ZunoSpinner(size = 24.dp)
                }
            }
        }

        is ZunoRoute.SystemRoomDetail -> {
            val roomObj = activeLiveRoom?.takeIf { it.id == screen.roomId }
                ?: liveRooms.items?.featured?.takeIf { it.id == screen.roomId }
                ?: liveRooms.items?.rooms?.firstOrNull { it.id == screen.roomId }
            LaunchedEffect(screen.roomId) { zunoViewModel.refreshLiveRoom(screen.roomId) }
            if (roomObj != null) {
                SystemRoomDetailScreen(
                    room = roomObj,
                    languageName = LearningLanguages.find(roomObj.language, languages).displayName(appLanguage),
                    busy = busy,
                    onBack = pop,
                    onShare = { shareLink(context.getString(R.string.route_ui_share_room_title, roomObj.title)) },
                    onJoin = {
                        withMicrophone {
                            runWithVoicePermissions {
                                zunoViewModel.joinLiveRoom(roomObj.id) { joined ->
                                    onSetActiveRoom(joined.room.id, System.currentTimeMillis())
                                    joined.livekit?.let { voiceViewModel.connectPeerCall(it, enableCamera = false) }
                                    replace(ZunoRoute.ActiveLiveRoom(joined.room.id))
                                }
                            }
                        }
                    },
                    modifier = modifier,
                )
            } else {
                Box(Modifier.fillMaxSize().zunoCanvasBackground(), contentAlignment = Alignment.Center) {
                    ZunoSpinner(size = 24.dp)
                }
            }
        }

        is ZunoRoute.ActiveLiveRoom -> {
            LaunchedEffect(screen.roomId) {
                while (true) {
                    zunoViewModel.pingLiveRoom(screen.roomId)
                    zunoViewModel.refreshLiveRoom(screen.roomId)
                    delay(15_000)
                }
            }
            val roomObj = activeLiveRoom?.takeIf { it.id == screen.roomId }
                ?: liveRooms.items?.featured?.takeIf { it.id == screen.roomId }
                ?: liveRooms.items?.rooms?.firstOrNull { it.id == screen.roomId }
            if (roomObj != null) {
                val userName = profile?.firstName?.ifBlank { null } ?: profile?.displayName.orEmpty().ifBlank { stringResource(R.string.chat_sender_you) }
                val userInitial = userName.take(1).uppercase()
                ActiveLiveRoomScreen(
                    roomData = roomObj,
                    userName = userName,
                    userInitial = userInitial,
                    startedAtMillis = callStartedAt,
                    turns = voiceMessages.drop(voiceMessageStart),
                    isMuted = isMuted,
                    isCameraOn = isCameraOn,
                    isSpeakerOn = isSpeakerOn,
                    livekitRoom = voiceViewModel.activeRoom,
                    localVideoTrack = localVideoTrack,
                    onToggleMute = { voiceViewModel.toggleMute() },
                    onToggleCamera = {
                        if (isCameraOn) voiceViewModel.toggleCamera(false)
                        else withCameraPermission { voiceViewModel.toggleCamera(true) }
                    },
                    onToggleSpeaker = { voiceViewModel.toggleSpeaker() },
                    onNextQuestion = { zunoViewModel.updateLiveRoom(roomObj.id, nextQuestion = true) },
                    onSwitchVisibility = {
                        val nextVis = if (roomObj.isPublic) "private" else "public"
                        val nextVisLabel = context.getString(
                            if (roomObj.isPublic) R.string.courses_private_badge else R.string.courses_public_badge,
                        )
                        zunoViewModel.updateLiveRoom(roomObj.id, visibility = nextVis) {
                            toasts.show(ToastEvent(context.getString(R.string.route_ui_room_switched_visibility, nextVisLabel), ToastIcon.Check))
                        }
                    },
                    onInviteMember = {
                        val inviteText = roomObj.code?.let { context.getString(R.string.route_ui_invite_room_code, it) }
                            ?: context.getString(R.string.route_ui_invite_room_title, roomObj.title)
                        shareLink(inviteText)
                    },
                    onSpeakStarter = { starter ->
                        tts.speak(
                            text = starter,
                            language = language.code,
                            nativeLanguage = appLanguage.code,
                            voiceKey = activeTutor.id,
                        )
                    },
                    onTranslate = { line ->
                        tts.speak(
                            text = line,
                            language = language.code,
                            nativeLanguage = appLanguage.code,
                            voiceKey = activeTutor.id,
                        )
                    },
                    onSlowReplay = { line ->
                        tts.speak(
                            text = line,
                            language = language.code,
                            nativeLanguage = appLanguage.code,
                            voiceKey = activeTutor.id,
                            slow = true,
                        )
                    },
                    onEndRoom = {
                        val elapsedSec = callStartedAt?.let { ((System.currentTimeMillis() - it) / 1000L).toInt().coerceAtLeast(0) } ?: 0
                        voiceViewModel.disconnect()
                        onSetActiveRoom(null, null)
                        CallNotification.cancel(context)
                        zunoViewModel.endLiveRoom(roomObj.id, durationSec = elapsedSec) { pop() }
                    },
                    status = when (agentState) {
                        AgentState.DISCONNECTED, AgentState.CONNECTING -> VoiceCallStatus.Connecting
                        AgentState.THINKING -> VoiceCallStatus.Thinking
                        AgentState.SPEAKING -> VoiceCallStatus.Speaking
                        AgentState.IDLE, AgentState.LISTENING -> if (isMuted) VoiceCallStatus.Muted else VoiceCallStatus.Listening
                    },
                    audioLevel = {
                        when (agentState) {
                            AgentState.SPEAKING -> voiceViewModel.agentAudioLevel.value
                            AgentState.IDLE, AgentState.LISTENING -> maxOf(voiceViewModel.userAudioLevel.value, 0.12f)
                            else -> 0f
                        }
                    },
                    userAudioLevel = { voiceViewModel.userAudioLevel.value },
                    activeSpeaker = activeSpeaker,
                    hasError = !voiceError.isNullOrBlank(),
                    modifier = modifier,
                )
            } else {
                Box(Modifier.fillMaxSize().zunoCanvasBackground(), contentAlignment = Alignment.Center) {
                    ZunoSpinner(size = 24.dp)
                }
            }
        }

        else -> Unit
    }
}

@Composable
internal fun SettingsAndNotificationsRouteHost(
    screen: ZunoRoute,
    context: Context,
    localizedContext: Context,
    zunoViewModel: ZunoViewModel,
    profile: Profile?,
    languages: List<LearningLanguage>,
    language: LearningLanguage,
    appLanguage: AppLanguage,
    activeTutor: TutorAvatarProfile,
    tts: CartesiaAudioPlayer,
    toasts: ToastController,
    busy: Boolean,
    uploadingPhoto: Boolean,
    systemNotifications: List<SystemNotificationItem>,
    appUpdateInfo: AppUpdateInfo?,
    hasLoadedSchedules: Boolean,
    hasActiveVoice: Boolean,
    canReturnBackAfterLangSwitch: Boolean,
    endVoice: () -> Unit,
    matchDeviceLanguage: Boolean,
    selectAppLanguage: (AppLanguage) -> Unit,
    toggleMatchDeviceLanguage: (Boolean) -> Unit,
    startLevelCheck: () -> Unit,
    onPickPhoto: () -> Unit,
    onTakePhoto: () -> Unit,
    onContactSupport: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    withNotificationPermission: (() -> Unit) -> Unit,
    openPlayStoreForUpdate: (String) -> Unit,
    openTerms: () -> Unit,
    openPrivacy: () -> Unit,
    str: (Int, Array<Any>) -> String,
    navigate: (ZunoRoute) -> Unit,
    navigateHomeClear: () -> Unit,
    replace: (ZunoRoute) -> Unit,
    openSection: (ZunoRoute) -> Unit,
    pop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ttsSpeaking by tts.isSpeaking.collectAsStateWithLifecycle()
    val messagesOverview by zunoViewModel.messagesOverview.collectAsStateWithLifecycle()
    val privacySettings by zunoViewModel.privacySettings.collectAsStateWithLifecycle()
    val notificationPrefs by zunoViewModel.notificationPrefs.collectAsStateWithLifecycle()
    val preferences = profile?.preferences

    when (screen) {
        ZunoRoute.Notifications -> {
            LaunchedEffect(Unit) {
                zunoViewModel.loadMessagesOverview(silent = true)
                zunoViewModel.loadLiveRooms(silent = true)
                if (!hasLoadedSchedules) zunoViewModel.loadSchedules()
            }
            NotificationsScreen(
                items = systemNotifications,
                onBack = pop,
                onOpenNotificationSettings = { navigate(ZunoRoute.SettingsNotifications) },
                onItemClick = { item ->
                    zunoViewModel.markNotificationRead(item.id)
                    when (item.kind) {
                        SystemNotificationKind.AppUpdate -> navigate(ZunoRoute.SettingsWhatsNew)
                        SystemNotificationKind.UserMessage -> {
                            val convId = item.peerConversationId
                            val pId = item.partnerId
                            if (!convId.isNullOrBlank() && !pId.isNullOrBlank()) {
                                zunoViewModel.markPeerChatRead(convId)
                                navigate(ZunoRoute.PeerChat(convId, pId))
                            } else {
                                openSection(ZunoRoute.Messages(MessagesFilter.People))
                            }
                        }
                        SystemNotificationKind.LiveRoomInvite -> {
                            val roomId = item.roomId
                            if (!roomId.isNullOrBlank()) navigate(ZunoRoute.LiveRoomLobby(roomId))
                            else openSection(ZunoRoute.LiveRooms)
                        }
                        SystemNotificationKind.Announcement -> navigate(ZunoRoute.SettingsTutor)
                        SystemNotificationKind.StreakMilestone -> openSection(ZunoRoute.Progress)
                        SystemNotificationKind.ScheduledSession -> openSection(ZunoRoute.Scheduled)
                    }
                },
                modifier = modifier,
            )
        }

        ZunoRoute.Settings -> SettingsOverviewScreen(
            profile = profile,
            appLanguage = appLanguage,
            onBack = pop,
            onUpgrade = { navigate(ZunoRoute.Paywall) },
            onAccount = { navigate(ZunoRoute.SettingsAccount) },
            onLearning = { navigate(ZunoRoute.SettingsLearning) },
            onTutor = { navigate(ZunoRoute.SettingsTutor) },
            onAppLanguage = { navigate(ZunoRoute.SettingsAppLanguage) },
            onPreferences = { navigate(ZunoRoute.SettingsPreferences) },
            onNotifications = { navigate(ZunoRoute.SettingsNotifications) },
            onAbout = { navigate(ZunoRoute.SettingsAbout) },
            onContactSupport = onContactSupport,
            onSignOut = onSignOut,
            onDeleteAccount = onDeleteAccount,
            availableUpdateVersion = appUpdateInfo?.takeIf { it.hasUpdate }?.latestVersion,
            modifier = modifier,
        )

        ZunoRoute.SettingsPreferences -> SettingsPreferencesScreen(
            preferences = preferences ?: com.zuno.ai.data.Preferences(),
            targetLanguage = language,
            appLanguage = appLanguage,
            onChange = zunoViewModel::updatePreferences,
            onOpenTutor = { navigate(ZunoRoute.SettingsTutor) },
            onOpenExplanations = { navigate(ZunoRoute.SettingsExplanations) },
            onBack = pop,
            modifier = modifier,
        )

        ZunoRoute.SettingsExplanations -> SettingsExplanationsScreen(
            preferences = preferences ?: com.zuno.ai.data.Preferences(),
            targetLanguage = language,
            appLanguage = appLanguage,
            onSelectExplanationLanguage = { chosenCode ->
                if (hasActiveVoice) endVoice()
                zunoViewModel.updatePreferences { it.copy(explanationLanguage = chosenCode) }
            },
            onBack = pop,
            modifier = modifier,
        )

        ZunoRoute.SettingsTutor -> SettingsTutorScreen(
            selectedTutorId = activeTutor.id,
            targetLanguage = language,
            appLanguage = appLanguage,
            isSpeaking = ttsSpeaking,
            onSelectTutor = { chosen ->
                zunoViewModel.updatePreferences {
                    it.copy(tutorId = chosen.id, tutorVoice = chosen.voicePreset)
                }
            },
            onPreviewTutor = { chosen, sampleText ->
                tts.speak(
                    text = sampleText,
                    language = language.code,
                    nativeLanguage = appLanguage.code,
                    defaultLanguage = appLanguage.code,
                    voiceKey = chosen.id,
                )
            },
            onStopPreview = { tts.stop() },
            onBack = pop,
            modifier = modifier,
        )

        ZunoRoute.SettingsAppLanguage -> SettingsAppLanguageScreen(
            selectedLanguage = appLanguage,
            onSelectLanguage = { chosen ->
                if (hasActiveVoice) endVoice()
                selectAppLanguage(chosen)
            },
            matchDeviceLanguage = matchDeviceLanguage,
            onToggleMatchDevice = { enabled ->
                if (hasActiveVoice) endVoice()
                toggleMatchDeviceLanguage(enabled)
            },
            onBack = pop,
            modifier = modifier,
        )

        ZunoRoute.SettingsLearning -> SettingsLearningScreen(
            profile = profile,
            appLanguage = appLanguage,
            onOpenLanguages = { navigate(ZunoRoute.SettingsLearningLanguage) },
            onAccentChange = { zunoViewModel.updateProfile(accent = it) },
            onLevelChange = { zunoViewModel.updateProfile(level = it) },
            onFindLevel = startLevelCheck,
            onPreferencesChange = zunoViewModel::updatePreferences,
            onBack = pop,
            onUpdateInterests = { interests -> zunoViewModel.updateProfile(interests = interests) },
            modifier = modifier,
        )

        ZunoRoute.SettingsLearningLanguage -> SettingsLearningLanguageScreen(
            languages = languages,
            profile = profile,
            appLanguage = appLanguage,
            busy = busy,
            onSwitch = { target ->
                if (hasActiveVoice) endVoice()
                zunoViewModel.switchLearningLanguage(target.code) { updated ->
                    if (canReturnBackAfterLangSwitch) pop()
                    toasts.show(
                        ToastEvent(
                            str(R.string.learning_language_switched, arrayOf(updated.language.displayName(localizedContext, appLanguage))),
                            ToastIcon.Check,
                        ),
                    )
                }
            },
            onBack = pop,
            modifier = modifier,
        )

        ZunoRoute.SettingsAccount -> SettingsAccountScreen(
            profile = profile,
            uploadingPhoto = uploadingPhoto,
            onUpdateName = { zunoViewModel.updateProfile(name = it) },
            onChangePhoto = onPickPhoto,
            onTakePhoto = onTakePhoto,
            onRemovePhoto = {
                zunoViewModel.removeAvatar { ok ->
                    if (ok) toasts.show(ToastEvent(str(R.string.account_photo_removed, emptyArray()), ToastIcon.Trash))
                }
            },
            onPlanClick = { navigate(ZunoRoute.Paywall) },
            onDownloadData = {
                zunoViewModel.requestDataExport { email ->
                    toasts.show(
                        ToastEvent(
                            str(R.string.account_export_sent_toast, arrayOf(email.ifBlank { profile?.email.orEmpty() })),
                            ToastIcon.Check,
                        ),
                    )
                }
            },
            onDeleteAccount = onDeleteAccount,
            onBack = pop,
            openToSpeak = messagesOverview.items?.openToSpeak ?: true,
            onToggleOpenToSpeak = { enabled -> zunoViewModel.toggleOpenToSpeak(enabled) },
            onOpenPrivacy = { navigate(ZunoRoute.SettingsPrivacy) },
            modifier = modifier,
        )

        ZunoRoute.SettingsPrivacy -> {
            LaunchedEffect(Unit) { zunoViewModel.loadPrivacySettings() }
            SettingsPrivacyScreen(
                privacy = privacySettings,
                languageName = language.displayName(appLanguage),
                level = profile?.level ?: "B1",
                onUpdate = { openToSpeak, allowCallInvites, whoCanMessage ->
                    zunoViewModel.updatePrivacySettings(openToSpeak, allowCallInvites, whoCanMessage)
                },
                onUnblock = { uid ->
                    zunoViewModel.unblockLearner(uid) {
                        toasts.show(ToastEvent(str(R.string.account_privacy_unblocked_toast, emptyArray()), ToastIcon.Check))
                    }
                },
                onBack = pop,
                modifier = modifier,
            )
        }

        ZunoRoute.SettingsNotifications -> {
            LaunchedEffect(Unit) { zunoViewModel.loadNotificationPrefs() }
            SettingsNotificationsScreen(
                prefs = notificationPrefs,
                onChange = { transform ->
                    val before = notificationPrefs
                    zunoViewModel.updateNotificationPrefs(transform)
                    val after = before?.let(transform)
                    val turnedOnPush = before != null && after != null &&
                        ((!before.dailyReminder && after.dailyReminder) || (!before.scheduledSessions && after.scheduledSessions) ||
                            (!before.progressMilestones && after.progressMilestones))
                    if (turnedOnPush) withNotificationPermission {}
                },
                onOpenSystemSettings = {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                },
                onBack = pop,
                modifier = modifier,
            )
        }

        ZunoRoute.SettingsAbout -> {
            var checkingUpdates by remember { mutableStateOf(false) }
            SettingsAboutScreen(
                availableUpdate = appUpdateInfo,
                onWhatsNew = { navigate(ZunoRoute.SettingsWhatsNew) },
                onUpdateNow = { openPlayStoreForUpdate(appUpdateInfo?.storeUrl ?: AppUpdateInfo.PLAY_STORE_HTTPS_URL) },
                onRateApp = { openPlayStoreForUpdate(AppUpdateInfo.PLAY_STORE_HTTPS_URL) },
                onTerms = openTerms,
                onPrivacy = openPrivacy,
                onCheckForUpdates = {
                    if (!checkingUpdates) {
                        checkingUpdates = true
                        zunoViewModel.checkForAppUpdate { outcome, _ ->
                            checkingUpdates = false
                            when (outcome) {
                                AppUpdateCheckOutcome.UpToDate -> toasts.show(
                                    ToastEvent(
                                        context.getString(R.string.about_up_to_date_toast, BuildConfig.VERSION_NAME),
                                        ToastIcon.Check,
                                    ),
                                )
                                AppUpdateCheckOutcome.Failed -> toasts.show(
                                    ToastEvent(
                                        context.getString(R.string.about_check_updates_failed),
                                        ToastIcon.Alert,
                                    ),
                                )
                                AppUpdateCheckOutcome.UpdateAvailable -> Unit
                            }
                        }
                    }
                },
                isCheckingUpdates = checkingUpdates,
                onBack = pop,
                modifier = modifier,
            )
        }

        ZunoRoute.SettingsWhatsNew -> SettingsWhatsNewScreen(
            availableUpdate = appUpdateInfo,
            onUpdateNow = { openPlayStoreForUpdate(appUpdateInfo?.storeUrl ?: AppUpdateInfo.PLAY_STORE_HTTPS_URL) },
            onBack = pop,
            modifier = modifier,
        )

        ZunoRoute.Paywall -> PaywallScreen(
            onClose = pop,
            onStartTrial = { yearly ->
                toasts.show(
                    ToastEvent(
                        localizedContext.getString(
                            if (yearly) R.string.route_ui_pro_trial_selected else R.string.route_ui_pro_monthly_selected,
                        ),
                        ToastIcon.Check,
                    ),
                )
                replace(ZunoRoute.WelcomeToPro)
            },
            onOpenTerms = openTerms,
            onOpenPrivacy = openPrivacy,
            onRestorePurchases = {
                toasts.show(ToastEvent(localizedContext.getString(R.string.route_ui_no_previous_purchases), ToastIcon.Alert))
            },
            modifier = modifier,
        )

        ZunoRoute.WelcomeToPro -> WelcomeToProScreen(
            onStartPractising = navigateHomeClear,
            onManageSubscription = { replace(ZunoRoute.SettingsAccount) },
            modifier = modifier,
        )

        else -> Unit
    }
}

@Composable
internal fun VoiceLessonRouteHost(
    screen: ZunoRoute.VoiceLesson,
    viewModel: VoiceSessionViewModel,
    zunoViewModel: ZunoViewModel,
    tts: CartesiaAudioPlayer,
    toasts: ToastController,
    profile: Profile?,
    language: LearningLanguage,
    appLanguage: AppLanguage,
    activeTutor: TutorAvatarProfile,
    voiceConversationId: String?,
    voiceMessageStart: Int,
    callStartedAt: Long?,
    isCurrentTop: Boolean,
    onClearVoiceSession: () -> Unit,
    onEndVoice: (commit: Boolean) -> Unit,
    onReconnectLesson: (quietMode: Boolean) -> Unit,
    onReplaceWithEvaluation: () -> Unit,
    onPop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val agentState by viewModel.agentState.collectAsStateWithLifecycle()
    val voiceMessages by viewModel.messages.collectAsStateWithLifecycle()
    val isMuted by viewModel.isMuted.collectAsStateWithLifecycle()
    val isSpeakerOn by viewModel.isSpeakerOn.collectAsStateWithLifecycle()
    val activeSpeaker by viewModel.activeSpeaker.collectAsStateWithLifecycle()
    val voiceError by viewModel.errorMessage.collectAsStateWithLifecycle()
    val lessonStage by viewModel.lessonStage.collectAsStateWithLifecycle()
    val lessonTurns by viewModel.lessonTurns.collectAsStateWithLifecycle()
    val pronunciationEval by viewModel.pronunciationEval.collectAsStateWithLifecycle()
    val writingEval by viewModel.writingEval.collectAsStateWithLifecycle()
    val audioAlert by viewModel.audioAlert.collectAsStateWithLifecycle()
    val isQuietMode by viewModel.isQuietMode.collectAsStateWithLifecycle()
    val isReconnecting by viewModel.isReconnecting.collectAsStateWithLifecycle()
    val hasConnectionLost by viewModel.hasConnectionLost.collectAsStateWithLifecycle()
    val reconnectedBanner by viewModel.reconnectedBanner.collectAsStateWithLifecycle()
    val rescuePayload by viewModel.rescuePayload.collectAsStateWithLifecycle()
    val completedLessonEval by viewModel.completedLessonEvaluation.collectAsStateWithLifecycle()
    val topicDetails by zunoViewModel.topicDetails.collectAsStateWithLifecycle()
    val savedVocabPhrases by zunoViewModel.savedVocabPhrases.collectAsStateWithLifecycle()

    val inVoice = voiceConversationId == screen.conversationId
    val topicDetail = topicDetails[screen.courseId]
    val currentLesson = topicDetail?.lessons?.firstOrNull { it.id == screen.lessonId }

    LaunchedEffect(Unit) {
        if (inVoice && viewModel.agentState.value == AgentState.DISCONNECTED && !viewModel.hasConnectionLost.value) {
            onClearVoiceSession()
        }
    }
    LaunchedEffect(inVoice, hasConnectionLost) {
        if (!inVoice && !hasConnectionLost && isCurrentTop && completedLessonEval == null) {
            onPop()
        }
    }

    LaunchedEffect(completedLessonEval) {
        val rawEval = completedLessonEval ?: return@LaunchedEffect
        val spoken = viewModel.messages.value.drop(voiceMessageStart)
            .filter { it.isFinal && it.text.isNotBlank() }
            .map { (it.speaker == Speaker.USER) to it.text }
        if (spoken.isNotEmpty()) {
            zunoViewModel.saveVoiceTurns(screen.conversationId, spoken)
        }
        val enriched = rawEval.copy(
            lessonId = screen.lessonId,
            courseId = screen.courseId,
            lessonPosition = screen.position,
            totalLessons = screen.totalLessons,
            lessonTitle = rawEval.lessonTitle.ifBlank { currentLesson?.title.orEmpty() },
            lessonTranslation = rawEval.lessonTranslation.ifBlank { currentLesson?.translation.orEmpty() },
        )
        zunoViewModel.saveLessonEvaluation(screen.lessonId, screen.conversationId, enriched)
        viewModel.clearCompletedLessonEvaluation()
        viewModel.disconnect()
        onClearVoiceSession()
        if (isCurrentTop) {
            onReplaceWithEvaluation()
        }
    }

    val status = when {
        agentState == AgentState.CONNECTING -> VoiceCallStatus.Connecting
        agentState == AgentState.SPEAKING -> VoiceCallStatus.Speaking
        agentState == AgentState.THINKING -> VoiceCallStatus.Thinking
        isMuted -> VoiceCallStatus.Muted
        else -> VoiceCallStatus.Listening
    }
    val context = LocalContext.current
    val recentTurns = if (inVoice) voiceMessages.drop(voiceMessageStart) else emptyList()
    val userName = profile?.firstName?.ifBlank { null } ?: profile?.displayName.orEmpty().ifBlank { stringResource(R.string.chat_sender_you) }
    val userInitial = userName.take(1).uppercase()

    VoiceModeScreen(
        status = status,
        level = {
            when (status) {
                VoiceCallStatus.Speaking -> viewModel.agentAudioLevel.value
                VoiceCallStatus.Listening -> maxOf(viewModel.userAudioLevel.value, 0.14f)
                else -> 0f
            }
        },
        startedAtMillis = callStartedAt.takeIf { inVoice },
        tutorLine = recentTurns.lastOrNull { it.speaker == Speaker.AGENT }?.text,
        userLine = recentTurns.lastOrNull()?.takeIf { it.speaker == Speaker.USER }?.text,
        turns = recentTurns,
        isMuted = isMuted,
        menu = listOf(
            ZunoMenuAction(
                label = stringResource(if (isQuietMode) R.string.route_ui_switch_to_voice else R.string.route_ui_quiet_mode_type),
                icon = if (isQuietMode) R.drawable.zuno_ic_t_mic else R.drawable.zuno_ic_keyboard,
                onClick = { viewModel.setQuietMode(!isQuietMode) },
            ),
            ZunoMenuAction(
                label = stringResource(R.string.route_ui_finish_see_summary),
                icon = R.drawable.zuno_ic_t_check_circle,
                dividerBefore = true,
                onClick = { viewModel.sendLessonAction("finish_early", null) },
            ),
        ),
        isLessonMode = true,
        callMode = VoiceCallMode.Lesson,
        lessonPosition = screen.position,
        lessonTitle = currentLesson?.title.orEmpty().ifBlank { topicDetail?.summary?.title.orEmpty() },
        lessonTutorName = "ZunoAI",
        learnerLevel = profile?.level ?: "B1",
        lessonStage = lessonStage,
        lessonTurns = lessonTurns,
        pronunciationEval = pronunciationEval,
        writingEval = writingEval,
        audioAlert = audioAlert,
        rescuePayload = rescuePayload,
        isQuietMode = isQuietMode,
        isReconnecting = isReconnecting,
        hasConnectionLost = hasConnectionLost,
        reconnectedBanner = reconnectedBanner,
        savedVocabPhrases = savedVocabPhrases,
        targetLanguageName = language.displayName(LocalContext.current),
        userName = userName,
        userInitial = userInitial,
        userImageUrl = profile?.imageUrl,
        isCameraOn = false,
        isSpeakerOn = isSpeakerOn,
        room = viewModel.activeRoom,
        localVideoTrack = null,
        tutor = activeTutor,
        avatarSpeechSink = viewModel.avatarSpeechSink,
        onToggleCamera = {},
        onToggleSpeaker = { viewModel.toggleSpeaker() },
        onLessonAction = { action, payload -> viewModel.sendLessonAction(action, payload) },
        onSendTextTurn = { text, source -> viewModel.sendTextTurn(text, source) },
        onPauseLesson = {
            viewModel.setMicPausedForAudioPreview(true)
            viewModel.sendLessonAction("pause_session", null)
        },
        onResumeLesson = {
            viewModel.setMicPausedForAudioPreview(false)
            viewModel.sendLessonAction("resume_session", null)
        },
        onFinishEarly = {
            viewModel.sendLessonAction("finish_early", null)
        },
        onReconnect = {
            onReconnectLesson(isQuietMode)
        },
        onLookupWord = { word, sentence ->
            zunoViewModel.lookupWordInSession(word, sentence, language.code)
        },
        onSaveLookupWord = { word, translation ->
            val added = zunoViewModel.toggleSavedVocabularyPhrase(
                phrase = word,
                source = context.getString(R.string.route_ui_course_lesson_source, screen.position),
                translation = translation,
            )
            if (added) {
                toasts.show(ToastEvent(context.getString(R.string.route_ui_saved_word_vocab, word), ToastIcon.Check))
            }
        },
        onPlayLocalSample = { sample, slow ->
            viewModel.setMicPausedForAudioPreview(true)
            tts.speak(
                text = sample,
                language = language.code,
                nativeLanguage = appLanguage.code,
                voiceKey = activeTutor.id,
                slow = slow,
                onFinished = { viewModel.setMicPausedForAudioPreview(false) },
            )
        },
        onDismissKeyboardTip = {
            viewModel.dismissKeyboardTipInSession()
            zunoViewModel.dismissKeyboardTip()
        },
        onEnd = {
            onEndVoice(false)
            zunoViewModel.loadCourse(screen.courseId)
            if (isCurrentTop) onPop()
        },
        onInterrupt = { viewModel.interrupt() },
        onToggleMute = { viewModel.toggleMute() },
        userAudioLevel = { viewModel.userAudioLevel.value },
        activeSpeaker = activeSpeaker,
        hasError = !voiceError.isNullOrBlank(),
        modifier = modifier,
    )
}

@Composable
internal fun LessonEvaluationRouteHost(
    screen: ZunoRoute.LessonEvaluation,
    zunoViewModel: ZunoViewModel,
    tts: CartesiaAudioPlayer,
    toasts: ToastController,
    context: Context,
    language: LearningLanguage,
    appLanguage: AppLanguage,
    activeTutor: TutorAvatarProfile,
    busy: Boolean,
    onStartNextLesson: (lessonId: String) -> Unit,
    onPracticeLesson: (resume: Boolean, startFresh: Boolean) -> Unit,
    onBackToCourse: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val topicDetails by zunoViewModel.topicDetails.collectAsStateWithLifecycle()
    val lessonEvaluations by zunoViewModel.lessonEvaluations.collectAsStateWithLifecycle()
    val savedVocabPhrases by zunoViewModel.savedVocabPhrases.collectAsStateWithLifecycle()

    val topicDetail = topicDetails[screen.courseId]
    val lesson = topicDetail?.lessons?.firstOrNull { it.id == screen.lessonId }
    val evaluation = lessonEvaluations[screen.lessonId]

    LaunchedEffect(screen.courseId, screen.lessonId) {
        if (topicDetail == null) zunoViewModel.loadCourse(screen.courseId)
        if (evaluation == null) zunoViewModel.loadLessonEvaluation(screen.lessonId)
        zunoViewModel.loadVocabulary(silent = true)
    }

    LessonEvaluationScreen(
        evaluation = evaluation,
        lessonTitleFallback = lesson?.title.orEmpty(),
        lessonPositionFallback = lesson?.position ?: 1,
        totalLessonsFallback = topicDetail?.summary?.totalLessons ?: 5,
        busy = busy,
        savedPhrases = savedVocabPhrases,
        onToggleSavePhrase = { phrase ->
            val added = zunoViewModel.toggleSavedVocabularyPhrase(
                phrase = phrase,
                source = context.getString(R.string.route_ui_course_lesson_source, lesson?.position ?: 1),
            )
            if (added) {
                toasts.show(
                    ToastEvent(
                        context.getString(R.string.courses_eval_saved_toast, phrase),
                        ToastIcon.Check,
                        actionLabel = context.getString(R.string.common_undo),
                        onAction = { zunoViewModel.removeSavedVocabularyPhrases(listOf(phrase)) },
                    ),
                )
            }
        },
        onSaveAllPhrases = { phrases ->
            val addedCount = zunoViewModel.saveAllVocabularyPhrases(
                phrases = phrases,
                source = context.getString(R.string.route_ui_course_lesson_source, lesson?.position ?: 1),
            )
            if (addedCount > 0) {
                toasts.show(
                    ToastEvent(
                        context.getString(R.string.courses_eval_saved_count_toast, addedCount),
                        ToastIcon.Check,
                        actionLabel = context.getString(R.string.common_undo),
                        onAction = { zunoViewModel.removeSavedVocabularyPhrases(phrases) },
                    ),
                )
            }
        },
        onPlaySample = { sample ->
            tts.speak(
                text = sample,
                language = language.code,
                nativeLanguage = appLanguage.code,
                voiceKey = activeTutor.id,
            )
        },
        onNextLesson = onStartNextLesson,
        onPracticeAgain = {
            val isPartial = evaluation?.partial == true
            onPracticeLesson(isPartial, !isPartial)
        },
        onBackToCourse = {
            tts.stop()
            zunoViewModel.loadCourse(screen.courseId)
            onBackToCourse()
        },
        onRetryLoad = { zunoViewModel.loadLessonEvaluation(screen.lessonId) },
        modifier = modifier,
    )
}

private data class AiFriendExplainUiState(
    val message: Message,
    val structured: StructuredExplanation? = null,
    val fallbackText: String? = null,
    val loaded: Boolean = false,
)

@Composable
internal fun ChatRouteHost(
    conversationId: String,
    chat: ChatState?,
    drafts: List<DraftAttachment>,
    typingHint: String?,
    typingHintAnnotations: List<TypingHintAnnotation>,
    menu: List<ZunoMenuAction>,
    zunoViewModel: ZunoViewModel,
    tts: CartesiaAudioPlayer,
    toasts: ToastController,
    localizedContext: Context,
    language: LearningLanguage,
    appLanguage: AppLanguage,
    profile: Profile?,
    preferences: Preferences?,
    activeTutor: TutorAvatarProfile,
    sessionLabelOf: (Conversation) -> String,
    withMicrophone: (() -> Unit) -> Unit,
    onStartVoice: (initialCaptionsOn: Boolean, isAudioOnly: Boolean, tutorId: String?) -> Unit,
    onSelectPracticeBridge: (PracticeBridgeAction) -> Unit,
    onBack: () -> Unit,
    onLegacyExplain: (Message) -> Unit,
    onAttach: () -> Unit,
    onOpenAttachment: (Attachment) -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val conversation = chat?.conversation
    val chatTutor = conversation?.tutorId?.let { TutorAvatarCatalog.resolve(it) } ?: activeTutor
    val isAiFriendChat = conversation?.kind == ConversationKind.FreeTalk && !conversation.tutorId.isNullOrBlank()
    val isHomeFreeTalk = conversation?.kind == ConversationKind.FreeTalk && !isAiFriendChat && !conversation.levelCheck
    val isBilingualFreeTalk = isHomeFreeTalk && preferences?.teachInTarget != true
    val targetLanguageName = language.displayName(appLanguage)
    val composerPlaceholder = if (isBilingualFreeTalk) {
        stringResource(R.string.free_talk_composer_placeholder, targetLanguageName)
    } else {
        language.placeholder
    }
    val lastAssistantMsg = chat?.messages?.lastOrNull { !it.isUser && it.kind != "call_summary" }
    val lastAssistantText = lastAssistantMsg?.text
    val recentIdeaMessages = remember(chat?.messages) {
        chat?.messages.orEmpty()
            .filter { it.kind != "call_summary" && it.text.isNotBlank() }
            .takeLast(10)
    }
    val lastIdeaMsgId = recentIdeaMessages.lastOrNull()?.id
    val chatLangLevelLabel = "$targetLanguageName ${profile?.level ?: "B1"}"

    LaunchedEffect(conversationId) {
        if (chat == null) zunoViewModel.loadConversation(conversationId)
        zunoViewModel.restoreDraft(conversationId)
    }

    // AI Friend interactive learning states (strictly scoped to isAiFriendChat)
    var wordLookup by remember(conversationId) { mutableStateOf<ActiveWordLookupUi?>(null) }
    var translatingMessageIds by remember(conversationId) { mutableStateOf<Set<String>>(emptySet()) }
    var explainSheet by remember(conversationId) { mutableStateOf<AiFriendExplainUiState?>(null) }
    var ideasPrompts by remember(conversationId, lastIdeaMsgId) { mutableStateOf<CoachPrompts?>(null) }
    var ideasLoading by remember(conversationId, lastIdeaMsgId) { mutableStateOf(false) }

    val voiceNoteRecorder = remember(localizedContext) { VoiceNoteRecorder(localizedContext) }
    val isRecording by voiceNoteRecorder.isRecording.collectAsStateWithLifecycle()
    val recordingElapsed by voiceNoteRecorder.elapsedSec.collectAsStateWithLifecycle()
    val recordingBars by voiceNoteRecorder.liveBars.collectAsStateWithLifecycle()
    var recordingTargetWord by remember(conversationId) { mutableStateOf<String?>(null) }
    var recordingTargetCue by remember(conversationId) { mutableStateOf<String?>(null) }

    val activeUrlKey by tts.activeUrlKey.collectAsStateWithLifecycle()
    val urlPlaybackProgress by tts.urlPlaybackProgress.collectAsStateWithLifecycle()

    DisposableEffect(conversationId) {
        onDispose {
            voiceNoteRecorder.cancel()
        }
    }

    fun submitRecordedVoiceNote(recorded: com.zuno.ai.data.VoiceNoteRecordingResult?) {
        val word = recordingTargetWord
        val cue = recordingTargetCue
        recordingTargetWord = null
        recordingTargetCue = null
        if (recorded == null) {
            val msgRes = if (voiceNoteRecorder.lastFailureReason == com.zuno.ai.data.VoiceNoteFailureReason.NO_SPEECH) {
                R.string.aifriend_voice_note_no_speech
            } else {
                R.string.aifriend_voice_note_too_short
            }
            onToast(localizedContext.getString(msgRes))
            return
        }
        zunoViewModel.sendVoiceNote(
            conversationId = conversationId,
            audioFile = recorded.file,
            durationSec = recorded.durationSec,
            waveform = recorded.waveform,
            targetWord = word,
            pronunciationCue = cue,
        )
    }

    val speakNormal: (String) -> Unit = { text ->
        tts.speak(
            text = text,
            language = language.code,
            nativeLanguage = appLanguage.code,
            defaultLanguage = appLanguage.code.takeIf { isBilingualFreeTalk },
            voiceKey = chatTutor.id,
        )
    }
    val speakSlow: (String) -> Unit = { text ->
        tts.speak(
            text = text,
            language = language.code,
            nativeLanguage = appLanguage.code,
            defaultLanguage = appLanguage.code.takeIf { isBilingualFreeTalk },
            voiceKey = chatTutor.id,
            slow = true,
        )
    }
    val vocabSourceLabel = if (isHomeFreeTalk) localizedContext.getString(R.string.app_banner_zuno_free_talk) else chatTutor.displayName
    val savePhrase: (String, String) -> Unit = { phrase, translation ->
        if (phrase.isNotBlank()) {
            zunoViewModel.captureVocabPhrases(
                listOf(Triple(phrase, translation.takeIf { it.isNotBlank() }, vocabSourceLabel)),
            ) {
                toasts.show(
                    ToastEvent(
                        localizedContext.getString(R.string.chat_glossary_saved_toast, phrase),
                        ToastIcon.Check,
                    ),
                )
            }
        }
    }

    ChatScreen(
        title = conversation?.title.orEmpty(),
        sessionLabel = conversation?.let(sessionLabelOf).orEmpty(),
        messages = chat?.messages,
        pendingText = chat?.pendingText,
        pendingAttachments = chat?.pendingAttachments.orEmpty(),
        drafts = drafts,
        error = chat?.error,
        placeholder = composerPlaceholder,
        typingHint = typingHint,
        typingHintAnnotations = typingHintAnnotations,
        menu = menu,
        onBack = {
            voiceNoteRecorder.cancel()
            tts.stop()
            zunoViewModel.discardDraftChat(conversationId)
            onBack()
        },
        onRetryLoad = { zunoViewModel.loadConversation(conversationId) },
        onSend = { text ->
            wordLookup = null
            zunoViewModel.send(conversationId, text)
        },
        onDraftChanged = { draftText ->
            if (preferences?.suggestReplies != false) {
                zunoViewModel.onDraftChanged(draftText, lastAssistantText, isAiFriend = isAiFriendChat)
            }
        },
        savedDraft = { zunoViewModel.draftText(conversationId) },
        onSaveDraft = { zunoViewModel.saveDraftText(conversationId, it) },
        onStartVoice = {
            if (chat?.pendingText == null) {
                voiceNoteRecorder.cancel()
                withMicrophone {
                    zunoViewModel.ensureConversationPersisted(conversationId) {
                        val kind = chat?.conversation?.kind
                        onStartVoice(
                            kind == ConversationKind.Lesson || kind == ConversationKind.Roleplay,
                            isHomeFreeTalk,
                            if (isHomeFreeTalk) null else chatTutor.id,
                        )
                    }
                }
            } else {
                onToast(localizedContext.getString(R.string.chat_still_replying))
            }
        },
        onListen = speakNormal,
        onListenSlow = speakSlow,
        onSaveGlossary = { entry ->
            val parts = entry.split("—", " - ", limit = 2)
            val phrase = parts.firstOrNull()?.trim().orEmpty()
            val translation = parts.getOrNull(1)?.trim().orEmpty()
            savePhrase(phrase, translation)
        },
        onSaveVocabPhrase = savePhrase,
        onSaveAllCallPhrases = { phrases ->
            val items = phrases.map { Triple(it.phrase, it.translation.takeIf { tr -> tr.isNotBlank() }, vocabSourceLabel) }
            if (items.isNotEmpty()) {
                zunoViewModel.captureVocabPhrases(items) {
                    toasts.show(
                        ToastEvent(
                            localizedContext.resources.getQuantityString(R.plurals.route_ui_saved_phrases_vocab, items.size, items.size),
                            ToastIcon.Check,
                        ),
                    )
                }
            }
        },
        onSelectPracticeBridge = onSelectPracticeBridge,
        onExplain = { message ->
            if (isAiFriendChat) {
                explainSheet = AiFriendExplainUiState(message = message, loaded = false)
                scope.launch {
                    val result = zunoViewModel.explainDetailed(message.id)
                    val detailed = result.getOrNull()
                    explainSheet = explainSheet?.takeIf { it.message.id == message.id }?.copy(
                        structured = detailed?.structured,
                        fallbackText = detailed?.explanation
                            ?: result.exceptionOrNull()?.message
                            ?: localizedContext.getString(R.string.explain_failed),
                        loaded = true,
                    )
                }
            } else {
                onLegacyExplain(message)
            }
        },
        onAttach = onAttach,
        onRemoveAttachment = { zunoViewModel.removeAttachment(conversationId, it.localId) },
        onRetryAttachment = { zunoViewModel.retryAttachment(conversationId, it.localId) },
        onOpenAttachment = onOpenAttachment,
        showTranslations = preferences?.showTranslations != false,
        suggestRepliesEnabled = preferences?.suggestReplies != false,
        levelLabel = profile?.level ?: "B1",
        languageLevelLabel = chatLangLevelLabel,
        targetLanguageName = targetLanguageName,
        nativeLanguageName = appLanguage.nativeLabel,
        tutor = chatTutor,
        isAiFriendChat = isAiFriendChat,
        isHomeFreeTalk = isHomeFreeTalk,
        savedNormalizedPhrases = chat?.savedNormalizedPhrases.orEmpty(),
        translatingMessageIds = translatingMessageIds,
        pendingVoiceNote = chat?.pendingVoiceNote,
        activeWordLookup = wordLookup,
        activeVoiceNoteId = activeUrlKey,
        voiceNoteProgress = urlPlaybackProgress,
        isRecordingVoiceNote = isRecording,
        recordingTargetWord = recordingTargetWord,
        recordingElapsedSec = recordingElapsed,
        recordingLiveBars = recordingBars,
        aiFriendIdeas = ideasPrompts,
        aiFriendIdeasLoading = ideasLoading,
        onRequestTranslation = { msg ->
            if (msg.id !in translatingMessageIds) {
                translatingMessageIds = translatingMessageIds + msg.id
                scope.launch {
                    try {
                        zunoViewModel.translateMessage(conversationId, msg.id)
                    } finally {
                        translatingMessageIds = translatingMessageIds - msg.id
                    }
                }
            }
        },
        onWordTapLookup = { msgId, word, range, sentence ->
            val same = wordLookup?.messageId == msgId && wordLookup?.range == range
            if (same) {
                wordLookup = null
            } else {
                wordLookup = ActiveWordLookupUi(messageId = msgId, word = word, range = range, loading = true)
                scope.launch {
                    val res = zunoViewModel.lookupWordInSession(word, sentence, language.code)
                    wordLookup = wordLookup?.takeIf { it.messageId == msgId && it.range == range }?.copy(
                        loading = false,
                        result = res,
                    )
                }
            }
        },
        onDismissWordLookup = { wordLookup = null },
        onStartPronunciationVoiceNote = { targetWord, cue ->
            withMicrophone {
                tts.stop()
                recordingTargetWord = targetWord
                recordingTargetCue = cue
                val started = voiceNoteRecorder.start { autoResult ->
                    submitRecordedVoiceNote(autoResult)
                }
                if (!started) {
                    recordingTargetWord = null
                    recordingTargetCue = null
                    onToast(localizedContext.getString(R.string.aifriend_voice_note_too_short))
                }
            }
        },
        onStartVoiceNote = {
            withMicrophone {
                tts.stop()
                recordingTargetWord = null
                recordingTargetCue = null
                val started = voiceNoteRecorder.start { autoResult ->
                    submitRecordedVoiceNote(autoResult)
                }
                if (!started) {
                    onToast(localizedContext.getString(R.string.aifriend_voice_note_too_short))
                }
            }
        },
        onCancelVoiceNoteRecording = {
            voiceNoteRecorder.cancel()
            recordingTargetWord = null
            recordingTargetCue = null
        },
        onSendVoiceNoteRecording = {
            submitRecordedVoiceNote(voiceNoteRecorder.stop())
        },
        onTogglePlayVoiceNote = { msgId, url ->
            tts.togglePlayUrl(playbackKey = msgId, url = url)
        },
        onRequestAiFriendIdeas = {
            if (ideasPrompts == null && !ideasLoading) {
                ideasLoading = true
                scope.launch {
                    val loaded = zunoViewModel.loadAiFriendIdeas(
                        conversationId = conversationId,
                        lastMessageId = lastIdeaMsgId,
                        tutorId = chatTutor.id,
                        contextLabel = conversation?.title,
                        lastLine = lastAssistantText,
                        recentMessages = recentIdeaMessages.map { it.isUser to it.text },
                    )
                    ideasPrompts = loaded
                    ideasLoading = false
                }
            }
        },
        modifier = modifier,
    )

    explainSheet?.let { sheet ->
        val localizedFreeTalk = stringResource(R.string.session_kind_free_talk)
        val localizedFreeTalkAlt = stringResource(R.string.home_free_talk_title)
        val courseSuffix = conversation?.title
            ?.takeIf {
                it.isNotBlank() &&
                    !it.equals("Free Talk", ignoreCase = true) &&
                    !it.equals(localizedFreeTalk, ignoreCase = true) &&
                    !it.equals(localizedFreeTalkAlt, ignoreCase = true)
            }
            ?.let { " · $it" }
            .orEmpty()
        AiFriendExplainSheet(
            sourceText = sheet.message.text,
            sourceTranslation = sheet.message.translation,
            structured = sheet.structured,
            fallbackText = sheet.fallbackText,
            loaded = sheet.loaded,
            savedNormalizedPhrases = chat?.savedNormalizedPhrases.orEmpty(),
            onListen = speakNormal,
            onListenSlow = speakSlow,
            onSavePhrase = savePhrase,
            onDismiss = { explainSheet = null },
            tutorName = if (isHomeFreeTalk) "Zuno" else chatTutor.displayName,
            contextSubtitle = "$chatLangLevelLabel$courseSuffix",
        )
    }
}

@Composable
internal fun PeerChatRouteContainer(
    peerConversationId: String,
    partnerId: String,
    thread: com.zuno.ai.data.PeerConversationThread?,
    drafts: List<DraftAttachment>,
    language: LearningLanguage,
    appLanguage: AppLanguage,
    activeTutorId: String,
    zunoViewModel: ZunoViewModel,
    tts: CartesiaAudioPlayer,
    toasts: ToastController,
    localizedContext: Context,
    withMicrophone: (() -> Unit) -> Unit,
    onRequestMessagesNotificationsOnce: () -> Unit,
    onAttach: () -> Unit,
    onOpenAttachment: (Attachment) -> Unit,
    onStartCall: () -> Unit,
    onJoinCall: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val recentPeerMessages = remember(thread?.messages) {
        thread?.messages.orEmpty()
            .filter { it.kind != "call_summary" && it.text.isNotBlank() }
            .takeLast(10)
    }
    val lastPeerMsgId = recentPeerMessages.lastOrNull()?.id
    val lastIncomingMsg = recentPeerMessages.lastOrNull { !it.isMine }
    var translatingIds by remember(peerConversationId) { mutableStateOf<Set<String>>(emptySet()) }
    var peerIdeas by remember(peerConversationId, lastPeerMsgId) { mutableStateOf<CoachPrompts?>(null) }
    var peerIdeasLoading by remember(peerConversationId, lastPeerMsgId) { mutableStateOf(false) }

    val peerVoiceRecorder = remember(localizedContext) { VoiceNoteRecorder(localizedContext) }
    val peerIsRecording by peerVoiceRecorder.isRecording.collectAsStateWithLifecycle()
    val peerRecordingElapsed by peerVoiceRecorder.elapsedSec.collectAsStateWithLifecycle()
    val peerRecordingBars by peerVoiceRecorder.liveBars.collectAsStateWithLifecycle()
    val activeVoiceNoteKey by tts.activeUrlKey.collectAsStateWithLifecycle()
    val voiceNoteProgress by tts.urlPlaybackProgress.collectAsStateWithLifecycle()

    DisposableEffect(peerConversationId) {
        onDispose { peerVoiceRecorder.cancel() }
    }

    fun submitPeerVoiceNote(recorded: com.zuno.ai.data.VoiceNoteRecordingResult?) {
        if (recorded == null) {
            val msgRes = if (peerVoiceRecorder.lastFailureReason == com.zuno.ai.data.VoiceNoteFailureReason.NO_SPEECH) {
                R.string.aifriend_voice_note_no_speech
            } else {
                R.string.aifriend_voice_note_too_short
            }
            toasts.show(ToastEvent(localizedContext.getString(msgRes)))
            return
        }
        zunoViewModel.sendPeerVoiceNote(
            conversationId = peerConversationId,
            audioFile = recorded.file,
            durationSec = recorded.durationSec,
            waveform = recorded.waveform,
        )
    }

    LaunchedEffect(peerConversationId) {
        zunoViewModel.loadPeerChat(peerConversationId)
        zunoViewModel.markPeerChatRead(peerConversationId)
        onRequestMessagesNotificationsOnce()
    }
    LaunchedEffect(peerConversationId, thread?.messages?.size) {
        if (thread != null) {
            zunoViewModel.markPeerChatRead(peerConversationId)
        }
    }

    com.zuno.ai.ui.screens.PeerChatScreen(
        thread = thread,
        nativeLanguageName = appLanguage.nativeLabel,
        drafts = drafts,
        peerIdeas = peerIdeas,
        peerIdeasLoading = peerIdeasLoading,
        translatingMessageIds = translatingIds,
        activeVoiceNoteId = activeVoiceNoteKey,
        voiceNoteProgress = voiceNoteProgress,
        isRecordingVoiceNote = peerIsRecording,
        recordingElapsedSec = peerRecordingElapsed,
        recordingLiveBars = peerRecordingBars,
        onRefresh = { zunoViewModel.loadPeerChat(peerConversationId, silent = true) },
        onBack = {
            peerVoiceRecorder.cancel()
            tts.stop()
            onBack()
        },
        onSendMessage = { text -> zunoViewModel.sendPeerMessage(peerConversationId, text) },
        onListen = { text ->
            tts.speak(
                text = text,
                language = thread?.conversation?.language ?: language.code,
                nativeLanguage = appLanguage.code,
                voiceKey = activeTutorId,
            )
        },
        onRequestTranslation = { msg ->
            if (msg.id !in translatingIds) {
                translatingIds = translatingIds + msg.id
                zunoViewModel.translatePeerMessage(peerConversationId, msg.id) {
                    translatingIds = translatingIds - msg.id
                }
            }
        },
        onRequestIdeas = {
            if (peerIdeas == null && !peerIdeasLoading) {
                peerIdeasLoading = true
                scope.launch {
                    val loaded = zunoViewModel.loadPeerIdeas(
                        conversationId = peerConversationId,
                        lastMessageId = lastPeerMsgId,
                        targetLanguage = thread?.conversation?.language ?: language.code,
                        partnerName = thread?.partner?.name,
                        lastLine = lastIncomingMsg?.text,
                        recentMessages = recentPeerMessages.map { it.isMine to it.text },
                    )
                    peerIdeas = loaded
                    peerIdeasLoading = false
                }
            }
        },
        onAttach = onAttach,
        onRemoveAttachment = { zunoViewModel.removeAttachment(peerConversationId, it.localId) },
        onRetryAttachment = { zunoViewModel.retryAttachment(peerConversationId, it.localId) },
        onOpenAttachment = onOpenAttachment,
        onStartVoiceNote = {
            withMicrophone {
                tts.stop()
                val started = peerVoiceRecorder.start { autoResult ->
                    submitPeerVoiceNote(autoResult)
                }
                if (!started) {
                    toasts.show(ToastEvent(localizedContext.getString(R.string.aifriend_voice_note_too_short)))
                }
            }
        },
        onCancelVoiceNoteRecording = { peerVoiceRecorder.cancel() },
        onSendVoiceNoteRecording = { submitPeerVoiceNote(peerVoiceRecorder.stop()) },
        onTogglePlayVoiceNote = { msgId, url ->
            tts.togglePlayUrl(playbackKey = msgId, url = url)
        },
        onStartCall = {
            peerVoiceRecorder.cancel()
            onStartCall()
        },
        onJoinCall = { callId ->
            peerVoiceRecorder.cancel()
            onJoinCall(callId)
        },
        onDeclineCall = { callId ->
            zunoViewModel.declinePeerCall(peerConversationId, callId)
        },
        onTogglePartner = { partner, add ->
            zunoViewModel.togglePartner(partner.id, add) { added ->
                toasts.show(
                    ToastEvent(
                        message = localizedContext.getString(
                            if (added) R.string.member_partner_added_toast else R.string.member_partner_removed_toast,
                            partner.name,
                        ),
                        icon = ToastIcon.Check,
                        actionLabel = localizedContext.getString(R.string.common_undo),
                        onAction = { zunoViewModel.togglePartner(partner.id, !added) },
                    ),
                )
            }
        },
        onToggleMute = { muted ->
            zunoViewModel.mutePeerChat(peerConversationId, muted) {
                toasts.show(
                    ToastEvent(
                        localizedContext.getString(
                            if (it) R.string.member_chat_muted_toast else R.string.member_chat_unmuted_toast,
                        ),
                        ToastIcon.Check,
                    ),
                )
            }
        },
        onReportUser = { reason, details, alsoBlock, onDone ->
            zunoViewModel.reportPeerUser(peerConversationId, reason, details, alsoBlock) { blocked ->
                onDone(blocked)
            }
        },
        onDeleteChat = {
            zunoViewModel.deletePeerChat(peerConversationId) {
                onBack()
                toasts.show(
                    ToastEvent(
                        localizedContext.getString(R.string.member_chat_deleted_toast),
                        ToastIcon.Trash,
                    ),
                )
            }
        },
        modifier = modifier,
    )
}
