package com.zuno.ai.ui.components

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient as NativeLinearGradient
import android.graphics.Matrix as NativeMatrix
import android.graphics.Paint as NativePaint
import android.graphics.RadialGradient as NativeRadialGradient
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.zuno.ai.R
import com.zuno.ai.ui.theme.ZunoColors
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * What the agent glow is expressing.
 * - [Idle]: resting Smoked Carbon horizon (`#1E1E24`→`#52525B`).
 * - [Connecting]: opening voice session; warm amber horizon (`#2E1B04`→`#AD6F12` / `#FBBF24`).
 * - [Listening]: the user is talking; cool blue horizon (`#132B52`→`#3D7CE0` / `#60A5FA`).
 * - [Thinking]: waiting for the tutor's reply; transitions through amber horizon.
 * - [Speaking]: the tutor is talking; emerald horizon (`#082D1B`→`#26A364` / `#4ADE80`).
 * - [Cancelling]: the user is sliding away to cancel; the glow dims.
 * - [Disabled]: mic blocked or muted; dim Smoked Carbon baseline.
 */
enum class AgentGlowState(val reactsToVoice: Boolean) {
    Idle(false),
    Connecting(false),
    Listening(true),
    Thinking(false),
    Speaking(true),
    Cancelling(false),
    Disabled(false),
}

enum class GlowTheme {
    Mono,
    Cobalt,
}

/**
 * Per-state motion. [speed] scales the drift clock (voice adds up to +75% on top), [breath] and [lift]
 * are vertical offsets as a fraction of the glow height.
 */
private class GlowTune(
    val speed: Float,
    val breath: Float,
    val brightness: Float,
    val lift: Float,
    val bandSpeed: Float,
    val bandAlpha: Float,
    val pulse: Float,
)

private fun tuneFor(state: AgentGlowState): GlowTune = when (state) {
    AgentGlowState.Idle -> GlowTune(1.0f, 0.012f, 1.00f, 0.00f, 0.10f, 0.00f, 0f)
    AgentGlowState.Connecting -> GlowTune(1.4f, 0.012f, 1.00f, 0.02f, 0.45f, 0.12f, 0.6f)
    AgentGlowState.Listening -> GlowTune(2.0f, 0.008f, 1.00f, 0.02f, 0.32f, 0.00f, 0f)
    AgentGlowState.Thinking -> GlowTune(1.6f, 0.012f, 1.00f, 0.03f, 0.55f, 0.18f, 1f)
    AgentGlowState.Speaking -> GlowTune(2.0f, 0.008f, 1.00f, 0.02f, 0.40f, 0.00f, 0f)
    AgentGlowState.Cancelling -> GlowTune(0.6f, 0.000f, 0.50f, -0.10f, 0.06f, 0.00f, 0f)
    AgentGlowState.Disabled -> GlowTune(0.4f, 0.000f, 0.45f, -0.10f, 0.00f, 0.00f, 0f)
}

/** Animated (850ms) view of a [GlowTune], so state changes ease smoothly instead of jumping. */
private class AnimatedTune(
    val speed: State<Float>,
    val breath: State<Float>,
    val brightness: State<Float>,
    val lift: State<Float>,
    val bandSpeed: State<Float>,
    val bandAlpha: State<Float>,
    val pulse: State<Float>,
)

private val GlowStateEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private val GlowThemeEasing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

@Composable
private fun animatedTune(state: AgentGlowState, intensity: Float = 1f): AnimatedTune {
    val tune = tuneFor(state)
    val spec = tween<Float>(durationMillis = 850, easing = GlowStateEasing)
    return AnimatedTune(
        speed = animateFloatAsState(tune.speed, spec, label = "glowSpeed"),
        breath = animateFloatAsState(tune.breath, spec, label = "glowBreath"),
        brightness = animateFloatAsState(tune.brightness * intensity, spec, label = "glowBrightness"),
        lift = animateFloatAsState(tune.lift, spec, label = "glowLift"),
        bandSpeed = animateFloatAsState(tune.bandSpeed, spec, label = "glowBandSpeed"),
        bandAlpha = animateFloatAsState(tune.bandAlpha, spec, label = "glowBandAlpha"),
        pulse = animateFloatAsState(tune.pulse, spec, label = "glowPulse"),
    )
}

/** Frame-driven values; read only in the draw phase so animation never recomposes. */
private class GlowMotion {
    /** Drift clock in seconds of idle motion; runs faster with the state speed and the voice. */
    var time by mutableFloatStateOf(0f)
        private set
    var bandPhase by mutableFloatStateOf(0f)
        private set
    /** Smoothed voice level (0..1). */
    var energy by mutableFloatStateOf(0f)
        private set

    fun advance(dt: Float, speed: Float, bandSpeed: Float, target: Float) {
        // ~55ms attack, ~285ms release: each word swells the glow, pauses let it settle.
        val rate = if (target > energy) 18f else 3.5f
        energy += (target - energy) * (1f - exp(-rate * dt))
        time += dt * speed * (1f + 0.75f * energy)
        bandPhase = (bandPhase + dt * bandSpeed) % 1f
    }
}

private val IS_EMULATOR: Boolean by lazy {
    Build.FINGERPRINT.contains("generic", ignoreCase = true) ||
        Build.HARDWARE.contains("vbox", ignoreCase = true) ||
        Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
        Build.PRODUCT.contains("vbox", ignoreCase = true) ||
        Build.MANUFACTURER.contains("Genymobile", ignoreCase = true)
}

@Composable
private fun rememberGlowMotion(
    state: AgentGlowState,
    tune: AnimatedTune,
    audioLevel: () -> Float,
    activeTransition: Boolean = false,
): GlowMotion {
    val currentState by rememberUpdatedState(state)
    val currentLevel by rememberUpdatedState(audioLevel)
    val isTransitioning by rememberUpdatedState(activeTransition)
    val motion = remember { GlowMotion() }
    LaunchedEffect(motion) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.1f)
                last = now
                val target = if (currentState.reactsToVoice) currentLevel().coerceIn(0f, 1f) else 0f
                motion.advance(dt, tune.speed.value, tune.bandSpeed.value, target)
            }
            // Only throttle on emulators so slow GPU / UiAutomation.rootInActiveWindow stays responsive;
            // real devices run at full native VSync (60/120fps) for silky-smooth gradient transitions.
            if (IS_EMULATOR) {
                delay(if (currentState == AgentGlowState.Idle && !isTransitioning) 32L else 16L)
            }
        }
    }
    return motion
}

private const val TWO_PI = (2.0 * PI).toFloat()
private const val BREATH_PERIOD = 7f

// Exact Figma V3 · Wide Horizon (`02 · Home`: 7365:20294, 7383:13321, 11015:14537, 11015:14588) stops.
private val BaseOffsets = floatArrayOf(0f, 0.22f, 0.40f, 0.56f, 0.72f, 0.86f, 1.00f)

private class HorizonPalette(
    val base: Array<Color>,
    val sheen: Array<Color>,
)

private val ActiveHorizonPalette = HorizonPalette(
    base = arrayOf(
        Color(0x001E1E24), // 0%
        Color(0x001E1E24), // 0%
        Color(0x241E1E24), // 14%
        Color(0x6624242B), // 40%
        Color(0xB833333D), // 72%
        Color(0xE642424E), // 90%
        Color(0xFF52525B), // 100%
    ),
    sheen = arrayOf(
        Color(0xE0C8C8D2), // 88%
        Color(0x7082828E), // 44%
        Color(0x0052525B), // 0%
    ),
)

private val SpeakingHorizonPalette = HorizonPalette(
    base = arrayOf(
        Color(0x00082D1B), // 0%
        Color(0x00082D1B), // 0%
        Color(0x240B3B24), // 14%
        Color(0x660F4F30), // 40%
        Color(0xB815693F), // 72%
        Color(0xE61C8550), // 90%
        Color(0xFF26A364), // 100%
    ),
    sheen = arrayOf(
        Color(0xE0B8FAD2), // 88%
        Color(0x704ADE80), // 44%
        Color(0x001E8E55), // 0%
    ),
)

private val ListeningHorizonPalette = HorizonPalette(
    base = arrayOf(
        Color(0x00132B52), // 0%
        Color(0x00132B52), // 0%
        Color(0x2418386B), // 14%
        Color(0x661E4687), // 40%
        Color(0xB82656A6), // 72%
        Color(0xE63168C4), // 90%
        Color(0xFF3D7CE0), // 100%
    ),
    sheen = arrayOf(
        Color(0xE0C4E2FF), // 88%
        Color(0x7060A5FA), // 44%
        Color(0x00336FD1), // 0%
    ),
)

private val ConnectingHorizonPalette = HorizonPalette(
    base = arrayOf(
        Color(0x002E1B04), // 0%
        Color(0x002E1B04), // 0%
        Color(0x243D2506), // 14%
        Color(0x66543308), // 40%
        Color(0xB870450B), // 72%
        Color(0xE68F5A0E), // 90%
        Color(0xFFAD6F12), // 100%
    ),
    sheen = arrayOf(
        Color(0xE0FDE68A), // 88%
        Color(0x70FBBF24), // 44%
        Color(0x009E6310), // 0%
    ),
)

private val SheenOffsets = floatArrayOf(0f, 0.42f, 1.00f)

private const val BASE_SAMPLE_COUNT = 33
private const val SHEEN_SAMPLE_COUNT = 33

private fun paletteFor(state: AgentGlowState, theme: GlowTheme): HorizonPalette = when (state) {
    AgentGlowState.Speaking -> SpeakingHorizonPalette
    AgentGlowState.Listening -> ListeningHorizonPalette
    AgentGlowState.Connecting, AgentGlowState.Thinking -> ConnectingHorizonPalette
    AgentGlowState.Idle -> if (theme == GlowTheme.Cobalt) ListeningHorizonPalette else ActiveHorizonPalette
    AgentGlowState.Cancelling, AgentGlowState.Disabled -> ActiveHorizonPalette
}

/**
 * Agent Horizon glow — mirrors Figma V3 · Wide Horizon (`02 · Home`):
 * 1) 7-stop vertical base gradient (`Active` Smoked Carbon, `Speaking` Emerald `#4ADE80`,
 *    `Listening` Blue `#60A5FA`, `Connecting` Amber `#FBBF24`).
 * 2) Elliptical radial sheen anchored at bottom-center (`rx = 0.78*w`, `ry = 0.54*h`,
 *    opacities `0.88 → 0.44 → 0.00`).
 *
 * Resamples stops using straight (unpremultiplied) sRGB linear interpolation so Android's Skia
 * premultiplied shader matches Figma's straight-sRGB gradient blending pixel-for-pixel.
 */
@Composable
fun ZunoAgentGlow(
    state: AgentGlowState,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") audioLevel: () -> Float = { 0f },
    intensity: Float = 1f,
    theme: GlowTheme = GlowTheme.Mono,
    @Suppress("UNUSED_PARAMETER") canvasColor: Color = ZunoColors.BgCanvas,
    shape: Shape = RoundedCornerShape(40.dp),
) {
    val targetBrightness = when (state) {
        AgentGlowState.Cancelling -> 0.50f
        AgentGlowState.Disabled -> 0.45f
        else -> 1.00f
    } * intensity
    val brightness = animateFloatAsState(
        targetValue = targetBrightness.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 850, easing = GlowStateEasing),
        label = "glowBrightness",
    )
    val targetPalette = paletteFor(state, theme)
    val paletteSpec = tween<Color>(durationMillis = 900, easing = GlowThemeEasing)
    val animBase = Array(BaseOffsets.size) { i ->
        androidx.compose.animation.animateColorAsState(
            targetValue = targetPalette.base[i],
            animationSpec = paletteSpec,
            label = "horizonBase$i",
        ).value
    }
    val animSheen = Array(SheenOffsets.size) { i ->
        androidx.compose.animation.animateColorAsState(
            targetValue = targetPalette.sheen[i],
            animationSpec = paletteSpec,
            label = "horizonSheen$i",
        ).value
    }

    Spacer(
        modifier
            .clip(shape)
            .drawWithCache {
                val ditherPaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG or NativePaint.DITHER_FLAG)
                val sheenMatrix = NativeMatrix()
                val basePositions = FloatArray(BASE_SAMPLE_COUNT)
                val baseArgbs = IntArray(BASE_SAMPLE_COUNT)
                val sheenPositions = FloatArray(SHEEN_SAMPLE_COUNT)
                val sheenArgbs = IntArray(SHEEN_SAMPLE_COUNT)
                onDrawBehind {
                    drawHorizon(
                        brightness = brightness.value,
                        baseColors = animBase,
                        sheenColors = animSheen,
                        paint = ditherPaint,
                        sheenMatrix = sheenMatrix,
                        basePositions = basePositions,
                        baseArgbs = baseArgbs,
                        sheenPositions = sheenPositions,
                        sheenArgbs = sheenArgbs,
                    )
                }
            },
    )
}

/** Straight (unpremultiplied) sRGB interpolation matching Figma's CSS/canvas gradient math. */
private fun lerpStraight(a: Color, b: Color, t: Float): Color {
    val u = t.coerceIn(0f, 1f)
    return Color(
        red = (a.red + (b.red - a.red) * u).coerceIn(0f, 1f),
        green = (a.green + (b.green - a.green) * u).coerceIn(0f, 1f),
        blue = (a.blue + (b.blue - a.blue) * u).coerceIn(0f, 1f),
        alpha = (a.alpha + (b.alpha - a.alpha) * u).coerceIn(0f, 1f),
    )
}

private fun sampleStraightRamp(
    offsets: FloatArray,
    colors: Array<Color>,
    u: Float,
): Color {
    if (u <= offsets[0]) return colors[0]
    val last = offsets.lastIndex
    if (u >= offsets[last]) return colors[last]
    for (i in 0 until last) {
        val x0 = offsets[i]
        val x1 = offsets[i + 1]
        if (u <= x1) {
            val f = ((u - x0) / (x1 - x0).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
            return lerpStraight(colors[i], colors[i + 1], f)
        }
    }
    return colors[last]
}

private fun DrawScope.drawHorizon(
    brightness: Float,
    baseColors: Array<Color>,
    sheenColors: Array<Color>,
    paint: NativePaint,
    sheenMatrix: NativeMatrix,
    basePositions: FloatArray,
    baseArgbs: IntArray,
    sheenPositions: FloatArray,
    sheenArgbs: IntArray,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val b = brightness.coerceIn(0f, 1f)

    // 1. Base gradient: exact 7 Figma stops resampled in straight sRGB + hardware dithering.
    val baseKeyColors = Array(BaseOffsets.size) { i ->
        val c = baseColors[i]
        c.copy(alpha = c.alpha * b)
    }
    for (s in 0 until BASE_SAMPLE_COUNT) {
        val u = s.toFloat() / (BASE_SAMPLE_COUNT - 1)
        basePositions[s] = u
        baseArgbs[s] = sampleStraightRamp(BaseOffsets, baseKeyColors, u).toArgb()
    }
    drawIntoCanvas { canvas ->
        paint.shader = NativeLinearGradient(
            0f,
            0f,
            0f,
            h,
            baseArgbs,
            basePositions,
            Shader.TileMode.CLAMP,
        )
        canvas.nativeCanvas.drawRect(0f, 0f, w, h, paint)
    }

    // 2. Elliptical radial Sheen anchored at bottom-center (V3 · Wide Horizon: rx = 0.78*w, ry = 0.54*h).
    val rx = w * 0.78f
    val ry = h * 0.54f
    if (rx > 0f && ry > 0f) {
        val sheenKeyColors = Array(SheenOffsets.size) { i ->
            val c = sheenColors[i]
            c.copy(alpha = c.alpha * b)
        }
        for (s in 0 until SHEEN_SAMPLE_COUNT) {
            val u = s.toFloat() / (SHEEN_SAMPLE_COUNT - 1)
            sheenPositions[s] = u
            sheenArgbs[s] = sampleStraightRamp(SheenOffsets, sheenKeyColors, u).toArgb()
        }
        drawIntoCanvas { canvas ->
            val radial = NativeRadialGradient(
                0f,
                0f,
                rx,
                sheenArgbs,
                sheenPositions,
                Shader.TileMode.CLAMP,
            )
            sheenMatrix.reset()
            sheenMatrix.setScale(1f, (ry / rx).coerceAtLeast(0.1f))
            sheenMatrix.postTranslate(w / 2f, h)
            radial.setLocalMatrix(sheenMatrix)
            paint.shader = radial
            canvas.nativeCanvas.drawRect(0f, 0f, w, h, paint)
        }
    }
    paint.shader = null
}

// Tutor palette for the live indicator: emerald → teal → blue.
private val TutorGreen = ZunoColors.Emerald400
private val TutorTeal = ZunoColors.Teal400
private val TutorBlue = ZunoColors.StatusListening

@Composable
private fun liveLabel(state: AgentGlowState): String = when (state) {
    AgentGlowState.Speaking -> stringResource(R.string.cd_zuno_speaking)
    AgentGlowState.Listening -> stringResource(R.string.voice_status_listening)
    AgentGlowState.Connecting -> stringResource(R.string.voice_status_connecting)
    AgentGlowState.Thinking -> stringResource(R.string.voice_status_thinking)
    AgentGlowState.Idle, AgentGlowState.Cancelling, AgentGlowState.Disabled -> stringResource(R.string.cd_mic_off)
}

/**
 * Center of the live voice dock — Figma "Live Indicator": a dark pill with two blurred blobs glowing
 * up from the bottom. Gray while the user talks, tutor green/teal/blue while Zuno speaks; in both
 * cases the glow grows and lightens with [audioLevel] (0..1, polled per frame) of whoever is talking.
 */
@Composable
fun ZunoLiveIndicator(
    state: AgentGlowState,
    modifier: Modifier = Modifier,
    audioLevel: () -> Float = { 0f },
) {
    val tune = animatedTune(state, intensity = if (state == AgentGlowState.Thinking) 0.85f else 1f)
    val motion = rememberGlowMotion(state, tune, audioLevel)
    val colorful = animateFloatAsState(
        if (state == AgentGlowState.Speaking) 1f else 0f,
        tween(durationMillis = 600),
        label = "liveColorful",
    )
    val liveCd = liveLabel(state)

    Spacer(
        modifier
            .height(56.dp)
            .clip(CircleShape)
            .background(ZunoColors.BgCanvas)
            .drawWithCache {
                val d = density
                val w = size.width
                // Figma: outer 90% x 50 (blur 14), inner 60% x 34 (blur 10); tutor blobs split the outer one.
                val outer = BlurredOval.create(w * 0.90f, 50f * d, 7f * d)
                val inner = BlurredOval.create(w * 0.60f, 34f * d, 5f * d)
                val tinted = BlurredOval.create(w * 0.55f, 50f * d, 7f * d)
                onDrawBehind {
                    drawLiveGlow(d, outer, inner, tinted, motion, tune, colorful.value)
                }
            }
            .border(1.dp, ZunoColors.BorderDefault, CircleShape)
            .semantics { contentDescription = liveCd }
    )
}

private fun DrawScope.drawLiveGlow(
    d: Float,
    outer: BlurredOval,
    inner: BlurredOval,
    tinted: BlurredOval,
    motion: GlowMotion,
    tune: AnimatedTune,
    colorful: Float,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val cx = w / 2f
    val t = motion.time
    val e = motion.energy
    val b = tune.brightness.value.coerceIn(0f, 1f)
    val pulsing = 1f + tune.pulse.value * 0.22f * sin(t * 3.2f)
    val breathing = sin(t * TWO_PI / BREATH_PERIOD)
    // Rest: blob centers sit 4-5dp below the bottom edge (Figma). The voice raises them up to ~10dp.
    val lift = d * (tune.lift.value * 40f + tune.breath.value * 80f * breathing + 10f * e)
    val grow = 1f + 0.3f * e

    val mono = 1f - colorful
    if (mono > 0.001f) {
        drawBlob(
            outer, cx + 3f * d * sin(t * 0.5f), h + 4f * d - lift, grow,
            lerp(ZunoColors.GlowAccent, ZunoColors.Gray10, e), mono * b,
        )
    }
    if (colorful > 0.001f) {
        val drift = w * 0.06f
        val y = h + 4f * d - lift
        drawBlob(tinted, w * 0.28f + drift * sin(t * 0.45f), y, grow, TutorGreen, colorful * b)
        drawBlob(tinted, w * 0.72f + drift * sin(t * 0.38f + 2.1f), y, grow, TutorBlue, colorful * b)
        drawBlob(tinted, cx + drift * sin(t * 0.52f + 4.2f), y + 2f * d, grow * 0.9f, TutorTeal, colorful * b)
    }

    val innerMono = lerp(ZunoColors.GlowHighlight, ZunoColors.White, 0.6f * e)
    val innerTutor = lerp(lerp(TutorTeal, ZunoColors.White, 0.45f), ZunoColors.White, 0.3f * e)
    drawBlob(
        inner,
        cx + 4f * d * sin(t * 0.41f + 1.3f),
        h + 5f * d - lift * 0.8f,
        (1f + 0.3f * e) * pulsing,
        lerp(innerMono, innerTutor, colorful),
        b,
    )
}

/**
 * A pre-blurred white oval (Figma layer blur), rendered once in software so it works on every API
 * level; tinted at draw time.
 */
private class BlurredOval(val image: ImageBitmap, val width: Float, val height: Float, val pad: Float) {
    companion object {
        fun create(width: Float, height: Float, sigma: Float): BlurredOval {
            // Blurred content survives heavy downsampling; keep ~6px of sigma in the bitmap.
            val scale = (6f / sigma.coerceAtLeast(0.01f)).coerceAtMost(1f)
            val s = sigma * scale
            val pad = ceil(s * 3f)
            val bitmap = Bitmap.createBitmap(
                ceil(width * scale + pad * 2f).toInt().coerceAtLeast(1),
                ceil(height * scale + pad * 2f).toInt().coerceAtLeast(1),
                Bitmap.Config.ARGB_8888,
            )
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                // Skia: sigma = 0.57735 * radius + 0.5
                maskFilter = BlurMaskFilter(((s - 0.5f) / 0.57735f).coerceAtLeast(0.1f), BlurMaskFilter.Blur.NORMAL)
            }
            android.graphics.Canvas(bitmap).drawOval(pad, pad, pad + width * scale, pad + height * scale, paint)
            return BlurredOval(bitmap.asImageBitmap(), width, height, pad / scale)
        }
    }
}

private fun DrawScope.drawBlob(
    blob: BlurredOval,
    centerX: Float,
    centerY: Float,
    scale: Float,
    color: Color,
    alpha: Float,
) {
    val a = alpha.coerceIn(0f, 1f)
    if (a <= 0.001f) return
    val w = (blob.width + blob.pad * 2f) * scale
    val h = (blob.height + blob.pad * 2f) * scale
    drawImage(
        image = blob.image,
        dstOffset = IntOffset((centerX - w / 2f).roundToInt(), (centerY - h / 2f).roundToInt()),
        dstSize = IntSize(w.roundToInt(), h.roundToInt()),
        alpha = a,
        colorFilter = ColorFilter.tint(color),
        filterQuality = FilterQuality.Low,
    )
}

@Preview(name = "Agent Glow · Listening", widthDp = 386, heightDp = 600)
@Composable
private fun ZunoAgentGlowPreview() {
    ZunoAgentGlow(
        state = AgentGlowState.Listening,
        audioLevel = { 0.5f },
        modifier = Modifier.background(ZunoColors.BgCanvas).fillMaxSize(),
    )
}

@Preview(name = "Live Indicator · Speaking", widthDp = 118, heightDp = 56)
@Composable
private fun ZunoLiveIndicatorPreview() {
    ZunoLiveIndicator(
        state = AgentGlowState.Speaking,
        audioLevel = { 0.5f },
        modifier = Modifier.width(118.dp),
    )
}
