package com.zuno.ai.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.zuno.ai.R
import com.zuno.ai.avatar.audio.AvatarSpeechSink
import com.zuno.ai.avatar.catalog.TutorAvatarCatalog
import com.zuno.ai.avatar.model.TutorAvatarProfile
import com.zuno.ai.avatar.ui.TutorStageAvatar
import com.zuno.ai.data.AudioAlertUi
import com.zuno.ai.data.CoachPromptItem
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
import com.zuno.ai.ui.components.ZunoIconButton
import com.zuno.ai.ui.components.ZunoIconButtonStyle
import com.zuno.ai.ui.components.ZunoScramblePromptBubble
import com.zuno.ai.data.WritingEvalUi
import com.zuno.ai.model.ChatMessage
import com.zuno.ai.model.Speaker
import com.zuno.ai.ui.components.AgentGlowState
import com.zuno.ai.ui.components.BubbleActionChip
import com.zuno.ai.ui.components.CallAvatarItem
import com.zuno.ai.ui.components.GlowTheme
import com.zuno.ai.ui.components.LiveKitVideoFeed
import com.zuno.ai.ui.components.TurnPillState
import com.zuno.ai.ui.components.VoiceOrbState
import com.zuno.ai.ui.components.ZunoAgentGlow
import com.zuno.ai.ui.components.ZunoAssistantBubble
import com.zuno.ai.ui.components.ZunoAudioPromptBubble
import com.zuno.ai.ui.components.ZunoOpenToSpeakAvatar
import com.zuno.ai.ui.components.ZunoPauseLessonSheet
import com.zuno.ai.ui.components.ZunoWordLookupInlineCard
import com.zuno.ai.ui.components.ZunoButton
import com.zuno.ai.ui.components.ZunoButtonSize
import com.zuno.ai.ui.components.ZunoButtonVariant
import com.zuno.ai.ui.components.ZunoCallControlsBar
import com.zuno.ai.ui.components.ZunoCallTopBar
import com.zuno.ai.ui.components.ZunoChip
import com.zuno.ai.ui.components.ZunoCompactTitleTopBar
import com.zuno.ai.ui.components.ZunoDialog
import com.zuno.ai.ui.components.ZunoFeedbackPill
import com.zuno.ai.ui.components.ZunoIcon
import com.zuno.ai.ui.components.ZunoIconButtonSize
import com.zuno.ai.ui.components.ZunoLessonCoachCard
import com.zuno.ai.ui.components.ZunoLessonRescueBar
import com.zuno.ai.ui.components.ZunoListeningIndicator
import com.zuno.ai.ui.components.ZunoMenuAction
import com.zuno.ai.ui.components.ZunoOverflowMenu
import com.zuno.ai.ui.components.ZunoPronunciationFeedback
import com.zuno.ai.ui.components.ZunoRecallPrompt
import com.zuno.ai.ui.components.ZunoRoleplayPill
import com.zuno.ai.ui.components.ZunoScaffoldCard
import com.zuno.ai.ui.components.ZunoSpokenAssembly
import com.zuno.ai.ui.components.ZunoTabbedCoachCard
import com.zuno.ai.ui.components.ZunoTeachCard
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
import com.zuno.ai.ui.theme.zunoGlassElevated
import com.zuno.ai.ui.theme.zunoGlassMediaPill
import com.zuno.ai.ui.theme.zunoGlassSubtle
import com.zuno.ai.ui.theme.zunoLayout
import io.livekit.android.room.Room
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** What the live call is doing, as shown under the orb. */
enum class VoiceCallStatus(val orb: VoiceOrbState) {
    Connecting(VoiceOrbState.Thinking),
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

private val CompactOrbSphereSize = 140.dp
private val CompactOrbCanvasSize = 218.dp
internal val OrbSphereSize = 190.dp
internal val OrbCanvasSize = 296.dp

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
    onPauseAndSave: (() -> Unit)? = null,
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
    modifier: Modifier = Modifier,
) {
    val effectiveIsLesson = callMode == VoiceCallMode.Lesson || isLessonMode || lessonStage != null
    val effectiveAudioOnly = callMode == VoiceCallMode.HomeAudioOnly
    val effectiveCameraOn = isCameraOn && !effectiveAudioOnly && !effectiveIsLesson
    val defaultCaptions = if (effectiveIsLesson) true else (initialCaptionsOn ?: false)
    var captionsOn by rememberSaveable(effectiveIsLesson, initialCaptionsOn) { mutableStateOf(defaultCaptions) }
    var composerOpen by rememberSaveable(effectiveIsLesson) { mutableStateOf(isQuietMode) }
    var confirmExitLesson by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isQuietMode) {
        if (isQuietMode) composerOpen = true
    }

    val handleExitRequest = {
        when {
            effectiveIsLesson && composerOpen && !isQuietMode && lessonStage?.composer?.visible != true -> {
                composerOpen = false
            }
            effectiveIsLesson -> confirmExitLesson = true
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

    val elapsedRaw = rememberElapsed(startedAtMillis)
    val elapsed = if (status == VoiceCallStatus.Connecting && startedAtMillis == null) "" else elapsedRaw
    val topBarLabel = when {
        effectiveIsLesson -> "Topic session"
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

    Column(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground()
            .statusBarsPadding()
            .navigationBarsPadding()
            .then(if (effectiveIsLesson || captionsOn) Modifier.imePadding() else Modifier),
    ) {
        ZunoCallTopBar(
            sessionLabel = topBarLabel,
            elapsed = elapsed,
            showAvatars = if (effectiveIsLesson) false else captionsOn,
            avatars = topAvatars,
            useZunoBrandBadge = !effectiveIsLesson && effectiveAudioOnly,
            onBack = handleExitRequest,
            trailing = {
                if (menu.isNotEmpty()) {
                    ZunoOverflowMenu(menu, size = ZunoIconButtonSize.Large)
                } else {
                    Spacer(Modifier.size(44.dp))
                }
            },
        )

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
                isMuted = isMuted,
                isSpeakerOn = isSpeakerOn,
                isQuietMode = isQuietMode,
                isReconnecting = isReconnecting,
                hasConnectionLost = hasConnectionLost,
                reconnectedBanner = reconnectedBanner,
                savedVocabPhrases = savedVocabPhrases,
                targetLanguageName = targetLanguageName,
                tutor = tutor,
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
                onEnd = { confirmExitLesson = true },
                onToggleComposer = { composerOpen = !composerOpen },
                onOpenComposer = { composerOpen = true },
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
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        }
    }

    if (confirmExitLesson) {
        ZunoPauseLessonSheet(
            lessonPosition = lessonPosition,
            stageNumber = lessonStage?.stageNumber ?: 1,
            stageLabel = lessonStage?.stageLabel.orEmpty(),
            onSaveAndPause = {
                confirmExitLesson = false
                if (onPauseAndSave != null) {
                    onPauseAndSave()
                } else {
                    onEnd()
                }
            },
            onKeepPracticing = { confirmExitLesson = false },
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
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val tutorSpeaking = status == VoiceCallStatus.Speaking
    val displaySpeakerName = if (isAudioOnly) "Zuno" else tutor.displayName
    var quietInputOpen by rememberSaveable { mutableStateOf(false) }
    var quietDraft by rememberSaveable { mutableStateOf("") }
    var activeWordLookup by remember { mutableStateOf<ActiveWordLookupUi?>(null) }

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
                                            val baseLabel = if (!isAudioOnly) tutor.displayName else "Zuno · $sessionKindLabel"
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
                                                senderLabel = if (turn.isFinal) "You" else stringResource(R.string.voice_you_speaking),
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

                            ZunoTurnPillRow(
                                state = if (quietInputOpen) TurnPillState.Write else turnPillState,
                                speakerName = displaySpeakerName,
                                audioLevel = level,
                                userAudioLevel = userAudioLevel,
                                onClick = {
                                    if (quietInputOpen) {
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

                            if (quietInputOpen) {
                                LessonInlineComposer(
                                    value = quietDraft,
                                    onValueChange = { quietDraft = it },
                                    placeholder = stringResource(R.string.free_talk_quiet_placeholder, targetLanguageName),
                                    autoFocus = true,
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
                            } else {
                                FreeTalkCoachCard(
                                    sessionKindLabel = sessionKindLabel,
                                    languageLevelLabel = languageLevelLabel,
                                    coachPrompts = coachPrompts,
                                    onSpeakCoachPhrase = onSpeakCoachPhrase,
                                    onSwitchTopic = onSwitchTopic,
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

                    // `Home · 6 / 6a / 6b` (`7383:13309`, `11015:14525`, `11015:14576`) — V3 Wide Horizon states (Home only)
                    else -> {
                        val glowState = when (status) {
                            VoiceCallStatus.Speaking -> AgentGlowState.Speaking
                            VoiceCallStatus.Listening -> AgentGlowState.Listening
                            VoiceCallStatus.Connecting -> AgentGlowState.Connecting
                            VoiceCallStatus.Thinking -> AgentGlowState.Thinking
                            VoiceCallStatus.Muted -> AgentGlowState.Disabled
                        }
                        val glowTheme = if (status == VoiceCallStatus.Muted) {
                            GlowTheme.Mono
                        } else {
                            GlowTheme.Cobalt
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = ZunoSpace.s8, end = ZunoSpace.s8, top = 70.dp)
                                .clickable(
                                    enabled = tutorSpeaking,
                                    role = Role.Button,
                                    onClick = onInterrupt,
                                )
                                .semantics { contentDescription = "ZunoAI — ${if (tutorSpeaking) "tap to interrupt" else "active"}" },
                            contentAlignment = Alignment.Center,
                        ) {
                            ZunoAgentGlow(
                                state = glowState,
                                audioLevel = level,
                                theme = glowTheme,
                                canvasColor = ZunoColors.BgCanvas,
                                shape = RoundedCornerShape(40.dp),
                                modifier = Modifier.fillMaxSize(),
                            )
                            Column(
                                modifier = Modifier
                                    .padding(horizontal = zunoLayout.screenPaddingH)
                                    .padding(bottom = 72.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                            ) {
                                Text(
                                    text = "ZunoAI",
                                    style = ZunoType.WebTitle.copy(fontWeight = FontWeight.Medium, fontSize = 22.sp),
                                    color = ZunoColors.TextPrimary,
                                )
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
                                    style = ZunoType.LabelSmall.copy(fontWeight = FontWeight.Normal),
                                    color = ZunoColors.TextTertiary,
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

        ZunoCallControlsBar(
            isMuted = isMuted || quietInputOpen,
            isCameraOn = isCameraOn,
            isSpeakerOn = isSpeakerOn,
            isCaptionsOn = if (captionsOn) quietInputOpen else false,
            cameraAvailable = !isAudioOnly,
            endCallLabel = if (quietInputOpen) "End" else stringResource(R.string.voice_end_call),
            rightSlotIcon = if (captionsOn) R.drawable.zuno_ic_keyboard else R.drawable.zuno_ic_captions,
            rightSlotContentDescription = if (captionsOn) "Type reply" else null,
            onToggleMute = {
                if (quietInputOpen) {
                    quietInputOpen = false
                    onToggleQuietMode?.invoke(false)
                } else {
                    onToggleMute()
                }
            },
            onToggleCamera = {
                if (isAudioOnly) {
                    showAudioOnlyHint = true
                } else {
                    onToggleCamera()
                }
            },
            onEndCall = onEnd,
            onToggleSpeaker = onToggleSpeaker,
            onToggleCaptions = {
                if (captionsOn) {
                    val next = !quietInputOpen
                    quietInputOpen = next
                    onToggleQuietMode?.invoke(next)
                } else {
                    onToggleCaptions()
                }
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
            .semantics { contentDescription = "${tutor.displayName} AI tutor — tap to interrupt" },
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
                        text = stringResource(R.string.chats_filter_ai_tutor),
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
                    text = stringResource(R.string.call_you_name, userName.ifBlank { "You" }),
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
private fun PortraitStageCard(
    tutor: TutorAvatarProfile,
    avatarSpeechSink: AvatarSpeechSink?,
    tutorSpeaking: Boolean,
    isCameraOn: Boolean,
    room: Room?,
    localVideoTrack: VideoTrack?,
    bottomScrimHeight: androidx.compose.ui.unit.Dp,
    pipWidth: androidx.compose.ui.unit.Dp,
    pipHeight: androidx.compose.ui.unit.Dp,
    onInterrupt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clickable(
                enabled = tutorSpeaking,
                role = Role.Button,
                onClick = onInterrupt,
            )
            .semantics { contentDescription = "${tutor.displayName} AI tutor — tap to interrupt" },
    ) {
        TutorStageAvatar(
            tutor = tutor,
            speechSink = avatarSpeechSink,
            contentDescription = tutor.displayName,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(28.dp)
                .background(
                    Brush.verticalGradient(
                        0f to ZunoColors.BgCanvas.copy(alpha = 0.70f),
                        0.5f to ZunoColors.BgCanvas.copy(alpha = 0.25f),
                        1f to Color.Transparent,
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(bottomScrimHeight)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to ZunoColors.BgCanvas.copy(alpha = 0.22f),
                        0.80f to ZunoColors.BgCanvas.copy(alpha = 0.68f),
                        1f to ZunoColors.BgCanvas,
                    ),
                ),
        )
        if (isCameraOn && localVideoTrack != null) {
            val pipShape = RoundedCornerShape(ZunoRadius.xl)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = ZunoSpace.s16, bottom = ZunoSpace.s12)
                    .size(width = pipWidth, height = pipHeight)
                    .clip(pipShape)
                    .background(ZunoColors.BgElevated)
                    .border(1.dp, ZunoColors.BorderDefault, pipShape),
            ) {
                LiveKitVideoFeed(
                    room = room,
                    videoTrack = localVideoTrack,
                    mirror = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun ListeningTurnPlaceholderBubble(
    senderLabel: String = stringResource(R.string.voice_you_listening),
    placeholderText: String = stringResource(R.string.voice_listening_turn_placeholder),
) {
    val shape = RoundedCornerShape(
        topStart = ZunoRadius.xl,
        topEnd = ZunoRadius.xl,
        bottomEnd = ZunoRadius.xs,
        bottomStart = ZunoRadius.xl,
    )
    val dashColor = ZunoColors.BorderSubtle
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
    ) {
        Text(
            text = senderLabel,
            style = ZunoType.Micro,
            color = ZunoColors.TextTertiary,
        )
        Box(
            modifier = Modifier
                .clip(shape)
                .background(ZunoColors.SurfaceSubtle)
                .drawBehind {
                    val radiusPx = ZunoRadius.xl.toPx()
                    drawRoundRect(
                        color = dashColor,
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(
                            width = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                        ),
                    )
                }
                .padding(horizontal = ZunoSpace.s16, vertical = ZunoSpace.s10),
        ) {
            Text(
                text = placeholderText,
                style = ZunoType.BodyMedium,
                color = ZunoColors.TextTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FreeTalkCoachCard(
    sessionKindLabel: String,
    languageLevelLabel: String,
    coachPrompts: CoachPrompts,
    onSpeakCoachPhrase: (String) -> Unit,
    onSwitchTopic: (() -> Unit)?,
) {
    var expandedTab by rememberSaveable { mutableStateOf<Int?>(null) }
    val cardShape = RoundedCornerShape(ZunoRadius.xxxl)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zunoGlassSubtle(
                cardShape,
                fillColor = ZunoColors.SurfaceDefault,
                borderBrush = SolidColor(ZunoColors.BorderDefault),
            )
            .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s10),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        Text(
            text = "$sessionKindLabel · $languageLevelLabel",
            style = ZunoType.LabelSmall,
            color = ZunoColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ZunoChip(
                label = stringResource(R.string.call_coach_answers),
                leadingIcon = R.drawable.zuno_ic_t_message_circle,
                leadingIconTint = ZunoColors.IconSecondary,
                selected = expandedTab == 0,
                onClick = { expandedTab = if (expandedTab == 0) null else 0 },
            )
            ZunoChip(
                label = stringResource(R.string.call_coach_switch_topic),
                leadingIcon = R.drawable.zuno_ic_sparkles,
                onClick = { onSwitchTopic?.invoke() },
            )
            ZunoChip(
                label = stringResource(R.string.call_coach_questions),
                leadingIcon = R.drawable.zuno_ic_plus,
                leadingIconTint = ZunoColors.IconSecondary,
                selected = expandedTab == 2,
                onClick = { expandedTab = if (expandedTab == 2) null else 2 },
            )
        }

        val activeItems: List<CoachPromptItem> = when (expandedTab) {
            0 -> coachPrompts.answers
            2 -> coachPrompts.questions
            else -> emptyList()
        }
        if (activeItems.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                activeItems.take(2).forEach { item ->
                    val rowShape = RoundedCornerShape(ZunoRadius.lg)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zunoGlassSubtle(
                                rowShape,
                                fillColor = ZunoColors.SurfaceDefault,
                                borderBrush = SolidColor(ZunoColors.BorderDefault),
                            )
                            .clickable(role = Role.Button, onClick = { onSpeakCoachPhrase(item.phrase) })
                            .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s8),
                        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "“${item.phrase}”",
                                style = ZunoType.FootnoteStrong,
                                color = ZunoColors.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            ZunoIcon(R.drawable.zuno_ic_t_volume, 14.dp, tint = ZunoColors.IconSecondary)
                        }
                        Text(
                            text = item.translation,
                            style = ZunoType.FootnoteRegular,
                            color = ZunoColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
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
    isMuted: Boolean,
    isSpeakerOn: Boolean,
    isQuietMode: Boolean,
    isReconnecting: Boolean,
    hasConnectionLost: Boolean,
    reconnectedBanner: String?,
    savedVocabPhrases: Set<String>,
    targetLanguageName: String,
    tutor: TutorAvatarProfile,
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
    val tutorName = tutor.displayName
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var draftText by remember(lessonStage?.stage, lessonStage?.seq) { mutableStateOf("") }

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
                            senderLabel = if (tutorSpeaking) "$tutorName · Speaking" else tutorName,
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
                            senderLabel = "$tutorName · Audio prompt (text hidden)",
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
                            senderLabel = "${card.speakerRole} · Audio clip (text hidden)",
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
                                    senderLabel = if (tutorSpeaking) "$roleLabel · Speaking" else roleLabel,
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
                isReconnecting -> "Reconnecting to your lesson…"
                hasConnectionLost -> "Connection paused — progress is saved"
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
                    ZunoChip(label = "Reconnect", selected = true, onClick = onReconnect)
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
                draftText = draftText,
                onDraftChange = { draftText = it },
                onSendText = { txt, src ->
                    val clean = txt.trim()
                    if (clean.isNotEmpty()) {
                        draftText = ""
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

        ZunoCallControlsBar(
            isMuted = isMuted,
            isCameraOn = false,
            isSpeakerOn = isSpeakerOn,
            isCaptionsOn = composerOpen,
            onToggleMute = onToggleMute,
            onToggleCamera = {},
            onEndCall = onEnd,
            onToggleSpeaker = onToggleSpeaker,
            onToggleCaptions = onToggleComposer,
            endCallLabel = "End",
            cameraAvailable = false,
            rightSlotIcon = R.drawable.zuno_ic_keyboard,
            rightSlotContentDescription = if (composerOpen) "Hide keyboard" else "Show keyboard",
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
    draftText: String,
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
                        val actionChips = turn.actions.mapNotNull { actionKey ->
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
                        val displaySender = if (!turn.isFinal && !turn.senderLabel.contains("Speaking", ignoreCase = true)) {
                            "${turn.senderLabel} · ${stringResource(R.string.voice_status_dot_speaking)}"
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
                            "You · ${pronunciationEval.score}% spoken"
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
                        )
                    }
                }
                is LessonCardUi.WordOrderCard -> {
                    item(key = "scramble_prompt_card") {
                        val tokens = draftText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
                        ZunoScramblePromptBubble(
                            template = stageCard.template,
                            tilesCount = stageCard.tiles.size,
                            assembledTokens = tokens,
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
                rescuePayload.action != "native_rescue"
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
                        if (currentGoal != null) "You · Speaking (Goal ${currentGoal.index} of $total)" else stringResource(R.string.voice_you_speaking)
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
            hasConnectionLost -> "Offline" to "· Tap Reconnect above"
            isReconnecting -> "Reconnecting" to "· State preserved"
            audioAlert != null -> "Choose mode" to "· Speak or type"
            isQuietMode -> "Mic muted" to if (draftText.isNotBlank()) "· Tap send" else "· Text active"
            rescuePayload?.action == "native_rescue" -> "Listening" to "· Try saying it aloud"
            effectiveLessonPillState == TurnPillState.Speaking && stageKind == LessonStageKind.TeachModel ->
                "$tutorName speaking" to "· Listen first"
            stageKind == LessonStageKind.QuickRepair && effectiveLessonPillState == TurnPillState.Listening ->
                "Your turn" to "· Say or type the fix"
            stageKind == LessonStageKind.ActiveRecall && effectiveLessonPillState == TurnPillState.Listening ->
                "Your turn" to "· Speak or type from memory"
            stageKind == LessonStageKind.ShadowDrill && effectiveLessonPillState == TurnPillState.Listening ->
                "Listening" to if (completedStages > 0) "· $completedStages of $totalStages stages done" else "· Try once more or continue"
            effectiveLessonPillState == TurnPillState.Write && lessonStage?.card is LessonCardUi.WordOrderCard ->
                "Build sentence" to if (draftText.isNotBlank()) "· Tap send" else "· Tap tiles or type"
            effectiveLessonPillState == TurnPillState.Write && lessonStage?.card is LessonCardUi.ClozeCard ->
                "Write mode" to "· Ready to send"
            effectiveLessonPillState == TurnPillState.Write && stageKind == LessonStageKind.Dictation ->
                "Write mode" to if (draftText.isNotBlank()) "· Ready to send" else "· Type what you heard"
            effectiveLessonPillState == TurnPillState.Write && stageKind == LessonStageKind.ListeningCheck ->
                "Write answer" to if (draftText.isNotBlank()) "· Ready to send" else "· 1 short phrase"
            effectiveLessonPillState == TurnPillState.Write && stageKind == LessonStageKind.LockIn ->
                "Write word" to "· Lock in spelling"
            effectiveLessonPillState == TurnPillState.Write && stageKind == LessonStageKind.RegisterRewrite ->
                "Rewrite politely" to if (draftText.isNotBlank()) "· Tap send" else "· Formal register"
            effectiveLessonPillState == TurnPillState.Write && stageKind == LessonStageKind.Roleplay ->
                "Write detail" to if (draftText.isNotBlank()) "· Tap send" else "· Exact detail"
            effectiveLessonPillState == TurnPillState.Listening && lessonStage?.card is LessonCardUi.ClozeCard ->
                "Your choice" to "· Speak or tap/type"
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
                draftText = draftText,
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
        "Listen",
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
        "Save",
        R.drawable.zuno_ic_bookmark,
        { onSavePhrase(turnText, null) },
    )
    "tap_word" -> Triple(
        "Tap any word",
        R.drawable.zuno_ic_t_book_open,
        { onLessonAction("tap_word_hint", null) },
    )
    else -> Triple("", R.drawable.zuno_ic_volume, null)
}

@Composable
internal fun rememberElapsed(startedAtMillis: Long?): String {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAtMillis) {
        while (startedAtMillis != null) {
            now = System.currentTimeMillis()
            delay(1000 - (now - startedAtMillis) % 1000)
        }
    }
    val seconds = startedAtMillis?.let { ((now - it) / 1000).coerceAtLeast(0) } ?: 0
    return "%02d:%02d".format(seconds / 60, seconds % 60)
}

@Composable
private fun StatusText(status: VoiceCallStatus) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
        Text("ZunoAI", style = ZunoType.Headline, color = ZunoColors.TextPrimary)
        Text(
            stringResource(
                when (status) {
                    VoiceCallStatus.Connecting -> R.string.voice_connecting
                    VoiceCallStatus.Listening -> R.string.voice_listening
                    VoiceCallStatus.Muted -> R.string.voice_muted
                    VoiceCallStatus.Thinking -> R.string.voice_thinking
                    VoiceCallStatus.Speaking -> R.string.voice_tap_to_interrupt
                },
            ),
            style = ZunoType.CaptionRegular,
            color = ZunoColors.TextTertiary,
            textAlign = TextAlign.Center,
        )
    }
}

/** The tutor's line: the sentence before dimmed, the current one large. */
@Composable
private fun Captions(line: String) {
    val sentences = line.trim().split(Regex("(?<=[.!?…])\\s+")).filter { it.isNotBlank() }
    val current = sentences.lastOrNull().orEmpty()
    val previous = sentences.dropLast(1).lastOrNull()
    Column(
        modifier = Modifier.width(338.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
    ) {
        previous?.let {
            Text(it, style = ZunoType.BodyMedium, color = ZunoColors.TextTertiary, textAlign = TextAlign.Center, maxLines = 2)
        }
        Text(current, style = ZunoType.TitleLarge, color = ZunoColors.TextPrimary, textAlign = TextAlign.Center, maxLines = 4)
    }
}

@Composable
private fun CallControls(
    isMuted: Boolean,
    captionsOn: Boolean,
    onToggleMute: () -> Unit,
    onEnd: () -> Unit,
    onToggleCaptions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CallButton(
            icon = if (isMuted) R.drawable.zuno_ic_mic_off else R.drawable.zuno_ic_mic_secondary,
            active = isMuted,
            onClick = onToggleMute,
            contentDescription = stringResource(if (isMuted) R.string.voice_unmute else R.string.voice_mute),
        )
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            ZunoButton(
                stringResource(R.string.voice_end_call),
                onEnd,
                variant = ZunoButtonVariant.Secondary,
                size = ZunoButtonSize.Medium,
            )
        }
        CallButton(
            icon = R.drawable.zuno_ic_captions,
            active = captionsOn,
            activeSubtle = true,
            onClick = onToggleCaptions,
            contentDescription = stringResource(if (captionsOn) R.string.voice_hide_captions else R.string.voice_show_captions),
        )
    }
}

/** 44dp round control; Active turns white for mute or strong surface for captions (`Home · 7`). */
@Composable
private fun CallButton(
    @DrawableRes icon: Int,
    active: Boolean,
    onClick: () -> Unit,
    contentDescription: String,
    activeSubtle: Boolean = false,
) {
    val bg = when {
        active && activeSubtle -> ZunoColors.SurfaceStronger
        active -> ZunoColors.SurfaceInverse
        else -> ZunoColors.SurfaceDefault
    }
    val tint = if (active && !activeSubtle) ZunoColors.IconOnInverse else ZunoColors.IconPrimary
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(bg)
            .then(if (active && activeSubtle) Modifier.border(1.dp, ZunoColors.BorderDefault, CircleShape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) {
        ZunoIcon(icon, 24.dp, tint = tint)
    }
}

@Preview(backgroundColor = 0xFF0B0B0D, showBackground = true, widthDp = 402, heightDp = 874)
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

@Preview(backgroundColor = 0xFF0B0B0D, showBackground = true, widthDp = 402, heightDp = 874)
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
