package com.zuno.ai.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.data.CoachPrompts
import com.zuno.ai.data.PeerLearner
import com.zuno.ai.model.ChatMessage
import com.zuno.ai.model.Speaker
import com.zuno.ai.ui.components.CallAvatarItem
import com.zuno.ai.ui.components.LiveKitVideoFeed
import com.zuno.ai.ui.components.TurnPillState
import com.zuno.ai.ui.components.ZunoAssistantBubble
import com.zuno.ai.ui.components.ZunoCallControlsBar
import com.zuno.ai.ui.components.ZunoOpenToSpeakAvatar
import com.zuno.ai.ui.components.ZunoCallTopBar
import com.zuno.ai.ui.components.ZunoIcon
import com.zuno.ai.ui.components.ZunoIconButtonSize
import com.zuno.ai.ui.components.ZunoMenuAction
import com.zuno.ai.ui.components.ZunoOverflowMenu
import com.zuno.ai.ui.components.ZunoTabbedCoachCard
import com.zuno.ai.ui.components.ZunoTurnPillRow
import com.zuno.ai.ui.components.ZunoUserBubble
import com.zuno.ai.ui.components.ZunoVoiceWaveform
import com.zuno.ai.ui.components.rememberTurnPillState
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoCanvasBackground
import com.zuno.ai.ui.theme.zunoGlassElevated
import com.zuno.ai.ui.theme.zunoGlassMediaPill
import com.zuno.ai.ui.theme.zunoGlassSubtle
import com.zuno.ai.ui.theme.zunoLayout
import io.livekit.android.room.Room
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.delay

@Composable
fun PeerCallScreen(
    partner: PeerLearner?,
    userName: String,
    userInitial: String,
    userImageUrl: String? = null,
    languageName: String,
    userLevel: String,
    partnerJoined: Boolean,
    status: VoiceCallStatus,
    audioLevel: () -> Float,
    startedAtMillis: Long?,
    partnerLine: String?,
    turns: List<ChatMessage> = emptyList(),
    isMuted: Boolean,
    isCameraOn: Boolean,
    isSpeakerOn: Boolean,
    room: Room?,
    localVideoTrack: VideoTrack?,
    remoteVideoTrack: VideoTrack?,
    coachPrompts: CoachPrompts,
    menu: List<ZunoMenuAction>,
    onToggleMute: () -> Unit,
    onToggleCamera: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onEndCall: (durationSec: Int) -> Unit,
    onPingPartner: () -> Unit,
    onTranslate: (String) -> Unit,
    onSlowReplay: (String) -> Unit,
    onSpeakCoachPhrase: (String) -> Unit,
    userAudioLevel: () -> Float = audioLevel,
    activeSpeaker: Speaker? = null,
    hasError: Boolean = false,
    modifier: Modifier = Modifier,
) {
    var captionsOn by rememberSaveable { mutableStateOf(true) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(startedAtMillis) {
        while (startedAtMillis != null) {
            now = System.currentTimeMillis()
            delay(1_000)
        }
    }
    val elapsedSec = startedAtMillis?.let { ((now - it) / 1000L).toInt().coerceAtLeast(0) } ?: 0
    val elapsedText = "%02d:%02d".format(elapsedSec / 60, elapsedSec % 60)

    val handleEnd = { onEndCall(elapsedSec) }
    BackHandler(onBack = handleEnd)

    val partnerFallback = stringResource(R.string.peer_ui_partner_fallback)
    val partnerName = partner?.name ?: partnerFallback
    val partnerShort = partner?.shortName ?: partnerFallback
    val partnerInitial = partner?.initial ?: "L"
    val partnerLevel = partner?.level ?: userLevel

    val topSessionLabel = if (!partnerJoined) {
        stringResource(R.string.call_calling_partner, partnerName)
    } else {
        stringResource(
            if (isCameraOn || remoteVideoTrack != null) R.string.call_video_label else R.string.call_voice_label,
        )
    }
    val topAvatars = remember(partnerInitial, partner?.imageUrl, userInitial, userImageUrl) {
        listOf(
            CallAvatarItem(initial = partnerInitial, imageUrl = partner?.imageUrl),
            CallAvatarItem(initial = userInitial, imageUrl = userImageUrl),
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        ZunoCallTopBar(
            sessionLabel = topSessionLabel,
            elapsed = if (partnerJoined) elapsedText else "",
            showAvatars = !partnerJoined || captionsOn,
            avatars = topAvatars,
            onBack = handleEnd,
            trailing = {
                if (menu.isNotEmpty()) {
                    ZunoOverflowMenu(menu, size = ZunoIconButtonSize.Large)
                } else {
                    Spacer(Modifier.size(44.dp))
                }
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s6),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
        ) {
            if (!partnerJoined) {
                // `PC-03 · 2`: Call Room — Waiting for Partner (2 vertically stacked full-width tiles, no coach card)
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
                ) {
                    WaitingParticipantTile(
                        name = partnerName,
                        initial = partnerInitial,
                        imageUrl = partner?.imageUrl,
                        subtitle = stringResource(R.string.call_ringing_waiting),
                        avatarSize = 72.dp,
                        room = room,
                        videoTrack = null,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    WaitingParticipantTile(
                        name = stringResource(R.string.call_you_name, userName.ifBlank { stringResource(R.string.chat_sender_you) }),
                        initial = userInitial,
                        imageUrl = userImageUrl,
                        subtitle = stringResource(R.string.call_mic_ready_lang, languageName, userLevel),
                        avatarSize = 64.dp,
                        room = room,
                        videoTrack = localVideoTrack,
                        mirrorVideo = true,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            } else if (!captionsOn) {
                // `Chats · 20 · Member Call — Voice Mode (No Captions, Avatars Only)` (`7353:15600`)
                val partnerSpeaking = status == VoiceCallStatus.Speaking
                val userSpeaking = status == VoiceCallStatus.Listening
                Column(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
                ) {
                    ParticipantTile(
                        name = partnerName,
                        initial = partnerInitial,
                        imageUrl = partner?.imageUrl,
                        subtitle = stringResource(R.string.peer_ui_open_to_speak_level, partnerLevel),
                        badgeText = if (partnerSpeaking) stringResource(R.string.voice_status_dot_speaking) else null,
                        highlightColor = if (partnerSpeaking) ZunoColors.StatusSpeaking else null,
                        isSpeaking = partnerSpeaking,
                        isMuted = false,
                        audioLevel = audioLevel,
                        room = room,
                        videoTrack = remoteVideoTrack,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    ParticipantTile(
                        name = stringResource(R.string.call_you_name, userName.ifBlank { stringResource(R.string.chat_sender_you) }),
                        initial = userInitial,
                        imageUrl = userImageUrl,
                        subtitle = "${if (isMuted) stringResource(R.string.voice_status_dot_muted) else stringResource(R.string.voice_status_dot_listening)} · $languageName $userLevel",
                        badgeText = null,
                        highlightColor = if (userSpeaking && !isMuted) ZunoColors.StatusListening else null,
                        isSpeaking = false,
                        isMuted = isMuted,
                        audioLevel = audioLevel,
                        room = room,
                        videoTrack = localVideoTrack,
                        mirrorVideo = true,
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                }
            } else {
                // `Chats · 14`: Full-height Conversation (`You` + `Partner · Speaking`) + Tabbed Coach Card
                val displayTurns = remember(turns, partnerLine) {
                    if (turns.isNotEmpty()) {
                        turns.filter { it.text.isNotBlank() }
                    } else {
                        buildList {
                            partnerLine?.trim()?.takeIf { it.isNotEmpty() }?.let {
                                add(ChatMessage(id = "partner-preview", speaker = Speaker.AGENT, text = it, isFinal = true))
                            }
                        }
                    }
                }
                val listState = rememberLazyListState()
                val lastText = displayTurns.lastOrNull()?.text.orEmpty()
                LaunchedEffect(displayTurns.size, lastText) {
                    if (displayTurns.isNotEmpty()) {
                        delay(50)
                        listState.animateScrollToItem(displayTurns.size - 1)
                    }
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(vertical = ZunoSpace.s4),
                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                ) {
                    itemsIndexed(displayTurns, key = { _, turn -> turn.id }) { index, turn ->
                        val turnMod = if (index < displayTurns.lastIndex) Modifier.alpha(0.78f) else Modifier
                        when (turn.speaker) {
                            Speaker.USER -> {
                                ZunoUserBubble(
                                    message = turn.text,
                                    senderLabel = if (turn.isFinal) stringResource(R.string.chat_sender_you) else stringResource(R.string.voice_you_speaking),
                                    modifier = turnMod,
                                )
                            }
                            Speaker.AGENT -> {
                                val baseName = turn.senderName?.takeIf { it.isNotBlank() } ?: partnerName
                                val bubbleLabel = if (!turn.isFinal) {
                                    "$baseName · ${stringResource(R.string.voice_status_dot_speaking)}"
                                } else {
                                    baseName
                                }
                                ZunoAssistantBubble(
                                    message = turn.text,
                                    senderLabel = bubbleLabel,
                                    onListen = { onTranslate(turn.text) },
                                    listenLabel = stringResource(R.string.voice_chip_translate),
                                    listenIcon = R.drawable.zuno_ic_languages,
                                    onExplain = { onSlowReplay(turn.text) },
                                    explainLabel = stringResource(R.string.voice_chip_replay),
                                    explainIcon = R.drawable.zuno_ic_rotate_ccw_secondary,
                                    modifier = turnMod,
                                )
                            }
                        }
                    }
                }
            }

            if (partnerJoined && captionsOn) {
                val hasActiveUserSpeech = turns.any { it.speaker == Speaker.USER && !it.isFinal }
                val turnPillState = rememberTurnPillState(
                    status = status,
                    userAudioLevel = userAudioLevel,
                    activeSpeaker = activeSpeaker,
                    hasActiveUserSpeech = hasActiveUserSpeech,
                    hasError = hasError,
                )
                ZunoTurnPillRow(
                    state = turnPillState,
                    speakerName = partnerShort,
                    audioLevel = audioLevel,
                    userAudioLevel = userAudioLevel,
                    onClick = if (turnPillState == TurnPillState.Muted) onToggleMute else null,
                )
            }

            if (partnerJoined && captionsOn) {
                ZunoTabbedCoachCard(
                    prompts = coachPrompts,
                    onSpeakPhrase = onSpeakCoachPhrase,
                )
            }
        }

        ZunoCallControlsBar(
            isMuted = isMuted,
            isCameraOn = isCameraOn,
            isSpeakerOn = isSpeakerOn,
            isCaptionsOn = captionsOn,
            onToggleMute = onToggleMute,
            onToggleCamera = onToggleCamera,
            onEndCall = handleEnd,
            onToggleSpeaker = onToggleSpeaker,
            onToggleCaptions = { captionsOn = !captionsOn },
        )
    }
}

@Composable
private fun WaitingParticipantTile(
    name: String,
    initial: String,
    subtitle: String,
    avatarSize: androidx.compose.ui.unit.Dp,
    room: Room?,
    videoTrack: VideoTrack?,
    modifier: Modifier = Modifier,
    imageUrl: String? = null,
    mirrorVideo: Boolean = false,
) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier.zunoGlassSubtle(
            shape = shape,
            fillColor = ZunoColors.SurfaceSubtle,
            borderBrush = androidx.compose.ui.graphics.SolidColor(ZunoColors.BorderSubtle),
        ),
        contentAlignment = Alignment.Center,
    ) {
        if (videoTrack != null) {
            LiveKitVideoFeed(
                room = room,
                videoTrack = videoTrack,
                mirror = mirrorVideo,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(98.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to ZunoColors.ScrimVideoMid,
                            1f to ZunoColors.ScrimVideoBottom,
                        ),
                    ),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = ZunoSpace.s16, vertical = ZunoSpace.s20),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s12, Alignment.CenterVertically),
        ) {
            if (videoTrack == null) {
                ZunoOpenToSpeakAvatar(
                    initial = initial.take(1).uppercase(),
                    imageUrl = imageUrl,
                    size = avatarSize,
                    openToSpeak = false,
                    textStyle = ZunoType.TitleLarge,
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s4),
            ) {
                Text(
                    text = name,
                    style = ZunoType.BodyMediumStrong,
                    color = ZunoColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = ZunoType.CaptionRegular,
                    color = ZunoColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun ParticipantTile(
    name: String,
    initial: String,
    subtitle: String,
    badgeText: String?,
    highlightColor: Color?,
    isSpeaking: Boolean,
    isMuted: Boolean,
    audioLevel: () -> Float,
    room: Room?,
    videoTrack: VideoTrack?,
    modifier: Modifier = Modifier,
    imageUrl: String? = null,
    mirrorVideo: Boolean = false,
    dimmed: Boolean = false,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)

    Box(
        modifier = modifier
            .alpha(if (dimmed) 0.72f else 1f)
            .then(
                if (highlightColor != null) {
                    Modifier.zunoGlassElevated(shape, borderWidth = 1.5.dp, borderBrush = androidx.compose.ui.graphics.SolidColor(highlightColor))
                } else {
                    Modifier.zunoGlassSubtle(shape)
                },
            ),
    ) {
        if (videoTrack != null) {
            LiveKitVideoFeed(
                room = room,
                videoTrack = videoTrack,
                mirror = mirrorVideo,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(98.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to ZunoColors.ScrimVideoMid,
                            1f to ZunoColors.ScrimVideoBottom,
                        ),
                    ),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top badge / waveform / mic pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (badgeText != null) Arrangement.SpaceBetween else Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (badgeText != null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(highlightColor ?: ZunoColors.StatusSpeaking),
                        )
                        Text(
                            text = badgeText,
                            style = ZunoType.Micro,
                            color = highlightColor ?: ZunoColors.StatusSpeaking,
                            maxLines = 1,
                        )
                    }
                }
                if (isSpeaking) {
                    ZunoVoiceWaveform(
                        active = true,
                        audioLevel = audioLevel,
                        modifier = Modifier.width(42.dp),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(23.dp)
                            .zunoGlassMediaPill(CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        ZunoIcon(
                            icon = if (isMuted) R.drawable.zuno_ic_mic_off else R.drawable.zuno_ic_t_mic,
                            size = 13.dp,
                            tint = if (isMuted) ZunoColors.TextDanger else ZunoColors.IconPrimary,
                        )
                    }
                }
            }

            // Center avatar halo when camera is off
            if (videoTrack == null) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .then(
                                if (highlightColor != null) {
                                    Modifier.border(1.5.dp, highlightColor, CircleShape)
                                } else Modifier,
                            )
                            .padding(4.dp),
                    ) {
                        ZunoOpenToSpeakAvatar(
                            initial = initial.take(1).uppercase(),
                            imageUrl = imageUrl,
                            size = 68.dp,
                            openToSpeak = false,
                            textStyle = ZunoType.TitleLarge,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = name,
                    style = ZunoType.BodyMediumStrong,
                    color = ZunoColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = ZunoType.FootnoteRegular,
                    color = highlightColor ?: ZunoColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
