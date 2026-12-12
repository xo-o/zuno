package com.zuno.ai.ui.screens

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.zuno.ai.R
import com.zuno.ai.data.Attachment
import com.zuno.ai.data.CoachPrompts
import com.zuno.ai.data.PeerCallRoom
import com.zuno.ai.data.PeerConversationThread
import com.zuno.ai.data.PeerLearner
import com.zuno.ai.data.PeerMessage
import com.zuno.ai.ui.components.AiFriendVoiceNoteBubble
import com.zuno.ai.ui.components.InComposerVoiceRecorder
import com.zuno.ai.ui.components.TabbedIdeasLoadingCard
import com.zuno.ai.ui.components.ZunoButton
import com.zuno.ai.ui.components.ZunoButtonSize
import com.zuno.ai.ui.components.ZunoButtonVariant
import com.zuno.ai.ui.components.ZunoChip
import com.zuno.ai.ui.components.ZunoComposer
import com.zuno.ai.ui.components.ZunoDialog
import com.zuno.ai.ui.components.ZunoDivider
import com.zuno.ai.ui.components.ZunoDraftAttachment
import com.zuno.ai.ui.components.ZunoIcon
import com.zuno.ai.ui.components.ZunoIconButton
import com.zuno.ai.ui.components.ZunoIconButtonSize
import com.zuno.ai.ui.components.ZunoIconButtonStyle
import com.zuno.ai.ui.components.ZunoLoadState
import com.zuno.ai.ui.components.ZunoLogoMark
import com.zuno.ai.ui.components.ZunoMenuAction
import com.zuno.ai.ui.components.ZunoMessageAttachments
import com.zuno.ai.ui.components.ZunoOpenToSpeakAvatar
import com.zuno.ai.ui.components.ZunoOverflowMenu
import com.zuno.ai.ui.components.ZunoRadioRow
import com.zuno.ai.ui.components.ZunoSheet
import com.zuno.ai.ui.components.ZunoTabbedCoachCard
import com.zuno.ai.ui.components.ZunoUserBubble
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoGlassHairline
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoCanvasBackground
import com.zuno.ai.ui.theme.zunoGlassElevated
import com.zuno.ai.ui.theme.zunoGlassOverlay
import com.zuno.ai.ui.theme.zunoGlassSubtle
import com.zuno.ai.ui.theme.zunoLayout
import com.zuno.ai.viewmodel.DraftAttachment
import com.zuno.ai.viewmodel.DraftUploadState
import kotlinx.coroutines.delay
import java.util.Date

private data class SubmittedReportState(
    val reasonLabel: String,
    val blocked: Boolean,
)

@Composable
fun PeerChatScreen(
    thread: PeerConversationThread?,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onStartCall: () -> Unit,
    onJoinCall: (String) -> Unit,
    onDeclineCall: (String) -> Unit,
    onTogglePartner: (PeerLearner, Boolean) -> Unit,
    onToggleMute: (Boolean) -> Unit,
    onReportUser: (reason: String, details: String, alsoBlock: Boolean, onDone: (blocked: Boolean) -> Unit) -> Unit,
    onDeleteChat: () -> Unit,
    modifier: Modifier = Modifier,
    nativeLanguageName: String = "English",
    drafts: List<DraftAttachment> = emptyList(),
    peerIdeas: CoachPrompts? = null,
    peerIdeasLoading: Boolean = false,
    translatingMessageIds: Set<String> = emptySet(),
    activeVoiceNoteId: String? = null,
    voiceNoteProgress: Float = 0f,
    isRecordingVoiceNote: Boolean = false,
    recordingElapsedSec: Int = 0,
    recordingLiveBars: List<Float> = emptyList(),
    onListen: (String) -> Unit = {},
    onRequestTranslation: (PeerMessage) -> Unit = {},
    onRequestIdeas: () -> Unit = {},
    onAttach: () -> Unit = {},
    onRemoveAttachment: (DraftAttachment) -> Unit = {},
    onRetryAttachment: (DraftAttachment) -> Unit = {},
    onOpenAttachment: (Attachment) -> Unit = {},
    onStartVoiceNote: () -> Unit = {},
    onCancelVoiceNoteRecording: () -> Unit = {},
    onSendVoiceNoteRecording: () -> Unit = {},
    onTogglePlayVoiceNote: (messageId: String, audioUrl: String) -> Unit = { _, _ -> },
) {
    var draft by rememberSaveable(thread?.conversation?.id) { mutableStateOf("") }
    var ideasCardOpen by rememberSaveable(thread?.conversation?.id) { mutableStateOf(false) }
    var revealedTranslations by remember(thread?.conversation?.id) { mutableStateOf(emptySet<String>()) }
    var showProfileSheet by remember { mutableStateOf(false) }
    var showReportSheet by remember { mutableStateOf(false) }
    var submittedReport by remember { mutableStateOf<SubmittedReportState?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var bannerDismissedCallId by rememberSaveable { mutableStateOf<String?>(null) }
    val composerFocusRequester = remember { FocusRequester() }

    // Poll every 2 seconds while in the foreground for real-time replies & incoming call invites
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(thread?.conversation?.id, lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(2_000)
                onRefresh()
            }
        }
    }

    val partner = thread?.partner
    val messages = thread?.messages
    val activeCall = thread?.activeCall
    val listState = rememberLazyListState()
    val attachmentsReady = drafts.all { it.state == DraftUploadState.Ready }

    LaunchedEffect(messages?.size) {
        if (!messages.isNullOrEmpty()) {
            listState.animateScrollToItem(messages.size)
        }
    }

    val incomingWaitingCall = activeCall?.takeIf {
        it.status == "waiting" &&
            it.hostUserId == partner?.id &&
            bannerDismissedCallId != it.id
    }

    val menuActions = if (thread == null || partner == null) {
        emptyList()
    } else {
        listOf(
            ZunoMenuAction(
                label = stringResource(R.string.member_menu_view_profile),
                icon = R.drawable.zuno_ic_user_circle,
                onClick = { showProfileSheet = true },
            ),
            ZunoMenuAction(
                label = stringResource(
                    if (partner.isPartner) R.string.member_menu_partner_added else R.string.member_menu_add_partner,
                ),
                icon = if (partner.isPartner) R.drawable.zuno_ic_t_check_circle else R.drawable.zuno_ic_user_plus,
                onClick = { onTogglePartner(partner, !partner.isPartner) },
            ),
            ZunoMenuAction(
                label = stringResource(
                    if (thread.conversation.muted) R.string.member_menu_unmute_chat else R.string.member_menu_mute_chat,
                ),
                icon = R.drawable.zuno_ic_t_bell_off,
                onClick = { onToggleMute(!thread.conversation.muted) },
            ),
            ZunoMenuAction(
                label = stringResource(R.string.member_menu_report_user),
                icon = R.drawable.zuno_ic_t_flag,
                destructive = true,
                dividerBefore = true,
                onClick = { showReportSheet = true },
            ),
            ZunoMenuAction(
                label = stringResource(R.string.member_menu_delete_chat),
                icon = R.drawable.zuno_ic_t_trash,
                destructive = true,
                onClick = { confirmDelete = true },
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .zunoCanvasBackground(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            MemberTopBar(
                partner = partner,
                menu = menuActions,
                onBack = onBack,
                onProfileClick = { if (partner != null) showProfileSheet = true },
                onStartCall = onStartCall,
            )

            // `PC-05 · 1`: Muted chat banner directly under top bar
            AnimatedVisibility(visible = thread?.conversation?.muted == true) {
                MutedChatBanner(onUnmute = { onToggleMute(false) })
            }

            if (messages == null) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ZunoLoadState(error = null, onRetry = onRefresh)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(
                        horizontal = zunoLayout.screenPaddingH,
                        vertical = ZunoSpace.s16,
                    ),
                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
                ) {
                    item(key = "time-header") {
                        val headerContext = LocalContext.current
                        val headerText = if (messages.isNotEmpty()) {
                            formatDayTime(headerContext, messages.first().createdAtMillis)
                        } else {
                            formatDayTime(headerContext, System.currentTimeMillis())
                        }
                        if (messages.isEmpty()) {
                            // `PC-01 · 1`: Empty new 1:1 chat shows hairline divider with timestamp
                            ZunoDivider(label = headerText)
                        } else {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Text(
                                    text = headerText,
                                    style = ZunoType.FootnoteRegular,
                                    color = ZunoColors.TextTertiary,
                                )
                            }
                        }
                    }

                    items(messages, key = { it.id }) { msg ->
                        val partnerFallback = stringResource(R.string.peer_ui_partner_fallback)
                        when (msg.kind) {
                            "call_invite" -> CallRoomInviteCard(
                                message = msg,
                                partnerName = partner?.name ?: partnerFallback,
                                activeCall = activeCall,
                                onDecline = { msg.callRoomId?.let(onDeclineCall) },
                                onJoin = { msg.callRoomId?.let(onJoinCall) },
                            )
                            "missed_invite" -> MissedInviteCard(
                                message = msg,
                                partnerShortName = partner?.shortName ?: partnerFallback,
                                onTapToCall = onStartCall,
                            )
                            "call_summary" -> PeerCallSummaryCard(
                                message = msg,
                                languageName = partner?.languageName ?: "English",
                                level = partner?.level ?: "B1",
                                onTapToCall = onStartCall,
                            )
                            "voice_note" -> {
                                val vn = msg.voiceNote
                                if (vn != null) {
                                    AiFriendVoiceNoteBubble(
                                        voiceNote = vn,
                                        isPlaying = activeVoiceNoteId == msg.id,
                                        playbackProgress = if (activeVoiceNoteId == msg.id) voiceNoteProgress else 0f,
                                        isEvaluating = msg.id.startsWith("temp-vn-"),
                                        onTogglePlay = {
                                            val url = vn.audioUrl
                                            if (!url.isNullOrBlank()) {
                                                onTogglePlayVoiceNote(msg.id, url)
                                            }
                                        },
                                        horizontalAlignment = if (msg.isMine) Alignment.End else Alignment.Start,
                                        senderLabel = if (msg.isMine) null else (partner?.name ?: partnerFallback),
                                    )
                                }
                            }
                            else -> {
                                if (msg.isMine) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                                    ) {
                                        if (msg.attachments.isNotEmpty()) {
                                            ZunoMessageAttachments(msg.attachments, onOpenAttachment)
                                        }
                                        if (msg.text.isNotBlank()) {
                                            ZunoUserBubble(message = msg.text, showSender = false)
                                        }
                                    }
                                } else {
                                    val isTranslationRevealed = msg.id in revealedTranslations
                                    IncomingMemberBubble(
                                        senderName = partner?.name ?: partnerFallback,
                                        text = msg.text,
                                        attachments = msg.attachments,
                                        translation = msg.translation.takeIf { isTranslationRevealed },
                                        nativeLanguageName = nativeLanguageName,
                                        translateSelected = isTranslationRevealed,
                                        translateLoading = msg.id in translatingMessageIds,
                                        onOpenAttachment = onOpenAttachment,
                                        onListen = { onListen(msg.text) },
                                        onTranslate = {
                                            if (isTranslationRevealed) {
                                                revealedTranslations = revealedTranslations - msg.id
                                            } else {
                                                revealedTranslations = revealedTranslations + msg.id
                                                if (msg.translation.isNullOrBlank()) {
                                                    onRequestTranslation(msg)
                                                }
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // `PC-02 · 2 & 3`: On-request Coach Ideas loading / tabbed card above composer
            val hasPeerHistory = remember(thread?.messages) {
                thread?.messages.orEmpty().any { it.kind != "call_summary" && it.text.isNotBlank() }
            }
            val latestPeerMsgId = thread?.messages?.lastOrNull { it.kind != "call_summary" && it.text.isNotBlank() }?.id
            LaunchedEffect(latestPeerMsgId) {
                ideasCardOpen = false
            }
            var wasLoadingPeerIdeas by remember { mutableStateOf(false) }
            LaunchedEffect(peerIdeasLoading, peerIdeas) {
                if (wasLoadingPeerIdeas && !peerIdeasLoading && peerIdeas?.hasAny != true) {
                    ideasCardOpen = false
                }
                wasLoadingPeerIdeas = peerIdeasLoading
            }
            if (!isRecordingVoiceNote && ideasCardOpen) {
                val prompts = peerIdeas
                if (prompts != null && prompts.hasAny) {
                    ZunoTabbedCoachCard(
                        prompts = prompts,
                        onSpeakPhrase = onListen,
                        defaultTab = 0,
                        firstTabLabel = if (!hasPeerHistory) stringResource(R.string.call_coach_greetings) else null,
                        onSelectPhrase = { phrase ->
                            draft = phrase
                            ideasCardOpen = false
                            runCatching { composerFocusRequester.requestFocus() }
                        },
                        modifier = Modifier.padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s6),
                    )
                } else if (peerIdeasLoading) {
                    TabbedIdeasLoadingCard(
                        onDismiss = { ideasCardOpen = false },
                        modifier = Modifier.padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s6),
                    )
                }
            }

            // `PC-04 · 4`: Live voice note recording bar or `ZunoComposer` with Ideas + Attachments
            if (isRecordingVoiceNote) {
                InComposerVoiceRecorder(
                    elapsedSec = recordingElapsedSec,
                    liveBars = recordingLiveBars,
                    onCancel = onCancelVoiceNoteRecording,
                    onSend = onSendVoiceNoteRecording,
                    modifier = Modifier.padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s8),
                )
            } else {
                Box(
                    modifier = Modifier.padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s8),
                ) {
                    ZunoComposer(
                        value = draft,
                        onValueChange = { draft = it },
                        onSend = {
                            val trimmed = draft.trim()
                            if ((trimmed.isNotEmpty() || drafts.isNotEmpty()) && thread != null && attachmentsReady) {
                                ideasCardOpen = false
                                onSendMessage(trimmed)
                                draft = ""
                            }
                        },
                        onAttach = onAttach,
                        onVoice = onStartVoiceNote,
                        focusRequester = composerFocusRequester,
                        showAttach = true,
                        attachments = if (drafts.isEmpty()) null else {
                            {
                                drafts.forEach { attachment ->
                                    key(attachment.localId) {
                                        ZunoDraftAttachment(
                                            draft = attachment,
                                            onRemove = { onRemoveAttachment(attachment) },
                                            onRetry = { onRetryAttachment(attachment) },
                                        )
                                    }
                                }
                            }
                        },
                        sendEnabled = attachmentsReady,
                        leadingToolbarContent = {
                            ZunoChip(
                                label = stringResource(R.string.aifriend_action_ideas),
                                leadingIcon = R.drawable.zuno_ic_lightbulb,
                                selected = ideasCardOpen,
                                onClick = {
                                    val next = !ideasCardOpen
                                    ideasCardOpen = next
                                    if (next) onRequestIdeas()
                                },
                            )
                        },
                        inverseSendButton = true,
                        placeholder = stringResource(
                            R.string.member_message_placeholder,
                            partner?.shortName ?: stringResource(R.string.peer_ui_partner_fallback),
                        ),
                        enabled = thread != null,
                    )
                }
            }
        }

        // In-app Call Invite Banner (`PC-03 · 1`)
        AnimatedVisibility(
            visible = incomingWaitingCall != null && partner != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = ZunoSpace.s16, vertical = ZunoSpace.s8),
        ) {
            if (incomingWaitingCall != null && partner != null) {
                IncomingInviteNotificationBanner(
                    partnerName = partner.name,
                    languageName = partner.languageName,
                    level = partner.level,
                    onJoin = {
                        bannerDismissedCallId = incomingWaitingCall.id
                        onJoinCall(incomingWaitingCall.id)
                    },
                    onDismiss = { bannerDismissedCallId = incomingWaitingCall.id },
                )
            }
        }
    }

    if (showProfileSheet && partner != null) {
        MemberProfileSheet(
            member = partner,
            onDismiss = { showProfileSheet = false },
            onInviteToTalk = {
                showProfileSheet = false
                onStartCall()
            },
            onSendMessage = { showProfileSheet = false },
            onTogglePartner = { add -> onTogglePartner(partner, add) },
        )
    }

    if (showReportSheet && partner != null) {
        ReportPeerSheet(
            partnerName = partner.name,
            partnerShortName = partner.shortName,
            onDismiss = { showReportSheet = false },
            onSubmit = { reasonCode, reasonLabel, alsoBlock ->
                showReportSheet = false
                onReportUser(reasonCode, "", alsoBlock) { blocked ->
                    submittedReport = SubmittedReportState(reasonLabel = reasonLabel, blocked = blocked)
                }
            },
        )
    }

    submittedReport?.let { reportState ->
        if (partner != null) {
            ReportSubmittedSheet(
                partnerName = partner.name,
                reasonLabel = reportState.reasonLabel,
                blocked = reportState.blocked,
                onDone = {
                    val wasBlocked = reportState.blocked
                    submittedReport = null
                    if (wasBlocked) onBack()
                },
            )
        }
    }

    if (confirmDelete && partner != null) {
        ZunoDialog(
            title = stringResource(R.string.member_menu_delete_chat),
            body = stringResource(R.string.peer_ui_delete_chat_body, partner.name),
            confirmLabel = stringResource(R.string.common_delete),
            dismissLabel = stringResource(R.string.common_cancel),
            destructive = true,
            onConfirm = {
                confirmDelete = false
                onDeleteChat()
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun MutedChatBanner(
    onUnmute: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .background(ZunoColors.SurfaceSubtle)
                .padding(horizontal = zunoLayout.screenPaddingH),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.member_muted_banner),
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.member_muted_unmute),
                style = ZunoType.FootnoteStrong,
                color = ZunoColors.TextPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(ZunoRadius.sm))
                    .clickable(role = Role.Button, onClick = onUnmute)
                    .padding(horizontal = ZunoSpace.s6, vertical = ZunoSpace.s4),
            )
        }
        ZunoGlassHairline()
    }
}

@Composable
private fun MemberTopBar(
    partner: PeerLearner?,
    menu: List<ZunoMenuAction>,
    onBack: () -> Unit,
    onProfileClick: () -> Unit,
    onStartCall: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = zunoLayout.topBarPaddingH),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ZunoIconButton(
            icon = R.drawable.zuno_ic_arrow_left,
            onClick = onBack,
            style = ZunoIconButtonStyle.Ghost,
            size = ZunoIconButtonSize.Large,
            contentDescription = stringResource(R.string.common_back),
        )
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(ZunoRadius.md))
                .clickable(enabled = partner != null, role = Role.Button, onClick = onProfileClick)
                .padding(vertical = ZunoSpace.s4, horizontal = ZunoSpace.s2),
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ZunoOpenToSpeakAvatar(
                initial = partner?.initial ?: "L",
                imageUrl = partner?.imageUrl,
                size = 36.dp,
                openToSpeak = false,
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = partner?.name.orEmpty(),
                        style = ZunoType.LabelMedium,
                        color = ZunoColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (partner?.openToSpeak == true) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(ZunoColors.StatusSpeaking),
                        )
                    }
                }
                if (partner != null) {
                    Text(
                        text = if (partner.openToSpeak) {
                            stringResource(R.string.member_open_status, partner.languageName, partner.level)
                        } else {
                            "${partner.activeLabel} · ${partner.languageName} ${partner.level}"
                        },
                        style = ZunoType.FootnoteRegular,
                        color = ZunoColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ZunoIconButton(
                icon = R.drawable.zuno_ic_t_phone,
                onClick = onStartCall,
                style = ZunoIconButtonStyle.Ghost,
                size = ZunoIconButtonSize.Large,
                tint = ZunoColors.IconPrimary,
                contentDescription = stringResource(R.string.member_invite_to_talk),
            )
            if (menu.isNotEmpty()) {
                ZunoOverflowMenu(menu, size = ZunoIconButtonSize.Large)
            }
        }
    }
}

@Composable
private fun IncomingMemberBubble(
    senderName: String,
    text: String,
    attachments: List<Attachment>,
    translation: String?,
    nativeLanguageName: String,
    translateSelected: Boolean,
    translateLoading: Boolean,
    onOpenAttachment: (Attachment) -> Unit,
    onListen: () -> Unit,
    onTranslate: () -> Unit,
) {
    val shape = RoundedCornerShape(
        topStart = ZunoRadius.xs,
        topEnd = ZunoRadius.xl,
        bottomEnd = ZunoRadius.xl,
        bottomStart = ZunoRadius.xl,
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        Column(
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s4),
        ) {
            Text(
                text = senderName,
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextTertiary,
            )
            if (attachments.isNotEmpty()) {
                ZunoMessageAttachments(attachments, onOpenAttachment)
            }
            if (text.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 290.dp)
                        .zunoGlassSubtle(
                            shape = shape,
                            fillColor = ZunoColors.SurfaceDefault,
                            borderBrush = SolidColor(ZunoColors.BorderSubtle),
                        )
                        .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
                ) {
                    Text(
                        text = text,
                        style = ZunoType.BodyMedium,
                        color = ZunoColors.TextPrimary,
                    )
                }
            }
        }

        // `PC-04 · 1`: On-demand Listen & Translate chips
        if (text.isNotBlank()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ZunoChip(
                    label = stringResource(R.string.chat_action_listen),
                    leadingIcon = R.drawable.zuno_ic_volume,
                    onClick = onListen,
                )
                ZunoChip(
                    label = stringResource(
                        if (translateLoading) R.string.aifriend_action_translating else R.string.aifriend_action_translate,
                    ),
                    leadingIcon = R.drawable.zuno_ic_languages,
                    selected = translateSelected,
                    onClick = onTranslate,
                )
            }
        }

        // `PC-04 · 2`: Inline translation revealed below peer bubble
        if (!translation.isNullOrBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .zunoGlassSubtle(
                        shape = RoundedCornerShape(ZunoRadius.lg),
                        fillColor = ZunoColors.SurfaceSubtle,
                        borderBrush = SolidColor(ZunoColors.BorderSubtle),
                    )
                    .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s10),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s4),
            ) {
                Text(
                    text = stringResource(R.string.member_translation_header, nativeLanguageName),
                    style = ZunoType.Micro,
                    color = ZunoColors.TextSecondary,
                )
                Text(
                    text = translation,
                    style = ZunoType.BodySmall,
                    color = ZunoColors.TextPrimary,
                )
            }
        }
    }
}

@Composable
private fun CallRoomInviteCard(
    message: PeerMessage,
    partnerName: String,
    activeCall: PeerCallRoom?,
    onDecline: () -> Unit,
    onJoin: () -> Unit,
) {
    val shape = RoundedCornerShape(ZunoRadius.xl)
    val isLive = activeCall == null || activeCall.id != message.callRoomId || activeCall.status in listOf("waiting", "active")
    val short = partnerName.substringBefore(" ")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .zunoGlassSubtle(
                shape = shape,
                fillColor = ZunoColors.SurfaceDefault,
                borderBrush = SolidColor(ZunoColors.BorderDefault),
            )
            .padding(ZunoSpace.s14),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (isLive) ZunoColors.StatusSpeaking else ZunoColors.IconTertiary),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2)) {
                Text(
                    text = if (message.isMine) stringResource(R.string.peer_ui_you_invited_to_talk, short) else stringResource(R.string.member_call_invite_title, short),
                    style = ZunoType.LabelMedium,
                    color = ZunoColors.TextPrimary,
                )
                Text(
                    text = stringResource(R.string.member_call_invite_sub),
                    style = ZunoType.FootnoteRegular,
                    color = ZunoColors.TextTertiary,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
        ) {
            ZunoButton(
                label = stringResource(R.string.member_call_decline),
                onClick = onDecline,
                variant = ZunoButtonVariant.Secondary,
                size = ZunoButtonSize.Small,
                modifier = Modifier.weight(1f),
            )
            ZunoButton(
                label = stringResource(R.string.member_call_join),
                onClick = onJoin,
                leadingIcon = R.drawable.zuno_ic_t_phone,
                leadingIconTint = ZunoColors.IconOnInverse,
                variant = ZunoButtonVariant.Primary,
                size = ZunoButtonSize.Small,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun MissedInviteCard(
    message: PeerMessage,
    partnerShortName: String,
    onTapToCall: () -> Unit,
) {
    val context = LocalContext.current
    val timeText = DateFormat.getTimeFormat(context).format(Date(message.createdAtMillis))
    val shape = RoundedCornerShape(ZunoRadius.xl)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zunoGlassSubtle(shape)
            .clickable(role = Role.Button, onClick = onTapToCall)
            .padding(ZunoSpace.s14),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(ZunoColors.TextDanger),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2)) {
            Text(
                text = stringResource(R.string.peer_ui_missed_invite_time, timeText),
                style = ZunoType.LabelMedium,
                color = ZunoColors.TextPrimary,
            )
            Text(
                text = stringResource(R.string.member_call_missed_sub, partnerShortName),
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextTertiary,
            )
        }
    }
}

@Composable
private fun PeerCallSummaryCard(
    message: PeerMessage,
    languageName: String,
    level: String,
    onTapToCall: () -> Unit,
) {
    val context = LocalContext.current
    val timeText = DateFormat.getTimeFormat(context).format(Date(message.createdAtMillis))
    val shape = RoundedCornerShape(ZunoRadius.xl)
    val title = message.durationSec?.let { dur ->
        val mm = "%02d".format(dur / 60)
        val ss = "%02d".format(dur % 60)
        stringResource(
            if (message.isVideo) R.string.call_summary_video_title else R.string.call_summary_voice_title,
            "$mm:$ss",
        )
    } ?: message.text

    // `PC-01 · 4`: Call Summary Card
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zunoGlassSubtle(
                shape = shape,
                fillColor = ZunoColors.SurfaceDefault,
                borderBrush = SolidColor(ZunoColors.BorderDefault),
            )
            .clickable(role = Role.Button, onClick = onTapToCall)
            .padding(ZunoSpace.s14),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(ZunoColors.IconTertiary),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2)) {
            Text(
                text = title,
                style = ZunoType.LabelMedium,
                color = ZunoColors.TextPrimary,
            )
            Text(
                text = stringResource(R.string.member_call_summary_sub, languageName, level, timeText),
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextTertiary,
            )
        }
    }
}

@Composable
private fun IncomingInviteNotificationBanner(
    partnerName: String,
    languageName: String,
    level: String,
    onJoin: () -> Unit,
    onDismiss: () -> Unit,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zunoGlassOverlay(shape, shadowElevation = 14.dp)
            .clickable(role = Role.Button, onClick = onJoin)
            .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .zunoGlassElevated(
                    shape = RoundedCornerShape(ZunoRadius.sm),
                    fillColor = ZunoColors.BgCanvas,
                ),
            contentAlignment = Alignment.Center,
        ) {
            ZunoLogoMark(24.dp)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.peer_ui_partner_invited_you, partnerName),
                    style = ZunoType.LabelMedium,
                    color = ZunoColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = stringResource(R.string.peer_ui_now_lower),
                    style = ZunoType.FootnoteRegular,
                    color = ZunoColors.TextTertiary,
                )
            }
            Text(
                text = stringResource(R.string.member_invite_banner_body, languageName, level),
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ReportPeerSheet(
    partnerName: String,
    partnerShortName: String,
    onDismiss: () -> Unit,
    onSubmit: (reasonCode: String, reasonLabel: String, alsoBlock: Boolean) -> Unit,
) {
    val reasons = listOf(
        "spam" to stringResource(R.string.member_report_reason_spam),
        "inappropriate" to stringResource(R.string.member_report_reason_inappropriate),
        "harassment" to stringResource(R.string.member_report_reason_harassment),
        "other" to stringResource(R.string.member_report_reason_other),
    )
    var selected by remember { mutableStateOf<Pair<String, String>?>(reasons.first()) }
    var alsoBlock by remember { mutableStateOf(true) }

    // `PC-05 · 2`: Report & block sheet
    ZunoSheet(
        onDismiss = onDismiss,
        title = stringResource(R.string.member_report_sheet_title, partnerName),
        description = stringResource(R.string.member_report_sheet_subtitle, partnerShortName),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ZunoSpace.s8),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2)) {
                reasons.forEach { pair ->
                    ZunoRadioRow(
                        label = pair.second,
                        selected = selected?.first == pair.first,
                        onClick = { selected = pair },
                    )
                }
            }

            // Block Option toggle card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zunoGlassSubtle(
                        shape = RoundedCornerShape(ZunoRadius.xxl),
                        fillColor = ZunoColors.SurfaceSubtle,
                        borderBrush = SolidColor(ZunoColors.BorderSubtle),
                    )
                    .clickable(role = Role.Switch, onClick = { alsoBlock = !alsoBlock })
                    .padding(horizontal = ZunoSpace.s16, vertical = ZunoSpace.s12),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ZunoIcon(
                    icon = R.drawable.zuno_ic_t_lock,
                    size = 18.dp,
                    tint = ZunoColors.IconPrimary,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2),
                ) {
                    Text(
                        text = stringResource(R.string.member_report_also_block, partnerName),
                        style = ZunoType.BodyMedium,
                        color = ZunoColors.TextPrimary,
                    )
                    Text(
                        text = stringResource(R.string.member_report_also_block_sub),
                        style = ZunoType.FootnoteRegular,
                        color = ZunoColors.TextTertiary,
                    )
                }
                ZunoSwitch(
                    checked = alsoBlock,
                    onCheckedChange = { alsoBlock = it },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
            ) {
                ZunoButton(
                    label = stringResource(R.string.common_cancel),
                    onClick = onDismiss,
                    variant = ZunoButtonVariant.Secondary,
                    size = ZunoButtonSize.Large,
                    modifier = Modifier.weight(1f),
                )
                ZunoButton(
                    label = stringResource(
                        if (alsoBlock) R.string.member_report_submit_and_block else R.string.report_submit,
                    ),
                    onClick = {
                        selected?.let { (code, label) -> onSubmit(code, label, alsoBlock) }
                    },
                    enabled = selected != null,
                    variant = ZunoButtonVariant.Primary,
                    size = ZunoButtonSize.Large,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ReportSubmittedSheet(
    partnerName: String,
    reasonLabel: String,
    blocked: Boolean,
    onDone: () -> Unit,
) {
    // `PC-05 · 3`: Report submitted confirmation sheet
    ZunoSheet(
        onDismiss = onDone,
        title = stringResource(R.string.member_report_submitted_title),
        description = stringResource(R.string.member_report_submitted_subtitle),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ZunoSpace.s8),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zunoGlassSubtle(
                        shape = RoundedCornerShape(ZunoRadius.xxl),
                        fillColor = ZunoColors.SurfaceDefault,
                        borderBrush = SolidColor(ZunoColors.BorderSubtle),
                    )
                    .padding(horizontal = ZunoSpace.s16, vertical = ZunoSpace.s14),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ZunoIcon(
                    icon = R.drawable.zuno_ic_t_check_circle,
                    size = 24.dp,
                    tint = ZunoColors.IconPrimary,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2),
                ) {
                    Text(
                        text = stringResource(R.string.member_report_submitted_card_title, reasonLabel),
                        style = ZunoType.LabelMedium,
                        color = ZunoColors.TextPrimary,
                    )
                    Text(
                        text = stringResource(
                            if (blocked) R.string.member_report_submitted_card_sub_blocked
                            else R.string.member_report_submitted_card_sub_unblocked,
                            partnerName,
                        ),
                        style = ZunoType.CaptionRegular,
                        color = ZunoColors.TextSecondary,
                    )
                }
            }

            ZunoButton(
                label = stringResource(R.string.common_done),
                onClick = onDone,
                variant = ZunoButtonVariant.Primary,
                size = ZunoButtonSize.Large,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun formatDayTime(context: android.content.Context, millis: Long): String {
    val date = Date(millis)
    val time = DateFormat.getTimeFormat(context).format(date)
    return context.getString(R.string.peer_ui_today_time, time)
}
