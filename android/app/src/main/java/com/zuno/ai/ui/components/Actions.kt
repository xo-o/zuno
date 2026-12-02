package com.zuno.ai.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoGlassHairlineBrush
import com.zuno.ai.ui.theme.ZunoRadius
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoGlassElevated
import com.zuno.ai.ui.theme.zunoGlassSubtle

/**
 * Draws a design asset with the colors baked into the Figma export. Pass [tint] for the white
 * `zuno_ic_t_*` glyphs, which are meant to be recolored with an icon/text token.
 */
@Composable
fun ZunoIcon(
    @DrawableRes icon: Int,
    size: Dp,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    tint: Color? = null,
) {
    Image(
        painter = painterResource(icon),
        contentDescription = contentDescription,
        modifier = modifier.size(size),
        colorFilter = tint?.let { ColorFilter.tint(it) },
    )
}

enum class ZunoButtonVariant { Primary, Secondary, Ghost, Danger }

enum class ZunoButtonSize(val height: Dp, val horizontalPadding: Dp, val gap: Dp, val iconSize: Dp) {
    Large(52.dp, ZunoSpace.s24, ZunoSpace.s8, 20.dp),
    Medium(44.dp, ZunoSpace.s20, ZunoSpace.s8, 18.dp),
    Small(36.dp, ZunoSpace.s16, ZunoSpace.s6, 16.dp),
}

/** Pill button. Primary = main CTA, Secondary = alternative action, Ghost = low emphasis. */
@Composable
fun ZunoButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: ZunoButtonVariant = ZunoButtonVariant.Primary,
    size: ZunoButtonSize = ZunoButtonSize.Large,
    enabled: Boolean = true,
    @DrawableRes leadingIcon: Int? = null,
    leadingIconTint: Color? = null,
    @DrawableRes trailingIcon: Int? = null,
    trailingIconTint: Color? = null,
    loading: Boolean = false,
) {
    val shape = CircleShape
    val contentColor = if (variant == ZunoButtonVariant.Primary) ZunoColors.TextOnInverse else ZunoColors.TextPrimary
    val textStyle = if (size == ZunoButtonSize.Small) ZunoType.LabelSmall else ZunoType.LabelLarge
    val surfaceModifier = when (variant) {
        ZunoButtonVariant.Primary -> Modifier.clip(shape).background(ZunoColors.SurfaceInverse)
        ZunoButtonVariant.Secondary -> Modifier.zunoGlassSubtle(shape, borderBrush = SolidColor(ZunoColors.BorderDefault))
        ZunoButtonVariant.Ghost -> Modifier.clip(shape)
        ZunoButtonVariant.Danger -> Modifier.clip(shape).background(ZunoColors.SurfaceDanger)
    }

    Row(
        modifier = modifier
            .alpha(if (enabled || loading) 1f else 0.4f)
            .height(size.height)
            .then(surfaceModifier)
            .clickable(enabled = enabled && !loading, role = Role.Button, onClick = onClick)
            .padding(horizontal = size.horizontalPadding),
        horizontalArrangement = Arrangement.spacedBy(size.gap, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (loading) {
            ZunoSpinner(size = size.iconSize, color = contentColor)
        } else {
            leadingIcon?.let { ZunoIcon(it, size.iconSize, tint = leadingIconTint) }
        }
        Text(text = label, style = textStyle, color = contentColor, maxLines = 1)
        trailingIcon?.let { ZunoIcon(it, size.iconSize, tint = trailingIconTint) }
    }
}

enum class ZunoIconButtonStyle { Ghost, Subtle, Outline, Strong }

enum class ZunoIconButtonSize(val button: Dp, val icon: Dp) {
    /** Top bars. */
    Large(44.dp, 24.dp),
    Medium(40.dp, 20.dp),
    /** Dense rows. */
    Small(32.dp, 16.dp),
}

/** Circular icon-only button: 44dp (Large, top bars), 40dp (Medium) or 32dp (Small). */
@Composable
fun ZunoIconButton(
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: ZunoIconButtonStyle = ZunoIconButtonStyle.Ghost,
    size: ZunoIconButtonSize = ZunoIconButtonSize.Medium,
    iconSize: Dp = size.icon,
    tint: Color? = null,
    contentDescription: String? = null,
) {
    val buttonSize = size.button
    val surfaceModifier = when (style) {
        ZunoIconButtonStyle.Ghost -> Modifier.clip(CircleShape)
        ZunoIconButtonStyle.Subtle -> Modifier.clip(CircleShape).background(ZunoColors.SurfaceDefault)
        ZunoIconButtonStyle.Outline -> Modifier.zunoGlassSubtle(CircleShape, borderBrush = SolidColor(ZunoColors.BorderDefault))
        ZunoIconButtonStyle.Strong -> Modifier.zunoGlassElevated(
            CircleShape,
            fillColor = ZunoColors.SurfaceStronger,
            borderBrush = SolidColor(ZunoColors.BorderDefault),
        )
    }
    Box(
        modifier = modifier
            .size(buttonSize)
            .then(surfaceModifier)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ZunoIcon(icon, iconSize, contentDescription = contentDescription, tint = tint)
    }
}

/** Compact pill for secondary inline actions (Listen, Translate, Explain) and choices ([selected] fills it). */
@Composable
fun ZunoChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes leadingIcon: Int? = null,
    leadingIconTint: Color? = ZunoColors.IconPrimary,
    selected: Boolean = false,
) {
    val shape = CircleShape
    Row(
        modifier = modifier
            .height(32.dp)
            .then(
                if (selected) {
                    Modifier.zunoGlassElevated(
                        shape,
                        fillColor = ZunoColors.SurfaceStrong,
                        borderBrush = SolidColor(ZunoColors.BorderDefault),
                    )
                } else {
                    Modifier.zunoGlassSubtle(shape, borderBrush = SolidColor(ZunoColors.BorderDefault))
                },
            )
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ZunoSpace.s12),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s6),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leadingIcon?.let { ZunoIcon(it, 14.dp, tint = leadingIconTint) }
        Text(label, style = ZunoType.FootnoteStrong, color = ZunoColors.TextPrimary, maxLines = 1)
    }
}

/** Labelled single-line input: 52dp field, Body/Large text. */
@Composable
fun ZunoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    helper: String? = null,
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(ZunoRadius.lg)

    Column(
        modifier = modifier.alpha(if (enabled) 1f else 0.4f),
        verticalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
    ) {
        label?.let { Text(it, style = ZunoType.LabelMedium, color = ZunoColors.TextPrimary) }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = true,
            textStyle = ZunoType.BodyMedium.copy(color = ZunoColors.TextPrimary),
            cursorBrush = SolidColor(ZunoColors.TextPrimary),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            interactionSource = interactionSource,
            modifier = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .then(
                            if (focused) {
                                Modifier.zunoGlassElevated(shape, borderBrush = SolidColor(ZunoColors.BorderFocus))
                            } else {
                                Modifier.zunoGlassSubtle(shape, borderBrush = SolidColor(ZunoColors.BorderDefault))
                            },
                        )
                        .padding(horizontal = ZunoSpace.s16),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (value.isEmpty()) {
                        Text(placeholder, style = ZunoType.BodyMedium, color = ZunoColors.TextPlaceholder, maxLines = 1)
                    }
                    inner()
                }
            },
        )
        helper?.let { Text(it, style = ZunoType.FootnoteRegular, color = ZunoColors.TextTertiary) }
    }
}

/** [ZunoTextField] for a [TextFieldValue], so callers can control the selection (e.g. select all on open). */
@Composable
fun ZunoTextFieldValue(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minHeight: Dp = 52.dp,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(ZunoRadius.lg)
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        textStyle = ZunoType.BodyMedium.copy(color = ZunoColors.TextPrimary),
        cursorBrush = SolidColor(ZunoColors.TextPrimary),
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        interactionSource = interactionSource,
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .then(
                        if (focused) {
                            Modifier.zunoGlassElevated(shape, borderBrush = SolidColor(ZunoColors.BorderFocus))
                        } else {
                            Modifier.zunoGlassSubtle(shape, borderBrush = SolidColor(ZunoColors.BorderDefault))
                        },
                    )
                    .padding(horizontal = ZunoSpace.s16, vertical = if (singleLine) 0.dp else ZunoSpace.s16),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (value.text.isEmpty()) {
                    Text(placeholder, style = ZunoType.BodyMedium, color = ZunoColors.TextPlaceholder)
                }
                inner()
            }
        },
    )
}

/** Hairline separator (`Glass/Divider/Hairline`); pass a label for the auth "or" split. */
@Composable
fun ZunoDivider(modifier: Modifier = Modifier, label: String? = null) {
    Row(
        modifier = modifier.fillMaxWidth().height(20.dp),
        horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f).height(1.dp).background(ZunoGlassHairlineBrush))
        if (label != null) {
            Text(label, style = ZunoType.FootnoteRegular, color = ZunoColors.TextTertiary)
            Box(Modifier.weight(1f).height(1.dp).background(ZunoGlassHairlineBrush))
        }
    }
}

/** Single-line text with ellipsis — shared by list rows. */
@Composable
internal fun EllipsizedText(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    Text(text, style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier)
}
