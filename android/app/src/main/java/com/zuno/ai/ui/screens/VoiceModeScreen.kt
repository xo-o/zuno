package com.zuno.ai.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zuno.ai.R
import com.zuno.ai.avatar.audio.AvatarSpeechSink
import com.zuno.ai.avatar.catalog.TutorAvatarCatalog
import com.zuno.ai.avatar.model.TutorAvatarProfile
import com.zuno.ai.avatar.ui.TutorStageAvatar
import com.zuno.ai.data.AudioAlertUi
import com.zuno.ai.data.CoachPrompts
import com.zuno.ai.data.LessonCardUi
import com.zuno.ai.data.LessonStageKind
import com.zuno.ai.data.LessonStageUi
import com.zuno.ai.data.LessonTurnUi
import com.zuno.ai.data.PronunciationEvalUi
import com.zuno.ai.data.RescuePayloadUi
import com.zuno.ai.data.WordLookupResult
import com.zuno.ai.data.normalizeVocabPhraseKey
import com.zuno.ai.ui.components.AiFriendWordLookupCard
import com.zuno.ai.ui.components.LessonInlineComposer
import com.zuno.ai.ui.components.ZunoClozePromptBubble
import com.zuno.ai.ui.components.ZunoScramblePromptBubble
import com.zuno.ai.data.WritingEvalUi
import com.zuno.ai.model.ChatMessage
import com.zuno.ai.model.Speaker
import com.zuno.ai.ui.components.BubbleActionChip
import com.zuno.ai.ui.components.CallAvatarItem
import com.zuno.ai.ui.components.LiveKitVideoFeed
import com.zuno.ai.ui.components.SharedVoiceOrbController
import com.zuno.ai.ui.components.TurnPillState
import com.zuno.ai.ui.components.VoiceOrbState
import com.zuno.ai.ui.components.ZunoAssistantBubble
import com.zuno.ai.ui.components.ZunoAudioPromptBubble
import com.zuno.ai.ui.components.ZunoOpenToSpeakAvatar
import com.zuno.ai.ui.components.ZunoPauseLessonModal
import com.zuno.ai.ui.components.ZunoWordLookupInlineCard
import com.zuno.ai.ui.components.ZunoCallControlsBar
import com.zuno.ai.ui.components.ZunoTopicCallControlsBar
import com.zuno.ai.ui.components.ZunoCallTopBar
import com.zuno.ai.ui.components.ZunoTopicSessionTopBar
import com.zuno.ai.ui.components.ZunoChip
import com.zuno.ai.ui.components.ZunoFeedbackPill
import com.zuno.ai.ui.components.ZunoIcon
import com.zuno.ai.ui.components.ZunoIconButtonSize
import com.zuno.ai.ui.components.ZunoLessonCoachCard
import com.zuno.ai.ui.components.ZunoMenuAction
import com.zuno.ai.ui.components.ZunoOverflowMenu
import com.zuno.ai.ui.components.ZunoTabbedCoachCard
import com.zuno.ai.ui.components.ZunoTurnPillRow
import com.zuno.ai.ui.components.ZunoUserBubble
import com.zuno.ai.ui.components.ZunoVoiceOrb
import com.zuno.ai.ui.components.ZunoVoiceWaveform
import com.zuno.ai.ui.components.rememberTurnPillState
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoTheme
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoCanvasBackground
import com.zuno.ai.ui.theme.zunoGlassMediaPill
import com.zuno.ai.ui.theme.zunoLayout
import io.livekit.android.room.Room
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min

/** What the live call is doing, as shown under the orb. */
enum class VoiceCallStatus(val orb: VoiceOrbState) {
    Connecting(VoiceOrbState.Connecting),
    Listening(VoiceOrbState.Listening),
    Muted(VoiceOrbState.Idle),
    Thinking(VoiceOrbState.Thinking),
    Speaking(VoiceOrbState.Speaking),
}

/** Explicit presentation contract so Home Free Talk never leaks into Chats AI Friend calls. */
enum class VoiceCallMode {
    HomeAudioOnly,
    AiFriendCall,
    Lesson,
}

/** Where the orb sits on Home and in a standard call, as a share of the space under the top bar. */
internal const val OrbTopFraction = 0.21f


/**
 * Voice mode — handles both standard live tutor calls (Free Talk / Roleplay) and the
 * 5-stage `03g` interactive voice lesson flow (`03a` Teach & Model → `03b` Shadow → `03c` Build → `03d` Recall → `03e/03f` Roleplay).
 */
@Composable
fun VoiceModeScreen(
    status: VoiceCallStatus,
    level: () -> Float,
    startedAtMillis: Long?,
    tutorLine: String?,
    userLine: String? = null,
    turns: List<ChatMessage> = emptyList(),
    isMuted: Boolean,
    menu: List<ZunoMenuAction>,
    onEnd: () -> Unit,
    onInterrupt: () -> Unit,
    onToggleMute: () -> Unit,
    isLessonMode: Boolean = false,
    lessonPosition: Int = 1,
    lessonTitle: String = "",
    lessonTutorName: String = "ZunoAI",
    learnerLevel: String = "B1",
    lessonStage: LessonStageUi? = null,
    lessonTurns: List<LessonTurnUi> = emptyList(),
    pronunciationEval: PronunciationEvalUi? = null,
    writingEval: WritingEvalUi? = null,
    audioAlert: AudioAlertUi? = null,
    rescuePayload: RescuePayloadUi? = null,
    isQuietMode: Boolean = false,
    isReconnecting: Boolean = false,
    hasConnectionLost: Boolean = false,
    reconnectedBanner: String? = null,
    savedVocabPhrases: Set<String> = emptySet(),
    targetLanguageName: String = "Spanish",
    onLessonAction: (action: String, payload: String?) -> Unit = { _, _ -> },
    onSendTextTurn: (text: String, source: String) -> Unit = { _, _ -> },
    onToggleQuietMode: ((Boolean) -> Unit)? = null,
    onPauseLesson: (() -> Unit)? = null,
    onResumeLesson: (() -> Unit)? = null,
    initialLessonPaused: Boolean = false,
    onFinishEarly: (() -> Unit)? = null,
    onReconnect: (() -> Unit)? = null,
    onLookupWord: (suspend (word: String, sentence: String) -> WordLookupResult?)? = null,
    onSaveLookupWord: ((word: String, translation: String?) -> Unit)? = null,
    onPlayLocalSample: ((text: String, slow: Boolean) -> Unit)? = null,
    onDismissKeyboardTip: () -> Unit = {},
    sessionKindLabel: String = "Free talk",
    languageLevelLabel: String = "Spanish $learnerLevel",
    initialCaptionsOn: Boolean? = null,
    isAudioOnly: Boolean = false,
    callMode: VoiceCallMode = when {
        isLessonMode -> VoiceCallMode.Lesson
        isAudioOnly -> VoiceCallMode.HomeAudioOnly
        else -> VoiceCallMode.AiFriendCall
    },
    userName: String = "You",
    userInitial: String = "Y",
    userImageUrl: String? = null,
    isCameraOn: Boolean = false,
    isSpeakerOn: Boolean = true,
    room: Room? = null,
    localVideoTrack: VideoTrack? = null,
    tutor: TutorAvatarProfile = TutorAvatarCatalog.DEFAULT_TUTOR,
    avatarSpeechSink: AvatarSpeechSink? = null,
    coachPrompts: CoachPrompts = CoachPrompts(),
    onMinimize: (() -> Unit)? = null,
    onToggleCamera: () -> Unit = {},
    onToggleSpeaker: () -> Unit = {},
    onSpeakCoachPhrase: (String) -> Unit = {},
    onTranslate: ((String) -> Unit)? = null,
    onTranslateTurn: ((String, String) -> Unit)? = null,
    onSlowReplay: ((String) -> Unit)? = null,
    onSwitchTopic: (() -> Unit)? = null,
    userAudioLevel: () -> Float = level,
    activeSpeaker: Speaker? = null,
    hasError: Boolean = false,
    sharedOrbController: SharedVoiceOrbController? = null,
    isOrbOwner: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val effectiveIsLesson = callMode == VoiceCallMode.Lesson || isLessonMode || lessonStage != null
    val effectiveAudioOnly = callMode == VoiceCallMode.HomeAudioOnly
    val effectiveCameraOn = isCameraOn && !effectiveAudioOnly && !effectiveIsLesson
    val defaultCaptions = if (effectiveIsLesson) true else (initialCaptionsOn ?: false)
    var captionsOn by rememberSaveable(effectiveIsLesson, initialCaptionsOn) { mutableStateOf(defaultCaptions) }
    var composerOpen by rememberSaveable(effectiveIsLesson) { mutableStateOf(isQuietMode) }
    var composerFocusKey by remember { mutableIntStateOf(0) }
    var lessonPausedModalVisible by rememberSaveable(initialLessonPaused) { mutableStateOf(initialLessonPaused) }

    LaunchedEffect(isQuietMode) {
        if (isQuietMode) {
            if (effectiveIsLesson) {
                composerOpen = true
                composerFocusKey++
            } else {
                captionsOn = true
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, effectiveIsLesson, status, hasError) {
        if (!effectiveIsLesson) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP &&
                    !lessonPausedModalVisible &&
                    status != VoiceCallStatus.Connecting &&
                    !hasError
                ) {
                    lessonPausedModalVisible = true
                    if (onPauseLesson != null) {
                        onPauseLesson()
                    } else {
                        onLessonAction("pause_session", null)
                    }
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }
    }

    val handleExitRequest = {
        when {
            effectiveIsLesson -> onEnd()
            onMinimize != null -> onMinimize()
            else -> onEnd()
        }
    }
    BackHandler(onBack = handleExitRequest)

    // 6.0-second silence timer in 03d Active Recall to subtly pulse the `First word` chip
    var pulseFirstWord by remember { mutableStateOf(false) }
    val inActiveRecall = lessonStage?.stage == LessonStageKind.ActiveRecall
    LaunchedEffect(inActiveRecall, status, userLine, rescuePayload) {
        pulseFirstWord = false
        if (inActiveRecall && status == VoiceCallStatus.Listening && userLine.isNullOrBlank() && rescuePayload == null) {
            delay(6_000)
            pulseFirstWord = true
        }
    }

    val elapsedRaw = rememberElapsed(startedAtMillis, paused = lessonPausedModalVisible)
    val elapsed = if (status == VoiceCallStatus.Connecting && startedAtMillis == null) "" else elapsedRaw
    val topBarLabel = when {
        effectiveIsLesson -> stringResource(R.string.voice_ui_course_session)
        effectiveCameraOn -> stringResource(R.string.call_video_label)
        !effectiveAudioOnly -> stringResource(R.string.call_voice_label)
        else -> sessionKindLabel
    }
    val topAvatars = remember(tutor, userInitial, userImageUrl, effectiveCameraOn, effectiveAudioOnly, effectiveIsLesson) {
        buildList {
            add(CallAvatarItem(initial = tutor.displayName.take(1), tutor = tutor))
            if (!effectiveIsLesson && (!effectiveAudioOnly || effectiveCameraOn)) {
                add(CallAvatarItem(initial = userInitial, imageUrl = userImageUrl))
            }
        }
    }

    val usingSharedOrb = sharedOrbController != null && effectiveAudioOnly && !effectiveIsLesson && !captionsOn
    if (sharedOrbController != null && isOrbOwner && !usingSharedOrb) {
        SideEffect {
            sharedOrbController.isVisible = false
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .then(if (usingSharedOrb) Modifier else Modifier.zunoCanvasBackground())
            .statusBarsPadding()
            .navigationBarsPadding()
            .then(if (effectiveIsLesson || captionsOn) Modifier.imePadding() else Modifier),
    ) {
        if (effectiveIsLesson) {
            val stageNum = lessonStage?.stageNumber ?: 1
            val totalStages = (lessonStage?.totalStages ?: 4).coerceAtLeast(1)
            val shortStageName = when (stageNum) {
                1 -> stringResource(R.string.lesson_stage_short_learn)
                2 -> stringResource(R.string.lesson_stage_short_build)
                3 -> stringResource(R.string.lesson_stage_short_recall)
                else -> stringResource(R.string.lesson_stage_short_roleplay)
            }
            ZunoTopicSessionTopBar(
                title = lessonTitle.ifBlank { topBarLabel },
                elapsed = if (status == VoiceCallStatus.Connecting) "" else elapsed,
                stageName = shortStageName,
                stageProgress = "$stageNum/$totalStages",
                onBack = handleExitRequest,
                trailing = {
                    if (menu.isNotEmpty()) {
                        ZunoOverflowMenu(menu, size = ZunoIconButtonSize.Large)
                    } else {
                        Spacer(Modifier.size(44.dp))
                    }
                },
            )
        } else {
            ZunoCallTopBar(
                sessionLabel = topBarLabel,
                elapsed = if (status == VoiceCallStatus.Connecting) "" else elapsed,
                showAvatars = if (effectiveAudioOnly) false else captionsOn,
                avatars = topAvatars,
                showZunoLogo = false,
                onBack = handleExitRequest,
                trailing = {
                    if (menu.isNotEmpty()) {
                        ZunoOverflowMenu(menu, size = ZunoIconButtonSize.Large)
                    } else {
                        Spacer(Modifier.size(44.dp))
                    }
                },
            )
        }

        if (effectiveIsLesson) {
            LessonAvatarVoiceBody(
                status = status,
                level = level,
                userAudioLevel = userAudioLevel,
                activeSpeaker = activeSpeaker,
                hasError = hasError,
                tutorLine = tutorLine,
                userLine = userLine,
                composerOpen = composerOpen,
                composerFocusKey = composerFocusKey,
                isMuted = isMuted,
                isSpeakerOn = isSpeakerOn,
                isQuietMode = isQuietMode,
                isReconnecting = isReconnecting,
                hasConnectionLost = hasConnectionLost,
                reconnectedBanner = reconnectedBanner,
                savedVocabPhrases = savedVocabPhrases,
                targetLanguageName = targetLanguageName,
                tutor = tutor,
                lessonTutorName = lessonTutorName,
                lessonStage = lessonStage,
                lessonTurns = lessonTurns,
                pronunciationEval = pronunciationEval,
                writingEval = writingEval,
                audioAlert = audioAlert,
                rescuePayload = rescuePayload,
                pulseFirstWord = pulseFirstWord,
                onInterrupt = onInterrupt,
                onToggleMute = onToggleMute,
                onToggleSpeaker = onToggleSpeaker,
                onEnd = onEnd,
                onToggleComposer = {
                    val next = !composerOpen
                    composerOpen = next
                    if (next) composerFocusKey++
                },
                onOpenComposer = {
                    composerOpen = true
                    composerFocusKey++
                },
                onLessonAction = onLessonAction,
                onSendTextTurn = onSendTextTurn,
                onReconnect = onReconnect,
                onLookupWord = onLookupWord,
                onSaveLookupWord = onSaveLookupWord,
                onPlayLocalSample = onPlayLocalSample,
                onDismissKeyboardTip = onDismissKeyboardTip,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        } else {
            PortraitVoiceCallBody(
                status = status,
                level = level,
                userAudioLevel = userAudioLevel,
                activeSpeaker = activeSpeaker,
                hasError = hasError,
                tutorLine = tutorLine,
                userLine = userLine,
                turns = turns,
                rescuePayload = rescuePayload,
                captionsOn = captionsOn,
                isAudioOnly = effectiveAudioOnly,
                isMuted = isMuted,
                isQuietMode = isQuietMode,
                isCameraOn = effectiveCameraOn,
                isSpeakerOn = isSpeakerOn,
                sessionKindLabel = sessionKindLabel,
                learnerLevel = learnerLevel,
                languageLevelLabel = languageLevelLabel,
                userName = userName,
                userInitial = userInitial,
                userImageUrl = userImageUrl,
                room = room,
                localVideoTrack = localVideoTrack,
                tutor = tutor,
                avatarSpeechSink = avatarSpeechSink,
                coachPrompts = coachPrompts,
                onInterrupt = onInterrupt,
                onToggleMute = onToggleMute,
                onToggleCamera = onToggleCamera,
                onToggleSpeaker = onToggleSpeaker,
                onEnd = onEnd,
                onToggleCaptions = { captionsOn = !captionsOn },
                onSpeakCoachPhrase = onSpeakCoachPhrase,
                onTranslate = onTranslate,
                onTranslateTurn = onTranslateTurn,
                onSlowReplay = onSlowReplay,
                onSwitchTopic = onSwitchTopic,
                targetLanguageName = targetLanguageName,
                savedVocabPhrases = savedVocabPhrases,
                onLookupWord = onLookupWord,
                onSaveLookupWord = onSaveLookupWord,
                onPlayLocalSample = onPlayLocalSample,
                onSendTextTurn = onSendTextTurn,
                onToggleQuietMode = onToggleQuietMode,
                sharedOrbController = if (usingSharedOrb) sharedOrbController else null,
                isOrbOwner = isOrbOwner,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }

    if (lessonPausedModalVisible) {
        ZunoPauseLessonModal(
            stageNumber = lessonStage?.stageNumber ?: 1,
            totalStages = (lessonStage?.totalStages ?: 4).coerceAtLeast(1),
            onContinue = {
                lessonPausedModalVisible = false
                if (onResumeLesson != null) {
                    onResumeLesson()
                } else {
                    onLessonAction("resume_session", null)
                }
            },
            onExitLesson = {
                lessonPausedModalVisible = false
                onEnd()
            },
        )
    }
}

@Composable
private fun PortraitVoiceCallBody(
    status: VoiceCallStatus,
    level: () -> Float,
    userAudioLevel: () -> Float,
    activeSpeaker: Speaker?,
    hasError: Boolean,
    tutorLine: String?,
    userLine: String?,
    turns: List<ChatMessage>,
    rescuePayload: RescuePayloadUi?,
    captionsOn: Boolean,
    isAudioOnly: Boolean,
    isMuted: Boolean,
    isQuietMode: Boolean = false,
    isCameraOn: Boolean,
    isSpeakerOn: Boolean,
    sessionKindLabel: String,
    learnerLevel: String,
    languageLevelLabel: String,
    userName: String,
    userInitial: String,
    userImageUrl: String?,
    room: Room?,
    localVideoTrack: VideoTrack?,
    tutor: TutorAvatarProfile,
    avatarSpeechSink: AvatarSpeechSink?,
    coachPrompts: CoachPrompts,
    onInterrupt: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleCamera: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onEnd: () -> Unit,
    onToggleCaptions: () -> Unit,
    onSpeakCoachPhrase: (String) -> Unit,
    onTranslate: ((String) -> Unit)?,
    onTranslateTurn: ((String, String) -> Unit)?,
    onSlowReplay: ((String) -> Unit)?,
    onSwitchTopic: (() -> Unit)?,
    targetLanguageName: String = "Spanish",
    savedVocabPhrases: Set<String> = emptySet(),
    onLookupWord: (suspend (word: String, sentence: String) -> WordLookupResult?)? = null,
    onSaveLookupWord: ((word: String, translation: String?) -> Unit)? = null,
    onPlayLocalSample: ((text: String, slow: Boolean) -> Unit)? = null,
    onSendTextTurn: (text: String, source: String) -> Unit = { _, _ -> },
    onToggleQuietMode: ((Boolean) -> Unit)? = null,
    sharedOrbController: SharedVoiceOrbController? = null,
    isOrbOwner: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val tutorSpeaking = status == VoiceCallStatus.Speaking
    val displaySpeakerName = if (isAudioOnly) "Zuno" else tutor.displayName
    val allowQuietMode = !isAudioOnly
    var quietInputOpen by rememberSaveable(allowQuietMode) { mutableStateOf(allowQuietMode && isQuietMode) }
    var quietFocusKey by remember { mutableIntStateOf(0) }
    var quietDraft by rememberSaveable { mutableStateOf("") }
    var activeWordLookup by remember { mutableStateOf<ActiveWordLookupUi?>(null) }

    LaunchedEffect(isQuietMode, allowQuietMode) {
        quietInputOpen = allowQuietMode && isQuietMode
        if (allowQuietMode && isQuietMode) quietFocusKey++
    }

    val displayTurns = remember(turns, tutorLine, userLine) {
        if (turns.isNotEmpty()) {
            turns.filter { it.text.isNotBlank() }
        } else {
            buildList {
                tutorLine?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    add(ChatMessage(id = "tutor-preview", speaker = Speaker.AGENT, text = it, isFinal = true))
                }
                userLine?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    add(ChatMessage(id = "user-preview", speaker = Speaker.USER, text = it, isFinal = false))
                }
            }
        }
    }
    val hasActiveUserSpeech = displayTurns.any { it.speaker == Speaker.USER && !it.isFinal }
    val turnPillState = rememberTurnPillState(
        status = status,
        userAudioLevel = userAudioLevel,
        activeSpeaker = activeSpeaker,
        hasActiveUserSpeech = hasActiveUserSpeech,
        hasError = hasError,
    )
    val listState = rememberLazyListState()
    val lastTurnText = displayTurns.lastOrNull()?.text.orEmpty()

    var showAudioOnlyHint by rememberSaveable(isAudioOnly) { mutableStateOf(false) }
    LaunchedEffect(showAudioOnlyHint) {
        if (showAudioOnlyHint) {
            delay(3_500L)
            showAudioOnlyHint = false
        }
    }

    LaunchedEffect(captionsOn, displayTurns.size, lastTurnText, rescuePayload) {
        if (!captionsOn) return@LaunchedEffect
        val total = displayTurns.size + if (rescuePayload != null && rescuePayload.text.isNotBlank()) 1 else 0
        if (total > 0) {
            delay(50)
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = ZunoSpace.s4),
        ) {
            AnimatedContent(
                targetState = captionsOn,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "voiceCallCaptionsMode",
                modifier = Modifier.fillMaxSize(),
            ) { showCaptions ->
                when {
                    // `Chats · 13 · AI Friend — Video Call` (`2847:15551`) & `Home · 7 / 7a · Free Talk — Captions, Tap Word & Quiet Mode` (`2738:13222`, `13008:13529`)
                    showCaptions -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = zunoLayout.screenPaddingH),
                            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                        ) {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                                contentPadding = PaddingValues(vertical = ZunoSpace.s4),
                                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                            ) {
                                itemsIndexed(displayTurns, key = { _, turn -> turn.id }) { index, turn ->
                                    val isOlder = index < displayTurns.lastIndex
                                    val turnMod = if (isOlder) Modifier.alpha(0.78f) else Modifier
                                    when (turn.speaker) {
                                        Speaker.AGENT -> {
                                            val baseLabel = if (!isAudioOnly) tutor.displayName else stringResource(R.string.voice_ui_zuno_session_label, sessionKindLabel)
                                            val liveLabel = if (turn.isFinal) baseLabel else "$baseLabel · ${stringResource(R.string.voice_status_dot_speaking)}"
                                            val activeLookupForTurn = activeWordLookup?.takeIf { it.messageId == turn.id }
                                            Column(
                                                modifier = turnMod.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                                            ) {
                                                ZunoAssistantBubble(
                                                    message = turn.text,
                                                    translation = turn.translation,
                                                    senderLabel = liveLabel,
                                                    onListen = {
                                                        onTranslateTurn?.invoke(turn.id, turn.text)
                                                            ?: onTranslate?.invoke(turn.text)
                                                    },
                                                    listenLabel = stringResource(R.string.voice_chip_translate),
                                                    listenIcon = R.drawable.zuno_ic_languages,
                                                    onExplain = { onSlowReplay?.invoke(turn.text) },
                                                    explainLabel = stringResource(R.string.voice_chip_speed_slow),
                                                    explainIcon = R.drawable.zuno_ic_rotate_ccw_secondary,
                                                    highlightedWordRange = activeLookupForTurn?.range,
                                                    onWordTapWithRange = if (onLookupWord != null && turn.isFinal) {
                                                        { word, range ->
                                                            activeWordLookup = ActiveWordLookupUi(
                                                                messageId = turn.id,
                                                                word = word,
                                                                range = range,
                                                                loading = true,
                                                            )
                                                            scope.launch {
                                                                val res = onLookupWord(word, turn.text)
                                                                if (activeWordLookup?.messageId == turn.id && activeWordLookup?.word == word) {
                                                                    activeWordLookup = activeWordLookup?.copy(loading = false, result = res)
                                                                }
                                                            }
                                                        }
                                                    } else null,
                                                )
                                                if (activeLookupForTurn != null) {
                                                    val lookupWord = activeLookupForTurn.result?.word?.ifBlank { null } ?: activeLookupForTurn.word
                                                    val isSaved = activeLookupForTurn.result?.alreadySaved == true ||
                                                        normalizeVocabPhraseKey(lookupWord) in savedVocabPhrases
                                                    AiFriendWordLookupCard(
                                                        word = activeLookupForTurn.word,
                                                        result = activeLookupForTurn.result,
                                                        loading = activeLookupForTurn.loading,
                                                        isSaved = isSaved,
                                                        onListen = { phrase -> onPlayLocalSample?.invoke(phrase, false) ?: onSpeakCoachPhrase(phrase) },
                                                        onListenSlow = { phrase -> onPlayLocalSample?.invoke(phrase, true) ?: onSlowReplay?.invoke(phrase) },
                                                        onSave = {
                                                            val res = activeLookupForTurn.result
                                                            val phrase = res?.word?.ifBlank { null } ?: activeLookupForTurn.word
                                                            onSaveLookupWord?.invoke(phrase, res?.translation)
                                                        },
                                                        onDismiss = { activeWordLookup = null },
                                                    )
                                                }
                                            }
                                        }
                                        Speaker.USER -> {
                                            ZunoUserBubble(
                                                message = turn.text,
                                                senderLabel = if (turn.isFinal) stringResource(R.string.chat_sender_you) else stringResource(R.string.voice_you_speaking),
                                                modifier = turnMod,
                                            )
                                        }
                                    }
                                }

                                if (rescuePayload != null && rescuePayload.text.isNotBlank()) {
                                    item(key = "free_talk_rescue_pill") {
                                        ZunoFeedbackPill(text = rescuePayload.text, fillWidth = true)
                                    }
                                }
                            }

                            val effectiveQuietOpen = allowQuietMode && quietInputOpen
                            ZunoTurnPillRow(
                                state = if (effectiveQuietOpen) TurnPillState.Write else turnPillState,
                                speakerName = displaySpeakerName,
                                audioLevel = level,
                                userAudioLevel = userAudioLevel,
                                onClick = {
                                    if (effectiveQuietOpen) {
                                        quietInputOpen = false
                                        onToggleQuietMode?.invoke(false)
                                    } else {
                                        when (turnPillState) {
                                            TurnPillState.Speaking -> onInterrupt()
                                            TurnPillState.Muted -> onToggleMute()
                                            else -> Unit
                                        }
                                    }
                                },
                            )

                            if (effectiveQuietOpen) {
                                LessonInlineComposer(
                                    value = quietDraft,
                                    onValueChange = { quietDraft = it },
                                    placeholder = stringResource(R.string.free_talk_quiet_placeholder, targetLanguageName),
                                    autoFocus = true,
                                    focusRequestKey = quietFocusKey,
                                    onSend = {
                                        val clean = quietDraft.trim()
                                        if (clean.isNotEmpty()) {
                                            onSendTextTurn(clean, "quiet")
                                            quietDraft = ""
                                        }
                                    },
                                )
                            } else if (!isAudioOnly) {
                                ZunoTabbedCoachCard(
                                    prompts = coachPrompts,
                                    onSpeakPhrase = onSpeakCoachPhrase,
                                )
                            }
                        }
                    }

                    // `Chats · 14 / 14b · AI Friend — Video/Voice Call (No Captions)` (`7353:15475`, `11076:13324`)
                    // Always shows both stacked tiles (AI Friend avatar on top, User camera or placeholder on bottom).
                    !isAudioOnly -> {
                        val aiStatusSubtitle = when (status) {
                            VoiceCallStatus.Speaking -> "${stringResource(R.string.voice_status_dot_speaking)} · $sessionKindLabel"
                            VoiceCallStatus.Connecting -> stringResource(R.string.voice_connecting)
                            VoiceCallStatus.Thinking -> stringResource(R.string.voice_thinking)
                            VoiceCallStatus.Muted -> stringResource(R.string.voice_status_dot_muted)
                            VoiceCallStatus.Listening -> "${stringResource(R.string.voice_status_dot_listening)} · $sessionKindLabel"
                        }
                        StackedAiVideoParticipants(
                            tutor = tutor,
                            avatarSpeechSink = avatarSpeechSink,
                            tutorSpeaking = tutorSpeaking,
                            showUserTile = true,
                            isMuted = isMuted,
                            audioLevel = level,
                            sessionKindLabel = aiStatusSubtitle,
                            learnerLevel = learnerLevel,
                            userName = userName,
                            userInitial = userInitial,
                            userImageUrl = userImageUrl,
                            room = room,
                            localVideoTrack = localVideoTrack,
                            onInterrupt = onInterrupt,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s8),
                        )
                    }

                    // `Home · 6 / 6a / 6b` (`7383:13309`, `11015:14525`, `11015:14576`) — Blue Voice Orb states
                    else -> {
                        val orbState = when (status) {
                            VoiceCallStatus.Speaking -> VoiceOrbState.Speaking
                            VoiceCallStatus.Listening -> VoiceOrbState.Listening
                            VoiceCallStatus.Connecting -> VoiceOrbState.Connecting
                            VoiceCallStatus.Thinking -> VoiceOrbState.Thinking
                            VoiceCallStatus.Muted -> VoiceOrbState.Listening
                        }
                        var orbAnchor by remember { mutableStateOf<Pair<Offset, Float>?>(null) }
                        if (sharedOrbController != null && isOrbOwner) {
                            SideEffect {
                                orbAnchor?.let { (center, sizePx) ->
                                    sharedOrbController.updateAnchor(center, sizePx)
                                }
                                sharedOrbController.orbState = orbState
                                sharedOrbController.scaleMultiplier = 1f
                                sharedOrbController.isMuted = status == VoiceCallStatus.Muted
                                sharedOrbController.audioLevel = level
                                sharedOrbController.isVisible = true
                            }
                        }
                        val orbContentDescription = stringResource(
                            if (tutorSpeaking) R.string.voice_ui_zuno_orb_interrupt_cd else R.string.voice_ui_zuno_orb_active_cd,
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = zunoLayout.screenPaddingH)
                                .clickable(
                                    enabled = tutorSpeaking,
                                    role = Role.Button,
                                    onClick = onInterrupt,
                                )
                                .semantics { contentDescription = orbContentDescription },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(204.dp)
                                        .onGloballyPositioned { coords ->
                                            val pos = coords.positionInRoot()
                                            val center = Offset(
                                                pos.x + coords.size.width / 2f,
                                                pos.y + coords.size.height / 2f,
                                            )
                                            val sizePx = min(coords.size.width, coords.size.height).toFloat()
                                            orbAnchor = center to sizePx
                                            if (sharedOrbController != null && isOrbOwner) {
                                                sharedOrbController.updateAnchor(center, sizePx)
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (sharedOrbController == null) {
                                        ZunoVoiceOrb(
                                            state = orbState,
                                            size = 204.dp,
                                            audioLevel = level,
                                            isMuted = status == VoiceCallStatus.Muted,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(ZunoSpace.s24))
                                Text(
                                    text = "Zuno",
                                    style = ZunoType.TitleLarge,
                                    color = ZunoColors.TextPrimary,
                                )
                                Spacer(Modifier.height(ZunoSpace.s8))
                                Text(
                                    text = stringResource(
                                        when (status) {
                                            VoiceCallStatus.Connecting -> R.string.voice_connecting
                                            VoiceCallStatus.Listening -> R.string.voice_listening
                                            VoiceCallStatus.Muted -> R.string.voice_muted
                                            VoiceCallStatus.Thinking -> R.string.voice_thinking
                                            VoiceCallStatus.Speaking -> R.string.voice_speak_anytime_interrupt
                                        },
                                    ),
                                    style = ZunoType.CaptionRegular,
                                    color = ZunoColors.TextSecondary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }

            // `Home · 6c · Tap Video → Audio-only Hint` (`11068:13557`)
            AudioOnlyHintPill(
                visible = isAudioOnly && showAudioOnlyHint,
                onDismiss = { showAudioOnlyHint = false },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s12),
            )
        }

        val effectiveQuietOpen = allowQuietMode && quietInputOpen
        val cameraDisabledByCaptions = !isAudioOnly && captionsOn
        ZunoCallControlsBar(
            isMuted = isMuted || effectiveQuietOpen,
            isCameraOn = isCameraOn && !captionsOn,
            isSpeakerOn = isSpeakerOn,
            isCaptionsOn = captionsOn,
            cameraAvailable = !isAudioOnly && !captionsOn,
            allowDisabledCameraClick = isAudioOnly,
            showCameraAndSpeaker = !isAudioOnly,
            endCallLabel = stringResource(R.string.voice_end_call),
            rightSlotIcon = R.drawable.zuno_ic_captions,
            onToggleMute = {
                if (effectiveQuietOpen) {
                    quietInputOpen = false
                    onToggleQuietMode?.invoke(false)
                } else {
                    onToggleMute()
                }
            },
            onToggleCamera = {
                if (isAudioOnly) {
                    showAudioOnlyHint = true
                } else if (!cameraDisabledByCaptions) {
                    onToggleCamera()
                }
            },
            onEndCall = onEnd,
            onToggleSpeaker = onToggleSpeaker,
            onToggleCaptions = {
                val turningCaptionsOn = !captionsOn
                if (turningCaptionsOn && isCameraOn && !isAudioOnly) {
                    onToggleCamera()
                }
                if (captionsOn && effectiveQuietOpen) {
                    quietInputOpen = false
                    onToggleQuietMode?.invoke(false)
                }
                onToggleCaptions()
            },
        )
    }
}

@Composable
private fun AudioOnlyHintPill(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(ZunoColors.BgElevated.copy(alpha = 0.88f), CircleShape)
                .border(1.dp, ZunoColors.BorderSubtle, CircleShape)
                .clickable(role = Role.Button, onClick = onDismiss)
                .padding(horizontal = ZunoSpace.s12, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.voice_audio_only_home_hint),
                style = ZunoType.Micro.copy(fontWeight = FontWeight.Normal),
                color = ZunoColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StackedAiVideoParticipants(
    tutor: TutorAvatarProfile,
    avatarSpeechSink: AvatarSpeechSink?,
    tutorSpeaking: Boolean,
    isMuted: Boolean,
    audioLevel: () -> Float,
    sessionKindLabel: String,
    learnerLevel: String,
    userName: String,
    userInitial: String,
    userImageUrl: String?,
    room: Room?,
    localVideoTrack: VideoTrack?,
    onInterrupt: () -> Unit,
    modifier: Modifier = Modifier,
    showUserTile: Boolean = true,
) {
    Column(
        modifier = modifier.animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
    ) {
        AiTutorVideoTile(
            tutor = tutor,
            avatarSpeechSink = avatarSpeechSink,
            tutorSpeaking = tutorSpeaking,
            audioLevel = audioLevel,
            subtitle = sessionKindLabel,
            onInterrupt = onInterrupt,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        )
        if (showUserTile) {
            UserVideoTile(
                userName = userName,
                userInitial = userInitial,
                userImageUrl = userImageUrl,
                learnerLevel = learnerLevel,
                isMuted = isMuted,
                room = room,
                localVideoTrack = localVideoTrack,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun AiTutorVideoTile(
    tutor: TutorAvatarProfile,
    avatarSpeechSink: AvatarSpeechSink?,
    tutorSpeaking: Boolean,
    audioLevel: () -> Float,
    subtitle: String,
    onInterrupt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tileShape = RoundedCornerShape(ZunoRadius.xxl)
    val scrim = Brush.verticalGradient(
        0f to Color.Transparent,
        0.55f to ZunoColors.ScrimVideoMid,
        1f to ZunoColors.ScrimVideoBottom,
    )

    val tutorInterruptCd = stringResource(R.string.voice_ui_tutor_interrupt_cd, tutor.displayName)
    Box(
        modifier = modifier
            .clip(tileShape)
            .background(ZunoColors.SurfaceDefault)
            .border(
                width = if (tutorSpeaking) 1.5.dp else 1.dp,
                color = if (tutorSpeaking) ZunoColors.StatusSpeaking else ZunoColors.BorderDefault,
                shape = tileShape,
            )
            .clickable(
                enabled = tutorSpeaking,
                role = Role.Button,
                onClick = onInterrupt,
            )
            .semantics { contentDescription = tutorInterruptCd },
    ) {
        TutorStageAvatar(
            tutor = tutor,
            speechSink = avatarSpeechSink,
            contentDescription = tutor.displayName,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(98.dp)
                .background(scrim),
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s10),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .zunoGlassMediaPill(CircleShape)
                        .padding(horizontal = ZunoSpace.s8, vertical = ZunoSpace.s4),
                    horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ZunoIcon(
                        icon = R.drawable.zuno_ic_t_sparkles,
                        size = 11.dp,
                        tint = ZunoColors.IconPrimary,
                    )
                    Text(
                        text = stringResource(R.string.messages_filter_ai_tutor),
                        style = ZunoType.Micro,
                        color = ZunoColors.TextPrimary,
                        maxLines = 1,
                    )
                }
                if (tutorSpeaking) {
                    Box(
                        modifier = Modifier
                            .height(22.dp)
                            .zunoGlassMediaPill(CircleShape)
                            .padding(horizontal = ZunoSpace.s8),
                        contentAlignment = Alignment.Center,
                    ) {
                        ZunoVoiceWaveform(
                            active = true,
                            audioLevel = audioLevel,
                            modifier = Modifier.width(23.dp),
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .zunoGlassMediaPill(CircleShape)
                            .padding(horizontal = 7.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ZunoIcon(
                            icon = R.drawable.zuno_ic_t_mic,
                            size = 12.dp,
                            tint = ZunoColors.IconPrimary,
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2)) {
                Text(
                    text = tutor.displayName,
                    style = ZunoType.BodyMediumStrong,
                    color = ZunoColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = ZunoType.FootnoteRegular,
                    color = if (tutorSpeaking) ZunoColors.StatusSpeaking else ZunoColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun UserVideoTile(
    userName: String,
    userInitial: String,
    userImageUrl: String?,
    learnerLevel: String,
    isMuted: Boolean,
    room: Room?,
    localVideoTrack: VideoTrack?,
    modifier: Modifier = Modifier,
) {
    val tileShape = RoundedCornerShape(ZunoRadius.xxl)
    val scrim = Brush.verticalGradient(
        0f to Color.Transparent,
        0.55f to ZunoColors.ScrimVideoMid,
        1f to ZunoColors.ScrimVideoBottom,
    )

    Box(
        modifier = modifier
            .clip(tileShape)
            .background(ZunoColors.SurfaceDefault)
            .border(1.dp, ZunoColors.BorderDefault, tileShape),
    ) {
        if (localVideoTrack != null) {
            LiveKitVideoFeed(
                room = room,
                videoTrack = localVideoTrack,
                mirror = true,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(98.dp)
                    .background(scrim),
            )
        } else {
            ZunoOpenToSpeakAvatar(
                initial = userInitial.take(1).uppercase(),
                imageUrl = userImageUrl,
                size = 68.dp,
                openToSpeak = false,
                textStyle = ZunoType.TitleLarge,
                modifier = Modifier.align(Alignment.Center),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ZunoSpace.s12, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .zunoGlassMediaPill(CircleShape)
                        .padding(horizontal = 7.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ZunoIcon(
                        icon = if (isMuted) R.drawable.zuno_ic_mic_off else R.drawable.zuno_ic_t_mic,
                        size = 12.dp,
                        tint = if (isMuted) ZunoColors.TextDanger else ZunoColors.IconPrimary,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2)) {
                Text(
                    text = stringResource(R.string.call_you_name, userName.ifBlank { stringResource(R.string.chat_sender_you) }),
                    style = ZunoType.BodyMediumStrong,
                    color = ZunoColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${if (isMuted) stringResource(R.string.voice_status_dot_muted) else stringResource(R.string.voice_status_dot_listening)} · $learnerLevel",
                    style = ZunoType.FootnoteRegular,
                    color = ZunoColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LessonAvatarVoiceBody(
    status: VoiceCallStatus,
    level: () -> Float,
    userAudioLevel: () -> Float,
    activeSpeaker: Speaker?,
    hasError: Boolean,
    tutorLine: String?,
    userLine: String?,
    composerOpen: Boolean,
    composerFocusKey: Int,
    isMuted: Boolean,
    isSpeakerOn: Boolean,
    isQuietMode: Boolean,
    isReconnecting: Boolean,
    hasConnectionLost: Boolean,
    reconnectedBanner: String?,
    savedVocabPhrases: Set<String>,
    targetLanguageName: String,
    tutor: TutorAvatarProfile,
    lessonTutorName: String,
    lessonStage: LessonStageUi?,
    lessonTurns: List<LessonTurnUi>,
    pronunciationEval: PronunciationEvalUi?,
    writingEval: WritingEvalUi?,
    audioAlert: AudioAlertUi?,
    rescuePayload: RescuePayloadUi?,
    pulseFirstWord: Boolean,
    onInterrupt: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onEnd: () -> Unit,
    onToggleComposer: () -> Unit,
    onOpenComposer: () -> Unit,
    onLessonAction: (action: String, payload: String?) -> Unit,
    onSendTextTurn: (text: String, source: String) -> Unit,
    onReconnect: (() -> Unit)?,
    onLookupWord: (suspend (word: String, sentence: String) -> WordLookupResult?)?,
    onSaveLookupWord: ((word: String, translation: String?) -> Unit)?,
    onPlayLocalSample: ((text: String, slow: Boolean) -> Unit)?,
    onDismissKeyboardTip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tutorSpeaking = status == VoiceCallStatus.Speaking
    val stageKind = lessonStage?.stage
    val tutorName = lessonTutorName.ifBlank { tutor.displayName }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var draftText by remember(lessonStage?.stage, lessonStage?.seq, lessonStage?.card) { mutableStateOf("") }
    val selectedTileIndices = remember(lessonStage?.stage, lessonStage?.seq, lessonStage?.card) {
        androidx.compose.runtime.mutableStateListOf<Int>()
    }

    // UC-10 · Mid-lesson tap-a-word inline lookup state
    var lookupTurnId by remember { mutableStateOf<String?>(null) }
    var lookupWord by remember { mutableStateOf<String?>(null) }
    var lookupResult by remember { mutableStateOf<WordLookupResult?>(null) }
    var lookupLoading by remember { mutableStateOf(false) }

    val displayTurns = remember(lessonTurns, lessonStage, tutorLine, tutorName) {
        if (lessonTurns.isNotEmpty()) {
            lessonTurns
        } else {
            buildList {
                when (val card = lessonStage?.card) {
                    is LessonCardUi.TeachCard -> add(
                        LessonTurnUi(
                            id = "stage-teach",
                            isUser = false,
                            senderLabel = if (tutorSpeaking) context.getString(R.string.voice_ui_sender_speaking, tutorName) else tutorName,
                            text = card.phrase,
                            translation = card.translation.takeIf { it.isNotBlank() },
                            actions = listOf("listen_normal", "listen_slow"),
                            wordLookupEnabled = true,
                        ),
                    )
                    is LessonCardUi.ScaffoldCard -> add(
                        LessonTurnUi(
                            id = "stage-build",
                            isUser = false,
                            senderLabel = tutorName,
                            text = card.prompt,
                            actions = listOf("hint", "reveal"),
                        ),
                    )
                    is LessonCardUi.DictationCard -> add(
                        LessonTurnUi(
                            id = "stage-dict",
                            isUser = false,
                            senderLabel = context.getString(R.string.voice_ui_audio_prompt_hidden, tutorName),
                            text = "",
                            modality = "audio_prompt",
                            textHidden = true,
                            audioDurationSec = card.audioDurationSec,
                            actions = listOf("listen_normal", "listen_slow", "reveal_text"),
                        ),
                    )
                    is LessonCardUi.ListeningCheckCard -> add(
                        LessonTurnUi(
                            id = "stage-lc",
                            isUser = false,
                            senderLabel = context.getString(R.string.voice_ui_audio_clip_hidden, card.speakerRole),
                            text = "",
                            modality = "audio_prompt",
                            textHidden = true,
                            audioDurationSec = card.audioDurationSec,
                            actions = listOf("listen_normal", "listen_slow", "reveal_text"),
                        ),
                    )
                    else -> {
                        val recall = lessonStage?.recallPrompt
                        if (stageKind == LessonStageKind.ActiveRecall && recall != null) {
                            add(
                                LessonTurnUi(
                                    id = "stage-recall",
                                    isUser = false,
                                    senderLabel = tutorName,
                                    text = recall.cue,
                                    actions = listOf("first_word", "reveal"),
                                ),
                            )
                        } else if (!tutorLine.isNullOrBlank()) {
                            val roleLabel = lessonStage?.pill?.role?.takeIf { it.isNotBlank() }?.let { "$it · $tutorName" } ?: tutorName
                            add(
                                LessonTurnUi(
                                    id = "stage-tutor",
                                    isUser = false,
                                    senderLabel = if (tutorSpeaking) context.getString(R.string.voice_ui_sender_speaking, roleLabel) else roleLabel,
                                    text = tutorLine,
                                    actions = if (stageKind == LessonStageKind.Roleplay) {
                                        listOf("listen_normal", "translate", "listen_slow")
                                    } else {
                                        listOf("listen_normal", "listen_slow")
                                    },
                                    wordLookupEnabled = true,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }

    val liveUserText = userLine?.trim()?.takeIf { it.isNotEmpty() && !isQuietMode }
    val lastUserBubble = displayTurns.lastOrNull { it.isUser }?.text?.trim('“', '”', '"', ' ')
    val showLiveUserBubble = liveUserText != null && liveUserText != lastUserBubble
    val hasActiveUserSpeech = showLiveUserBubble || displayTurns.any { it.isUser && !it.isFinal }
    val turnPillState = rememberTurnPillState(
        status = if (isReconnecting) VoiceCallStatus.Connecting else status,
        userAudioLevel = userAudioLevel,
        activeSpeaker = activeSpeaker,
        hasActiveUserSpeech = hasActiveUserSpeech,
        hasError = hasError || hasConnectionLost,
    )
    val listState = rememberLazyListState()
    val lastTurnText = displayTurns.lastOrNull()?.text.orEmpty()

    LaunchedEffect(displayTurns.size, lastTurnText, liveUserText, showLiveUserBubble, rescuePayload, lookupWord) {
        val total = displayTurns.size +
            (if (showLiveUserBubble) 1 else 0) +
            (if (rescuePayload != null) 1 else 0) +
            (if (lookupWord != null) 1 else 0)
        if (total > 0) {
            delay(50)
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(modifier = modifier) {
        if (isReconnecting || hasConnectionLost || !reconnectedBanner.isNullOrBlank()) {
            val bannerText = when {
                isReconnecting -> stringResource(R.string.voice_ui_reconnecting_lesson)
                hasConnectionLost -> stringResource(R.string.voice_ui_connection_paused)
                else -> reconnectedBanner.orEmpty()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s4)
                    .clip(RoundedCornerShape(ZunoRadius.lg))
                    .background(ZunoColors.SurfaceDefault)
                    .border(1.dp, ZunoColors.BorderDefault, RoundedCornerShape(ZunoRadius.lg))
                    .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s8),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = bannerText,
                    style = ZunoType.FootnoteStrong,
                    color = ZunoColors.TextSecondary,
                    modifier = Modifier.weight(1f),
                )
                if (hasConnectionLost && onReconnect != null) {
                    ZunoChip(label = stringResource(R.string.voice_ui_reconnect), selected = true, onClick = onReconnect)
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(bottom = ZunoSpace.s4),
        ) {
            LessonConversationAndCoach(
                displayTurns = displayTurns,
                listState = listState,
                stageKind = stageKind,
                tutorName = tutorName,
                turnPillState = turnPillState,
                isReconnecting = isReconnecting,
                hasConnectionLost = hasConnectionLost,
                audioLevel = level,
                userAudioLevel = userAudioLevel,
                liveUserText = liveUserText,
                showLiveUserBubble = showLiveUserBubble,
                lessonStage = lessonStage,
                pronunciationEval = pronunciationEval,
                writingEval = writingEval,
                audioAlert = audioAlert,
                rescuePayload = rescuePayload,
                pulseFirstWord = pulseFirstWord,
                isQuietMode = isQuietMode,
                composerOpen = composerOpen,
                composerFocusKey = composerFocusKey,
                draftText = draftText,
                selectedTileIndices = selectedTileIndices,
                onDraftChange = { draftText = it },
                onSendText = { txt, src ->
                    val clean = txt.trim()
                    if (clean.isNotEmpty()) {
                        draftText = ""
                        selectedTileIndices.clear()
                        onSendTextTurn(clean, src)
                    }
                },
                onOpenComposer = onOpenComposer,
                lookupTurnId = lookupTurnId,
                lookupWord = lookupWord,
                lookupResult = lookupResult,
                lookupLoading = lookupLoading,
                savedVocabPhrases = savedVocabPhrases,
                targetLanguageName = targetLanguageName,
                onWordTap = { turnId, word, sentence ->
                    if (onLookupWord != null) {
                        lookupTurnId = turnId
                        lookupWord = word
                        lookupResult = null
                        lookupLoading = true
                        scope.launch {
                            lookupResult = onLookupWord(word, sentence)
                            lookupLoading = false
                        }
                    }
                },
                onDismissLookup = {
                    lookupTurnId = null
                    lookupWord = null
                    lookupResult = null
                },
                onSaveLookup = { w, trans ->
                    onSaveLookupWord?.invoke(w, trans)
                    lookupResult = lookupResult?.copy(alreadySaved = true)
                },
                onPlayLocalSample = onPlayLocalSample,
                onDismissKeyboardTip = onDismissKeyboardTip,
                onOpenKeyboardSettings = {
                    runCatching {
                        context.startActivity(
                            Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    }
                },
                onInterrupt = onInterrupt,
                onToggleMute = onToggleMute,
                onLessonAction = onLessonAction,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = zunoLayout.screenPaddingH),
            )
        }

        val hintAvailable = audioAlert == null &&
            rescuePayload?.action != "native_rescue" &&
            (
                stageKind in setOf(
                    LessonStageKind.BuildingBlocks,
                    LessonStageKind.RegisterRewrite,
                    LessonStageKind.ActiveRecall,
                    LessonStageKind.Roleplay,
                    LessonStageKind.ListeningCheck,
                    LessonStageKind.LockIn,
                ) ||
                    lessonStage?.card is LessonCardUi.ClozeCard ||
                    lessonStage?.card is LessonCardUi.WordOrderCard ||
                    lessonStage?.card is LessonCardUi.RegisterRewriteCard ||
                    lessonStage?.card is LessonCardUi.ScaffoldCard ||
                    lessonStage?.card is LessonCardUi.ListeningCheckCard ||
                    lessonStage?.card is LessonCardUi.LockInCard ||
                    lessonStage?.rescueChips?.any { it == "hint" || it == "first_word" } == true
                )

        ZunoTopicCallControlsBar(
            isMuted = isMuted,
            hintAvailable = hintAvailable,
            onToggleMute = onToggleMute,
            onEndCall = onEnd,
            onHintClick = {
                val action = if (stageKind == LessonStageKind.ActiveRecall) "first_word" else "hint"
                onLessonAction(action, null)
            },
            endCallLabel = stringResource(R.string.voice_end_call),
        )
    }
}

@Composable
private fun LessonConversationAndCoach(
    displayTurns: List<LessonTurnUi>,
    listState: androidx.compose.foundation.lazy.LazyListState,
    stageKind: LessonStageKind?,
    tutorName: String,
    turnPillState: TurnPillState,
    isReconnecting: Boolean,
    hasConnectionLost: Boolean,
    audioLevel: () -> Float,
    userAudioLevel: () -> Float,
    liveUserText: String?,
    showLiveUserBubble: Boolean,
    lessonStage: LessonStageUi?,
    pronunciationEval: PronunciationEvalUi?,
    writingEval: WritingEvalUi?,
    audioAlert: AudioAlertUi?,
    rescuePayload: RescuePayloadUi?,
    pulseFirstWord: Boolean,
    isQuietMode: Boolean,
    composerOpen: Boolean,
    composerFocusKey: Int,
    draftText: String,
    selectedTileIndices: MutableList<Int>,
    onDraftChange: (String) -> Unit,
    onSendText: (text: String, source: String) -> Unit,
    onOpenComposer: () -> Unit,
    lookupTurnId: String?,
    lookupWord: String?,
    lookupResult: WordLookupResult?,
    lookupLoading: Boolean,
    savedVocabPhrases: Set<String>,
    targetLanguageName: String,
    onWordTap: (turnId: String, word: String, sentence: String) -> Unit,
    onDismissLookup: () -> Unit,
    onSaveLookup: (word: String, translation: String?) -> Unit,
    onPlayLocalSample: ((text: String, slow: Boolean) -> Unit)?,
    onDismissKeyboardTip: () -> Unit,
    onOpenKeyboardSettings: () -> Unit,
    onInterrupt: () -> Unit,
    onToggleMute: () -> Unit,
    onLessonAction: (action: String, payload: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = ZunoSpace.s4),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
        ) {
            itemsIndexed(displayTurns, key = { _, turn -> turn.id }) { index, turn ->
                val isOlder = index < displayTurns.lastIndex && !showLiveUserBubble
                val turnMod = if (isOlder) Modifier.alpha(0.78f) else Modifier
                Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                    if (!turn.isUser && turn.textHidden) {
                        ZunoAudioPromptBubble(
                            senderLabel = turn.senderLabel,
                            durationSec = turn.audioDurationSec ?: 4f,
                            onReplay = { onLessonAction("listen_normal", null) },
                            onSlowReplay = { onLessonAction("listen_slow", null) },
                            onRevealText = { onLessonAction("reveal_text", null) },
                            modifier = turnMod,
                        )
                    } else if (!turn.isUser) {
                        val actionChips = turn.actions
                            .filterNot { it == "hint" || it == "first_word" }
                            .mapNotNull { actionKey ->
                                val (label, iconRes, cb) = mapTurnAction(actionKey, turn.id, turn.text, onLessonAction, onSaveLookup)
                                if (cb != null && label.isNotBlank()) {
                                    BubbleActionChip(
                                        label = label,
                                        icon = iconRes,
                                        onClick = cb,
                                    )
                                } else {
                                    null
                                }
                            }
                        val speakingLabel = stringResource(R.string.voice_status_dot_speaking)
                        val speakingSuffix = stringResource(R.string.voice_ui_speaking_suffix)
                        val displaySender = if (
                            !turn.isFinal &&
                            !turn.senderLabel.contains("Speaking", ignoreCase = true) &&
                            !turn.senderLabel.contains(speakingLabel, ignoreCase = true) &&
                            !turn.senderLabel.contains(speakingSuffix, ignoreCase = true)
                        ) {
                            "${turn.senderLabel} · $speakingLabel"
                        } else {
                            turn.senderLabel
                        }
                        ZunoAssistantBubble(
                            message = turn.text,
                            translation = if (stageKind == LessonStageKind.ActiveRecall) null else turn.translation,
                            senderLabel = displaySender,
                            extraActions = actionChips,
                            onWordTap = if (turn.wordLookupEnabled) {
                                { tapped -> onWordTap(turn.id, tapped, turn.text) }
                            } else {
                                null
                            },
                            modifier = turnMod,
                        )
                        if (lookupTurnId == turn.id && lookupWord != null) {
                            val activeWord = lookupResult?.word?.ifBlank { null } ?: lookupWord
                            val isAlreadySaved = (lookupResult?.alreadySaved == true) ||
                                savedVocabPhrases.any { it.equals(activeWord, ignoreCase = true) }
                            ZunoWordLookupInlineCard(
                                word = activeWord,
                                result = lookupResult,
                                loading = lookupLoading,
                                saved = isAlreadySaved,
                                onListen = {
                                    if (onPlayLocalSample != null) onPlayLocalSample(activeWord, false)
                                    else onLessonAction("play_chunk", activeWord)
                                },
                                onSlowListen = {
                                    if (onPlayLocalSample != null) onPlayLocalSample(activeWord, true)
                                    else onLessonAction("listen_slow", activeWord)
                                },
                                onSave = { onSaveLookup(activeWord, lookupResult?.translation) },
                                onDismiss = onDismissLookup,
                            )
                        }
                    } else {
                        val evalSuffix = if (
                            stageKind == LessonStageKind.ShadowDrill &&
                            index == displayTurns.lastIndex &&
                            pronunciationEval != null &&
                            !turn.senderLabel.contains("%")
                        ) {
                            stringResource(R.string.voice_ui_you_spoken_score, pronunciationEval.score)
                        } else {
                            turn.senderLabel
                        }
                        ZunoUserBubble(
                            message = turn.text,
                            senderLabel = evalSuffix,
                            modifier = turnMod,
                        )
                        val bannerText = turn.feedbackBanner?.text
                            ?: if (stageKind == LessonStageKind.ShadowDrill && index == displayTurns.lastIndex) {
                                pronunciationEval?.feedbackText?.takeIf { it.isNotBlank() }
                            } else {
                                null
                            }
                        if (!bannerText.isNullOrBlank()) {
                            ZunoFeedbackPill(
                                text = bannerText,
                                fillWidth = true,
                                tone = turn.feedbackBanner?.tone ?: "positive",
                            )
                        }
                    }
                }
            }

            // `UC-03` Cloze & `UC-04` Scramble dedicated prompt bubbles with V2 dashed Word Placeholder slots
            when (val stageCard = lessonStage?.card) {
                is LessonCardUi.ClozeCard -> if (stageCard.template.isNotBlank()) {
                    item(key = "cloze_prompt_card") {
                        ZunoClozePromptBubble(
                            template = stageCard.template,
                            translation = stageCard.translation,
                            filledValue = draftText.trim(),
                            onSlotClick = onOpenComposer,
                        )
                    }
                }
                is LessonCardUi.WordOrderCard -> {
                    item(key = "scramble_prompt_card") {
                        val tokens = if (selectedTileIndices.isNotEmpty()) {
                            selectedTileIndices.mapNotNull { i -> stageCard.tiles.getOrNull(i) }
                        } else {
                            draftText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                        }
                        ZunoScramblePromptBubble(
                            template = stageCard.template,
                            tilesCount = stageCard.tiles.size,
                            assembledTokens = tokens,
                            onRemoveTokenAt = { pos ->
                                if (pos in selectedTileIndices.indices) {
                                    selectedTileIndices.removeAt(pos)
                                }
                            },
                            onSlotClick = onOpenComposer,
                        )
                    }
                }
                else -> Unit
            }

            if (audioAlert != null && audioAlert.message.isNotBlank()) {
                item(key = "audio_alert_pill") {
                    ZunoFeedbackPill(text = audioAlert.message, fillWidth = true, tone = "warning")
                }
            }

            if (
                rescuePayload != null &&
                rescuePayload.text.isNotBlank() &&
                rescuePayload.action != "translate" &&
                rescuePayload.action != "native_rescue" &&
                !(stageKind == LessonStageKind.ActiveRecall && rescuePayload.action == "first_word")
            ) {
                item(key = "rescue_pill") {
                    ZunoFeedbackPill(text = rescuePayload.text, fillWidth = true)
                }
            }

            if (showLiveUserBubble && liveUserText != null) {
                item(key = "live_user_speech") {
                    val label = if (stageKind == LessonStageKind.Roleplay) {
                        val currentGoal = lessonStage?.roleplayGoals?.firstOrNull { it.current }
                        val total = lessonStage?.roleplayGoals?.size ?: 2
                        if (currentGoal != null) stringResource(R.string.voice_ui_you_speaking_goal, currentGoal.index, total) else stringResource(R.string.voice_you_speaking)
                    } else {
                        stringResource(R.string.voice_you_speaking)
                    }
                    ZunoUserBubble(
                        message = "“$liveUserText”",
                        senderLabel = label,
                    )
                }
            }
        }

        val effectiveLessonPillState = when {
            hasConnectionLost -> TurnPillState.Error
            isReconnecting -> TurnPillState.Loading
            audioAlert != null -> TurnPillState.Listening
            isQuietMode -> TurnPillState.Muted
            turnPillState == TurnPillState.Error || turnPillState == TurnPillState.Loading || turnPillState == TurnPillState.Speaking || turnPillState == TurnPillState.Thinking -> turnPillState
            stageKind == LessonStageKind.QuickRepair -> TurnPillState.Listening
            stageKind in setOf(LessonStageKind.Dictation, LessonStageKind.ListeningCheck, LessonStageKind.LockIn, LessonStageKind.RegisterRewrite) ||
                lessonStage?.card is LessonCardUi.WordOrderCard ||
                (lessonStage?.card is LessonCardUi.ClozeCard && draftText.isNotBlank()) ||
                (stageKind == LessonStageKind.Roleplay && lessonStage?.inputMode == "write_required") -> TurnPillState.Write
            else -> turnPillState
        }
        val completedStages = ((lessonStage?.stageNumber ?: 1) - 1).coerceAtLeast(0)
        val totalStages = (lessonStage?.totalStages ?: 4).coerceAtLeast(1)
        val (pillPrimaryOverride, pillSecondaryOverride) = when {
            hasConnectionLost -> stringResource(R.string.voice_pill_offline) to stringResource(R.string.voice_pill_tap_reconnect)
            isReconnecting -> stringResource(R.string.voice_pill_reconnecting) to stringResource(R.string.voice_pill_state_preserved)
            audioAlert != null -> stringResource(R.string.voice_pill_choose_mode) to stringResource(R.string.voice_pill_speak_or_type)
            isQuietMode -> stringResource(R.string.voice_pill_mic_muted) to stringResource(if (draftText.isNotBlank()) R.string.voice_pill_tap_send else R.string.voice_pill_text_active)
            rescuePayload?.action == "native_rescue" -> stringResource(R.string.voice_pill_listening) to stringResource(R.string.voice_pill_try_saying_aloud)
            effectiveLessonPillState == TurnPillState.Speaking && stageKind == LessonStageKind.TeachModel ->
                stringResource(R.string.voice_pill_speaking, tutorName) to stringResource(R.string.voice_pill_listen_first)
            effectiveLessonPillState == TurnPillState.Speaking && stageKind == LessonStageKind.Roleplay ->
                stringResource(R.string.voice_pill_speaking, tutorName) to stringResource(R.string.voice_pill_listen_first)
            stageKind == LessonStageKind.QuickRepair && effectiveLessonPillState == TurnPillState.Listening ->
                stringResource(R.string.voice_pill_your_turn) to stringResource(R.string.voice_pill_say_or_type_fix)
            stageKind == LessonStageKind.ActiveRecall && effectiveLessonPillState == TurnPillState.Listening ->
                stringResource(R.string.voice_pill_your_turn) to stringResource(R.string.voice_pill_say_from_memory)
            stageKind == LessonStageKind.BuildingBlocks && lessonStage?.card is LessonCardUi.ScaffoldCard && effectiveLessonPillState == TurnPillState.Listening ->
                stringResource(R.string.voice_pill_your_turn) to stringResource(R.string.voice_pill_speak_new_sentence)
            stageKind == LessonStageKind.ShadowDrill && effectiveLessonPillState == TurnPillState.Listening ->
                if (pronunciationEval != null && !pronunciationEval.passed) {
                    stringResource(R.string.voice_pill_listening) to stringResource(R.string.voice_pill_try_once_more)
                } else {
                    stringResource(R.string.voice_pill_your_turn) to stringResource(R.string.voice_pill_repeat_aloud)
                }
            effectiveLessonPillState == TurnPillState.Write && lessonStage?.card is LessonCardUi.WordOrderCard ->
                stringResource(R.string.voice_pill_build_sentence) to stringResource(
                    if (selectedTileIndices.isNotEmpty() || draftText.isNotBlank()) R.string.voice_pill_tap_check else R.string.voice_pill_tap_tiles_in_order,
                )
            effectiveLessonPillState == TurnPillState.Write && lessonStage?.card is LessonCardUi.ClozeCard ->
                stringResource(R.string.voice_pill_fill_the_gap) to stringResource(R.string.voice_pill_tap_check)
            effectiveLessonPillState == TurnPillState.Write && stageKind == LessonStageKind.Dictation ->
                stringResource(R.string.voice_pill_write_mode) to stringResource(if (draftText.isNotBlank()) R.string.voice_pill_ready_to_send else R.string.voice_pill_type_what_heard)
            effectiveLessonPillState == TurnPillState.Write && stageKind == LessonStageKind.ListeningCheck ->
                stringResource(R.string.voice_pill_write_answer) to stringResource(if (draftText.isNotBlank()) R.string.voice_pill_ready_to_send else R.string.voice_pill_one_short_phrase)
            effectiveLessonPillState == TurnPillState.Write && stageKind == LessonStageKind.LockIn ->
                stringResource(R.string.voice_pill_write_word) to stringResource(R.string.voice_pill_lock_in_spelling)
            effectiveLessonPillState == TurnPillState.Write && stageKind == LessonStageKind.RegisterRewrite ->
                stringResource(R.string.voice_pill_rewrite_politely) to stringResource(if (draftText.isNotBlank()) R.string.voice_pill_tap_send else R.string.voice_pill_formal_register)
            effectiveLessonPillState == TurnPillState.Write && stageKind == LessonStageKind.Roleplay ->
                stringResource(R.string.voice_pill_write_detail) to stringResource(if (draftText.isNotBlank()) R.string.voice_pill_tap_send else R.string.voice_pill_exact_detail)
            effectiveLessonPillState == TurnPillState.Listening && lessonStage?.card is LessonCardUi.ClozeCard ->
                stringResource(R.string.voice_pill_fill_the_gap) to stringResource(R.string.voice_pill_tap_an_option)
            else -> null to null
        }

        ZunoTurnPillRow(
            state = effectiveLessonPillState,
            speakerName = tutorName,
            audioLevel = audioLevel,
            userAudioLevel = userAudioLevel,
            primaryTextOverride = pillPrimaryOverride,
            secondaryTextOverride = pillSecondaryOverride,
            onClick = {
                when (turnPillState) {
                    TurnPillState.Speaking -> onInterrupt()
                    TurnPillState.Muted -> onToggleMute()
                    else -> Unit
                }
            },
        )

        if (lessonStage != null) {
            ZunoLessonCoachCard(
                lessonStage = lessonStage,
                pronunciationEval = pronunciationEval,
                writingEval = writingEval,
                audioAlert = audioAlert,
                rescuePayload = rescuePayload,
                pulseFirstWord = pulseFirstWord,
                isQuietMode = isQuietMode,
                composerOpen = composerOpen,
                composerFocusKey = composerFocusKey,
                draftText = draftText,
                selectedTileIndices = selectedTileIndices,
                onDraftChange = onDraftChange,
                onSendText = onSendText,
                onOpenComposer = onOpenComposer,
                onDismissKeyboardTip = onDismissKeyboardTip,
                onOpenKeyboardSettings = onOpenKeyboardSettings,
                languageName = targetLanguageName,
                tutorName = tutorName,
                onLessonAction = onLessonAction,
            )
        }
    }
}

@Composable
private fun mapTurnAction(
    action: String?,
    turnId: String,
    turnText: String,
    onLessonAction: (action: String, payload: String?) -> Unit,
    onSavePhrase: (word: String, translation: String?) -> Unit = { _, _ -> },
): Triple<String, Int, (() -> Unit)?> = when (action) {
    "listen_normal" -> Triple(
        stringResource(R.string.voice_chip_listen),
        R.drawable.zuno_ic_volume,
        { onLessonAction("listen_normal", turnText) },
    )
    "listen_slow", "slow" -> Triple(
        stringResource(R.string.voice_chip_speed_slow),
        R.drawable.zuno_ic_rotate_ccw_secondary,
        { onLessonAction("listen_slow", turnText) },
    )
    "hint" -> Triple(
        stringResource(R.string.lesson_bubble_hint),
        R.drawable.zuno_ic_lightbulb,
        { onLessonAction("hint", null) },
    )
    "first_word" -> Triple(
        stringResource(R.string.lesson_bubble_first_word),
        R.drawable.zuno_ic_sparkles,
        { onLessonAction("first_word", null) },
    )
    "reveal", "reveal_text" -> Triple(
        stringResource(R.string.lesson_bubble_reveal),
        R.drawable.zuno_ic_t_book_open,
        { onLessonAction(action, null) },
    )
    "translate" -> Triple(
        stringResource(R.string.voice_chip_translate),
        R.drawable.zuno_ic_languages,
        {
            val payload = org.json.JSONObject().put("turnId", turnId).put("text", turnText).toString()
            onLessonAction("translate", payload)
        },
    )
    "save_phrase" -> Triple(
        stringResource(R.string.common_save),
        R.drawable.zuno_ic_bookmark,
        { onSavePhrase(turnText, null) },
    )
    "tap_word" -> Triple(
        stringResource(R.string.voice_ui_tap_any_word),
        R.drawable.zuno_ic_t_book_open,
        { onLessonAction("tap_word_hint", null) },
    )
    else -> Triple("", R.drawable.zuno_ic_volume, null)
}

@Composable
internal fun rememberElapsed(startedAtMillis: Long?, paused: Boolean = false): String {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAtMillis, paused) {
        while (startedAtMillis != null && !paused) {
            now = System.currentTimeMillis()
            delay(1000 - (now - startedAtMillis) % 1000)
        }
    }
    val seconds = startedAtMillis?.let { ((now - it) / 1000).coerceAtLeast(0) } ?: 0
    return "%02d:%02d".format(seconds / 60, seconds % 60)
}

@Preview(backgroundColor = 0xFF121212, showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun VoiceModeScreenNoCaptionsPreview() {
    ZunoTheme {
        VoiceModeScreen(
            status = VoiceCallStatus.Speaking,
            level = { 0.5f },
            startedAtMillis = System.currentTimeMillis() - 42_000,
            tutorLine = "Imagina que estás en un café en Madrid. ¿Qué vas a pedir? ¿Con leche o solo?",
            isMuted = false,
            menu = emptyList(),
            initialCaptionsOn = false,
            onEnd = {},
            onInterrupt = {},
            onToggleMute = {},
        )
    }
}

@Preview(backgroundColor = 0xFF121212, showBackground = true, widthDp = 402, heightDp = 874)
@Composable
private fun VoiceModeScreenCaptionsPreview() {
    ZunoTheme {
        VoiceModeScreen(
            status = VoiceCallStatus.Speaking,
            level = { 0.5f },
            startedAtMillis = System.currentTimeMillis() - 42_000,
            tutorLine = "Imagina que estás en un café en Madrid. ¿Qué vas a pedir? ¿Con leche o solo?",
            isMuted = false,
            menu = emptyList(),
            initialCaptionsOn = true,
            onEnd = {},
            onInterrupt = {},
            onToggleMute = {},
        )
    }
}
