package com.zuno.ai.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.data.CallNotePhrase
import com.zuno.ai.data.PracticeBridgeAction
import com.zuno.ai.data.TypingHintAnnotation
import com.zuno.ai.data.normalizeVocabPhraseKey
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoGlassHairline
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoGlassElevated
import com.zuno.ai.ui.theme.zunoGlassSubtle
import com.zuno.ai.ui.theme.zunoLayout

/**
 * Circular Zuno brand mark badge used in `Top Bar · Free Talk` (`36dp / 20dp`),
 * `Top Bar · Free Talk Call` (`24dp / 14dp`), and `Home · 4a` empty state (`56dp / 30dp`).
 */
@Composable
fun ZunoBrandBadge(
    size: Dp = 36.dp,
    markSize: Dp = 20.dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(ZunoColors.SurfaceStrong, CircleShape)
            .border(1.dp, ZunoColors.BorderSubtle, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        ZunoIcon(
            icon = R.drawable.zuno_logo_mark,
            size = markSize,
            tint = ZunoColors.IconPrimary,
        )
    }
}

data class FreeTalkStarterItem(
    val label: String,
    val draftSeed: String,
    val icon: Int,
    val opensAttachmentPicker: Boolean = false,
)

/**
 * `Home · 4a · Type Instead — Empty & Starters` (`13008:13208` / `11336:13672`).
 * Centered Zuno mark, bilingual invitation, and 5 utility starter chips.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreeTalkEmptyStarters(
    targetLanguageName: String,
    onSelectStarter: (FreeTalkStarterItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val lang = targetLanguageName.ifBlank { "Spanish" }
    val starters = listOf(
        FreeTalkStarterItem(
            label = stringResource(R.string.free_talk_starter_how_to_say),
            draftSeed = stringResource(R.string.free_talk_starter_how_to_say_seed),
            icon = R.drawable.zuno_ic_t_languages,
        ),
        FreeTalkStarterItem(
            label = stringResource(R.string.free_talk_starter_pronounce),
            draftSeed = stringResource(R.string.free_talk_starter_pronounce_seed),
            icon = R.drawable.zuno_ic_t_volume,
        ),
        FreeTalkStarterItem(
            label = stringResource(R.string.free_talk_starter_check),
            draftSeed = stringResource(R.string.free_talk_starter_check_seed, lang),
            icon = R.drawable.zuno_ic_t_sparkles,
        ),
        FreeTalkStarterItem(
            label = stringResource(R.string.free_talk_starter_photo),
            draftSeed = "",
            icon = R.drawable.zuno_ic_t_camera,
            opensAttachmentPicker = true,
        ),
        FreeTalkStarterItem(
            label = stringResource(R.string.free_talk_starter_chat, lang),
            draftSeed = stringResource(R.string.free_talk_starter_chat_seed, lang),
            icon = R.drawable.zuno_ic_t_audio_lines,
        ),
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = zunoLayout.screenPaddingH, vertical = ZunoSpace.s24),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s16),
    ) {
        ZunoBrandBadge(size = 56.dp, markSize = 30.dp)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        ) {
            Text(
                text = stringResource(R.string.free_talk_empty_title, lang),
                style = ZunoType.TitleMedium,
                color = ZunoColors.TextPrimary,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(R.string.free_talk_empty_sub, lang),
                style = ZunoType.BodySmall,
                color = ZunoColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(zunoLayout.chipGap, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
        ) {
            starters.forEach { starter ->
                ZunoChip(
                    label = starter.label,
                    leadingIcon = starter.icon,
                    onClick = { onSelectStarter(starter) },
                )
            }
        }
    }
}

/**
 * `Home · 4b` & `Home · 7b` — Smart Hub escalation chips below Zuno replies or post-call recaps.
 */
@Composable
fun PracticeBridgeRow(
    actions: List<PracticeBridgeAction>,
    onSelectAction: (PracticeBridgeAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (actions.isEmpty()) return
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(zunoLayout.chipGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEach { action ->
            val icon = if (action.kind == "topic") R.drawable.zuno_ic_t_book_open else R.drawable.zuno_ic_t_sparkles
            ZunoChip(
                label = action.label,
                leadingIcon = icon,
                onClick = { onSelectAction(action) },
            )
        }
    }
}

/**
 * `Home · 7b` (`13008:13674`) — Inline Key Phrases Card shown beneath a returned Free Talk call summary.
 */
@Composable
fun PostCallKeyPhrasesCard(
    phrases: List<CallNotePhrase>,
    savedNormalizedPhrases: Set<String>,
    onListen: (String) -> Unit,
    onToggleSave: (phrase: String, translation: String) -> Unit,
    onSaveAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (phrases.isEmpty()) return
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    val allSaved = phrases.all { normalizeVocabPhraseKey(it.phrase) in savedNormalizedPhrases }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(
                shape = shape,
                fillColor = ZunoColors.SurfaceDefault,
                borderBrush = SolidColor(ZunoColors.BorderDefault),
            )
            .padding(horizontal = zunoLayout.cardPaddingH, vertical = ZunoSpace.s12),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.free_talk_key_phrases),
                style = ZunoType.LabelSmall,
                color = ZunoColors.TextSecondary,
            )
            Text(
                text = stringResource(if (allSaved) R.string.free_talk_all_saved else R.string.free_talk_save_all),
                style = ZunoType.FootnoteStrong,
                color = if (allSaved) ZunoColors.StatusSpeaking else ZunoColors.TextPrimary,
                modifier = Modifier
                    .clip(RoundedCornerShape(ZunoRadius.sm))
                    .clickable(enabled = !allSaved, role = Role.Button, onClick = onSaveAll)
                    .padding(horizontal = ZunoSpace.s6, vertical = 2.dp),
            )
        }
        phrases.forEachIndexed { idx, item ->
            if (idx > 0) ZunoGlassHairline()
            val saved = normalizeVocabPhraseKey(item.phrase) in savedNormalizedPhrases
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onListen(item.phrase) }
                    .padding(vertical = ZunoSpace.s4),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.phrase,
                        style = ZunoType.BodyMediumStrong,
                        color = ZunoColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.translation.isNotBlank()) {
                        Text(
                            text = "· ${item.translation}",
                            style = ZunoType.FootnoteRegular,
                            color = ZunoColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                ZunoChip(
                    label = if (saved) stringResource(R.string.aifriend_saved) else stringResource(R.string.chat_glossary_save),
                    leadingIcon = if (saved) R.drawable.zuno_ic_t_check_circle else R.drawable.zuno_ic_bookmark,
                    selected = saved,
                    onClick = { onToggleSave(item.phrase, item.translation) },
                )
            }
        }
    }
}

/**
 * `AF-07 · 2` (`11203:4122`) — Pre-loaded tabs + skeleton rows Ideas loading card (zero layout jump).
 */
@Composable
fun TabbedIdeasLoadingCard(
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxxl)
    val pulse = rememberInfiniteTransition(label = "ideas-skeleton")
    val alpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ideas-skeleton-alpha",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(
                shape = shape,
                fillColor = ZunoColors.SurfaceDefault,
                borderBrush = SolidColor(ZunoColors.BorderDefault),
            )
            .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        ) {
            listOf("Answers", "Follow-ups", "Questions").forEachIndexed { idx, label ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (idx == 0) ZunoColors.SurfaceStrong else ZunoColors.SurfaceSubtle)
                        .border(
                            1.dp,
                            if (idx == 0) ZunoColors.BorderDefault else ZunoColors.BorderSubtle,
                            CircleShape,
                        )
                        .padding(horizontal = ZunoSpace.s10, vertical = ZunoSpace.s4),
                ) {
                    Text(
                        text = label,
                        style = ZunoType.FootnoteStrong,
                        color = if (idx == 0) ZunoColors.TextPrimary else ZunoColors.TextTertiary,
                    )
                }
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ZunoIcon(
                icon = R.drawable.zuno_ic_sparkles_secondary,
                size = 14.dp,
                tint = ZunoColors.IconSecondary,
            )
            Text(
                text = stringResource(R.string.aifriend_ideas_loading),
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextSecondary,
            )
        }
        repeat(2) { idx ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(alpha)
                    .clip(RoundedCornerShape(ZunoRadius.lg))
                    .background(ZunoColors.SurfaceSubtle)
                    .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s10),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (idx == 0) 0.78f else 0.62f)
                        .height(12.dp)
                        .clip(RoundedCornerShape(ZunoRadius.sm))
                        .background(ZunoColors.SurfaceStrong),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (idx == 0) 0.48f else 0.42f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(ZunoRadius.sm))
                        .background(ZunoColors.SurfaceStrong),
                )
            }
        }
    }
}

/**
 * `AF-04 · 1b / 1c` (`11275:5029`, `11275:5069`) — Compact anchored popover for a tapped inline
 * composer typing mark (`Quiero · needs an i`, `café caliente · adjective goes after noun`).
 */
@Composable
fun TypingHintMarkPopover(
    annotation: TypingHintAnnotation,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xl)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassElevated(
                shape = shape,
                fillColor = ZunoColors.BgElevated,
                borderBrush = SolidColor(ZunoColors.BorderStrong),
            )
            .clickable(role = Role.Button, onClick = onApply)
            .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s10),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ZunoIcon(
            icon = R.drawable.zuno_ic_t_sparkles,
            size = 16.dp,
            tint = ZunoColors.IconPrimary,
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = annotation.suggestion,
                    style = ZunoType.BodyMediumStrong,
                    color = ZunoColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (annotation.explanation.isNotBlank()) {
                    Text(
                        text = "· ${annotation.explanation}",
                        style = ZunoType.FootnoteRegular,
                        color = ZunoColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        ZunoIconButton(
            icon = R.drawable.zuno_ic_t_check,
            onClick = onApply,
            style = ZunoIconButtonStyle.Strong,
            size = ZunoIconButtonSize.Small,
            contentDescription = "Apply suggestion",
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
}
