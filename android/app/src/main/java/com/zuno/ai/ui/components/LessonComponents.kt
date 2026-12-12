package com.zuno.ai.ui.components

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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zuno.ai.R
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.zuno.ai.ui.theme.zunoGlassOverlay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.zuno.ai.data.AudioAlertUi
import com.zuno.ai.data.LessonCardUi
import com.zuno.ai.data.LessonStageKind
import com.zuno.ai.data.LessonStageUi
import com.zuno.ai.data.PronunciationEvalUi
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
        template.split(Regex("_{2,}|\\[\\s*\\]|…|\\.{3}"))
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
    onRemoveTokenAt: ((Int) -> Unit)? = null,
    onSlotClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    val templateBlankCount = remember(template) {
        Regex("_{2,}|\\[\\s*\\]|…|\\.{3}").findAll(template).count()
    }
    val slotCount = (if (templateBlankCount > 0) templateBlankCount else tilesCount).coerceIn(1, 6)
    val hasQuestionMark = remember(template) { template.trim().endsWith("?") }
    val stem = remember(template) {
        template.replace(Regex("_{2,}|\\[\\s*\\]|…|\\.{3}"), "").trim().trimEnd('?')
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassSubtle(shape, fillColor = ZunoColors.SurfaceDefault, borderBrush = SolidColor(ZunoColors.BorderDefault))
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
                val tok = assembledTokens.getOrNull(idx)
                ZunoWordPlaceholder(
                    text = tok,
                    minWidth = if (idx % 2 == 0) 56.dp else 88.dp,
                    onClick = if (tok != null && onRemoveTokenAt != null) {
                        { onRemoveTokenAt(idx) }
                    } else {
                        onSlotClick
                    },
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
            if (hasQuestionMark) {
                Text(
                    text = "?",
                    style = ZunoType.Headline,
                    color = ZunoColors.TextPrimary,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
            }
        }
        Text(
            text = stringResource(
                if (assembledTokens.isNotEmpty()) R.string.lesson_comp_ready_to_submit else R.string.lesson_comp_your_sentence,
            ),
            style = ZunoType.FootnoteRegular,
            color = ZunoColors.TextSecondary,
        )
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
    selectedTileIndices: MutableList<Int> = remember { mutableStateListOf() },
    onDraftChange: (String) -> Unit = {},
    onSendText: (text: String, source: String) -> Unit = { _, _ -> },
    onOpenComposer: () -> Unit = {},
    onDismissKeyboardTip: () -> Unit = {},
    onOpenKeyboardSettings: () -> Unit = {},
    languageName: String = stringResource(R.string.lesson_comp_default_target_lang),
    tutorName: String = stringResource(R.string.app_name),
) {
    val cardShape = RoundedCornerShape(ZunoRadius.xxxl)
    val shouldShowComposer = composerOpen ||
        (lessonStage.composer?.visible == true) ||
        isQuietMode ||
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
            CoachStageHeader(
                left = stringResource(R.string.lesson_comp_adaptive_helper),
                right = stringResource(R.string.lesson_comp_no_penalty),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            ) {
                ZunoChip(
                    label = stringResource(R.string.lesson_comp_type_this_turn),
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
                    label = stringResource(R.string.lesson_comp_try_speaking),
                    leadingIcon = R.drawable.zuno_ic_t_mic,
                    onClick = { onLessonAction("retry_speaking", null) },
                )
            }
            if (shouldShowComposer) {
                LessonInlineComposer(
                    value = draftText,
                    onValueChange = onDraftChange,
                    placeholder = lessonStage.composer?.placeholder?.ifBlank { null }
                        ?: stringResource(R.string.lesson_comp_reply_by_text_placeholder),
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
                if (!stressed.isNullOrBlank()) {
                    stringResource(R.string.lesson_comp_stress_syllable, stressed)
                } else {
                    stringResource(R.string.lesson_comp_try_saying_aloud)
                }
            }
            CoachStageHeader(
                left = stringResource(R.string.lesson_comp_rescue_repeat),
                right = stressHeader,
            )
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

        // UC-16 · 2 & 3 · Diacritic-tolerant diff card (only takes over Coach Card on passed diacritic tip; failed retries keep composer visible!)
        val diffEval = writingEval?.takeIf { eval -> eval.diffs.any { it.status != "ok" } }
        var showKeyboardTipStep by remember(writingEval) { mutableStateOf(false) }
        if (diffEval != null && diffEval.passed && !showKeyboardTipStep) {
            val statusRight = if (diffEval.passed) {
                stringResource(R.string.lesson_comp_score_passed, diffEval.score)
            } else {
                stringResource(R.string.home_percent, diffEval.score)
            }
            val headerLeft = stringResource(
                if (diffEval.diacriticOnly) {
                    R.string.lesson_comp_writing_diff_diacritics
                } else {
                    R.string.lesson_comp_writing_diff_review
                },
            )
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
                    label = stringResource(R.string.lesson_comp_next_arrow),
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
            CoachStageHeader(
                left = stringResource(R.string.lesson_comp_tip_faster_typing),
                right = stringResource(R.string.lesson_comp_one_time_tip),
            )
            Text(
                text = stringResource(R.string.lesson_comp_keyboard_tip_body, languageName),
                style = ZunoType.FootnoteRegular,
                color = ZunoColors.TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                ZunoChip(label = stringResource(R.string.common_got_it), selected = true, onClick = {
                    showKeyboardTipStep = false
                    onDismissKeyboardTip()
                    onLessonAction("next_step", null)
                })
                ZunoChip(label = stringResource(R.string.lesson_comp_how_to_add), onClick = {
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
                        text = stringResource(
                            if (isQuietMode) {
                                R.string.lesson_comp_up_next_type
                            } else {
                                R.string.lesson_comp_up_next_repeat_or_type
                            },
                        ),
                        style = ZunoType.FootnoteRegular,
                        color = ZunoColors.TextTertiary,
                    )
                }
            }

            LessonStageKind.ShadowDrill -> {
                val card = lessonStage.card as? LessonCardUi.TeachCard
                val headerLeft = if (isQuietMode) {
                    stringResource(R.string.lesson_comp_quiet_mode_active)
                } else {
                    "${lessonStage.pill.role} · ${lessonStage.pill.goal}".trim(' ', '·')
                }
                val headerRight = if (isQuietMode) {
                    stringResource(R.string.lesson_comp_tutor_speaks_aloud, tutorName)
                } else {
                    pronunciationEval?.feedbackText ?: lessonStage.pill.contextNote.ifBlank {
                        stringResource(R.string.lesson_comp_say_aloud_or_tap_chunk)
                    }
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
                            label = stringResource(R.string.lesson_comp_next_arrow),
                            selected = true,
                            onClick = { onLessonAction("next_step", null) },
                        )
                    }
                }
            }

            LessonStageKind.Dictation -> {
                val card = lessonStage.card as? LessonCardUi.DictationCard
                val headerLeft = "${lessonStage.pill.role} · ${lessonStage.pill.goal}".trim(' ', '·')
                val headerRight = if (draftText.isNotBlank()) {
                    stringResource(R.string.lesson_comp_tap_send)
                } else {
                    lessonStage.pill.contextNote.ifBlank { stringResource(R.string.lesson_comp_exact_spelling) }
                }
                CoachStageHeader(left = headerLeft, right = headerRight)
                LessonInlineComposer(
                    value = draftText,
                    onValueChange = onDraftChange,
                    placeholder = card?.placeholder?.ifBlank { null }
                        ?: stringResource(R.string.lesson_comp_dictation_placeholder),
                    autoFocus = true,
                    focusRequestKey = composerFocusKey,
                    onSend = { onSendText(draftText, "typed") },
                )
            }

            LessonStageKind.ListeningCheck -> {
                val card = lessonStage.card as? LessonCardUi.ListeningCheckCard
                val headerLeft = "${lessonStage.pill.role} · ${lessonStage.pill.goal}".trim(' ', '·')
                val headerRight = if (draftText.isNotBlank()) {
                    stringResource(R.string.lesson_comp_tap_send)
                } else {
                    lessonStage.pill.contextNote.ifBlank { stringResource(R.string.lesson_comp_from_audio) }
                }
                CoachStageHeader(left = headerLeft, right = headerRight)
                Row(horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                    ZunoChip(
                        label = stringResource(R.string.lesson_comp_replay_clip),
                        leadingIcon = R.drawable.zuno_ic_volume,
                        onClick = { onLessonAction("listen_normal", null) },
                    )
                }
                LessonInlineComposer(
                    value = draftText,
                    onValueChange = onDraftChange,
                    placeholder = card?.placeholder?.ifBlank { null }
                        ?: stringResource(R.string.lesson_comp_listening_placeholder),
                    autoFocus = lessonStage.composer?.autoFocus == true,
                    focusRequestKey = composerFocusKey,
                    onSend = { onSendText(draftText, "typed") },
                )
            }

            LessonStageKind.LockIn -> {
                val card = lessonStage.card as? LessonCardUi.LockInCard
                val headerLeft = "${lessonStage.pill.role} · ${lessonStage.pill.goal}".trim(' ', '·')
                val headerRight = stringResource(
                    if (draftText.isNotBlank()) R.string.lesson_comp_tap_send else R.string.lesson_comp_from_memory,
                )
                CoachStageHeader(left = headerLeft, right = headerRight)
                Row(horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
                    ZunoChip(
                        label = stringResource(R.string.lesson_comp_hear_word),
                        leadingIcon = R.drawable.zuno_ic_volume,
                        onClick = { onLessonAction("listen_normal", null) },
                    )
                }
                LessonInlineComposer(
                    value = draftText,
                    onValueChange = onDraftChange,
                    placeholder = card?.placeholder?.ifBlank { null }
                        ?: stringResource(R.string.lesson_comp_lockin_placeholder),
                    autoFocus = lessonStage.composer?.autoFocus == true,
                    focusRequestKey = composerFocusKey,
                    onSend = { onSendText(draftText, "typed") },
                )
            }

            LessonStageKind.BuildingBlocks, LessonStageKind.RegisterRewrite -> {
                val headerLeft = "${lessonStage.pill.role} · ${lessonStage.pill.goal}".trim(' ', '·')
                when (val card = lessonStage.card) {
                    is LessonCardUi.ClozeCard -> {
                        val hasSelection = draftText.isNotBlank()
                        val headerRight = if (hasSelection) {
                            stringResource(R.string.lesson_comp_selected)
                        } else {
                            lessonStage.pill.contextNote.ifBlank { stringResource(R.string.lesson_comp_speak_or_type) }
                        }
                        CoachStageHeader(left = headerLeft, right = headerRight)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                        ) {
                            card.options.forEach { option ->
                                val isSelected = draftText.trim().equals(option.trim(), ignoreCase = true)
                                ZunoChip(
                                    label = option,
                                    selected = isSelected,
                                    onClick = { onDraftChange(option) },
                                    modifier = if (hasSelection && !isSelected) Modifier.alpha(0.72f) else Modifier,
                                )
                            }
                        }
                        if (hasSelection && !shouldShowComposer) {
                            ZunoButton(
                                label = stringResource(R.string.lesson_comp_check),
                                onClick = { onSendText(draftText, "cloze") },
                                variant = ZunoButtonVariant.Primary,
                                size = ZunoButtonSize.Small,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    is LessonCardUi.WordOrderCard -> {
                        val remainingCount = (card.tiles.size - selectedTileIndices.size).coerceAtLeast(0)
                        val headerRight = if (remainingCount == 0 && selectedTileIndices.isNotEmpty()) {
                            stringResource(R.string.lesson_comp_complete)
                        } else {
                            pluralStringResource(R.plurals.lesson_comp_tiles_left, remainingCount, remainingCount)
                        }
                        CoachStageHeader(left = headerLeft, right = headerRight)
                        val stemPrefix = remember(card.template) {
                            card.template.replace(Regex("_{2,}|\\[\\s*\\]|…|\\.{3}"), "").trim().trimEnd('?', '!', '.')
                        }
                        val hasQuestionMark = card.template.trim().endsWith("?")
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                        ) {
                            card.tiles.forEachIndexed { idx, tile ->
                                val picked = idx in selectedTileIndices
                                ZunoChip(
                                    label = tile,
                                    selected = false,
                                    onClick = {
                                        if (picked) {
                                            selectedTileIndices.remove(idx)
                                        } else {
                                            selectedTileIndices.add(idx)
                                        }
                                    },
                                    modifier = if (picked) Modifier.alpha(0.35f) else Modifier,
                                )
                            }
                        }
                        if (selectedTileIndices.isNotEmpty() && !shouldShowComposer) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                ZunoButton(
                                    label = stringResource(R.string.lesson_comp_undo),
                                    onClick = {
                                        if (selectedTileIndices.isNotEmpty()) {
                                            selectedTileIndices.removeAt(selectedTileIndices.lastIndex)
                                        }
                                    },
                                    variant = ZunoButtonVariant.Secondary,
                                    size = ZunoButtonSize.Small,
                                )
                                ZunoButton(
                                    label = stringResource(R.string.lesson_comp_check),
                                    onClick = {
                                        val assembled = selectedTileIndices
                                            .mapNotNull { i -> card.tiles.getOrNull(i) }
                                            .joinToString(" ")
                                        val full = when {
                                            assembled.isEmpty() -> ""
                                            stemPrefix.isNotEmpty() -> {
                                                val joined = "$stemPrefix $assembled".trim()
                                                if (hasQuestionMark && !joined.endsWith("?")) "$joined?" else joined
                                            }
                                            else -> assembled
                                        }
                                        if (full.isNotBlank()) {
                                            onSendText(full, "tile")
                                        }
                                    },
                                    variant = ZunoButtonVariant.Primary,
                                    size = ZunoButtonSize.Small,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    is LessonCardUi.RegisterRewriteCard -> {
                        val headerRight = if (draftText.isNotBlank()) {
                            stringResource(R.string.lesson_comp_ready)
                        } else {
                            lessonStage.pill.contextNote.ifBlank { stringResource(R.string.lesson_comp_add_opener) }
                        }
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
                        val headerRight = if (draftText.isNotBlank()) {
                            stringResource(R.string.lesson_comp_ready)
                        } else {
                            lessonStage.pill.contextNote.ifBlank { stringResource(R.string.lesson_comp_say_aloud) }
                        }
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
                                        text = stringResource(R.string.lesson_comp_pattern_prefix, patternParts.first().trim()),
                                        style = ZunoType.BodySmall,
                                        color = ZunoColors.TextSecondary,
                                        modifier = Modifier.align(Alignment.CenterVertically),
                                    )
                                    patternParts.drop(1).forEach { tail ->
                                        ZunoWordPlaceholder(
                                            text = card.newWord.takeIf { it.isNotBlank() },
                                            minWidth = 76.dp,
                                            onClick = if (card.newWord.isNotBlank()) {
                                                { onLessonAction("play_chunk", card.newWord) }
                                            } else {
                                                onOpenComposer
                                            },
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
                                    text = stringResource(R.string.lesson_comp_pattern_full, card.stemHint),
                                    style = ZunoType.BodySmall,
                                    color = ZunoColors.TextSecondary,
                                )
                            }
                        }
                        if (card.newWord.isNotBlank()) {
                            val label = if (card.meaning.isNotBlank()) {
                                stringResource(R.string.lesson_comp_new_word_meaning, card.newWord, card.meaning)
                            } else {
                                card.newWord
                            }
                            ZunoChip(
                                label = label,
                                leadingIcon = R.drawable.zuno_ic_volume,
                                onClick = { onLessonAction("play_chunk", card.newWord) },
                            )
                        }
                    }

                    else -> {
                        val headerRight = if (draftText.isNotBlank()) {
                            stringResource(R.string.lesson_comp_ready)
                        } else {
                            lessonStage.pill.contextNote.ifBlank { stringResource(R.string.lesson_comp_speak_or_type) }
                        }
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
                                label = stringResource(R.string.aifriend_voice_note_say, shortFix),
                                leadingIcon = R.drawable.zuno_ic_t_mic,
                                onClick = { onLessonAction("retry_speaking", null) },
                            )
                        }
                        ZunoChip(
                            label = stringResource(R.string.lesson_comp_listen_model),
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
                    text = stringResource(R.string.lesson_comp_recall_parts_prompt, lengths.size),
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
                        val cleanFirst = firstWord.removePrefix("Start with:").trim()
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                            modifier = Modifier.alpha(pulseAlpha),
                        ) {
                            ZunoCoachTilePill(text = cleanFirst, stressed = true)
                            lengths.drop(1).take(5).forEach { len ->
                                ZunoBlankCueTile(
                                    wordLength = len,
                                    modifier = Modifier.align(Alignment.CenterVertically),
                                )
                            }
                            if (!shouldShowComposer) {
                                ZunoChip(
                                    label = stringResource(R.string.lesson_comp_type_answer),
                                    leadingIcon = R.drawable.zuno_ic_keyboard,
                                    onClick = onOpenComposer,
                                )
                            }
                        }
                    }
                    else -> {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                        ) {
                            lengths.take(5).forEach { len ->
                                ZunoBlankCueTile(
                                    wordLength = len,
                                    modifier = Modifier.align(Alignment.CenterVertically),
                                )
                            }
                            if (!shouldShowComposer) {
                                ZunoChip(
                                    label = stringResource(R.string.lesson_comp_type_answer),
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

                if (isQuietMode) {
                    CoachStageHeader(
                        left = stringResource(R.string.lesson_comp_quiet_mode_active),
                        right = stringResource(R.string.lesson_comp_tutor_speaks_aloud, tutorName),
                    )
                    val suggestions = lessonStage.quickReplies.ifEmpty {
                        goals.mapNotNull { it.samplePhrase.takeIf(String::isNotBlank) }.take(2)
                    }
                    if (suggestions.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            suggestions.forEach { reply ->
                                ZunoChip(
                                    label = reply,
                                    onClick = { onDraftChange(reply) },
                                )
                            }
                        }
                    }
                } else {
                    CoachStageHeader(
                        left = stringResource(
                            R.string.lesson_comp_roleplay_goal_progress,
                            defaultGoalIdx + 1,
                            goals.size.coerceAtLeast(1),
                        ),
                        right = if (draftText.isNotBlank()) {
                            stringResource(R.string.lesson_comp_ready)
                        } else {
                            lessonStage.pill.contextNote.ifBlank { stringResource(R.string.lesson_comp_speak_in_character) }
                        },
                    )
                    if (goals.isNotEmpty()) {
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
                        }
                        val activeGoal = goals.getOrNull(selectedTab)
                        if (activeGoal != null && activeGoal.description.isNotBlank()) {
                            Text(
                                text = activeGoal.description,
                                style = ZunoType.FootnoteRegular,
                                color = ZunoColors.TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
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
                ?: stringResource(
                    if (isQuietMode) {
                        R.string.lesson_comp_quiet_reply_placeholder
                    } else {
                        R.string.lesson_comp_type_reply_placeholder
                    },
                )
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
            ZunoChip(label = stringResource(R.string.voice_chip_replay), leadingIcon = R.drawable.zuno_ic_rotate_ccw_secondary, onClick = onReplay)
            ZunoChip(
                label = stringResource(R.string.voice_chip_speed_slow),
                onClick = onSlowReplay,
            )
            ZunoChip(label = stringResource(R.string.lesson_comp_reveal_text), leadingIcon = R.drawable.zuno_ic_languages, onClick = onRevealText)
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
                    label = stringResource(if (saved) R.string.aifriend_saved else R.string.aifriend_save_short),
                    leadingIcon = if (saved) R.drawable.zuno_ic_t_check_circle else R.drawable.zuno_ic_bookmark,
                    selected = saved,
                    onClick = onSave,
                )
                ZunoIconButton(
                    icon = R.drawable.zuno_ic_t_x,
                    onClick = onDismiss,
                    style = ZunoIconButtonStyle.Ghost,
                    size = ZunoIconButtonSize.Small,
                    contentDescription = stringResource(R.string.cd_close_lookup),
                )
            }
        }
        if (loading) {
            Text(
                text = stringResource(R.string.aifriend_lookup_loading, word),
                style = ZunoType.BodySmall,
                color = ZunoColors.TextSecondary,
            )
        } else if (result != null) {
            val unavailableText = stringResource(R.string.lesson_comp_translation_unavailable)
            val meaningLine = buildString {
                append(result.translation.ifBlank { unavailableText })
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
                ZunoChip(label = stringResource(R.string.chat_action_listen), leadingIcon = R.drawable.zuno_ic_volume, onClick = onListen)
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
 * UC-13 · 2 · Lesson Paused Modal (`11181:17310`) — Centered glass modal shown when swiping back,
 * tapping `←`, or tapping `End` during a live lesson. Tapping outside or pressing Back resumes
 * safely (`onContinue`); `Exit lesson` resets and leaves the lesson.
 */
@Composable
fun ZunoPauseLessonModal(
    stageNumber: Int,
    totalStages: Int,
    onContinue: () -> Unit,
    onExitLesson: () -> Unit,
) {
    val dialogShape = RoundedCornerShape(ZunoRadius.xxl)
    Dialog(
        onDismissRequest = onContinue,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = zunoLayout.modalPaddingH)
                .fillMaxWidth()
                .zunoGlassOverlay(dialogShape, shadowElevation = 14.dp)
                .padding(
                    start = zunoLayout.modalPaddingH,
                    end = zunoLayout.modalPaddingH,
                    top = ZunoSpace.s24,
                    bottom = ZunoSpace.s20,
                ),
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s20),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8)) {
                Text(
                    text = stringResource(R.string.lesson_comp_paused_title),
                    style = ZunoType.Headline,
                    color = ZunoColors.TextPrimary,
                )
                Text(
                    text = stringResource(R.string.lesson_comp_paused_body, stageNumber, totalStages),
                    style = ZunoType.BodyMedium,
                    color = ZunoColors.TextSecondary,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8, Alignment.End),
            ) {
                ZunoButton(
                    label = stringResource(R.string.lesson_comp_exit_lesson),
                    onClick = onExitLesson,
                    variant = ZunoButtonVariant.Secondary,
                    size = ZunoButtonSize.Medium,
                )
                ZunoButton(
                    label = stringResource(R.string.lesson_comp_continue),
                    onClick = onContinue,
                    variant = ZunoButtonVariant.Primary,
                    size = ZunoButtonSize.Medium,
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
    modifier: Modifier = Modifier,
) {
    val slotWidth = (wordLength.coerceIn(2, 7) * 7 + 14).dp
    Box(
        modifier = modifier
            .width(slotWidth)
            .height(2.dp)
            .clip(CircleShape)
            .background(ZunoColors.BorderStrong),
    )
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
