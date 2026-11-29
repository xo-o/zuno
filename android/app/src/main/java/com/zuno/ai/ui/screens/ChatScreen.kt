package com.zuno.ai.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.data.AiFriendLearningCard
import com.zuno.ai.data.Attachment
import com.zuno.ai.data.CoachPrompts
import com.zuno.ai.data.Message
import com.zuno.ai.data.SuggestedReply
import com.zuno.ai.data.VoiceNoteUi
import com.zuno.ai.data.WordLookupResult
import com.zuno.ai.data.normalizeVocabPhraseKey
import com.zuno.ai.avatar.catalog.LocalActiveTutor
import com.zuno.ai.avatar.model.TutorAvatarProfile
import com.zuno.ai.ui.components.AiFriendClarificationCard
import com.zuno.ai.ui.components.AiFriendFeedbackPill
import com.zuno.ai.ui.components.AiFriendGlossaryCard
import com.zuno.ai.ui.components.AiFriendPronunciationCard
import com.zuno.ai.ui.components.AiFriendRescueCard
import com.zuno.ai.ui.components.AiFriendVoiceNoteBubble
import com.zuno.ai.ui.components.AiFriendVoiceRecorderBar
import com.zuno.ai.ui.components.AiFriendWordLookupCard
import com.zuno.ai.ui.components.ZunoAiTutorAvatar
import com.zuno.ai.ui.components.ZunoAssistantBubble
import com.zuno.ai.ui.components.ZunoButton
import com.zuno.ai.ui.components.ZunoButtonSize
import com.zuno.ai.ui.components.ZunoButtonVariant
import com.zuno.ai.ui.components.ZunoChip
import com.zuno.ai.ui.components.ZunoComposer
import com.zuno.ai.ui.components.ZunoDraftAttachment
import com.zuno.ai.ui.components.ZunoIcon
import com.zuno.ai.ui.components.ZunoIconButton
import com.zuno.ai.ui.components.ZunoMessageAttachments
import com.zuno.ai.ui.components.ZunoPendingAttachments
import com.zuno.ai.ui.components.ZunoFeedbackPill
import com.zuno.ai.ui.components.ZunoLoadState
import com.zuno.ai.ui.components.ZunoMenuAction
import com.zuno.ai.ui.components.ZunoOverflowMenu
import com.zuno.ai.ui.components.ZunoSessionStart
import com.zuno.ai.ui.components.ZunoSheet
import com.zuno.ai.ui.components.ZunoTabbedCoachCard
import com.zuno.ai.ui.components.ZunoIconButtonSize
import com.zuno.ai.ui.components.ZunoIconButtonStyle
import com.zuno.ai.ui.components.ZunoTutorHint
import com.zuno.ai.ui.components.ZunoTypingBubble
import com.zuno.ai.ui.components.ZunoUserBubble
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoCanvasBackground
import com.zuno.ai.ui.theme.zunoGlassSubtle
import com.zuno.ai.ui.theme.zunoLayout
import com.zuno.ai.viewmodel.DraftAttachment
import com.zuno.ai.viewmodel.DraftUploadState

data class ActiveWordLookupUi(
    val messageId: String,
    val word: String,
    val range: IntRange,
    val loading: Boolean,
    val result: WordLookupResult? = null,
)

/** Free Talk / roleplay / lesson / AI Friend conversation. The mic opens voice mode ([VoiceModeScreen]) for it. */
@Composable
fun ChatScreen(
    title: String,
    sessionLabel: String,
    messages: List<Message>?,
    pendingText: String?,
    pendingAttachments: List<DraftAttachment>,
    drafts: List<DraftAttachment>,
    error: String?,
    placeholder: String,
    typingHint: String?,
    menu: List<ZunoMenuAction>,
    onBack: () -> Unit,
    onRetryLoad: () -> Unit,
    onSend: (String) -> Unit,
    onDraftChanged: (String) -> Unit,
    /** Saved composer text, restored when the chat reopens. */
    savedDraft: () -> String,
    onSaveDraft: (String) -> Unit,
    onStartVoice: () -> Unit,
    onListen: (String) -> Unit,
    onExplain: (Message) -> Unit,
    onAttach: () -> Unit,
    onRemoveAttachment: (DraftAttachment) -> Unit,
    onRetryAttachment: (DraftAttachment) -> Unit,
    onOpenAttachment: (Attachment) -> Unit,
    modifier: Modifier = Modifier,
    /** Preferences · Show translations (non-AI-Friend chats). */
    showTranslations: Boolean = true,
    /** Preferences · Suggest replies. */
    suggestRepliesEnabled: Boolean = true,
    levelLabel: String = "B1",
    languageLevelLabel: String = levelLabel,
    targetLanguageName: String = "",
    /** AI persona for this thread (defaults to user's active tutor; overridden for Chats AI Friends). */
    tutor: TutorAvatarProfile = LocalActiveTutor.current,
    /** Strictly enables `05b · AI Friend Chat — All Cases & Learning UX` for AI Friends Chat ONLY. */
    isAiFriendChat: Boolean = false,
    savedNormalizedPhrases: Set<String> = emptySet(),
    pendingVoiceNote: VoiceNoteUi? = null,
    activeWordLookup: ActiveWordLookupUi? = null,
    activeVoiceNoteId: String? = null,
    voiceNoteProgress: Float = 0f,
    isRecordingVoiceNote: Boolean = false,
    recordingTargetWord: String? = null,
    recordingElapsedSec: Int = 0,
    recordingLiveBars: List<Float> = emptyList(),
    aiFriendIdeas: CoachPrompts? = null,
    aiFriendIdeasLoading: Boolean = false,
    onListenSlow: ((String) -> Unit)? = null,
    onSaveGlossary: ((String) -> Unit)? = null,
    onSaveVocabPhrase: ((String, String) -> Unit)? = null,
    onRequestTranslation: ((Message) -> Unit)? = null,
    onWordTapLookup: ((messageId: String, word: String, range: IntRange, sentence: String) -> Unit)? = null,
    onDismissWordLookup: (() -> Unit)? = null,
    onStartPronunciationVoiceNote: ((targetWord: String, cue: String) -> Unit)? = null,
    onCancelVoiceNoteRecording: (() -> Unit)? = null,
    onSendVoiceNoteRecording: (() -> Unit)? = null,
    onTogglePlayVoiceNote: ((messageId: String, audioUrl: String) -> Unit)? = null,
    onRequestAiFriendIdeas: (() -> Unit)? = null,
) {
    val listState = rememberLazyListState()
    var activeCallNotes by remember { mutableStateOf<Message?>(null) }
    var showReplyIdeas by rememberSaveable { mutableStateOf(true) }
    var ideasCardOpen by rememberSaveable { mutableStateOf(false) }
    var revealedTranslations by remember { mutableStateOf<Set<String>>(emptySet()) }
    var composerDraft by rememberSaveable { mutableStateOf(savedDraft()) }
    val composerFocusRequester = remember { FocusRequester() }

    val latestSuggestedReplies = remember(messages, suggestRepliesEnabled, isAiFriendChat) {
        if (!suggestRepliesEnabled || isAiFriendChat) {
            emptyList()
        } else {
            messages.orEmpty()
                .lastOrNull { !it.isUser && it.kind != "call_summary" }
                ?.suggestedReplies
                .orEmpty()
        }
    }

    // Re-scroll whenever content at the bottom changes — including the typing bubble being replaced by the reply.
    LaunchedEffect(messages?.size, pendingText, pendingVoiceNote, error) {
        if (messages == null) return@LaunchedEffect
        val lastIndex = messages.size +
            (if (pendingText != null) 2 else 0) +
            (if (pendingVoiceNote != null) 1 else 0) +
            (if (error != null && pendingText == null) 1 else 0)
        if (lastIndex > 0) listState.animateScrollToItem(lastIndex)
    }

    val topBarTitle = if (isAiFriendChat && (title.isBlank() || title.equals("Free Talk", ignoreCase = true))) {
        stringResource(R.string.aifriend_new_chat)
    } else {
        title
    }
    val effectiveSessionLabel = if (isAiFriendChat) {
        stringResource(R.string.aifriend_today_session, languageLevelLabel)
    } else {
        sessionLabel
    }

    Box(modifier.fillMaxSize().zunoCanvasBackground()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
        ) {
            AiTutorTopBar(
                tutor = tutor,
                subtitle = if (topBarTitle.isNotBlank()) "$topBarTitle · $levelLabel" else levelLabel,
                onBack = onBack,
                onStartCall = onStartVoice,
                menu = menu,
            )
            if (messages == null) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ZunoLoadState(error = error, onRetry = onRetryLoad)
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = zunoLayout.screenPaddingH, end = zunoLayout.screenPaddingH, top = ZunoSpace.s8, bottom = ZunoSpace.s8),
                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
                ) {
                    item(key = "start") { ZunoSessionStart(effectiveSessionLabel) }
                    itemsIndexed(messages, key = { _, message -> message.id }) { index, message ->
                        if (message.kind == "call_summary") {
                            ReturnedCallSummaryCard(
                                message = message,
                                onNotesClick = { activeCallNotes = message },
                            )
                        } else if (message.isUser) {
                            if (isAiFriendChat && message.kind == "voice_note" && message.voiceNote != null) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                                ) {
                                    AiFriendVoiceNoteBubble(
                                        voiceNote = message.voiceNote,
                                        isPlaying = activeVoiceNoteId == message.id,
                                        playbackProgress = if (activeVoiceNoteId == message.id) voiceNoteProgress else 0f,
                                        onTogglePlay = {
                                            val url = message.voiceNote.audioUrl
                                            if (!url.isNullOrBlank()) onTogglePlayVoiceNote?.invoke(message.id, url)
                                        },
                                    )
                                    message.feedback?.takeIf { it.isNotBlank() }?.let { fb ->
                                        AiFriendFeedbackPill(text = fb, feedbackKind = message.feedbackKind)
                                    }
                                }
                            } else if (isAiFriendChat) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.End,
                                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                                ) {
                                    if (message.attachments.isNotEmpty()) {
                                        ZunoMessageAttachments(message.attachments, onOpenAttachment)
                                    }
                                    if (message.text.isNotBlank()) ZunoUserBubble(message = message.text)
                                    else Text(stringResource(R.string.chat_sender_you), style = ZunoType.Micro, color = ZunoColors.TextTertiary)
                                    message.feedback?.takeIf { it.isNotBlank() }?.let { fb ->
                                        AiFriendFeedbackPill(text = fb, feedbackKind = message.feedbackKind)
                                    }
                                }
                            } else {
                                UserTurn(message.text, message.feedback) {
                                    if (message.attachments.isNotEmpty()) ZunoMessageAttachments(message.attachments, onOpenAttachment)
                                }
                            }
                        } else {
                            // The note describes files on the learner turn just above; tapping it opens the first one.
                            val source = messages.getOrNull(index - 1)?.attachments?.firstOrNull()
                            if (isAiFriendChat) {
                                val isTranslationRevealed = message.id in revealedTranslations
                                val card = message.learningCard
                                val isPronCard = card is AiFriendLearningCard.Pronunciation
                                val showExplainChip = card == null && messages.getOrNull(index - 1)?.kind != "call_summary"
                                val activeLookupForMsg = activeWordLookup?.takeIf { it.messageId == message.id }

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
                                ) {
                                    ZunoAssistantBubble(
                                        message = message.text,
                                        translation = message.translation.takeIf { isTranslationRevealed },
                                        glossary = emptyList(),
                                        senderLabel = tutor.displayName,
                                        onListen = if (isPronCard) null else ({ onListen(message.text) }),
                                        onTranslate = if (isPronCard) null else {
                                            {
                                                if (isTranslationRevealed) {
                                                    revealedTranslations = revealedTranslations - message.id
                                                } else {
                                                    revealedTranslations = revealedTranslations + message.id
                                                    if (message.translation.isNullOrBlank()) {
                                                        onRequestTranslation?.invoke(message)
                                                    }
                                                }
                                            }
                                        },
                                        translateSelected = isTranslationRevealed,
                                        onExplain = if (showExplainChip) ({ onExplain(message) }) else null,
                                        explainLabel = stringResource(R.string.aifriend_action_explain),
                                        contextNote = message.contextNote,
                                        contextNoteAboveSender = true,
                                        onContextClick = source?.let { { onOpenAttachment(it) } },
                                        highlightedWordRange = activeLookupForMsg?.range,
                                        onWordTapWithRange = { word, range ->
                                            onWordTapLookup?.invoke(message.id, word, range, message.text)
                                        },
                                        belowBubbleContent = {
                                            when (card) {
                                                is AiFriendLearningCard.Rescue -> {
                                                    val saved = normalizeVocabPhraseKey(card.phrase) in savedNormalizedPhrases
                                                    AiFriendRescueCard(
                                                        card = card,
                                                        fallbackLanguageName = targetLanguageName,
                                                        isSaved = saved,
                                                        onListen = { onListen(card.phrase) },
                                                        onListenSlow = { (onListenSlow ?: onListen)(card.phrase) },
                                                        onSave = { onSaveVocabPhrase?.invoke(card.phrase, card.translation) },
                                                    )
                                                }
                                                is AiFriendLearningCard.Clarification -> {
                                                    val saved = normalizeVocabPhraseKey(card.term) in savedNormalizedPhrases
                                                    AiFriendClarificationCard(
                                                        card = card,
                                                        isSaved = saved,
                                                        onListenExample = { onListen(card.example.ifBlank { card.term }) },
                                                        onSave = { onSaveVocabPhrase?.invoke(card.term, card.meaning) },
                                                    )
                                                }
                                                is AiFriendLearningCard.Pronunciation -> {
                                                    AiFriendPronunciationCard(
                                                        card = card,
                                                        onListen = { onListen(card.targetWord) },
                                                        onListenSlow = { (onListenSlow ?: onListen)(card.targetWord) },
                                                        onTrySayingIt = {
                                                            onStartPronunciationVoiceNote?.invoke(card.targetWord, card.cue)
                                                        },
                                                    )
                                                }
                                                null -> {
                                                    if (message.glossary.isNotEmpty()) {
                                                        AiFriendGlossaryCard(
                                                            entries = message.glossary,
                                                            savedNormalizedPhrases = savedNormalizedPhrases,
                                                            onListenPhrase = onListen,
                                                            onSaveEntry = { phrase, meaning ->
                                                                onSaveVocabPhrase?.invoke(phrase, meaning)
                                                            },
                                                        )
                                                    }
                                                }
                                            }
                                        },
                                    )

                                    if (activeLookupForMsg != null) {
                                        val lookupWord = activeLookupForMsg.result?.word?.ifBlank { null } ?: activeLookupForMsg.word
                                        val isSaved = activeLookupForMsg.result?.alreadySaved == true ||
                                            normalizeVocabPhraseKey(lookupWord) in savedNormalizedPhrases
                                        AiFriendWordLookupCard(
                                            word = activeLookupForMsg.word,
                                            result = activeLookupForMsg.result,
                                            loading = activeLookupForMsg.loading,
                                            isSaved = isSaved,
                                            onListen = onListen,
                                            onListenSlow = onListenSlow ?: onListen,
                                            onSave = {
                                                val res = activeLookupForMsg.result
                                                val phrase = res?.word?.ifBlank { null } ?: activeLookupForMsg.word
                                                val meaning = res?.translation.orEmpty()
                                                onSaveVocabPhrase?.invoke(phrase, meaning)
                                            },
                                            onDismiss = { onDismissWordLookup?.invoke() },
                                        )
                                    }
                                }
                            } else {
                                ZunoAssistantBubble(
                                    message = message.text,
                                    translation = message.translation.takeIf { showTranslations },
                                    glossary = message.glossary,
                                    senderLabel = tutor.displayName,
                                    onListen = { onListen(message.text) },
                                    onListenSlow = onListenSlow?.let { slow -> { slow(message.text) } },
                                    onExplain = { onExplain(message) },
                                    onListenGlossary = onListen,
                                    onSaveGlossary = onSaveGlossary,
                                    contextNote = message.contextNote,
                                    onContextClick = source?.let { { onOpenAttachment(it) } },
                                )
                            }
                        }
                    }
                    if (pendingVoiceNote != null) {
                        item(key = "pending-voice-note") {
                            AiFriendVoiceNoteBubble(
                                voiceNote = pendingVoiceNote,
                                isPlaying = false,
                                playbackProgress = 0f,
                                isEvaluating = true,
                                onTogglePlay = {},
                            )
                        }
                    }
                    if (pendingText != null) {
                        item(key = "pending-user") {
                            UserTurn(pendingText, null) {
                                if (pendingAttachments.isNotEmpty()) ZunoPendingAttachments(pendingAttachments)
                            }
                        }
                        item(key = "pending-reply") { ZunoTypingBubble(senderLabel = tutor.displayName) }
                    }
                    if (error != null && pendingText == null) {
                        item(key = "error") {
                            Text(
                                error,
                                style = ZunoType.CaptionRegular,
                                color = ZunoColors.TextSecondary,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            if (isAiFriendChat && isRecordingVoiceNote) {
                AiFriendVoiceRecorderBar(
                    targetWord = recordingTargetWord,
                    elapsedSec = recordingElapsedSec,
                    liveBars = recordingLiveBars,
                    onCancel = { onCancelVoiceNoteRecording?.invoke() },
                    onSend = { onSendVoiceNoteRecording?.invoke() },
                    modifier = Modifier.padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s6),
                )
            } else if (isAiFriendChat && ideasCardOpen && pendingText == null) {
                val prompts = aiFriendIdeas
                if (prompts != null && (prompts.answers.isNotEmpty() || prompts.followUps.isNotEmpty() || prompts.questions.isNotEmpty())) {
                    ZunoTabbedCoachCard(
                        prompts = prompts,
                        onSpeakPhrase = onListen,
                        defaultTab = 0,
                        onSelectPhrase = { phrase ->
                            composerDraft = phrase
                            onDraftChanged(phrase)
                            onSaveDraft(phrase)
                            ideasCardOpen = false
                            runCatching { composerFocusRequester.requestFocus() }
                        },
                        modifier = Modifier.padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s6),
                    )
                } else if (aiFriendIdeasLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s6)
                            .zunoGlassSubtle(
                                RoundedCornerShape(ZunoRadius.xxxl),
                                fillColor = ZunoColors.SurfaceDefault,
                                borderBrush = SolidColor(ZunoColors.BorderDefault),
                            )
                            .padding(horizontal = ZunoSpace.s16, vertical = ZunoSpace.s14),
                    ) {
                        Text(
                            text = stringResource(R.string.aifriend_ideas_loading),
                            style = ZunoType.FootnoteRegular,
                            color = ZunoColors.TextSecondary,
                        )
                    }
                }
            } else if (!isAiFriendChat && latestSuggestedReplies.isNotEmpty() && pendingText == null) {
                ReplyIdeasStrip(
                    suggestions = latestSuggestedReplies,
                    languageLevelLabel = languageLevelLabel,
                    expanded = showReplyIdeas,
                    onToggleExpanded = { showReplyIdeas = !showReplyIdeas },
                    onSelectReply = { reply -> onSend(reply.phrase) },
                    onListenReply = { reply -> onListen(reply.phrase) },
                    modifier = Modifier.padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s4),
                )
            }

            ComposerFooter(
                draft = composerDraft,
                onDraftValueChange = {
                    composerDraft = it
                    onDraftChanged(it)
                    onSaveDraft(it)
                },
                focusRequester = composerFocusRequester,
                enabled = messages != null && pendingText == null && !isRecordingVoiceNote,
                placeholder = placeholder,
                typingHint = typingHint,
                drafts = drafts,
                isAiFriendChat = isAiFriendChat,
                ideasOpen = ideasCardOpen,
                onToggleIdeas = {
                    val next = !ideasCardOpen
                    ideasCardOpen = next
                    if (next) onRequestAiFriendIdeas?.invoke()
                },
                onAttach = onAttach,
                onRemoveAttachment = onRemoveAttachment,
                onRetryAttachment = onRetryAttachment,
                onSend = { text ->
                    ideasCardOpen = false
                    onSend(text)
                    composerDraft = ""
                    onSaveDraft("")
                },
                onVoice = onStartVoice,
            )
        }
    }

    activeCallNotes?.let { summaryMessage ->
        CallNotesSheet(
            message = summaryMessage,
            tutor = tutor,
            languageLevelLabel = languageLevelLabel,
            onDismiss = { activeCallNotes = null },
            onListenPhrase = onListen,
            onSavePhrase = { phrase, translation ->
                onSaveVocabPhrase?.invoke(phrase, translation)
            },
        )
    }
}

@Composable
private fun AiTutorTopBar(
    tutor: TutorAvatarProfile,
    subtitle: String,
    onBack: () -> Unit,
    onStartCall: () -> Unit,
    menu: List<ZunoMenuAction>,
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
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ZunoAiTutorAvatar(size = 36.dp, tutor = tutor)
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = tutor.displayName,
                    style = ZunoType.BodyMediumStrong,
                    color = ZunoColors.TextPrimary,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = ZunoType.FootnoteRegular,
                    color = ZunoColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
                contentDescription = stringResource(R.string.chats_action_talk),
            )
            ZunoOverflowMenu(menu, size = ZunoIconButtonSize.Large)
        }
    }
}

@Composable
private fun ReturnedCallSummaryCard(
    message: Message,
    onNotesClick: () -> Unit,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    val durationText = message.callDurationSec?.let { sec ->
        "%02d:%02d".format(sec / 60, sec % 60)
    }
    val localizedTitle = if (durationText != null) {
        stringResource(
            if (message.callIsVideo) R.string.call_summary_video_title else R.string.call_summary_voice_title,
            durationText,
        )
    } else {
        message.text
    }
    val tipsCount = message.callCoachingTips.size.takeIf { it > 0 } ?: message.callTipsCount
    val subtitle = if (tipsCount > 0) {
        stringResource(R.string.call_returned_summary_sub, tipsCount)
    } else {
        stringResource(R.string.call_summary_saved_no_tips)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .zunoGlassSubtle(shape)
            .clickable(role = Role.Button, onClick = onNotesClick)
            .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .zunoGlassSubtle(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            ZunoIcon(
                icon = if (message.callIsVideo) R.drawable.zuno_ic_t_video else R.drawable.zuno_ic_t_phone,
                size = 16.dp,
                tint = ZunoColors.IconPrimary,
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2)) {
            Text(
                text = localizedTitle,
                style = ZunoType.LabelMedium,
                color = ZunoColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextSecondary,
                maxLines = 1,
            )
        }
        ZunoChip(
            label = stringResource(R.string.call_returned_notes),
            onClick = onNotesClick,
        )
    }
}

/** `Chats · 12b` (`11078:13288`): Collapsible level-calibrated target-language reply ideas above the composer. */
@Composable
private fun ReplyIdeasStrip(
    suggestions: List<SuggestedReply>,
    languageLevelLabel: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectReply: (SuggestedReply) -> Unit,
    onListenReply: (SuggestedReply) -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = RoundedCornerShape(ZunoRadius.xl)
    if (!expanded) {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
        ) {
            ZunoChip(
                label = stringResource(R.string.chat_reply_ideas_show),
                onClick = onToggleExpanded,
                leadingIcon = R.drawable.zuno_ic_sparkles,
            )
        }
        return
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(
                cardShape,
                fillColor = ZunoColors.SurfaceDefault,
                borderBrush = SolidColor(ZunoColors.BorderSubtle),
            )
            .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s10),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.chat_reply_ideas_title, languageLevelLabel),
                style = ZunoType.FootnoteStrong,
                color = ZunoColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.chat_reply_ideas_hide),
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextTertiary,
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onToggleExpanded)
                    .padding(horizontal = ZunoSpace.s6, vertical = 2.dp),
            )
        }
        suggestions.take(2).forEach { suggestion ->
            val rowShape = RoundedCornerShape(ZunoRadius.lg)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zunoGlassSubtle(
                        rowShape,
                        fillColor = ZunoColors.SurfaceSubtle,
                        borderBrush = SolidColor(ZunoColors.BorderSubtle),
                    )
                    .clickable(role = Role.Button) { onSelectReply(suggestion) }
                    .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s8),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "“${suggestion.phrase}”",
                        style = ZunoType.FootnoteStrong,
                        color = ZunoColors.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (suggestion.translation.isNotBlank()) {
                        Text(
                            text = suggestion.translation,
                            style = ZunoType.FootnoteRegular,
                            color = ZunoColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable(role = Role.Button) { onListenReply(suggestion) },
                    contentAlignment = Alignment.Center,
                ) {
                    ZunoIcon(
                        icon = R.drawable.zuno_ic_t_volume,
                        size = 14.dp,
                        tint = ZunoColors.IconSecondary,
                        contentDescription = stringResource(R.string.chat_action_listen),
                    )
                }
            }
        }
    }
}

/** `Chats · 12c` (`11078:13380`): Post-call coaching tips & saveable key phrases sheet. */
@Composable
private fun CallNotesSheet(
    message: Message,
    tutor: TutorAvatarProfile,
    languageLevelLabel: String,
    onDismiss: () -> Unit,
    onListenPhrase: (String) -> Unit,
    onSavePhrase: (String, String) -> Unit,
) {
    val durationText = message.callDurationSec?.let { sec -> "%02d:%02d".format(sec / 60, sec % 60) } ?: "00:00"
    val callKindTitle = stringResource(
        if (message.callIsVideo) R.string.call_video_title else R.string.call_waiting_title,
        durationText,
    )
    ZunoSheet(
        onDismiss = onDismiss,
        title = "",
        spacing = ZunoSpace.s14,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ZunoSpace.s12),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s4)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.call_notes_title),
                        style = ZunoType.Headline,
                        color = ZunoColors.TextPrimary,
                    )
                    ZunoIconButton(
                        icon = R.drawable.zuno_ic_t_x,
                        onClick = onDismiss,
                        style = ZunoIconButtonStyle.Ghost,
                        size = ZunoIconButtonSize.Small,
                        tint = ZunoColors.IconSecondary,
                        contentDescription = stringResource(R.string.common_clear),
                    )
                }
                Text(
                    text = "$callKindTitle · ${tutor.displayName} · $languageLevelLabel",
                    style = ZunoType.FootnoteRegular,
                    color = ZunoColors.TextSecondary,
                )
            }

            if (message.callCoachingTips.isEmpty() && message.callPhrases.isEmpty()) {
                Text(
                    text = stringResource(R.string.call_notes_empty),
                    style = ZunoType.BodySmall,
                    color = ZunoColors.TextSecondary,
                )
            } else {
                if (message.callCoachingTips.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8)) {
                        Text(
                            text = stringResource(R.string.call_notes_coaching_tips),
                            style = ZunoType.LabelSmall,
                            color = ZunoColors.TextSecondary,
                        )
                        message.callCoachingTips.forEach { tip ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zunoGlassSubtle(
                                        RoundedCornerShape(ZunoRadius.lg),
                                        fillColor = ZunoColors.SurfaceDefault,
                                        borderBrush = SolidColor(ZunoColors.BorderSubtle),
                                    )
                                    .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
                                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
                                verticalAlignment = Alignment.Top,
                            ) {
                                ZunoIcon(
                                    icon = R.drawable.zuno_ic_check_feedback,
                                    size = 14.dp,
                                    modifier = Modifier.padding(top = 2.dp),
                                )
                                Text(
                                    text = tip,
                                    style = ZunoType.BodySmall,
                                    color = ZunoColors.TextPrimary,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                if (message.callPhrases.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8)) {
                        Text(
                            text = stringResource(R.string.call_notes_phrases),
                            style = ZunoType.LabelSmall,
                            color = ZunoColors.TextSecondary,
                        )
                        message.callPhrases.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zunoGlassSubtle(
                                        RoundedCornerShape(ZunoRadius.lg),
                                        fillColor = ZunoColors.SurfaceDefault,
                                        borderBrush = SolidColor(ZunoColors.BorderSubtle),
                                    )
                                    .clickable(role = Role.Button) { onListenPhrase(item.phrase) }
                                    .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s10),
                                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = item.phrase,
                                        style = ZunoType.BodyMediumStrong,
                                        color = ZunoColors.TextPrimary,
                                    )
                                    if (item.translation.isNotBlank()) {
                                        Text(
                                            text = item.translation,
                                            style = ZunoType.FootnoteRegular,
                                            color = ZunoColors.TextSecondary,
                                        )
                                    }
                                }
                                ZunoChip(
                                    label = stringResource(R.string.chat_glossary_save),
                                    onClick = { onSavePhrase(item.phrase, item.translation) },
                                )
                            }
                        }
                    }
                }
            }

            ZunoButton(
                label = stringResource(R.string.common_done),
                onClick = onDismiss,
                variant = ZunoButtonVariant.Primary,
                size = ZunoButtonSize.Large,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun UserTurn(text: String, feedback: String?, attachments: @Composable () -> Unit = {}) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        attachments()
        // A message can be just a file; the "You" label then sits under the attachment.
        if (text.isNotBlank()) ZunoUserBubble(message = text)
        else Text(stringResource(R.string.chat_sender_you), style = ZunoType.Micro, color = ZunoColors.TextTertiary)
        feedback?.let { ZunoFeedbackPill(it) }
    }
}

@Composable
private fun ComposerFooter(
    draft: String,
    onDraftValueChange: (String) -> Unit,
    focusRequester: FocusRequester,
    enabled: Boolean,
    placeholder: String,
    typingHint: String?,
    drafts: List<DraftAttachment>,
    isAiFriendChat: Boolean,
    ideasOpen: Boolean,
    onToggleIdeas: () -> Unit,
    onAttach: () -> Unit,
    onRemoveAttachment: (DraftAttachment) -> Unit,
    onRetryAttachment: (DraftAttachment) -> Unit,
    onSend: (String) -> Unit,
    onVoice: () -> Unit,
) {
    val attachmentsReady = drafts.all { it.state == DraftUploadState.Ready }
    Column(
        modifier = Modifier.padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        AnimatedVisibility(visible = typingHint != null && draft.isNotBlank()) {
            ZunoTutorHint(text = typingHint.orEmpty(), fillWidth = isAiFriendChat)
        }
        ZunoComposer(
            value = draft,
            onValueChange = onDraftValueChange,
            onSend = {
                val text = draft.trim()
                if ((text.isNotEmpty() || drafts.isNotEmpty()) && enabled && attachmentsReady) {
                    onSend(text)
                }
            },
            onAttach = onAttach,
            onVoice = onVoice,
            placeholder = placeholder,
            focusRequester = focusRequester,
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
            leadingToolbarContent = if (isAiFriendChat) {
                {
                    ZunoChip(
                        label = stringResource(R.string.aifriend_action_ideas),
                        leadingIcon = R.drawable.zuno_ic_lightbulb,
                        selected = ideasOpen,
                        onClick = onToggleIdeas,
                    )
                }
            } else {
                null
            },
            keepVoiceButtonWithSend = isAiFriendChat,
            inverseSendButton = isAiFriendChat,
        )
    }
}
