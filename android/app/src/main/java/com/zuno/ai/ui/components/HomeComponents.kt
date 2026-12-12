package com.zuno.ai.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.ui.theme.ZunoColors
import com.zuno.ai.ui.theme.ZunoSpace
import com.zuno.ai.ui.theme.ZunoType
import com.zuno.ai.ui.theme.zunoGlassSubtle
import com.zuno.ai.ui.theme.zunoLayout
import kotlin.math.sin

data class ContinueSessionUi(
    val conversationId: String,
    val title: String,
    val subtitle: String,
)

enum class HomeNavTab { Home, Learn, Zuno, Messages, More }

/**
 * Top Bar · Home (Sidebar) (`3095:3567`):
 * 56dp header: Ghost Large (44dp) menu button on left, borderless 32dp subtle Streak + Language·Level pills on right.
 */
@Composable
fun ZunoSidebarHomeTopBar(
    streakDays: Int,
    languageLabel: String,
    onMenuClick: () -> Unit,
    onStreakClick: () -> Unit,
    onLanguageClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(start = zunoLayout.topBarPaddingH, end = zunoLayout.topBarPillEndPadding),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ZunoIconButton(
            icon = R.drawable.zuno_ic_menu,
            onClick = onMenuClick,
            style = ZunoIconButtonStyle.Ghost,
            size = ZunoIconButtonSize.Large,
            contentDescription = stringResource(R.string.cd_open_navigation_menu),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(ZunoSpace.s8),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier
                    .height(32.dp)
                    .zunoGlassSubtle(CircleShape, borderBrush = null)
                    .clickable(role = Role.Button, onClick = onStreakClick)
                    .padding(start = 11.dp, end = ZunoSpace.s12),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ZunoIcon(R.drawable.zuno_ic_flame, 15.dp, tint = ZunoColors.IconSecondary)
                Text(
                    text = streakDays.toString(),
                    style = ZunoType.LabelSmall,
                    color = ZunoColors.TextPrimary,
                    maxLines = 1,
                )
            }
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .zunoGlassSubtle(CircleShape, borderBrush = null)
                    .clickable(role = Role.Button, onClick = onLanguageClick)
                    .padding(horizontal = ZunoSpace.s12),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = languageLabel,
                    style = ZunoType.LabelSmall,
                    color = ZunoColors.TextPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

private class WaveformMotion {
    var phase by mutableFloatStateOf(0f)
    var smoothed by mutableFloatStateOf(0.15f)
}

/** Compact 20-bar animated voice waveform (`30:639`) for Tactile HUD · S5, drawn in Canvas with zero recomposition. */
@Composable
fun ZunoVoiceWaveform(
    active: Boolean,
    audioLevel: () -> Float,
    modifier: Modifier = Modifier,
    color: Color = ZunoColors.IconPrimary,
) {
    val currentLevel by rememberUpdatedState(audioLevel)
    val currentActive by rememberUpdatedState(active)
    val motion = remember { WaveformMotion() }

    LaunchedEffect(motion) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0.016f else ((now - last) / 1_000_000_000f).coerceAtMost(0.08f)
                last = now
                val target = if (currentActive) maxOf(currentLevel().coerceIn(0f, 1f), 0.25f) else 0.12f
                val rate = if (target > motion.smoothed) 16f else 8f
                motion.smoothed += (target - motion.smoothed) * (1f - kotlin.math.exp(-rate * dt))
                motion.phase += dt * (if (currentActive) 7.5f else 2.2f)
            }
        }
    }

    // Normalized heights matching Figma Voice Waveform (`30:639`), trailing 5 fade out.
    val baseProfile = remember {
        floatArrayOf(
            0.18f, 0.34f, 0.50f, 0.75f, 0.92f, 0.66f, 0.42f, 0.58f, 0.84f, 1.00f,
            0.75f, 0.50f, 0.34f, 0.58f, 0.84f, 0.66f, 0.42f, 0.25f, 0.18f, 0.18f,
        )
    }

    Canvas(modifier = modifier.height(14.dp)) {
        val count = baseProfile.size
        val barWidth = 2.dp.toPx()
        val gap = if (count > 1) ((size.width - count * barWidth) / (count - 1)).coerceAtLeast(1.dp.toPx()) else 0f
        val radius = barWidth / 2f
        val p = motion.phase
        val s = motion.smoothed
        val isActive = currentActive
        for (i in 0 until count) {
            val wave = if (isActive) {
                0.55f + 0.45f * sin(p + i * 0.55f)
            } else {
                0.35f + 0.15f * sin(p + i * 0.4f)
            }
            val fraction = (baseProfile[i] * (0.35f + 0.85f * s) * wave).coerceIn(0.18f, 1f)
            val barHeight = size.height * fraction
            val x = i * (barWidth + gap)
            val top = (size.height - barHeight) / 2f
            drawRoundRect(
                color = color,
                topLeft = Offset(x, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(radius, radius),
                alpha = if (i >= 15) 0.4f else 1f,
            )
        }
    }
}
