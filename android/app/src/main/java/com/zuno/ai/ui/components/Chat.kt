package com.zuno.ai.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.data.TypingHintAnnotation
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoGlassHairline
import com.zuno.ai.ui.theme.ZunoGlassHairlineBrush
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoGlassElevated
import com.zuno.ai.ui.theme.zunoGlassSubtle

/** User message — right-aligned, tail bottom-right. */
@Composable
fun ZunoUserBubble(
    message: String,
    modifier: Modifier = Modifier,
    showSender: Boolean = true,
    senderLabel: String = stringResource(R.string.chat_sender_you),
) {
    val shape = RoundedCornerShape(
        topStart = ZunoRadius.xl,
        topEnd = ZunoRadius.xl,
        bottomEnd = ZunoRadius.xs,
        bottomStart = ZunoRadius.xl,
    )
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
    ) {
        if (showSender) {
            Text(senderLabel, style = ZunoType.Micro, color = ZunoColors.TextTertiary)
        }
        Box(
            modifier = Modifier
                .zunoGlassElevated(
                    shape,
                    fillColor = ZunoColors.SurfaceStrong,
                    borderBrush = SolidColor(ZunoColors.BorderSubtle),
                )
                .padding(horizontal = ZunoSpace.s16, vertical = ZunoSpace.s12),
        ) {
            Text(
                message,
                style = ZunoType.BodyMedium,
                color = ZunoColors.TextPrimary,
                modifier = Modifier.widthIn(max = 264.dp),
            )
        }
    }
}

/** Flexible action chip descriptor for multi-action assistant bubbles (e.g. Topic Session 3-chip rows). */
data class BubbleActionChip(
    val label: String,
    @param:androidx.annotation.DrawableRes val icon: Int? = null,
    val selected: Boolean = false,
    val onClick: () -> Unit,
)

/** Assistant message — full-width glass card with optional translation, glossary and quick actions. */
@Composable
fun ZunoAssistantBubble(
    message: String,
    modifier: Modifier = Modifier,
    translation: String? = null,
    glossary: List<String> = emptyList(),
    showSender: Boolean = true,
    senderLabel: String = "ZunoAI",
    onListen: (() -> Unit)? = null,
    onListenSlow: (() -> Unit)? = null,
    onTranslate: (() -> Unit)? = null,
    translateSelected: Boolean = false,
    translateLoading: Boolean = false,
    onExplain: (() -> Unit)? = null,
    onListenGlossary: ((String) -> Unit)? = null,
    onSaveGlossary: ((String) -> Unit)? = null,
    listenLabel: String = stringResource(R.string.chat_action_listen),
    listenIcon: Int = R.drawable.zuno_ic_volume,
    listenSlowLabel: String = stringResource(R.string.voice_chip_speed_slow),
    translateLabel: String = stringResource(R.string.aifriend_action_translate),
    explainLabel: String = stringResource(R.string.aifriend_action_explain),
    explainIcon: Int = R.drawable.zuno_ic_sparkles,
    extraActions: List<BubbleActionChip> = emptyList(),
    contextNote: String? = null,
    contextNoteAboveSender: Boolean = false,
    onContextClick: (() -> Unit)? = null,
    onWordTap: ((String) -> Unit)? = null,
    onWordTapWithRange: ((String, IntRange) -> Unit)? = null,
    highlightedWordRange: IntRange? = null,
    belowBubbleContent: (@Composable () -> Unit)? = null,
) {
    val shape = RoundedCornerShape(
        topStart = ZunoRadius.xs,
        topEnd = ZunoRadius.xl,
        bottomEnd = ZunoRadius.xl,
        bottomStart = ZunoRadius.xl,
    )
    val wordTapEnabled = onWordTap != null || onWordTapWithRange != null
    val displayText = remember(message, highlightedWordRange) {
        val range = highlightedWordRange
        if (range != null && range.first >= 0 && range.last < message.length && range.first <= range.last) {
            buildAnnotatedString {
                append(message.substring(0, range.first))
                withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) {
                    append(message.substring(range.first, range.last + 1))
                }
                if (range.last + 1 < message.length) {
                    append(message.substring(range.last + 1))
                }
            }
        } else {
            null
        }
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        ) {
            if (contextNoteAboveSender && !contextNote.isNullOrBlank()) {
                ZunoContextStatus(contextNote, onClick = onContextClick)
            }
            if (showSender) {
                Text(senderLabel, style = ZunoType.Micro, color = ZunoColors.TextTertiary)
            }
            if (!contextNoteAboveSender && !contextNote.isNullOrBlank()) {
                ZunoContextStatus(contextNote, onClick = onContextClick)
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .zunoGlassSubtle(shape, borderBrush = SolidColor(ZunoColors.BorderDefault))
                    .padding(ZunoSpace.s16),
                verticalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
            ) {
                if (wordTapEnabled) {
                    var layoutResult by remember(message) { mutableStateOf<TextLayoutResult?>(null) }
                    val tapModifier = Modifier.pointerInput(message, onWordTap, onWordTapWithRange) {
                        detectTapGestures { offset ->
                            val layout = layoutResult ?: return@detectTapGestures
                            val charIdx = layout.getOffsetForPosition(offset)
                            val hit = extractWordWithRangeAtOffset(message, charIdx) ?: return@detectTapGestures
                            onWordTapWithRange?.invoke(hit.first, hit.second)
                            onWordTap?.invoke(hit.first)
                        }
                    }
                    if (displayText != null) {
                        Text(
                            text = displayText,
                            style = ZunoType.BodyMedium,
                            color = ZunoColors.TextPrimary,
                            onTextLayout = { layoutResult = it },
                            modifier = tapModifier,
                        )
                    } else {
                        Text(
                            text = message,
                            style = ZunoType.BodyMedium,
                            color = ZunoColors.TextPrimary,
                            onTextLayout = { layoutResult = it },
                            modifier = tapModifier,
                        )
                    }
                } else {
                    Text(message, style = ZunoType.BodyMedium, color = ZunoColors.TextPrimary)
                }
                if (!translation.isNullOrBlank()) {
                    ZunoGlassHairline()
                    Text(translation, style = ZunoType.BodySmall, color = ZunoColors.TextSecondary)
                }
                if (glossary.isNotEmpty()) {
                    val glossaryShape = RoundedCornerShape(ZunoRadius.md)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .zunoGlassSubtle(glossaryShape)
                            .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s8),
                        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                    ) {
                        glossary.forEach { entry ->
                            val headPhrase = entry.substringBefore("—").substringBefore(" - ").trim()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .then(
                                        if (onListenGlossary != null && headPhrase.isNotBlank()) {
                                            Modifier.clickable(role = Role.Button) { onListenGlossary(headPhrase) }
                                        } else {
                                            Modifier
                                        },
                                    ),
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
                                if (onSaveGlossary != null) {
                                    Text(
                                        text = stringResource(R.string.chat_glossary_save),
                                        style = ZunoType.Micro,
                                        color = ZunoColors.TextPrimary,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(ZunoColors.SurfaceDefault)
                                            .border(1.dp, ZunoColors.BorderDefault, CircleShape)
                                            .clickable(role = Role.Button) { onSaveGlossary(entry) }
                                            .padding(horizontal = ZunoSpace.s8, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        belowBubbleContent?.invoke()
        if (onListen != null || onListenSlow != null || onTranslate != null || onExplain != null || extraActions.isNotEmpty()) {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                onListen?.let { ZunoChip(listenLabel, it, leadingIcon = listenIcon) }
                onListenSlow?.let { ZunoChip(listenSlowLabel, it, leadingIcon = R.drawable.zuno_ic_rotate_ccw_secondary) }
                onTranslate?.let {
                    ZunoChip(
                        label = if (translateLoading) stringResource(R.string.aifriend_action_translating) else translateLabel,
                        onClick = { if (!translateLoading) it() },
                        leadingIcon = R.drawable.zuno_ic_languages,
                        selected = translateSelected || translateLoading,
                    )
                }
                onExplain?.let { ZunoChip(explainLabel, it, leadingIcon = explainIcon) }
                extraActions.forEach { chip ->
                    ZunoChip(
                        label = chip.label,
                        onClick = chip.onClick,
                        leadingIcon = chip.icon,
                        selected = chip.selected,
                    )
                }
            }
        }
    }
}

/** Extracts the clean Unicode word and its inclusive character range under [offset]. */
internal fun extractWordWithRangeAtOffset(text: String, offset: Int): Pair<String, IntRange>? {
    if (text.isEmpty()) return null
    val idx = offset.coerceIn(0, text.lastIndex)
    if (!text[idx].isLetter()) return null
    var start = idx
    while (start > 0 && (text[start - 1].isLetter() || text[start - 1] == '\'' || text[start - 1] == '’' || text[start - 1] == '-')) {
        start--
    }
    var end = idx + 1
    while (end < text.length && (text[end].isLetter() || text[end] == '\'' || text[end] == '’' || text[end] == '-')) {
        end++
    }
    while (start < end && (text[start] == '\'' || text[start] == '’' || text[start] == '-')) start++
    while (end > start && (text[end - 1] == '\'' || text[end - 1] == '’' || text[end - 1] == '-')) end--
    if (start >= end) return null
    return text.substring(start, end) to (start until end)
}

/** Extracts the clean Unicode word under [offset] for mid-lesson tap-a-word lookup (UC-10). */
internal fun extractWordAtOffset(text: String, offset: Int): String? =
    extractWordWithRangeAtOffset(text, offset)?.first

/** Inline AI feedback under a user message (grammar, pronunciation, error rule, audio warning). */
@Composable
fun ZunoFeedbackPill(
    text: String,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = false,
    tone: String = "positive",
) {
    val shape = RoundedCornerShape(ZunoRadius.md)
    val isAlert = tone == "warning" || tone == "tip"
    Row(
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .zunoGlassSubtle(shape, borderBrush = SolidColor(ZunoColors.BorderSubtle))
            .padding(start = ZunoSpace.s10, end = ZunoSpace.s12, top = ZunoSpace.s8, bottom = ZunoSpace.s8),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        verticalAlignment = Alignment.Top,
    ) {
        if (isAlert) {
            ZunoIcon(
                icon = R.drawable.zuno_ic_t_alert_circle,
                size = 14.dp,
                tint = ZunoColors.IconSecondary,
                modifier = Modifier.padding(top = 1.dp),
            )
        } else {
            ZunoIcon(R.drawable.zuno_ic_check_feedback, 14.dp, Modifier.padding(top = 1.dp))
        }
        Text(
            text,
            style = ZunoType.FootnoteStrong,
            color = ZunoColors.TextSecondary,
            modifier = if (fillWidth) Modifier.weight(1f) else Modifier.widthIn(max = 306.dp),
        )
    }
}

/**
 * Bottom input card: optional pending [attachments], a multi-line text area, then a toolbar with
 * attach (+) and voice mode — or send once there is text or an attachment ([sendEnabled] dims it).
 */
@Composable
fun ZunoComposer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    onAttach: () -> Unit,
    onVoice: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Ask me anything",
    focusRequester: FocusRequester? = null,
    showAttach: Boolean = true,
    enabled: Boolean = true,
    attachments: (@Composable RowScope.() -> Unit)? = null,
    sendEnabled: Boolean = true,
    leadingToolbarContent: (@Composable RowScope.() -> Unit)? = null,
    keepVoiceButtonWithSend: Boolean = false,
    inverseSendButton: Boolean = false,
    typingAnnotations: List<TypingHintAnnotation> = emptyList(),
    activeAnnotation: TypingHintAnnotation? = null,
    onAnnotationSelected: ((TypingHintAnnotation?) -> Unit)? = null,
) {
    val shape = RoundedCornerShape(ZunoRadius.xxl)
    var fieldValue by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    if (fieldValue.text != value) {
        val clampedCursor = fieldValue.selection.end.coerceIn(0, value.length)
        fieldValue = fieldValue.copy(text = value, selection = TextRange(clampedCursor))
    }

    val markBg = ZunoColors.SurfaceStronger
    val activeBg = ZunoColors.BorderStrong
    val markColor = ZunoColors.TextPrimary
    val visualTransformation = remember(typingAnnotations, activeAnnotation, markBg, activeBg, markColor) {
        if (typingAnnotations.isEmpty()) {
            VisualTransformation.None
        } else {
            VisualTransformation { text ->
                val raw = text.text
                val styled = buildAnnotatedString {
                    append(raw)
                    typingAnnotations.forEach { ann ->
                        if (ann.start >= 0 && ann.end <= raw.length && ann.start < ann.end) {
                            val isSelected = activeAnnotation == ann
                            addStyle(
                                style = SpanStyle(
                                    color = markColor,
                                    background = if (isSelected) activeBg else markBg.copy(alpha = 0.55f),
                                    textDecoration = TextDecoration.Underline,
                                ),
                                start = ann.start,
                                end = ann.end,
                            )
                        }
                    }
                }
                TransformedText(styled, OffsetMapping.Identity)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .zunoGlassElevated(
                shape,
                fillColor = ZunoColors.SurfaceStrong,
                borderBrush = null,
            )
            .padding(
                start = ZunoSpace.s8,
                end = ZunoSpace.s8,
                top = if (attachments != null) ZunoSpace.s12 else ZunoSpace.s16,
                bottom = ZunoSpace.s8,
            ),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
    ) {
        if (attachments != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = ZunoSpace.s4),
                horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
                content = attachments,
            )
        }
        BasicTextField(
            value = fieldValue,
            onValueChange = { next ->
                val textChanged = next.text != fieldValue.text
                fieldValue = next
                if (textChanged) {
                    onValueChange(next.text)
                }
                if (onAnnotationSelected != null && typingAnnotations.isNotEmpty() && !textChanged) {
                    val cursor = next.selection.start
                    val hit = typingAnnotations.firstOrNull { cursor in it.start..it.end }
                    onAnnotationSelected(hit)
                }
            },
            enabled = enabled,
            maxLines = 6,
            textStyle = ZunoType.BodyLarge.copy(color = ZunoColors.TextPrimary),
            cursorBrush = SolidColor(ZunoColors.TextPrimary),
            visualTransformation = visualTransformation,
            keyboardOptions = LearnerKeyboard,
            keyboardActions = KeyboardActions(onSend = { onSend() }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ZunoSpace.s12, vertical = ZunoSpace.s4)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        EllipsizedText(placeholder, ZunoType.BodyLarge, ZunoColors.TextPlaceholder)
                    }
                    inner()
                }
            },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showAttach) {
                ZunoIconButton(
                    icon = R.drawable.zuno_ic_plus,
                    onClick = onAttach,
                    iconSize = 20.dp,
                    contentDescription = "Attach",
                )
            }
            leadingToolbarContent?.invoke(this)
            Spacer(Modifier.weight(1f))
            val hasInput = value.isNotBlank() || attachments != null
            if (hasInput) {
                if (keepVoiceButtonWithSend) {
                    ZunoIconButton(
                        icon = R.drawable.zuno_ic_t_audio_lines,
                        onClick = onVoice,
                        style = ZunoIconButtonStyle.Ghost,
                        size = ZunoIconButtonSize.Medium,
                        tint = ZunoColors.IconPrimary,
                        contentDescription = "Voice mode",
                    )
                }
                val canSend = enabled && sendEnabled
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .alpha(if (canSend) 1f else 0.4f)
                        .then(
                            if (inverseSendButton) {
                                Modifier
                                    .clip(CircleShape)
                                    .background(ZunoColors.SurfaceInverse, CircleShape)
                            } else {
                                Modifier.zunoGlassElevated(
                                    CircleShape,
                                    fillColor = ZunoColors.SurfaceStronger,
                                    borderBrush = SolidColor(ZunoColors.BorderDefault),
                                )
                            },
                        )
                        .clickable(enabled = canSend, role = Role.Button, onClick = onSend),
                    contentAlignment = Alignment.Center,
                ) {
                    ZunoIcon(
                        icon = if (inverseSendButton) R.drawable.zuno_ic_arrow_up_inverse else R.drawable.zuno_ic_arrow_up,
                        size = 20.dp,
                        tint = if (inverseSendButton) ZunoColors.IconOnInverse else ZunoColors.IconPrimary,
                        contentDescription = "Send",
                    )
                }
            } else {
                ZunoIconButton(
                    icon = R.drawable.zuno_ic_t_audio_lines,
                    onClick = onVoice,
                    style = ZunoIconButtonStyle.Strong,
                    size = ZunoIconButtonSize.Medium,
                    tint = ZunoColors.IconPrimary,
                    contentDescription = "Voice mode",
                )
            }
        }
    }
}

/** Assistant placeholder while the tutor is composing a reply (`2021:1526` Typing Indicator). */
@Composable
fun ZunoTypingBubble(
    modifier: Modifier = Modifier,
    senderLabel: String = "ZunoAI",
) {
    val shape = RoundedCornerShape(
        topStart = ZunoRadius.xs,
        topEnd = ZunoRadius.xl,
        bottomEnd = ZunoRadius.xl,
        bottomStart = ZunoRadius.xl,
    )
    val transition = rememberInfiniteTransition(label = "typing")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Restart),
        label = "typingPhase",
    )
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ZunoSpace.s6)) {
        Text(senderLabel, style = ZunoType.Micro, color = ZunoColors.TextTertiary)
        Row(
            modifier = Modifier
                .zunoGlassSubtle(shape)
                .padding(horizontal = ZunoSpace.s16, vertical = ZunoSpace.s14),
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(3) { idx ->
                val dist = kotlin.math.abs(phase - idx).coerceAtMost(1f)
                val dotAlpha = 0.35f + 0.60f * (1f - dist)
                Box(
                    Modifier
                        .size(6.dp)
                        .alpha(dotAlpha)
                        .clip(CircleShape)
                        .background(ZunoColors.TextPrimary),
                )
            }
        }
    }
}

/** "New Free Talk · Just now" divider at the top of a conversation. */
@Composable
fun ZunoSessionStart(label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().height(20.dp),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(ZunoGlassHairlineBrush))
        Text(label, style = ZunoType.FootnoteRegular, color = ZunoColors.TextTertiary)
        Box(Modifier.weight(1f).height(1.dp).background(ZunoGlassHairlineBrush))
    }
}
