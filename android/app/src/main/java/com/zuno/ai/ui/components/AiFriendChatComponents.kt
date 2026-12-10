package com.zuno.ai.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.avatar.model.TutorAvatarProfile
import com.zuno.ai.data.ChatLearningCard
import com.zuno.ai.data.StructuredExplanation
import com.zuno.ai.data.VoiceNoteUi
import com.zuno.ai.data.WordLookupResult
import com.zuno.ai.data.normalizeVocabPhraseKey
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoGlassHairline
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoGlassSubtle
import com.zuno.ai.ui.theme.zunoLayout

/**
 * Instant 0 ms empty state for a newly opened AI Friend Chat (lazy draft).
 * The learner initiates first — no unsolicited AI opening message or blocking LLM wait.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiFriendEmptyState(
    tutor: TutorAvatarProfile,
    targetLanguageName: String,
    onSelectTopic: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = zunoLayout.screenPaddingH),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
    ) {
        ZunoAiTutorAvatar(size = 56.dp, tutor = tutor)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        ) {
            Text(
                text = stringResource(R.string.aifriend_empty_title, tutor.displayName, targetLanguageName),
                style = ZunoType.Headline,
                color = ZunoColors.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(
                    R.string.aifriend_empty_sub,
                    stringResource(tutor.chatSubtitleRes),
                ),
                style = ZunoType.BodySmall,
                color = ZunoColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
        if (tutor.topicChipRes.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
            ) {
                tutor.topicChipRes.forEach { chipRes ->
                    val label = stringResource(chipRes)
                    val prompt = stringResource(R.string.aifriend_topic_starter_prompt, label)
                    ZunoChip(
                        label = label,
                        leadingIcon = R.drawable.zuno_ic_t_message_circle,
                        onClick = { onSelectTopic(prompt) },
                    )
                }
            }
        }
    }
}

/**
 * Cases `02`, `03`, `08` — Full-width subtle feedback pill beneath a learner turn in AI Friend Chat.
 * Displays `✓` for positive praise/tips and `!` circle for gentle corrections.
 */
@Composable
fun AiFriendFeedbackPill(
    text: String,
    feedbackKind: String,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.md)
    val icon = if (feedbackKind == "correction") {
        R.drawable.zuno_ic_alert_circle_secondary
    } else {
        R.drawable.zuno_ic_check_feedback
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(shape, fillColor = ZunoColors.SurfaceSubtle, borderBrush = SolidColor(ZunoColors.BorderSubtle))
            .padding(start = ZunoSpace.s10, end = ZunoSpace.s12, top = ZunoSpace.s8, bottom = ZunoSpace.s8),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
        verticalAlignment = Alignment.Top,
    ) {
        ZunoIcon(icon = icon, size = 14.dp, modifier = Modifier.padding(top = 1.dp))
        Text(
            text = text,
            style = ZunoType.FootnoteStrong,
            color = ZunoColors.TextSecondary,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * Cases `03`, `10` (`11088:14400`) — Standalone tappable glossary card sitting between the assistant
 * bubble and action chips, with live `+ Save` / `✓ Saved` state.
 */
@Composable
fun AiFriendGlossaryCard(
    entries: List<String>,
    savedNormalizedPhrases: Set<String>,
    onListenPhrase: (String) -> Unit,
    onSaveEntry: (phrase: String, meaning: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (entries.isEmpty()) return
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
    ) {
        entries.forEach { entry ->
            val parts = entry.split("—", " - ", limit = 2)
            val phrase = parts.firstOrNull()?.trim().orEmpty()
            val meaning = parts.getOrNull(1)?.trim().orEmpty()
            val isSaved = phrase.isNotBlank() && normalizeVocabPhraseKey(phrase) in savedNormalizedPhrases
            val shape = RoundedCornerShape(ZunoRadius.md)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .zunoGlassSubtle(
                        shape,
                        fillColor = ZunoColors.SurfaceSubtle,
                        borderBrush = SolidColor(ZunoColors.BorderSubtle),
                    )
                    .clickable(enabled = phrase.isNotBlank(), role = Role.Button) {
                        onListenPhrase(phrase)
                    }
                    .padding(start = ZunoSpace.s12, end = ZunoSpace.s10, top = ZunoSpace.s8, bottom = ZunoSpace.s8),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = entry,
                    style = ZunoType.FootnoteStrong,
                    color = ZunoColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                AiFriendSavePill(
                    saved = isSaved,
                    onClick = {
                        if (phrase.isNotBlank() && !isSaved) {
                            onSaveEntry(phrase, meaning)
                        }
                    },
                )
            }
        }
    }
}

/** Case `04` (`11088:14506`) — 90/10 native-language Phrase Rescue Card. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiFriendRescueCard(
    card: ChatLearningCard.Rescue,
    fallbackLanguageName: String,
    isSaved: Boolean,
    onListen: () -> Unit,
    onListenSlow: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    val langLabel = fallbackLanguageName.ifBlank { card.targetLanguageLabel }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(
                shape,
                fillColor = ZunoColors.SurfaceDefault,
                borderBrush = SolidColor(ZunoColors.BorderDefault),
            )
            .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        Text(
            text = stringResource(R.string.aifriend_rescue_eyebrow, langLabel),
            style = ZunoType.Micro,
            color = ZunoColors.TextTertiary,
        )
        Text(
            text = "“${card.phrase}”",
            style = ZunoType.BodyMediumStrong,
            color = ZunoColors.TextPrimary,
        )
        if (card.translation.isNotBlank()) {
            Text(
                text = card.translation,
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextSecondary,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        ) {
            ZunoChip(
                label = stringResource(R.string.chat_action_listen),
                leadingIcon = R.drawable.zuno_ic_volume,
                onClick = onListen,
            )
            ZunoChip(
                label = stringResource(R.string.voice_chip_speed_slow),
                leadingIcon = R.drawable.zuno_ic_rotate_ccw_secondary,
                onClick = onListenSlow,
            )
            ZunoChip(
                label = stringResource(if (isSaved) R.string.aifriend_saved else R.string.aifriend_save_short),
                leadingIcon = if (isSaved) R.drawable.zuno_ic_t_check else R.drawable.zuno_ic_plus,
                selected = isSaved,
                onClick = { if (!isSaved) onSave() },
            )
        }
    }
}

/** Case `05` (`11088:14639`) — Inline clarification meaning & usage card. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiFriendClarificationCard(
    card: ChatLearningCard.Clarification,
    isSaved: Boolean,
    onListenExample: () -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(
                shape,
                fillColor = ZunoColors.SurfaceDefault,
                borderBrush = SolidColor(ZunoColors.BorderDefault),
            )
            .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        Text(
            text = "${card.term} · ${card.meaning}",
            style = ZunoType.FootnoteStrong,
            color = ZunoColors.TextPrimary,
        )
        if (card.usageNote.isNotBlank()) {
            Text(
                text = card.usageNote,
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextSecondary,
            )
        }
        if (card.example.isNotBlank()) {
            Text(
                text = stringResource(R.string.aifriend_clarification_example, card.example),
                style = ZunoType.BodySmall,
                color = ZunoColors.TextPrimary,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        ) {
            if (card.example.isNotBlank()) {
                ZunoChip(
                    label = stringResource(R.string.aifriend_listen_example),
                    leadingIcon = R.drawable.zuno_ic_volume,
                    onClick = onListenExample,
                )
            }
            ZunoChip(
                label = stringResource(if (isSaved) R.string.aifriend_saved else R.string.aifriend_save_short),
                leadingIcon = if (isSaved) R.drawable.zuno_ic_t_check else R.drawable.zuno_ic_plus,
                selected = isSaved,
                onClick = { if (!isSaved) onSave() },
            )
        }
    }
}

/** Case `08` (`11088:15055`) — Pronunciation breakdown card with syllable chips & `Try saying it`. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiFriendPronunciationCard(
    card: ChatLearningCard.Pronunciation,
    onListen: () -> Unit,
    onListenSlow: () -> Unit,
    onTrySayingIt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(
                shape,
                fillColor = ZunoColors.SurfaceDefault,
                borderBrush = SolidColor(ZunoColors.BorderDefault),
            )
            .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
    ) {
        if (card.syllables.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            ) {
                card.syllables.forEach { syllable ->
                    Box(
                        modifier = Modifier
                            .height(32.dp)
                            .clip(CircleShape)
                            .background(if (syllable.stressed) ZunoColors.SurfaceStrong else ZunoColors.SurfaceSubtle)
                            .border(
                                1.dp,
                                if (syllable.stressed) ZunoColors.BorderStrong else ZunoColors.BorderDefault,
                                CircleShape,
                            )
                            .padding(horizontal = ZunoSpace.s12),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = syllable.text,
                            style = if (syllable.stressed) ZunoType.LabelSmall else ZunoType.FootnoteStrong,
                            color = ZunoColors.TextPrimary,
                        )
                    }
                }
            }
        }
        if (card.cue.isNotBlank()) {
            Text(
                text = card.cue,
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextSecondary,
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        ) {
            ZunoChip(
                label = stringResource(R.string.chat_action_listen),
                leadingIcon = R.drawable.zuno_ic_volume,
                onClick = onListen,
            )
            ZunoChip(
                label = stringResource(R.string.voice_chip_speed_slow),
                leadingIcon = R.drawable.zuno_ic_rotate_ccw_secondary,
                onClick = onListenSlow,
            )
            ZunoChip(
                label = stringResource(R.string.aifriend_pron_try_saying),
                leadingIcon = R.drawable.zuno_ic_t_mic,
                onClick = onTrySayingIt,
            )
        }
    }
}

/** Case `08` (`11088:15127`) — Right-aligned learner voice note bubble with play pill + 20-bar waveform. */
@Composable
fun AiFriendVoiceNoteBubble(
    voiceNote: VoiceNoteUi,
    isPlaying: Boolean,
    playbackProgress: Float,
    isEvaluating: Boolean = false,
    onTogglePlay: () -> Unit,
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.End,
    senderLabel: String? = null,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    val bars = remember(voiceNote.waveform) {
        if (voiceNote.waveform.isNotEmpty()) voiceNote.waveform.take(20)
        else DEFAULT_VOICE_NOTE_BARS
    }
    val durationLabel = "%d:%02d".format(voiceNote.durationSec / 60, voiceNote.durationSec % 60)
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = horizontalAlignment,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
    ) {
        if (!senderLabel.isNullOrBlank()) {
            Text(
                text = senderLabel,
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextTertiary,
            )
        }
        Row(
            modifier = Modifier
                .zunoGlassSubtle(
                    shape,
                    fillColor = ZunoColors.SurfaceDefault,
                    borderBrush = SolidColor(ZunoColors.BorderDefault),
                )
                .clickable(enabled = !isEvaluating && !voiceNote.audioUrl.isNullOrBlank(), role = Role.Button, onClick = onTogglePlay)
                .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s10),
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .clip(CircleShape)
                    .background(if (isPlaying) ZunoColors.SurfaceStrong else ZunoColors.SurfaceSubtle)
                    .border(1.dp, ZunoColors.BorderDefault, CircleShape)
                    .padding(horizontal = ZunoSpace.s12),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ZunoIcon(
                    icon = R.drawable.zuno_ic_volume,
                    size = 14.dp,
                    tint = ZunoColors.IconPrimary,
                )
                Text(
                    text = durationLabel,
                    style = ZunoType.FootnoteStrong,
                    color = ZunoColors.TextPrimary,
                )
            }
            Row(
                modifier = Modifier.height(24.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                bars.forEachIndexed { idx, amp ->
                    val frac = idx.toFloat() / bars.size.coerceAtLeast(1).toFloat()
                    val highlighted = if (isPlaying) frac <= playbackProgress else idx < (bars.size * 3 / 4)
                    val barHeight = (4f + amp.coerceIn(0.08f, 1f) * 20f).dp
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(barHeight)
                            .alpha(if (highlighted) 1f else 0.4f)
                            .clip(CircleShape)
                            .background(ZunoColors.IconPrimary),
                    )
                }
            }
        }
        if (isEvaluating) {
            Text(
                text = stringResource(R.string.aifriend_voice_note_evaluating),
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextTertiary,
            )
        }
    }
}

/** Case `08` — Inline recording bar displayed above the composer while capturing a pronunciation voice note. */
@Composable
fun AiFriendVoiceRecorderBar(
    targetWord: String?,
    elapsedSec: Int,
    liveBars: List<Float>,
    onCancel: () -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    val bars = if (liveBars.isEmpty()) List(16) { 0.16f } else {
        val padded = if (liveBars.size < 16) List(16 - liveBars.size) { 0.14f } + liveBars else liveBars.takeLast(16)
        padded
    }
    val timeText = "%d:%02d".format(elapsedSec / 60, elapsedSec % 60)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ZunoColors.BgElevated, shape)
            .border(1.dp, ZunoColors.BorderStrong, shape)
            .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(ZunoColors.SurfaceDanger),
                )
                Text(
                    text = if (!targetWord.isNullOrBlank()) {
                        stringResource(R.string.aifriend_voice_note_say, targetWord)
                    } else {
                        stringResource(R.string.aifriend_voice_note_recording)
                    },
                    style = ZunoType.FootnoteStrong,
                    color = ZunoColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = timeText,
                style = ZunoType.FootnoteStrong,
                color = ZunoColors.TextSecondary,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ZunoIconButton(
                icon = R.drawable.zuno_ic_t_x,
                onClick = onCancel,
                style = ZunoIconButtonStyle.Subtle,
                size = ZunoIconButtonSize.Small,
                contentDescription = stringResource(R.string.common_cancel),
            )
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                bars.forEach { amp ->
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height((4f + amp.coerceIn(0.08f, 1f) * 20f).dp)
                            .clip(CircleShape)
                            .background(ZunoColors.IconPrimary),
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(ZunoColors.SurfaceInverse)
                    .clickable(role = Role.Button, onClick = onSend),
                contentAlignment = Alignment.Center,
            ) {
                ZunoIcon(
                    icon = R.drawable.zuno_ic_arrow_up_inverse,
                    size = 18.dp,
                    tint = ZunoColors.IconOnInverse,
                    contentDescription = "Send voice note",
                )
            }
        }
    }
}

/**
 * Case `07` (`11088:14952`) — Inline Tap-a-Word Lookup Popover card directly beneath the tapped AI Friend message.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiFriendWordLookupCard(
    word: String,
    result: WordLookupResult?,
    loading: Boolean,
    isSaved: Boolean,
    onListen: (String) -> Unit,
    onListenSlow: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showMoreExamples by remember(word, result?.word) { mutableStateOf(false) }
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ZunoColors.BgElevated, shape)
            .border(1.dp, ZunoColors.BorderStrong, shape)
            .padding(horizontal = ZunoSpace.s16, vertical = ZunoSpace.s14),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val header = buildString {
                append(result?.word?.ifBlank { null } ?: word)
                result?.partOfSpeech?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
            }
            Text(
                text = header,
                style = ZunoType.Headline,
                color = ZunoColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!loading && result != null) {
                ZunoChip(
                    label = stringResource(if (isSaved) R.string.aifriend_saved else R.string.aifriend_save_short),
                    leadingIcon = if (isSaved) R.drawable.zuno_ic_t_check else R.drawable.zuno_ic_plus,
                    selected = isSaved,
                    onClick = { if (!isSaved) onSave() },
                )
            }
            ZunoIconButton(
                icon = R.drawable.zuno_ic_t_x,
                onClick = onDismiss,
                style = ZunoIconButtonStyle.Ghost,
                size = ZunoIconButtonSize.Small,
                tint = ZunoColors.IconSecondary,
                contentDescription = stringResource(R.string.common_clear),
            )
        }

        if (loading) {
            Text(
                text = stringResource(R.string.aifriend_lookup_loading, word),
                style = ZunoType.BodySmall,
                color = ZunoColors.TextSecondary,
            )
        } else if (result != null) {
            val meaningLine = buildString {
                append(result.translation.ifBlank { "—" })
                if (result.grammarNote.isNotBlank()) {
                    append(" (${result.grammarNote})")
                }
            }
            Text(
                text = meaningLine,
                style = ZunoType.BodySmall,
                color = ZunoColors.TextSecondary,
            )
            val subNote = result.inflectionNote.ifBlank {
                if (result.exampleSentence.isNotBlank()) "“${result.exampleSentence}”" else ""
            }
            if (subNote.isNotBlank()) {
                Text(
                    text = subNote,
                    style = ZunoType.FootnoteRegular,
                    color = ZunoColors.TextTertiary,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            ) {
                ZunoChip(
                    label = stringResource(R.string.chat_action_listen),
                    leadingIcon = R.drawable.zuno_ic_volume,
                    onClick = { onListen(result.word.ifBlank { word }) },
                )
                ZunoChip(
                    label = stringResource(R.string.voice_chip_speed_slow),
                    leadingIcon = R.drawable.zuno_ic_rotate_ccw_secondary,
                    onClick = { onListenSlow(result.word.ifBlank { word }) },
                )
                val examples = buildList {
                    if (result.exampleSentence.isNotBlank() && result.inflectionNote.isNotBlank()) {
                        add(result.exampleSentence to result.exampleTranslation)
                    }
                    result.moreExamples.forEach { add(it.sentence to it.translation) }
                }.distinctBy { it.first }.take(3)
                if (examples.isNotEmpty()) {
                    ZunoChip(
                        label = stringResource(R.string.aifriend_lookup_more_examples),
                        leadingIcon = R.drawable.zuno_ic_sparkles,
                        selected = showMoreExamples,
                        onClick = { showMoreExamples = !showMoreExamples },
                    )
                }
            }
            val examples = buildList {
                if (result.exampleSentence.isNotBlank() && result.inflectionNote.isNotBlank()) {
                    add(result.exampleSentence to result.exampleTranslation)
                }
                result.moreExamples.forEach { add(it.sentence to it.translation) }
            }.distinctBy { it.first }.take(3)
            AnimatedVisibility(visible = showMoreExamples && examples.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = ZunoSpace.s4),
                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                ) {
                    ZunoGlassHairline()
                    examples.forEach { (sentence, translation) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(ZunoRadius.md))
                                .background(ZunoColors.SurfaceSubtle)
                                .clickable(role = Role.Button) { onListen(sentence) }
                                .padding(horizontal = ZunoSpace.s10, vertical = ZunoSpace.s8),
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ZunoIcon(
                                icon = R.drawable.zuno_ic_t_volume,
                                size = 14.dp,
                                tint = ZunoColors.IconSecondary,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = sentence,
                                    style = ZunoType.FootnoteStrong,
                                    color = ZunoColors.TextPrimary,
                                )
                                if (translation.isNotBlank()) {
                                    Text(
                                        text = translation,
                                        style = ZunoType.FootnoteRegular,
                                        color = ZunoColors.TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Case `06` (`11155:16230`) — "How it works" Explain Bottom Sheet with audio controls,
 * highlighted sentence chunks, saveable Key phrases, and "How it's built" slot patterns.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiFriendExplainSheet(
    sourceText: String,
    sourceTranslation: String?,
    structured: StructuredExplanation?,
    fallbackText: String?,
    loaded: Boolean,
    savedNormalizedPhrases: Set<String>,
    onListen: (String) -> Unit,
    onListenSlow: (String) -> Unit,
    onSavePhrase: (phrase: String, meaning: String) -> Unit,
    onDismiss: () -> Unit,
    tutorName: String = "Zuno",
    contextSubtitle: String = "",
) {
    var loadingStep by remember(loaded, sourceText) { mutableIntStateOf(0) }
    LaunchedEffect(loaded, sourceText) {
        if (!loaded) {
            loadingStep = 0
            delay(550L)
            loadingStep = 1
            delay(950L)
            loadingStep = 2
        }
    }
    ZunoSheet(
        onDismiss = onDismiss,
        title = "",
        spacing = ZunoSpace.s12,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ZunoSpace.s16),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
        ) {
            val hasContent = loaded && (structured != null || (!fallbackText.isNullOrBlank() && !fallbackText.startsWith("Something went wrong")))
            // Header: "How it works" + X (never truncates in localized languages like Spanish "Cómo funciona")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.aifriend_explain_how_it_works),
                    style = ZunoType.TitleMedium,
                    color = ZunoColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                ZunoIconButton(
                    icon = R.drawable.zuno_ic_t_x,
                    onClick = onDismiss,
                    style = ZunoIconButtonStyle.Subtle,
                    size = ZunoIconButtonSize.Small,
                    tint = ZunoColors.IconPrimary,
                    contentDescription = stringResource(R.string.common_clear),
                )
            }
            if (hasContent) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ZunoChip(
                        label = stringResource(R.string.chat_action_listen),
                        leadingIcon = R.drawable.zuno_ic_volume,
                        onClick = { onListen(sourceText) },
                    )
                    ZunoChip(
                        label = stringResource(R.string.voice_chip_speed_slow),
                        leadingIcon = R.drawable.zuno_ic_rotate_ccw_secondary,
                        onClick = { onListenSlow(sourceText) },
                    )
                }
            }

            if (!loaded) {
                // `AF-03 · 2. Explain Sheet Loading` (`11203:3413`, `11260:4526`) — 3-step analysis stepper
                Text(
                    text = "Analyzing $tutorName’s message…",
                    style = ZunoType.FootnoteRegular,
                    color = ZunoColors.TextSecondary,
                )
                val steps = listOf(
                    "Reading sentence context" to contextSubtitle.ifBlank { "Checking phrasing & tone" },
                    "Identifying key phrases" to "Picking reusable chunks to save",
                    "Mapping grammar patterns" to "Breaking down how it’s built",
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zunoGlassSubtle(
                            RoundedCornerShape(ZunoRadius.xxl),
                            fillColor = ZunoColors.SurfaceDefault,
                            borderBrush = SolidColor(ZunoColors.BorderSubtle),
                        )
                        .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
                ) {
                    steps.forEachIndexed { idx, (title, sub) ->
                        if (idx > 0) ZunoGlassHairline()
                        val isDone = idx < loadingStep
                        val isActive = idx == loadingStep
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            when {
                                isDone -> Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(ZunoColors.SurfaceStrong)
                                        .border(1.dp, ZunoColors.BorderDefault, CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    ZunoIcon(
                                        icon = R.drawable.zuno_ic_t_check,
                                        size = 12.dp,
                                        tint = ZunoColors.IconPrimary,
                                    )
                                }
                                isActive -> ZunoSpinner(size = 22.dp, color = ZunoColors.TextPrimary)
                                else -> Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .border(1.dp, ZunoColors.BorderDefault, CircleShape),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = title,
                                    style = ZunoType.FootnoteStrong,
                                    color = if (isDone || isActive) ZunoColors.TextPrimary else ZunoColors.TextTertiary,
                                )
                                if (isDone || isActive) {
                                    Text(
                                        text = sub,
                                        style = ZunoType.Micro,
                                        color = ZunoColors.TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (structured != null) {
                // Annotated sentence card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .zunoGlassSubtle(
                            RoundedCornerShape(ZunoRadius.xxl),
                            fillColor = ZunoColors.SurfaceStrong,
                            borderBrush = SolidColor(ZunoColors.BorderDefault),
                        )
                        .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        structured.sentenceSegments.forEachIndexed { idx, seg ->
                            val raw = seg.text.trim()
                            if (raw.isEmpty()) return@forEachIndexed
                            val display = buildString {
                                if (idx == 0 && !raw.startsWith("“")) append("“")
                                append(raw)
                                if (idx == structured.sentenceSegments.lastIndex && !raw.endsWith("”")) append("”")
                            }
                            if (seg.highlight) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(ZunoRadius.xs))
                                        .background(ZunoColors.SurfaceStronger)
                                        .border(1.dp, ZunoColors.BorderDefault, RoundedCornerShape(ZunoRadius.xs))
                                        .clickable(role = Role.Button) { onListen(raw) }
                                        .padding(horizontal = ZunoSpace.s8, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = raw,
                                        style = ZunoType.BodyMediumStrong,
                                        color = ZunoColors.TextPrimary,
                                    )
                                }
                            } else {
                                Text(
                                    text = display,
                                    style = ZunoType.BodyMediumStrong,
                                    color = if (raw.length <= 2 && raw.all { it.isLetter() }) ZunoColors.TextTertiary else ZunoColors.TextPrimary,
                                    modifier = Modifier.padding(vertical = 2.dp),
                                )
                            }
                        }
                    }
                    val translated = structured.translation.ifBlank { sourceTranslation.orEmpty() }
                    if (translated.isNotBlank()) {
                        Text(
                            text = translated,
                            style = ZunoType.FootnoteRegular,
                            color = ZunoColors.TextSecondary,
                        )
                    }
                }

                // Key phrases card
                if (structured.keyPhrases.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zunoGlassSubtle(
                                RoundedCornerShape(ZunoRadius.xxl),
                                fillColor = ZunoColors.SurfaceDefault,
                                borderBrush = SolidColor(ZunoColors.BorderSubtle),
                            )
                            .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
                        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                    ) {
                        Text(
                            text = stringResource(R.string.aifriend_explain_key_phrases),
                            style = ZunoType.FootnoteStrong,
                            color = ZunoColors.TextSecondary,
                        )
                        structured.keyPhrases.forEachIndexed { idx, kp ->
                            if (idx > 0) ZunoGlassHairline()
                            val isSaved = kp.alreadySaved || normalizeVocabPhraseKey(kp.phrase) in savedNormalizedPhrases
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Button) { onListen(kp.phrase) }
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ZunoIcon(
                                    icon = R.drawable.zuno_ic_t_volume,
                                    size = 14.dp,
                                    tint = ZunoColors.IconSecondary,
                                )
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = kp.phrase,
                                        style = ZunoType.FootnoteStrong,
                                        color = ZunoColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (kp.meaning.isNotBlank()) {
                                        Text(
                                            text = "· ${kp.meaning}",
                                            style = ZunoType.Micro,
                                            color = ZunoColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                    }
                                }
                                AiFriendSavePill(
                                    saved = isSaved,
                                    compact = true,
                                    onClick = { if (!isSaved) onSavePhrase(kp.phrase, kp.meaning) },
                                )
                            }
                        }
                    }
                }

                // How it's built
                if (structured.patterns.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                    ) {
                        Text(
                            text = stringResource(R.string.aifriend_explain_how_built),
                            style = ZunoType.FootnoteStrong,
                            color = ZunoColors.TextSecondary,
                            modifier = Modifier.padding(start = 2.dp),
                        )
                        structured.patterns.forEach { pattern ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .zunoGlassSubtle(
                                        RoundedCornerShape(ZunoRadius.xxl),
                                        fillColor = ZunoColors.SurfaceDefault,
                                        borderBrush = SolidColor(ZunoColors.BorderSubtle),
                                    )
                                    .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
                                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    pattern.parts.forEach { part ->
                                        if (part.isSlot) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(ZunoRadius.xs))
                                                    .background(ZunoColors.SurfaceStrong)
                                                    .border(1.dp, ZunoColors.BorderDefault, RoundedCornerShape(ZunoRadius.xs))
                                                    .padding(horizontal = ZunoSpace.s8, vertical = 2.dp),
                                            ) {
                                                Text(
                                                    text = part.text,
                                                    style = ZunoType.FootnoteStrong,
                                                    color = ZunoColors.TextPrimary,
                                                )
                                            }
                                        } else {
                                            Text(
                                                text = part.text,
                                                style = ZunoType.LabelSmall,
                                                color = if (part.muted) ZunoColors.TextTertiary else ZunoColors.TextPrimary,
                                                modifier = Modifier.padding(vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                                if (pattern.explanation.isNotBlank()) {
                                    Text(
                                        text = pattern.explanation,
                                        style = ZunoType.FootnoteRegular,
                                        color = ZunoColors.TextSecondary,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = fallbackText.orEmpty().ifBlank { stringResource(R.string.explain_failed) },
                    style = ZunoType.BodySmall,
                    color = ZunoColors.TextSecondary,
                )
            }

            Spacer(Modifier.height(ZunoSpace.s8))
        }
    }
}

@Composable
private fun AiFriendSavePill(
    saved: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
) {
    val bg = if (saved) ZunoColors.SurfaceStronger else ZunoColors.SurfaceSubtle
    val border = if (saved) ZunoColors.BorderStrong else ZunoColors.BorderDefault
    val textColor = if (saved || !compact) ZunoColors.TextPrimary else ZunoColors.TextSecondary
    Row(
        modifier = Modifier
            .then(if (compact) Modifier else Modifier.height(32.dp))
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, border, CircleShape)
            .clickable(enabled = !saved, role = Role.Button, onClick = onClick)
            .padding(
                horizontal = if (compact) 9.dp else ZunoSpace.s12,
                vertical = if (compact) 4.dp else 0.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ZunoIcon(
            icon = if (saved) R.drawable.zuno_ic_t_check else R.drawable.zuno_ic_plus,
            size = if (compact) 12.dp else 13.dp,
            tint = textColor,
        )
        Text(
            text = stringResource(if (saved) R.string.aifriend_saved else R.string.aifriend_save_short),
            style = if (compact) ZunoType.Micro else ZunoType.FootnoteStrong,
            color = textColor,
        )
    }
}

private val DEFAULT_VOICE_NOTE_BARS = listOf(
    0.20f, 0.35f, 0.55f, 0.78f, 0.92f,
    0.68f, 0.44f, 0.60f, 0.85f, 1.00f,
    0.76f, 0.52f, 0.36f, 0.60f, 0.84f,
    0.66f, 0.42f, 0.28f, 0.20f, 0.18f,
)
