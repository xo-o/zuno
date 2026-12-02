package com.zuno.ai.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zuno.ai.R
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.zuno.ai.data.AudioAlertUi
import com.zuno.ai.data.LessonCardUi
import com.zuno.ai.data.LessonPillUi
import com.zuno.ai.data.LessonStageKind
import com.zuno.ai.data.LessonStageUi
import com.zuno.ai.data.PronunciationEvalUi
import com.zuno.ai.data.RecallPromptUi
import com.zuno.ai.data.RescuePayloadUi
import com.zuno.ai.data.WordLookupResult
import com.zuno.ai.data.WritingEvalUi
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoGlassElevated
import com.zuno.ai.ui.theme.zunoGlassSubtle
import com.zuno.ai.ui.theme.zunoLayout

internal val LessonSentenceStyle: TextStyle
    get() = ZunoType.TitleMedium

internal val LessonQuoteStyle: TextStyle
    get() = ZunoType.TitleMedium.copy(
        fontWeight = FontWeight.Medium,
        lineHeight = 28.sp,
    )

@DrawableRes
private fun stagePillIcon(iconKey: String): Int = when (iconKey) {
    "waveform" -> R.drawable.zuno_ic_waveform
    "sparkles" -> R.drawable.zuno_ic_sparkles
    "rotate-ccw" -> R.drawable.zuno_ic_rotate_ccw
    "users" -> R.drawable.zuno_ic_users
    else -> R.drawable.zuno_ic_book_open
}

/**
 * `Word Placeholder` (`11308:2336`) — V2 dashed drop-zone slot (`State=Empty`) and filled pill (`State=Filled`)
 * used across Cloze (`UC-03`), Scramble (`UC-04`), Pattern Swap (`03c`), and Active Recall (`03d`).
 */
@Composable
fun ZunoWordPlaceholder(
    text: String? = null,
    minWidth: Dp = 72.dp,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val filled = !text.isNullOrBlank()
    val shape = RoundedCornerShape(ZunoRadius.sm)
    val dashColor = ZunoColors.BorderStrong
    Box(
        modifier = modifier
            .then(if (!filled) Modifier.width(minWidth) else Modifier)
            .height(28.dp)
            .clip(shape)
            .background(if (filled) ZunoColors.SurfaceStronger else ZunoColors.SurfaceSubtle)
            .then(
                if (filled) {
                    Modifier.border(1.dp, ZunoColors.BorderStrong, shape)
                } else {
                    Modifier.drawBehind {
                        val stroke = 1.dp.toPx()
                        val r = ZunoRadius.sm.toPx()
                        drawRoundRect(
                            color = dashColor,
                            cornerRadius = CornerRadius(r, r),
                            style = Stroke(
                                width = stroke,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx()), 0f),
                            ),
                        )
                    }
                },
            )
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = ZunoSpace.s10),
        contentAlignment = Alignment.Center,
    ) {
        if (filled) {
            Text(
                text = text.orEmpty(),
                style = ZunoType.BodySmall.copy(fontWeight = FontWeight.Medium),
                color = ZunoColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * `UC-03` (`11179:2088`) & `UC-04` (`11179:2453`) — Dedicated exercise prompt bubble rendered in the
 * conversation stream with inline V2 dashed [ZunoWordPlaceholder] slots.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZunoClozePromptBubble(
    template: String,
    translation: String,
    filledValue: String,
    onSlotClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    val parts = remember(template) {
        template.split(Regex("_{2,}|\\[\\s*\\]"))
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(shape, fillColor = ZunoColors.SurfaceDefault, borderBrush = SolidColor(ZunoColors.BorderDefault))
            .then(if (onSlotClick != null) Modifier.clickable(role = Role.Button, onClick = onSlotClick) else Modifier)
            .padding(ZunoSpace.s16),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        ) {
            parts.forEachIndexed { idx, part ->
                val clean = part.trim()
                if (clean.isNotEmpty()) {
                    Text(
                        text = clean,
                        style = ZunoType.Headline,
                        color = ZunoColors.TextPrimary,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
                if (idx < parts.lastIndex) {
                    ZunoWordPlaceholder(
                        text = filledValue.takeIf { it.isNotBlank() },
                        minWidth = 84.dp,
                        onClick = onSlotClick,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                }
            }
        }
        if (translation.isNotBlank()) {
            Text(
                text = translation,
                style = ZunoType.BodySmall,
                color = ZunoColors.TextSecondary,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZunoScramblePromptBubble(
    template: String,
    tilesCount: Int,
    assembledTokens: List<String>,
    onSlotClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    val slotCount = tilesCount.coerceIn(2, 6)
    val stem = remember(template) {
        template.replace(Regex("_{2,}|\\[\\s*\\]"), "").trim()
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(shape, fillColor = ZunoColors.SurfaceDefault, borderBrush = SolidColor(ZunoColors.BorderDefault))
            .then(if (onSlotClick != null) Modifier.clickable(role = Role.Button, onClick = onSlotClick) else Modifier)
            .padding(ZunoSpace.s16),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        ) {
            if (stem.isNotEmpty()) {
                Text(
                    text = stem,
                    style = ZunoType.Headline,
                    color = ZunoColors.TextPrimary,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
            repeat(slotCount) { idx ->
                ZunoWordPlaceholder(
                    text = assembledTokens.getOrNull(idx),
                    minWidth = if (idx % 2 == 0) 56.dp else 88.dp,
                    onClick = onSlotClick,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }
        Text(
            text = "Your sentence",
            style = ZunoType.FootnoteRegular,
            color = ZunoColors.TextSecondary,
        )
    }
}

/**
 * Roleplay Pill (`2439:706`) — compact stage header capsule indicating active lesson phase
 * or roleplay persona + goal progress.
 */
@Composable
fun ZunoRoleplayPill(
    pill: LessonPillUi,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .zunoGlassSubtle(CircleShape)
            .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s6),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ZunoIcon(stagePillIcon(pill.icon), 13.dp, tint = ZunoColors.IconSecondary)
        Text(
            text = pill.role,
            style = ZunoType.FootnoteStrong,
            color = ZunoColors.TextSecondary,
            maxLines = 1,
        )
        if (pill.goal.isNotBlank()) {
            Text(
                text = "·",
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextTertiary,
            )
            Text(
                text = pill.goal,
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Teach Card (`2439:658`) — used in `03a · Teach & Model` and `03b · Shadow & Pronunciation`.
 * When [highlightFocusWord] is true (`03b`), non-focus words dim to `TextSecondary` while
 * `focusWord` stands out in `TextPrimary`.
 */
@Composable
fun ZunoTeachCard(
    card: LessonCardUi.TeachCard,
    highlightFocusWord: Boolean,
    onListenNormal: () -> Unit,
    onListenSlow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(shape)
            .padding(ZunoSpace.s20),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s14),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
            if (highlightFocusWord && card.focusWord.isNotBlank()) {
                val annotated = buildAnnotatedString {
                    val idx = card.phrase.indexOf(card.focusWord, ignoreCase = true)
                    if (idx >= 0) {
                        val end = idx + card.focusWord.length
                        withStyle(SpanStyle(color = ZunoColors.TextSecondary)) {
                            append(card.phrase.substring(0, idx))
                        }
                        withStyle(SpanStyle(color = ZunoColors.TextPrimary)) {
                            append(card.phrase.substring(idx, end))
                        }
                        withStyle(SpanStyle(color = ZunoColors.TextSecondary)) {
                            append(card.phrase.substring(end))
                        }
                    } else {
                        withStyle(SpanStyle(color = ZunoColors.TextPrimary)) {
                            append(card.phrase)
                        }
                    }
                }
                Text(text = annotated, style = LessonSentenceStyle)
            } else {
                Text(
                    text = card.phrase,
                    style = LessonSentenceStyle,
                    color = ZunoColors.TextPrimary,
                )
            }
            if (card.translation.isNotBlank()) {
                Text(
                    text = card.translation,
                    style = ZunoType.BodySmall,
                    color = ZunoColors.TextTertiary,
                )
            }
        }

        ZunoDivider()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false).padding(end = ZunoSpace.s8),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s2),
            ) {
                if (card.syllables.isNotBlank()) {
                    Text(
                        text = card.syllables,
                        style = ZunoType.LabelMedium,
                        color = ZunoColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (card.cue.isNotBlank()) {
                    Text(
                        text = card.cue,
                        style = ZunoType.FootnoteRegular,
                        color = ZunoColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                ZunoChip(
                    label = "Listen",
                    leadingIcon = R.drawable.zuno_ic_volume,
                    onClick = onListenNormal,
                )
                ZunoChip(
                    label = "0.75×",
                    leadingIcon = R.drawable.zuno_ic_rotate_ccw,
                    onClick = onListenSlow,
                )
            }
        }
    }
}

/**
 * Feedback Pill + Back-chaining chunk chips (`03b · Shadow & Pronunciation`, `2440:9875` & `2440:9887`).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZunoPronunciationFeedback(
    eval: PronunciationEvalUi,
    chunks: List<String>,
    onPlayChunk: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pillShape = RoundedCornerShape(ZunoRadius.md)
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .zunoGlassSubtle(pillShape)
                .padding(start = ZunoSpace.s10, end = ZunoSpace.s12, top = ZunoSpace.s8, bottom = ZunoSpace.s8),
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ZunoIcon(
                if (eval.passed) R.drawable.zuno_ic_check_feedback else R.drawable.zuno_ic_waveform,
                14.dp,
            )
            Text(
                text = eval.feedbackText,
                style = ZunoType.FootnoteStrong,
                color = ZunoColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (eval.showChunks && chunks.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
            ) {
                chunks.forEach { chunk ->
                    ZunoChip(
                        label = chunk,
                        leadingIcon = R.drawable.zuno_ic_volume,
                        onClick = { onPlayChunk(chunk) },
                    )
                }
            }
        }
    }
}

/**
 * Scaffold Card (`2439:694`) — used in `03c · Building Blocks`.
 */
@Composable
fun ZunoScaffoldCard(
    card: LessonCardUi.ScaffoldCard,
    revealedAnswer: String?,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    val vocabShape = RoundedCornerShape(ZunoRadius.lg)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(shape)
            .padding(ZunoSpace.s20),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s14),
    ) {
        Text(
            text = card.prompt,
            style = ZunoType.BodyMediumStrong,
            color = ZunoColors.TextPrimary,
        )
        if (!revealedAnswer.isNullOrBlank()) {
            Text(
                text = revealedAnswer,
                style = LessonSentenceStyle,
                color = ZunoColors.TextPrimary,
            )
        }
        ZunoDivider()
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .zunoGlassElevated(vocabShape)
                    .padding(horizontal = ZunoSpace.s10, vertical = ZunoSpace.s6),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ZunoIcon(R.drawable.zuno_ic_sparkles, 13.dp)
                Text(
                    text = card.newWord,
                    style = ZunoType.FootnoteStrong,
                    color = ZunoColors.TextPrimary,
                )
                if (card.meaning.isNotBlank()) {
                    Text(
                        text = card.meaning,
                        style = ZunoType.FootnoteRegular,
                        color = ZunoColors.TextTertiary,
                    )
                }
            }
            if (card.stemHint.isNotBlank()) {
                Text(
                    text = card.stemHint,
                    style = ZunoType.FootnoteRegular,
                    color = ZunoColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = ZunoSpace.s8),
                )
            }
        }
    }
}

/**
 * Live spoken assembly indicator below Scaffold Card (`03c · Building Blocks`, `2440:10295`).
 */
@Composable
fun ZunoSpokenAssembly(
    liveTranscript: String?,
    hintBanner: String?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        if (!liveTranscript.isNullOrBlank()) {
            Text(
                text = liveTranscript,
                style = LessonSentenceStyle,
                color = ZunoColors.TextPrimary,
                textAlign = TextAlign.Center,
            )
        } else if (!hintBanner.isNullOrBlank()) {
            Text(
                text = hintBanner,
                style = ZunoType.BodyMediumStrong,
                color = ZunoColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
        ZunoListeningIndicator(text = "Listening · Building sentence")
    }
}

/**
 * Active Recall prompt (`03d · Active Recall`, `2440:10713`).
 */
@Composable
fun ZunoRecallPrompt(
    prompt: RecallPromptUi,
    rescueBanner: String?,
    liveUserText: String?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = ZunoSpace.s8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
    ) {
        Text(
            text = prompt.eyebrow,
            style = ZunoType.FootnoteStrong,
            color = ZunoColors.TextTertiary,
            textAlign = TextAlign.Center,
        )
        Text(
            text = prompt.cue,
            style = LessonQuoteStyle,
            color = ZunoColors.TextPrimary,
            textAlign = TextAlign.Center,
        )
        if (!rescueBanner.isNullOrBlank()) {
            Text(
                text = rescueBanner,
                style = ZunoType.BodyMediumStrong,
                color = ZunoColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        } else if (!liveUserText.isNullOrBlank()) {
            Text(
                text = liveUserText,
                style = ZunoType.BodyLarge,
                color = ZunoColors.TextSecondary,
                textAlign = TextAlign.Center,
            )
        }
        ZunoListeningIndicator(text = "Target hidden · Speak when ready")
    }
}

@Composable
fun ZunoListeningIndicator(
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ZunoIcon(R.drawable.zuno_ic_waveform, 13.dp, tint = ZunoColors.IconTertiary)
        Text(
            text = text,
            style = ZunoType.FootnoteRegular,
            color = ZunoColors.TextTertiary,
        )
    }
}

/**
 * Bottom Rescue Actions bar (`03c`, `03d`, `03f`).
 * When [pulseFirstWord] is true (after 6s of learner silence in `03d`), subtly pulses the `First word` chip.
 */
@Composable
fun ZunoLessonRescueBar(
    chips: List<String>,
    pulseFirstWord: Boolean,
    onAction: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (chips.isEmpty()) return
    val pulseTransition = rememberInfiniteTransition(label = "rescuePulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (pulseFirstWord) 0.55f else 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "firstWordAlpha",
    )

    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = zunoLayout.screenPaddingH),
        horizontalArrangement = Arrangement.spacedBy(zunoLayout.chipGap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        chips.forEach { chip ->
            val (label, icon) = when (chip) {
                "first_word" -> "First word" to R.drawable.zuno_ic_sparkles
                "hint" -> "Hint" to R.drawable.zuno_ic_sparkles
                "reveal" -> "Reveal" to R.drawable.zuno_ic_languages
                "translate" -> "Translate" to R.drawable.zuno_ic_languages
                "slow" -> "Slow" to R.drawable.zuno_ic_volume
                else -> chip.replaceFirstChar { it.uppercase() } to R.drawable.zuno_ic_sparkles
            }
            val isPulsing = chip == "first_word" && pulseFirstWord
            ZunoChip(
                label = label,
                leadingIcon = icon,
                selected = isPulsing,
                onClick = { onAction(chip) },
                modifier = if (isPulsing) Modifier.alpha(pulseAlpha) else Modifier,
            )
        }
    }
}

/**
 * Unified Lesson Coach Card (`7400:15220` .. `7400:15408`) rendered at the bottom of the
 * avatar voice lesson stage (`03a`–`03f`), adapting cleanly per pedagogical stage.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZunoLessonCoachCard(
    lessonStage: LessonStageUi,
    pronunciationEval: PronunciationEvalUi?,
    rescuePayload: RescuePayloadUi?,
    pulseFirstWord: Boolean,
    onLessonAction: (action: String, payload: String?) -> Unit,
    modifier: Modifier = Modifier,
    writingEval: WritingEvalUi? = null,
    audioAlert: AudioAlertUi? = null,
    isQuietMode: Boolean = false,
    composerOpen: Boolean = false,
    composerFocusKey: Int = 0,
    draftText: String = "",
    onDraftChange: (String) -> Unit = {},
    onSendText: (text: String, source: String) -> Unit = { _, _ -> },
    onOpenComposer: () -> Unit = {},
    onDismissKeyboardTip: () -> Unit = {},
    onOpenKeyboardSettings: () -> Unit = {},
    languageName: String = "target",
    tutorName: String = "Zuno",
) {
    val cardShape = RoundedCornerShape(ZunoRadius.xxxl)
    val shouldShowComposer = composerOpen ||
        (lessonStage.composer?.visible == true) ||
        isQuietMode ||
        lessonStage.card is LessonCardUi.ClozeCard ||
        lessonStage.card is LessonCardUi.WordOrderCard ||
        lessonStage.stage in setOf(
            LessonStageKind.Dictation,
            LessonStageKind.ListeningCheck,
            LessonStageKind.LockIn,
            LessonStageKind.RegisterRewrite,
            LessonStageKind.QuickRepair,
        )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(
                cardShape,
                fillColor = ZunoColors.SurfaceDefault,
                borderBrush = SolidColor(ZunoColors.BorderDefault),
            )
            .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s10),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        // UC-12 · Adaptive Fallback card takes priority when noise blocked speech
        if (audioAlert != null) {
            CoachStageHeader(left = "Adaptive helper · Switch mode", right = "No penalty")
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            ) {
                ZunoChip(
                    label = "Type this turn",
                    leadingIcon = R.drawable.zuno_ic_keyboard,
                    selected = true,
                    onClick = {
                        onLessonAction("switch_to_text", null)
                        onOpenComposer()
                    },
                )
                ZunoChip(
                    label = stringResource(R.string.voice_chip_speed_slow),
                    leadingIcon = R.drawable.zuno_ic_rotate_ccw_secondary,
                    onClick = { onLessonAction("listen_slow", null) },
                )
                ZunoChip(
                    label = "Try speaking",
                    leadingIcon = R.drawable.zuno_ic_t_mic,
                    onClick = { onLessonAction("retry_speaking", null) },
                )
            }
            if (shouldShowComposer) {
                LessonInlineComposer(
                    value = draftText,
                    onValueChange = onDraftChange,
                    placeholder = lessonStage.composer?.placeholder?.ifBlank { null } ?: "Reply by text…",
                    autoFocus = true,
                    focusRequestKey = composerFocusKey,
                    onSend = { onSendText(draftText, "fallback") },
                )
            }
            return@Column
        }

        // UC-09 · 2 · Native Rescue Repeat Phrase Card (syllable stress pills + audio chip)
        if (rescuePayload?.action == "native_rescue" && rescuePayload.phrase.isNotBlank()) {
            val syllables = parseSyllables(rescuePayload.syllables)
            val stressHeader = rescuePayload.stressLabel.ifBlank {
                val stressed = syllables.firstOrNull { it.second }?.first
                if (!stressed.isNullOrBlank()) "Stress “-$stressed-”" else "Try saying it aloud"
            }
            CoachStageHeader(left = "Rescue · Repeat phrase", right = stressHeader)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            ) {
                syllables.forEach { (part, stressed) ->
                    ZunoCoachTilePill(
                        text = part,
                        stressed = stressed,
                        compactHorizontalPadding = true,
                        onClick = { onLessonAction("play_chunk", rescuePayload.focusWord.ifBlank { rescuePayload.phrase }) },
                    )
                }
                ZunoChip(
                    label = rescuePayload.focusWord.ifBlank { rescuePayload.phrase },
                    leadingIcon = R.drawable.zuno_ic_volume,
                    onClick = { onLessonAction("listen_normal", rescuePayload.phrase) },
                )
            }
            return@Column
        }

        // UC-02/03/04/05/06 Step-3 · Post-answer Transition Card (e.g. Comprehension · Complete, Fluency · Speak once)
        val transitionCard = lessonStage.card as? LessonCardUi.TransitionCard
        if (transitionCard != null) {
            CoachStageHeader(left = transitionCard.title, right = transitionCard.badge)
            if (transitionCard.prompt.isNotBlank()) {
                Text(
                    text = transitionCard.prompt,
                    style = ZunoType.FootnoteRegular,
                    color = ZunoColors.TextSecondary,
                )
            }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            ) {
                if (transitionCard.primaryLabel.isNotBlank()) {
                    val primaryIcon = when (transitionCard.primaryIcon) {
                        "volume" -> R.drawable.zuno_ic_volume
                        "sparkles" -> R.drawable.zuno_ic_sparkles
                        "lightbulb" -> R.drawable.zuno_ic_lightbulb
                        else -> R.drawable.zuno_ic_t_mic
                    }
                    ZunoChip(
                        label = transitionCard.primaryLabel,
                        leadingIcon = primaryIcon,
                        selected = true,
                        onClick = { onLessonAction(transitionCard.primaryAction.ifBlank { "next_step" }, null) },
                    )
                }
                if (transitionCard.secondaryLabel.isNotBlank()) {
                    val secondaryIcon = when (transitionCard.secondaryIcon) {
                        "mic" -> R.drawable.zuno_ic_t_mic
                        "lightbulb" -> R.drawable.zuno_ic_lightbulb
                        "sparkles" -> R.drawable.zuno_ic_sparkles
                        else -> R.drawable.zuno_ic_volume
                    }
                    ZunoChip(
                        label = transitionCard.secondaryLabel,
                        leadingIcon = secondaryIcon,
                        onClick = { onLessonAction(transitionCard.secondaryAction.ifBlank { "listen_normal" }, null) },
                    )
                }
                transitionCard.chips.forEach { chip ->
                    ZunoChip(
                        label = chip,
                        onClick = { onLessonAction("play_chunk", chip) },
                    )
                }
            }
            return@Column
        }

        // UC-16 · 2 & 3 · Diacritic-tolerant diff card → clean transition to one-time OS keyboard tip
        val diffEval = writingEval?.takeIf { eval -> eval.diffs.any { it.status != "ok" } }
        var showKeyboardTipStep by remember(writingEval) { mutableStateOf(false) }
        if (diffEval != null && !showKeyboardTipStep) {
            val statusRight = if (diffEval.passed) "${diffEval.score}% · Passed" else "${diffEval.score}%"
            val headerLeft = if (diffEval.diacriticOnly) "Writing diff · Diacritics" else "Writing diff · Review"
            CoachStageHeader(left = headerLeft, right = statusRight)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s4),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s4),
            ) {
                diffEval.diffs.forEach { diff ->
                    val highlighted = diff.status != "ok"
                    val displayToken = diff.text
                    if (highlighted) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(ZunoRadius.sm))
                                .background(ZunoColors.SurfaceStrong)
                                .border(1.dp, ZunoColors.BorderStrong, RoundedCornerShape(ZunoRadius.sm))
                                .padding(horizontal = ZunoSpace.s6, vertical = 2.dp),
                        ) {
                            Text(
                                text = displayToken,
                                style = ZunoType.FootnoteStrong,
                                color = ZunoColors.TextPrimary,
                            )
                        }
                    } else {
                        Text(
                            text = displayToken,
                            style = ZunoType.FootnoteRegular,
                            color = ZunoColors.TextSecondary,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }
            if (diffEval.feedbackText.isNotBlank()) {
                Text(
                    text = diffEval.feedbackText,
                    style = ZunoType.FootnoteRegular,
                    color = ZunoColors.TextSecondary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                ZunoChip(
                    label = stringResource(R.string.voice_chip_listen),
                    leadingIcon = R.drawable.zuno_ic_t_volume,
                    onClick = {
                        onLessonAction("listen_normal", diffEval.polishedText.takeIf { it.isNotBlank() })
                    },
                )
                ZunoChip(
                    label = "Next →",
                    selected = true,
                    onClick = {
                        if (diffEval.showKeyboardTip) {
                            showKeyboardTipStep = true
                        } else {
                            onLessonAction("next_step", null)
                        }
                    },
                )
            }
            return@Column
        } else if (writingEval?.showKeyboardTip == true) {
            CoachStageHeader(left = "Tip · Faster typing", right = "One-time tip")
            Text(
                text = "Add the $languageName keyboard in your phone settings for faster accents.",
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                ZunoChip(label = "Got it", selected = true, onClick = {
                    showKeyboardTipStep = false
                    onDismissKeyboardTip()
                    onLessonAction("next_step", null)
                })
                ZunoChip(label = "How to add", onClick = {
                    showKeyboardTipStep = false
                    onDismissKeyboardTip()
                    onOpenKeyboardSettings()
                })
            }
            return@Column
        }

        when (lessonStage.stage) {
            LessonStageKind.TeachModel -> {
                val card = lessonStage.card as? LessonCardUi.TeachCard
                val headerLeft = "${lessonStage.pill.role} · ${lessonStage.pill.goal}".trim(' ', '·')
                val headerRight = card?.goalLabel?.ifBlank { null } ?: lessonStage.pill.contextNote
                CoachStageHeader(left = headerLeft, right = headerRight)

                if (card != null) {
                    if (card.syllables.isNotBlank() || card.cue.isNotBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(ZunoRadius.md))
                                .background(ZunoColors.SurfaceSubtle)
                                .border(1.dp, ZunoColors.BorderSubtle, RoundedCornerShape(ZunoRadius.md))
                                .clickable(enabled = card.focusWord.isNotBlank(), role = Role.Button) {
                                    onLessonAction("play_chunk", card.focusWord)
                                }
                                .padding(horizontal = ZunoSpace.s10, vertical = ZunoSpace.s8),
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (card.syllables.isNotBlank()) {
                                Text(
                                    text = card.syllables,
                                    style = ZunoType.BodyMediumStrong,
                                    color = ZunoColors.TextPrimary,
                                )
                            }
                            if (card.cue.isNotBlank()) {
                                Text(
                                    text = card.cue,
                                    style = ZunoType.FootnoteRegular,
                                    color = ZunoColors.TextSecondary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                    Text(
                        text = if (isQuietMode) "Up next: Type it to practice" else "Up next: Repeat aloud or type it",
                        style = ZunoType.FootnoteRegular,
                        color = ZunoColors.TextTertiary,
                    )
                }
            }

            LessonStageKind.ShadowDrill -> {
                val card = lessonStage.card as? LessonCardUi.TeachCard
                val headerLeft = if (isQuietMode) "Quiet mode · Text active" else "${lessonStage.pill.role} · ${lessonStage.pill.goal}".trim(' ', '·')
                val headerRight = if (isQuietMode) {
                    "$tutorName speaks aloud"
                } else {
                    pronunciationEval?.feedbackText ?: lessonStage.pill.contextNote.ifBlank { "Tap to hear" }
                }
                CoachStageHeader(left = headerLeft, right = headerRight)

                if (isQuietMode) {
                    if (lessonStage.quickReplies.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ZunoChip(
                                label = "Ideas",
                                leadingIcon = R.drawable.zuno_ic_lightbulb,
                                onClick = { onLessonAction("hint", null) },
                            )
                            lessonStage.quickReplies.forEach { reply ->
                                ZunoChip(
                                    label = reply,
                                    onClick = { onDraftChange(reply) },
                                )
                            }
                        }
                    }
                } else if (card != null) {
                    val syllables = parseSyllables(card.syllables)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                    ) {
                        if (syllables.size >= 2 && card.chunks.isEmpty()) {
                            syllables.forEach { (part, stressed) ->
                                ZunoCoachTilePill(
                                    text = part,
                                    stressed = stressed,
                                    compactHorizontalPadding = true,
                                    onClick = { onLessonAction("play_chunk", card.focusWord.ifBlank { card.phrase }) },
                                )
                            }
                        }
                        card.chunks.forEach { chunk ->
                            ZunoChip(
                                label = chunk,
                                leadingIcon = R.drawable.zuno_ic_volume,
                                onClick = { onLessonAction("play_chunk", chunk) },
                            )
                        }
                        ZunoChip(
                            label = "Next →",
                            selected = true,
                            onClick = { onLessonAction("next_step", null) },
                        )
                    }
                }
            }

            LessonStageKind.Dictation -> {
                val card = lessonStage.card as? LessonCardUi.DictationCard
                val headerLeft = "${lessonStage.pill.role} · ${lessonStage.pill.goal}".trim(' ', '·')
                val headerRight = if (draftText.isNotBlank()) "Tap send" else lessonStage.pill.contextNote.ifBlank { "Exact spelling" }
                CoachStageHeader(left = headerLeft, right = headerRight)
                LessonInlineComposer(
                    value = draftText,
                    onValueChange = onDraftChange,
                    placeholder = card?.placeholder?.ifBlank { null } ?: "Type what you heard…",
                    autoFocus = true,
                    focusRequestKey = composerFocusKey,
                    onSend = { onSendText(draftText, "typed") },
                )
            }

            LessonStageKind.ListeningCheck -> {
                val card = lessonStage.card as? LessonCardUi.ListeningCheckCard
                val headerLeft = "${lessonStage.pill.role} · ${lessonStage.pill.goal}".trim(' ', '·')
                val headerRight = if (draftText.isNotBlank()) "Tap send" else lessonStage.pill.contextNote.ifBlank { "From audio" }
                CoachStageHeader(left = headerLeft, right = headerRight)
                Row(horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                    ZunoChip(
                        label = "Replay clip",
                        leadingIcon = R.drawable.zuno_ic_volume,
                        onClick = { onLessonAction("listen_normal", null) },
                    )
                    ZunoChip(
                        label = stringResource(R.string.lesson_bubble_hint),
                        leadingIcon = R.drawable.zuno_ic_sparkles,
                        onClick = { onLessonAction("hint", null) },
                    )
                }
                LessonInlineComposer(
                    value = draftText,
                    onValueChange = onDraftChange,
                    placeholder = card?.placeholder?.ifBlank { null } ?: "Type your short answer…",
                    autoFocus = true,
                    focusRequestKey = composerFocusKey,
                    onSend = { onSendText(draftText, "typed") },
                )
            }

            LessonStageKind.LockIn -> {
                val card = lessonStage.card as? LessonCardUi.LockInCard
                val headerLeft = "${lessonStage.pill.role} · ${lessonStage.pill.goal}".trim(' ', '·')
                val headerRight = if (draftText.isNotBlank()) "Tap send" else "From memory"
                CoachStageHeader(left = headerLeft, right = headerRight)
                Row(horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                    ZunoChip(
                        label = "Hear word",
                        leadingIcon = R.drawable.zuno_ic_volume,
                        onClick = { onLessonAction("listen_normal", null) },
                    )
                    ZunoChip(
                        label = stringResource(R.string.lesson_bubble_hint),
                        leadingIcon = R.drawable.zuno_ic_sparkles,
                        onClick = { onLessonAction("hint", null) },
                    )
                }
                LessonInlineComposer(
                    value = draftText,
                    onValueChange = onDraftChange,
                    placeholder = card?.placeholder?.ifBlank { null } ?: "Type the word from memory…",
                    autoFocus = true,
                    focusRequestKey = composerFocusKey,
                    onSend = { onSendText(draftText, "typed") },
                )
            }

            LessonStageKind.BuildingBlocks, LessonStageKind.RegisterRewrite -> {
                val headerLeft = "${lessonStage.pill.role} · ${lessonStage.pill.goal}".trim(' ', '·')
                when (val card = lessonStage.card) {
                    is LessonCardUi.ClozeCard -> {
                        val headerRight = if (draftText.isNotBlank()) "Selected" else lessonStage.pill.contextNote.ifBlank { "Speak or type" }
                        CoachStageHeader(left = headerLeft, right = headerRight)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                        ) {
                            card.options.forEach { option ->
                                ZunoChip(
                                    label = option,
                                    selected = draftText.trim().equals(option.trim(), ignoreCase = true),
                                    onClick = { onDraftChange(option) },
                                )
                            }
                        }
                    }

                    is LessonCardUi.WordOrderCard -> {
                        val selectedTiles = remember(card.tiles) { mutableStateListOf<String>() }
                        val remainingCount = (card.tiles.size - selectedTiles.size).coerceAtLeast(0)
                        val headerRight = if (remainingCount == 0 && selectedTiles.isNotEmpty()) {
                            "Complete"
                        } else {
                            "$remainingCount tiles left"
                        }
                        CoachStageHeader(left = headerLeft, right = headerRight)
                        val stemPrefix = remember(card.template) {
                            card.template.replace(Regex("_{2,}|\\[\\s*\\]"), "").trim().trimEnd('?', '!', '.')
                        }
                        val hasQuestionMark = card.template.trim().endsWith("?")
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                        ) {
                            card.tiles.forEach { tile ->
                                val picked = tile in selectedTiles
                                ZunoChip(
                                    label = tile,
                                    selected = picked,
                                    onClick = {
                                        if (picked) selectedTiles.remove(tile) else selectedTiles.add(tile)
                                        val assembled = selectedTiles.joinToString(" ")
                                        val full = when {
                                            assembled.isEmpty() -> ""
                                            stemPrefix.isNotEmpty() -> {
                                                val joined = "$stemPrefix $assembled".trim()
                                                if (hasQuestionMark && !joined.endsWith("?")) "$joined?" else joined
                                            }
                                            else -> assembled
                                        }
                                        onDraftChange(full)
                                    },
                                )
                            }
                        }
                    }

                    is LessonCardUi.RegisterRewriteCard -> {
                        val headerRight = if (draftText.isNotBlank()) "Ready" else lessonStage.pill.contextNote.ifBlank { "Add opener" }
                        CoachStageHeader(left = headerLeft, right = headerRight)
                        if (card.openers.isNotEmpty()) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                            ) {
                                card.openers.forEach { opener ->
                                    ZunoChip(
                                        label = opener,
                                        selected = draftText.startsWith(opener, ignoreCase = true),
                                        onClick = {
                                            val clean = draftText.trim()
                                            onDraftChange(if (clean.isEmpty()) "$opener " else "$opener $clean")
                                        },
                                    )
                                }
                            }
                        }
                    }

                    is LessonCardUi.ScaffoldCard -> {
                        val headerRight = if (draftText.isNotBlank()) "Ready" else lessonStage.pill.contextNote.ifBlank { "Speak or type" }
                        CoachStageHeader(left = headerLeft, right = headerRight)
                        if (card.stemHint.isNotBlank()) {
                            val patternParts = remember(card.stemHint) {
                                card.stemHint.split(Regex("_{2,}|…|\\.{3}|\\[\\s*\\]"))
                            }
                            if (patternParts.size > 1) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                                    verticalArrangement = Arrangement.spacedBy(ZunoSpace.s4),
                                ) {
                                    Text(
                                        text = "Pattern: “${patternParts.first().trim()}",
                                        style = ZunoType.BodySmall,
                                        color = ZunoColors.TextSecondary,
                                        modifier = Modifier.align(Alignment.CenterVertically),
                                    )
                                    patternParts.drop(1).forEach { tail ->
                                        ZunoWordPlaceholder(
                                            text = null,
                                            minWidth = 76.dp,
                                            onClick = onOpenComposer,
                                            modifier = Modifier.align(Alignment.CenterVertically),
                                        )
                                        val cleanTail = tail.trim()
                                        if (cleanTail.isNotEmpty()) {
                                            Text(
                                                text = "$cleanTail”",
                                                style = ZunoType.BodySmall,
                                                color = ZunoColors.TextSecondary,
                                                modifier = Modifier.align(Alignment.CenterVertically),
                                            )
                                        }
                                    }
                                    if (patternParts.last().trim().isEmpty()) {
                                        Text(
                                            text = "”",
                                            style = ZunoType.BodySmall,
                                            color = ZunoColors.TextSecondary,
                                            modifier = Modifier.align(Alignment.CenterVertically),
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "Pattern: “${card.stemHint}”",
                                    style = ZunoType.BodySmall,
                                    color = ZunoColors.TextSecondary,
                                )
                            }
                        }
                        if (card.newWord.isNotBlank()) {
                            val label = if (card.meaning.isNotBlank()) "New: ${card.newWord} (${card.meaning})" else card.newWord
                            ZunoChip(
                                label = label,
                                leadingIcon = R.drawable.zuno_ic_volume,
                                onClick = { onLessonAction("play_chunk", card.newWord) },
                            )
                        }
                    }

                    else -> {
                        val headerRight = if (draftText.isNotBlank()) "Ready" else lessonStage.pill.contextNote.ifBlank { "Speak or type" }
                        CoachStageHeader(left = headerLeft, right = headerRight)
                    }
                }
            }

            LessonStageKind.QuickRepair -> {
                val card = lessonStage.card as? LessonCardUi.QuickRepairCard
                CoachStageHeader(
                    left = "${lessonStage.pill.role} · ${lessonStage.pill.goal}".trim(' ', '·'),
                    right = card?.ruleBadge?.ifBlank { null } ?: lessonStage.pill.contextNote,
                )
                if (card != null) {
                    val shortFix = card.fixPhrase.takeIf { it.length <= 24 }
                        ?: card.fixPhrase.split(" ").takeLast(2).joinToString(" ")
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                    ) {
                        if (shortFix.isNotBlank()) {
                            ZunoChip(
                                label = "Say “$shortFix”",
                                leadingIcon = R.drawable.zuno_ic_t_mic,
                                onClick = { onLessonAction("retry_speaking", null) },
                            )
                        }
                        ZunoChip(
                            label = "Listen model",
                            leadingIcon = R.drawable.zuno_ic_volume,
                            onClick = { onLessonAction("listen_normal", card.fixPhrase) },
                        )
                    }
                }
            }

            LessonStageKind.ActiveRecall -> {
                val prompt = lessonStage.recallPrompt
                val headerLeft = "${lessonStage.pill.role} · ${lessonStage.pill.goal}".trim(' ', '·')
                val headerRight = lessonStage.pill.contextNote.ifBlank {
                    stringResource(R.string.lesson_stage_target_hidden)
                }
                CoachStageHeader(left = headerLeft, right = headerRight)

                val lengths = prompt?.blankLengths?.takeIf { it.isNotEmpty() } ?: listOf(5, 4, 6)
                Text(
                    text = "${lengths.size}-part phrase — speak aloud or tap Type below:",
                    style = ZunoType.FootnoteRegular,
                    color = ZunoColors.TextSecondary,
                )

                val revealed = rescuePayload?.takeIf { it.action == "reveal" }?.text
                val firstWord = rescuePayload?.takeIf { it.action == "first_word" }?.text
                when {
                    !revealed.isNullOrBlank() -> {
                        ZunoCoachTilePill(
                            text = revealed,
                            stressed = true,
                            onClick = { onLessonAction("play_chunk", revealed) },
                        )
                    }
                    !firstWord.isNullOrBlank() -> {
                        val pulseAlpha = if (pulseFirstWord) 0.72f else 1f
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                            modifier = Modifier.alpha(pulseAlpha),
                        ) {
                            ZunoCoachTilePill(text = firstWord, stressed = true)
                            lengths.drop(1).forEach { len -> ZunoBlankCueTile(wordLength = len, onClick = onOpenComposer) }
                            if (!shouldShowComposer) {
                                ZunoChip(
                                    label = "Type answer",
                                    leadingIcon = R.drawable.zuno_ic_keyboard,
                                    onClick = onOpenComposer,
                                )
                            }
                        }
                    }
                    else -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                        ) {
                            lengths.forEach { len -> ZunoBlankCueTile(wordLength = len, onClick = onOpenComposer) }
                            if (!shouldShowComposer) {
                                ZunoChip(
                                    label = "Type answer",
                                    leadingIcon = R.drawable.zuno_ic_keyboard,
                                    onClick = onOpenComposer,
                                )
                            }
                        }
                    }
                }
            }

            LessonStageKind.Roleplay -> {
                val goals = lessonStage.roleplayGoals
                val defaultGoalIdx = goals.indexOfFirst { it.current }.takeIf { it >= 0 } ?: 0
                var selectedTab by remember(goals) { mutableIntStateOf(defaultGoalIdx) }
                val rescueTabIdx = goals.size

                if (isQuietMode) {
                    CoachStageHeader(left = "Quiet mode · Text active", right = "$tutorName speaks aloud")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        ZunoChip(
                            label = "Ideas",
                            leadingIcon = R.drawable.zuno_ic_lightbulb,
                            onClick = { onLessonAction("hint", null) },
                        )
                        val suggestions = lessonStage.quickReplies.ifEmpty {
                            goals.mapNotNull { it.samplePhrase.takeIf(String::isNotBlank) }.take(2)
                        }
                        suggestions.forEach { reply ->
                            ZunoChip(
                                label = reply,
                                onClick = { onDraftChange(reply) },
                            )
                        }
                    }
                } else {
                    CoachStageHeader(
                        left = "Roleplay · Goal ${defaultGoalIdx + 1} of ${goals.size.coerceAtLeast(1)}",
                        right = if (draftText.isNotBlank()) "Ready" else lessonStage.pill.contextNote.ifBlank { "Speak or type" },
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        goals.forEachIndexed { idx, goal ->
                            val prefix = if (goal.completed) "✓ " else ""
                            ZunoChip(
                                label = "$prefix${goal.index}. ${goal.label}",
                                selected = selectedTab == idx,
                                onClick = { selectedTab = idx },
                            )
                        }
                        ZunoChip(
                            label = stringResource(R.string.lesson_bubble_hint),
                            leadingIcon = R.drawable.zuno_ic_lightbulb,
                            selected = selectedTab == rescueTabIdx,
                            onClick = {
                                if (selectedTab == rescueTabIdx) {
                                    onLessonAction("hint", null)
                                } else {
                                    selectedTab = rescueTabIdx
                                }
                            },
                        )
                    }

                    val promptRowShape = RoundedCornerShape(ZunoRadius.lg)
                    if (selectedTab < goals.size) {
                        val activeGoal = goals[selectedTab]
                        if (activeGoal.description.isNotBlank()) {
                            Text(
                                text = activeGoal.description,
                                style = ZunoType.FootnoteRegular,
                                color = ZunoColors.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .zunoGlassSubtle(
                                    promptRowShape,
                                    fillColor = ZunoColors.SurfaceDefault,
                                    borderBrush = SolidColor(ZunoColors.BorderDefault),
                                )
                                .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s8),
                            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                        ) {
                            if (!rescuePayload?.text.isNullOrBlank()) {
                                Text(
                                    text = rescuePayload!!.text,
                                    style = ZunoType.FootnoteStrong,
                                    color = ZunoColors.TextPrimary,
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ZunoChip(
                                    label = stringResource(R.string.lesson_bubble_hint),
                                    leadingIcon = R.drawable.zuno_ic_lightbulb,
                                    onClick = { onLessonAction("hint", null) },
                                )
                                ZunoChip(
                                    label = stringResource(R.string.voice_chip_translate),
                                    leadingIcon = R.drawable.zuno_ic_languages,
                                    onClick = { onLessonAction("translate", null) },
                                )
                                ZunoChip(
                                    label = stringResource(R.string.voice_chip_speed_slow),
                                    leadingIcon = R.drawable.zuno_ic_rotate_ccw_secondary,
                                    onClick = { onLessonAction("listen_slow", null) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Inline language-agnostic text composer (rendered for all stages other than Dictation/ListeningCheck/LockIn which render it above)
        val alreadyRenderedInline = lessonStage.stage in setOf(
            LessonStageKind.Dictation,
            LessonStageKind.ListeningCheck,
            LessonStageKind.LockIn,
        )
        if (shouldShowComposer && !alreadyRenderedInline) {
            val ph = lessonStage.composer?.placeholder?.ifBlank { null }
                ?: if (isQuietMode) "Reply by text while muted…" else "Type your reply…"
            LessonInlineComposer(
                value = draftText,
                onValueChange = onDraftChange,
                placeholder = ph,
                autoFocus = lessonStage.composer?.autoFocus == true,
                focusRequestKey = composerFocusKey,
                onSend = {
                    val source = when {
                        isQuietMode -> "quiet"
                        lessonStage.card is LessonCardUi.ClozeCard -> "cloze"
                        lessonStage.card is LessonCardUi.WordOrderCard -> "tile"
                        else -> "typed"
                    }
                    onSendText(draftText, source)
                },
            )
        }
    }
}

/** Language-agnostic inline text composer inside Lesson Coach Card (native OS keyboard/IME, no custom accent bar). */
@Composable
fun LessonInlineComposer(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
    focusRequestKey: Int = 0,
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    LaunchedEffect(autoFocus, focusRequestKey) {
        if (autoFocus || focusRequestKey > 0) {
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        }
    }
    val canSend = value.trim().isNotEmpty()
    val shape = RoundedCornerShape(ZunoRadius.xl)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ZunoColors.SurfaceSubtle)
            .border(1.dp, if (focused) ZunoColors.BorderFocus else ZunoColors.BorderDefault, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                runCatching { focusRequester.requestFocus() }
                keyboardController?.show()
            }
            .padding(start = ZunoSpace.s12, end = ZunoSpace.s6, top = ZunoSpace.s6, bottom = ZunoSpace.s6),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = ZunoType.BodySmall.copy(color = ZunoColors.TextPrimary),
            cursorBrush = SolidColor(ZunoColors.TextPrimary),
            maxLines = 3,
            interactionSource = interactionSource,
            keyboardOptions = LearnerKeyboard,
            keyboardActions = KeyboardActions(
                onSend = { if (canSend) onSend() },
            ),
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            decorationBox = { innerTextField ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 34.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = ZunoType.BodySmall,
                            color = ZunoColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            },
        )
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(if (canSend) ZunoColors.SurfaceInverse else ZunoColors.SurfaceStrong)
                .clickable(enabled = canSend, role = Role.Button, onClick = onSend),
            contentAlignment = Alignment.Center,
        ) {
            ZunoIcon(
                icon = R.drawable.zuno_ic_arrow_up,
                size = 16.dp,
                tint = if (canSend) ZunoColors.IconOnInverse else ZunoColors.IconTertiary,
            )
        }
    }
}

/** UC-01 / UC-02 · Audio-only masked prompt bubble (hides target text until submitted or Reveal text tapped). */
@Composable
fun ZunoAudioPromptBubble(
    senderLabel: String,
    durationSec: Float,
    onReplay: () -> Unit,
    onSlowReplay: () -> Unit,
    onRevealText: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xl)
    val secs = durationSec.toInt().coerceAtLeast(1)
    val durationLabel = "0:%02d".format(secs)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(shape)
            .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        Text(
            text = senderLabel,
            style = ZunoType.FootnoteStrong,
            color = ZunoColors.TextTertiary,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onReplay),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
        ) {
            Row(
                modifier = Modifier
                    .zunoGlassSubtle(
                        CircleShape,
                        fillColor = ZunoColors.SurfaceDefault,
                        borderBrush = SolidColor(ZunoColors.BorderDefault),
                    )
                    .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s6),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ZunoIcon(R.drawable.zuno_ic_volume, 14.dp, tint = ZunoColors.IconPrimary)
                Text(
                    text = durationLabel,
                    style = ZunoType.FootnoteStrong,
                    color = ZunoColors.TextPrimary,
                )
            }
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf(6, 12, 8, 16, 10, 18, 12, 20, 14, 18, 10, 16, 12, 8, 6, 4, 4).forEachIndexed { idx, h ->
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(h.dp)
                            .clip(CircleShape)
                            .background(if (idx < 12) ZunoColors.TextPrimary else ZunoColors.TextTertiary),
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
            ZunoChip(label = "Replay", leadingIcon = R.drawable.zuno_ic_rotate_ccw_secondary, onClick = onReplay)
            ZunoChip(
                label = stringResource(R.string.voice_chip_speed_slow),
                onClick = onSlowReplay,
            )
            ZunoChip(label = "Reveal text", leadingIcon = R.drawable.zuno_ic_languages, onClick = onRevealText)
        }
    }
}

/** UC-10 · Mid-lesson inline tap-a-word lookup card (does not disconnect LiveKit). */
@Composable
fun ZunoWordLookupInlineCard(
    word: String,
    result: WordLookupResult?,
    loading: Boolean,
    saved: Boolean,
    onListen: () -> Unit,
    onSlowListen: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xl)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassElevated(shape)
            .padding(horizontal = ZunoSpace.s14, vertical = ZunoSpace.s12),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val header = buildString {
                append(result?.word?.ifBlank { null } ?: word)
                result?.partOfSpeech?.takeIf { it.isNotBlank() }?.let { append(" · $it") }
            }
            Text(
                text = header,
                style = ZunoType.BodyMediumStrong,
                color = ZunoColors.TextPrimary,
                modifier = Modifier.weight(1f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6), verticalAlignment = Alignment.CenterVertically) {
                ZunoChip(
                    label = if (saved) "Saved" else "Save",
                    leadingIcon = if (saved) R.drawable.zuno_ic_t_check_circle else R.drawable.zuno_ic_bookmark,
                    selected = saved,
                    onClick = onSave,
                )
                ZunoIconButton(
                    icon = R.drawable.zuno_ic_t_x,
                    onClick = onDismiss,
                    style = ZunoIconButtonStyle.Ghost,
                    size = ZunoIconButtonSize.Small,
                    contentDescription = "Close lookup",
                )
            }
        }
        if (loading) {
            Text(
                text = "Looking up “$word”…",
                style = ZunoType.BodySmall,
                color = ZunoColors.TextSecondary,
            )
        } else if (result != null) {
            val meaningLine = buildString {
                append(result.translation.ifBlank { "Translation unavailable" })
                if (result.exampleSentence.isNotBlank()) {
                    append(" — “${result.exampleSentence}”")
                }
            }
            Text(
                text = meaningLine,
                style = ZunoType.BodySmall,
                color = ZunoColors.TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                ZunoChip(label = "Listen", leadingIcon = R.drawable.zuno_ic_volume, onClick = onListen)
                ZunoChip(
                    label = stringResource(R.string.voice_chip_speed_slow),
                    leadingIcon = R.drawable.zuno_ic_rotate_ccw_secondary,
                    onClick = onSlowListen,
                )
            }
        }
    }
}

/**
 * UC-13 · 2 · Pause Sheet (`11181:17310` / `11317:5716`) — Bottom sheet anchored to bottom when
 * tapping Back or End mid-lesson: grabber, `"Pause Lesson N?"` + circular `×` close button,
 * saved-progress body, and 2 full-width buttons (`Keep practicing` Primary, `Save & continue later` Secondary).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ZunoPauseLessonSheet(
    lessonPosition: Int,
    stageNumber: Int,
    stageLabel: String,
    onSaveAndPause: () -> Unit,
    onKeepPracticing: () -> Unit,
) {
    val sheetShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    val formattedStage = remember(stageNumber, stageLabel) {
        val raw = stageLabel.trim()
        when {
            raw.isEmpty() -> "Stage $stageNumber"
            raw.contains("·") -> {
                val left = raw.substringBefore("·").trim()
                val right = raw.substringAfter("·").trim()
                if (right.isNotEmpty()) "$left ($right)" else left
            }
            else -> raw
        }
    }

    ModalBottomSheet(
        onDismissRequest = onKeepPracticing,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.Transparent,
        scrimColor = ZunoColors.BgScrim,
        shape = sheetShape,
        dragHandle = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(sheetShape)
                .background(ZunoColors.BgElevated, sheetShape)
                .border(1.dp, ZunoColors.BorderSubtle, sheetShape)
                .navigationBarsPadding()
                .padding(
                    start = zunoLayout.screenPaddingH,
                    end = zunoLayout.screenPaddingH,
                    top = ZunoSpace.s12,
                    bottom = ZunoSpace.s24,
                ),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s14),
        ) {
            // Grabber Row (`11317:5717`)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(ZunoColors.BorderDefault),
            )
            // Header (`11317:5719`)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Pause Lesson $lessonPosition?",
                    style = ZunoType.TitleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = ZunoColors.TextPrimary,
                    modifier = Modifier.weight(1f).padding(end = ZunoSpace.s8),
                )
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(ZunoColors.SurfaceDefault)
                        .clickable(role = Role.Button, onClick = onKeepPracticing),
                    contentAlignment = Alignment.Center,
                ) {
                    ZunoIcon(
                        icon = R.drawable.zuno_ic_t_x,
                        size = 16.dp,
                        tint = ZunoColors.IconPrimary,
                    )
                }
            }
            // Body (`11317:5722`)
            Text(
                text = "Your progress is saved — you’ll resume right at $formattedStage.",
                style = ZunoType.BodySmall,
                color = ZunoColors.TextSecondary,
            )
            // Actions (`11317:5723`)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s10),
            ) {
                ZunoButton(
                    label = "Keep practicing",
                    onClick = onKeepPracticing,
                    variant = ZunoButtonVariant.Primary,
                    size = ZunoButtonSize.Large,
                    modifier = Modifier.fillMaxWidth(),
                )
                ZunoButton(
                    label = "Save & continue later",
                    onClick = onSaveAndPause,
                    variant = ZunoButtonVariant.Secondary,
                    size = ZunoButtonSize.Large,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun CoachStageHeader(left: String, right: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = left,
            style = ZunoType.LabelSmall,
            color = ZunoColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false).padding(end = ZunoSpace.s8),
        )
        if (right.isNotBlank()) {
            Text(
                text = right,
                style = ZunoType.LabelSmall,
                color = ZunoColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
internal fun ZunoCoachTilePill(
    text: String,
    stressed: Boolean,
    onClick: (() -> Unit)? = null,
    compactHorizontalPadding: Boolean = false,
) {
    val shape = RoundedCornerShape(ZunoRadius.lg)
    val baseModifier = if (stressed) {
        Modifier.zunoGlassElevated(
            shape = shape,
            fillColor = ZunoColors.SurfaceStrong,
            borderBrush = SolidColor(ZunoColors.BorderStrong),
        )
    } else {
        Modifier.zunoGlassSubtle(
            shape = shape,
            fillColor = ZunoColors.SurfaceDefault,
            borderBrush = SolidColor(ZunoColors.BorderDefault),
        )
    }
    Box(
        modifier = baseModifier
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(
                horizontal = if (compactHorizontalPadding) ZunoSpace.s10 else ZunoSpace.s12,
                vertical = ZunoSpace.s4,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = if (stressed) ZunoType.FootnoteStrong.copy(fontWeight = FontWeight.SemiBold) else ZunoType.FootnoteStrong,
            color = ZunoColors.TextPrimary,
            maxLines = 1,
        )
    }
}

@Composable
internal fun ZunoBlankCueTile(
    wordLength: Int,
    onClick: (() -> Unit)? = null,
) {
    val slotWidth = (wordLength.coerceIn(2, 7) * 10 + 28).dp
    ZunoWordPlaceholder(text = null, minWidth = slotWidth, onClick = onClick)
}

internal fun parseSyllables(raw: String): List<Pair<String, Boolean>> {
    val parts = raw.split("·").map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.isEmpty()) return emptyList()
    return parts.map { part ->
        val hasLetter = part.any { it.isLetter() }
        val isAllUpper = hasLetter && part.filter { it.isLetter() }.all { it.isUpperCase() }
        val stressed = isAllUpper && (parts.size > 1)
        part to stressed
    }
}
