package com.zuno.ai.ui.components

import android.graphics.SurfaceTexture
import android.opengl.GLES20
import android.provider.Settings
import android.view.TextureView
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.zuno.ai.ui.theme.ZunoColors
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.egl.EGLSurface
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.launch

/** Voice orb state aligned with `voice-orb-1` from `zuno-orb`. */
enum class VoiceOrbState {
    Idle,
    Connecting,
    Listening,
    Thinking,
    Speaking,
    Cancelling,
    Error,
    Disabled,
}

private data class OrbPalette(
    val deep: FloatArray,
    val mid: FloatArray,
    val light: FloatArray,
    val flow: Float,
    val turbulence: Float,
)

private fun paletteFor(state: VoiceOrbState): OrbPalette = when (state) {
    // Zuno Blue Orb (#2E90DF, #55CFFF, #B8DCFC)
    VoiceOrbState.Idle -> OrbPalette(
        deep = floatArrayOf(0.180f, 0.565f, 0.875f),
        mid = floatArrayOf(0.333f, 0.812f, 1.000f),
        light = floatArrayOf(0.722f, 0.863f, 0.988f),
        flow = 0.25f,
        turbulence = 0.14f,
    )
    VoiceOrbState.Connecting -> OrbPalette(
        deep = floatArrayOf(0.24f, 0.31f, 0.92f),
        mid = floatArrayOf(0.48f, 0.56f, 0.98f),
        light = floatArrayOf(0.90f, 0.94f, 1.00f),
        flow = 0.55f,
        turbulence = 0.36f,
    )
    VoiceOrbState.Listening -> OrbPalette(
        deep = floatArrayOf(0.10f, 0.40f, 0.96f),
        mid = floatArrayOf(0.30f, 0.68f, 1.00f),
        light = floatArrayOf(0.92f, 0.97f, 1.00f),
        flow = 0.72f,
        turbulence = 0.48f,
    )
    VoiceOrbState.Thinking -> OrbPalette(
        deep = floatArrayOf(0.42f, 0.30f, 0.95f),
        mid = floatArrayOf(0.66f, 0.55f, 1.00f),
        light = floatArrayOf(0.95f, 0.93f, 1.00f),
        flow = 1.45f,
        turbulence = 0.96f,
    )
    VoiceOrbState.Speaking -> OrbPalette(
        deep = floatArrayOf(0.05f, 0.52f, 0.96f),
        mid = floatArrayOf(0.25f, 0.82f, 0.98f),
        light = floatArrayOf(1.00f, 1.00f, 1.00f),
        flow = 1.15f,
        turbulence = 0.75f,
    )
    VoiceOrbState.Cancelling -> OrbPalette(
        deep = floatArrayOf(0.25f, 0.30f, 0.38f),
        mid = floatArrayOf(0.42f, 0.48f, 0.56f),
        light = floatArrayOf(0.68f, 0.74f, 0.82f),
        flow = 0.14f,
        turbulence = 0.10f,
    )
    VoiceOrbState.Error -> OrbPalette(
        deep = floatArrayOf(0.52f, 0.08f, 0.14f),
        mid = floatArrayOf(0.88f, 0.21f, 0.24f),
        light = floatArrayOf(1.00f, 0.72f, 0.69f),
        flow = 0.14f,
        turbulence = 0.28f,
    )
    VoiceOrbState.Disabled -> OrbPalette(
        deep = floatArrayOf(0.20f, 0.28f, 0.40f),
        mid = floatArrayOf(0.36f, 0.46f, 0.60f),
        light = floatArrayOf(0.65f, 0.74f, 0.86f),
        flow = 0.16f,
        turbulence = 0.12f,
    )
}

/**
 * Zuno Voice Orb (`voice-orb-1` GLSL shader port from `zuno-orb`).
 * Renders a 3D-shaded spherical FBM cloud orb with state-driven flow and ripples.
 */
@Composable
fun ZunoVoiceOrb(
    state: VoiceOrbState,
    modifier: Modifier = Modifier,
    size: Dp = 188.dp,
    audioLevel: (() -> Float)? = null,
    isMuted: Boolean = false,
    contentDescription: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val isPreview = LocalInspectionMode.current
    val reducedMotion = rememberReducedMotion()
    val currentState by rememberUpdatedState(state)
    val currentAudioLevel by rememberUpdatedState(audioLevel)
    val currentMuted by rememberUpdatedState(isMuted)

    var orbScale by remember { mutableFloatStateOf(1f) }

    val palette = paletteFor(state)
    val interaction = remember { MutableInteractionSource() }

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interaction,
            indication = null,
            role = Role.Button,
            onClick = onClick,
        )
    } else {
        Modifier
    }

    // Drive smooth Compose-side orb scale at display refresh rate.
    LaunchedEffect(reducedMotion) {
        if (isPreview || reducedMotion) {
            orbScale = 1f
            return@LaunchedEffect
        }
        var lastNanos = 0L
        var rawTime = 0f
        var connectingW = if (currentState == VoiceOrbState.Connecting) 1f else 0f
        var listeningW = if (currentState == VoiceOrbState.Listening) 1f else 0f
        var thinkingW = if (currentState == VoiceOrbState.Thinking) 1f else 0f
        var speakingW = if (currentState == VoiceOrbState.Speaking) 1f else 0f
        var errorW = if (currentState == VoiceOrbState.Error) 1f else 0f
        var mutedW = if (currentMuted) 1f else 0f

        while (true) {
            withFrameNanos { now ->
                if (lastNanos == 0L) lastNanos = now
                val dt = min(0.1f, (now - lastNanos) / 1_000_000_000f)
                lastNanos = now
                rawTime += dt

                val blend = 1f - exp(-dt * 7.5f)
                val s = currentState
                connectingW += ((if (s == VoiceOrbState.Connecting) 1f else 0f) - connectingW) * blend
                listeningW += ((if (s == VoiceOrbState.Listening) 1f else 0f) - listeningW) * blend
                thinkingW += ((if (s == VoiceOrbState.Thinking) 1f else 0f) - thinkingW) * blend
                speakingW += ((if (s == VoiceOrbState.Speaking) 1f else 0f) - speakingW) * blend
                errorW += ((if (s == VoiceOrbState.Error) 1f else 0f) - errorW) * blend
                mutedW += ((if (currentMuted || s == VoiceOrbState.Disabled) 1f else 0f) - mutedW) * blend

                val idleW = max(0f, min(1f, 1f - connectingW - listeningW - thinkingW - speakingW - errorW))
                val lvl = (currentAudioLevel?.invoke() ?: 0f).coerceIn(0f, 1f)

                val speechEnv = (0.46f +
                    0.32f * sin(rawTime * 6.4f) +
                    0.22f * sin(rawTime * 10.7f) +
                    0.18f * sin(rawTime * 3.1f) +
                    lvl * 0.25f).coerceIn(0f, 1f)
                val connectEnv = 0.5f + 0.5f * sin(rawTime * 3.2f)
                val listenEnv = 0.5f + 0.5f * sin(rawTime * 2.4f)
                val thinkEnv = 0.5f + 0.5f * sin(rawTime * 3.0f)

                val idleScale = 1f + 0.014f * sin(rawTime * 1.35f)
                val connectScale = 0.96f + 0.055f * connectEnv
                val listenScale = (0.982f + 0.034f * listenEnv + lvl * 0.04f) * (1f - mutedW * 0.04f)
                val thinkScale = 0.992f + 0.026f * thinkEnv
                val speakScale = 0.97f + speechEnv * 0.11f
                val errorScale = 1f + 0.01f * sin(rawTime * 1.1f)

                orbScale = idleW * idleScale +
                    connectingW * connectScale +
                    listeningW * listenScale +
                    thinkingW * thinkScale +
                    speakingW * speakScale +
                    errorW * errorScale
            }
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .then(clickModifier)
            .semantics { contentDescription?.let { this.contentDescription = it } },
        contentAlignment = Alignment.Center,
    ) {

        if (isPreview) {
            // Compose Canvas fallback for Android Studio Preview / InspectionMode
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = orbScale
                        scaleY = orbScale
                    },
            ) {
                val r = min(this.size.width, this.size.height) * 0.495f
                val deepColor = Color(palette.deep[0], palette.deep[1], palette.deep[2])
                val midColor = Color(palette.mid[0], palette.mid[1], palette.mid[2])
                val lightColor = Color(palette.light[0], palette.light[1], palette.light[2])
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to lightColor,
                        0.52f to midColor,
                        0.88f to deepColor,
                        1.0f to deepColor.copy(alpha = 0.85f),
                        center = Offset(this.size.width * 0.38f, this.size.height * 0.62f),
                        radius = r * 1.25f,
                    ),
                    radius = r,
                )
            }
        } else {
            VoiceOrbGlView(
                state = state,
                isMuted = isMuted || state == VoiceOrbState.Disabled,
                audioLevel = audioLevel,
                reducedMotion = reducedMotion,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = orbScale
                        scaleY = orbScale
                    },
            )
        }
    }
}

@Composable
private fun VoiceOrbGlView(
    state: VoiceOrbState,
    isMuted: Boolean,
    audioLevel: (() -> Float)?,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    val stateHolder = remember { OrbRenderParams() }
    stateHolder.state = state
    stateHolder.isMuted = isMuted
    stateHolder.audioLevel = audioLevel
    stateHolder.reducedMotion = reducedMotion

    val rendererRef = remember { arrayOfNulls<OrbGlThread>(1) }

    DisposableEffect(Unit) {
        onDispose {
            rendererRef[0]?.requestExitAndWait()
            rendererRef[0] = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            TextureView(context).apply {
                isOpaque = false
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                        val thread = OrbGlThread(surface, width, height, stateHolder)
                        rendererRef[0] = thread
                        thread.start()
                    }

                    override fun onSurfaceTextureSizeChanged(
                        surface: SurfaceTexture,
                        width: Int,
                        height: Int,
                    ) {
                        rendererRef[0]?.onResize(width, height)
                    }

                    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
                        rendererRef[0]?.requestExitAndWait()
                        rendererRef[0] = null
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit
                }
            }
        },
        update = {
            stateHolder.state = state
            stateHolder.isMuted = isMuted
            stateHolder.audioLevel = audioLevel
            stateHolder.reducedMotion = reducedMotion
        },
    )
}

private class OrbRenderParams {
    @Volatile var state: VoiceOrbState = VoiceOrbState.Idle
    @Volatile var isMuted: Boolean = false
    @Volatile var audioLevel: (() -> Float)? = null
    @Volatile var reducedMotion: Boolean = false
}

private class OrbGlThread(
    private val surfaceTexture: SurfaceTexture,
    initialWidth: Int,
    initialHeight: Int,
    private val params: OrbRenderParams,
) : Thread("ZunoVoiceOrbGL") {

    private val running = AtomicBoolean(true)
    @Volatile private var viewportWidth = initialWidth
    @Volatile private var viewportHeight = initialHeight
    @Volatile private var sizeDirty = true

    fun onResize(width: Int, height: Int) {
        viewportWidth = width
        viewportHeight = height
        sizeDirty = true
    }

    fun requestExitAndWait() {
        running.set(false)
        try {
            join(400)
        } catch (_: InterruptedException) {
            currentThread().interrupt()
        }
    }

    override fun run() {
        val egl = EGLContext.getEGL() as EGL10
        val display = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
        if (display === EGL10.EGL_NO_DISPLAY) return

        val version = IntArray(2)
        if (!egl.eglInitialize(display, version)) return

        val configSpec = intArrayOf(
            EGL10.EGL_RENDERABLE_TYPE, 4, // EGL_OPENGL_ES2_BIT
            EGL10.EGL_RED_SIZE, 8,
            EGL10.EGL_GREEN_SIZE, 8,
            EGL10.EGL_BLUE_SIZE, 8,
            EGL10.EGL_ALPHA_SIZE, 8,
            EGL10.EGL_DEPTH_SIZE, 0,
            EGL10.EGL_STENCIL_SIZE, 0,
            EGL10.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfig = IntArray(1)
        if (!egl.eglChooseConfig(display, configSpec, configs, 1, numConfig) || numConfig[0] <= 0) {
            egl.eglTerminate(display)
            return
        }
        val config = configs[0] ?: run {
            egl.eglTerminate(display)
            return
        }

        val contextAttribs = intArrayOf(0x3098, 2, EGL10.EGL_NONE) // EGL_CONTEXT_CLIENT_VERSION = 2
        val eglContext = egl.eglCreateContext(display, config, EGL10.EGL_NO_CONTEXT, contextAttribs)
        if (eglContext === EGL10.EGL_NO_CONTEXT) {
            egl.eglTerminate(display)
            return
        }

        val eglSurface: EGLSurface = egl.eglCreateWindowSurface(display, config, surfaceTexture, null)
        if (eglSurface === EGL10.EGL_NO_SURFACE) {
            egl.eglDestroyContext(display, eglContext)
            egl.eglTerminate(display)
            return
        }

        if (!egl.eglMakeCurrent(display, eglSurface, eglSurface, eglContext)) {
            egl.eglDestroySurface(display, eglSurface)
            egl.eglDestroyContext(display, eglContext)
            egl.eglTerminate(display)
            return
        }

        val program = createProgram(VERTEX_SHADER, FRAGMENT_SHADER)
        if (program == 0) {
            cleanupEgl(egl, display, eglSurface, eglContext)
            return
        }

        val quadCoords = floatArrayOf(-1f, -1f, 3f, -1f, -1f, 3f)
        val vertexBuffer: FloatBuffer = ByteBuffer
            .allocateDirect(quadCoords.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .put(quadCoords)
        vertexBuffer.position(0)

        GLES20.glUseProgram(program)
        val posLoc = GLES20.glGetAttribLocation(program, "p")
        if (posLoc >= 0) {
            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)
        }

        val uSize = GLES20.glGetUniformLocation(program, "size")
        val uPhase = GLES20.glGetUniformLocation(program, "phase")
        val uRawTime = GLES20.glGetUniformLocation(program, "rawTime")
        val uTurbulence = GLES20.glGetUniformLocation(program, "turbulence")
        val uPulse = GLES20.glGetUniformLocation(program, "pulse")
        val uConnecting = GLES20.glGetUniformLocation(program, "u_connecting")
        val uListening = GLES20.glGetUniformLocation(program, "u_listening")
        val uThinking = GLES20.glGetUniformLocation(program, "u_thinking")
        val uSpeaking = GLES20.glGetUniformLocation(program, "u_speaking")
        val uError = GLES20.glGetUniformLocation(program, "u_error")
        val uMuted = GLES20.glGetUniformLocation(program, "u_muted")
        val uDeep = GLES20.glGetUniformLocation(program, "deep")
        val uMid = GLES20.glGetUniformLocation(program, "mid")
        val uLight = GLES20.glGetUniformLocation(program, "light")

        val initialPalette = paletteFor(params.state)
        val deep = initialPalette.deep.copyOf()
        val mid = initialPalette.mid.copyOf()
        val light = initialPalette.light.copyOf()
        var turbulence = initialPalette.turbulence
        var flow = initialPalette.flow
        var phase = 0f
        var rawTime = 0f

        var connectingW = if (params.state == VoiceOrbState.Connecting) 1f else 0f
        var listeningW = if (params.state == VoiceOrbState.Listening) 1f else 0f
        var thinkingW = if (params.state == VoiceOrbState.Thinking) 1f else 0f
        var speakingW = if (params.state == VoiceOrbState.Speaking) 1f else 0f
        var errorW = if (params.state == VoiceOrbState.Error) 1f else 0f
        var mutedW = if (params.isMuted) 1f else 0f

        var lastNanos = System.nanoTime()

        while (running.get()) {
            val now = System.nanoTime()
            val dt = min(0.1f, max(0.001f, (now - lastNanos) / 1_000_000_000f))
            lastNanos = now

            if (sizeDirty) {
                GLES20.glViewport(0, 0, viewportWidth, viewportHeight)
                GLES20.glUniform1f(uSize, min(viewportWidth, viewportHeight).toFloat())
                sizeDirty = false
            }

            val state = params.state
            val muted = params.isMuted
            val reduced = params.reducedMotion
            val target = paletteFor(state)
            val mutedListening = muted && state == VoiceOrbState.Listening
            val targetFlow = if (mutedListening) 0.30f else target.flow
            val targetTurbulence = if (reduced) 0f else if (mutedListening) 0.20f else target.turbulence

            val stateBlend = if (reduced) 1f else 1f - exp(-dt * 7.5f)
            val colorBlend = if (reduced) 1f else 1f - exp(-dt * 6.0f)
            connectingW += ((if (state == VoiceOrbState.Connecting) 1f else 0f) - connectingW) * stateBlend
            listeningW += ((if (state == VoiceOrbState.Listening) 1f else 0f) - listeningW) * stateBlend
            thinkingW += ((if (state == VoiceOrbState.Thinking) 1f else 0f) - thinkingW) * stateBlend
            speakingW += ((if (state == VoiceOrbState.Speaking) 1f else 0f) - speakingW) * stateBlend
            errorW += ((if (state == VoiceOrbState.Error) 1f else 0f) - errorW) * stateBlend
            mutedW += ((if (muted) 1f else 0f) - mutedW) * stateBlend

            turbulence += (targetTurbulence - turbulence) * colorBlend
            flow += (targetFlow - flow) * colorBlend
            if (!reduced) {
                phase += dt * flow
                rawTime += dt
            }

            for (i in 0..2) {
                deep[i] += (target.deep[i] - deep[i]) * colorBlend
                mid[i] += (target.mid[i] - mid[i]) * colorBlend
                light[i] += (target.light[i] - light[i]) * colorBlend
            }

            val lvl = (params.audioLevel?.invoke() ?: 0f).coerceIn(0f, 1f)
            val speechEnv = if (reduced) {
                0.5f
            } else {
                (0.46f +
                    0.32f * sin(rawTime * 6.4f) +
                    0.22f * sin(rawTime * 10.7f) +
                    0.18f * sin(rawTime * 3.1f) +
                    lvl * 0.25f).coerceIn(0f, 1f)
            }
            val connectEnv = if (reduced) 0.5f else 0.5f + 0.5f * sin(rawTime * 3.2f)
            val listenEnv = if (reduced) 0.5f else 0.5f + 0.5f * sin(rawTime * 2.4f)
            val thinkEnv = if (reduced) 0.5f else 0.5f + 0.5f * sin(rawTime * 3.0f)

            val pulse = speakingW * speechEnv +
                connectingW * connectEnv +
                listeningW * listenEnv +
                thinkingW * thinkEnv

            GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

            GLES20.glUniform1f(uPhase, phase)
            GLES20.glUniform1f(uRawTime, rawTime)
            GLES20.glUniform1f(uTurbulence, turbulence)
            GLES20.glUniform1f(uPulse, pulse)
            GLES20.glUniform1f(uConnecting, connectingW)
            GLES20.glUniform1f(uListening, listeningW)
            GLES20.glUniform1f(uThinking, thinkingW)
            GLES20.glUniform1f(uSpeaking, speakingW)
            GLES20.glUniform1f(uError, errorW)
            GLES20.glUniform1f(uMuted, mutedW)
            GLES20.glUniform3fv(uDeep, 1, deep, 0)
            GLES20.glUniform3fv(uMid, 1, mid, 0)
            GLES20.glUniform3fv(uLight, 1, light, 0)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 3)
            egl.eglSwapBuffers(display, eglSurface)

            try {
                sleep(if (state == VoiceOrbState.Idle && !reduced) 16L else 16L)
            } catch (_: InterruptedException) {
                break
            }
        }

        GLES20.glDeleteProgram(program)
        cleanupEgl(egl, display, eglSurface, eglContext)
    }

    private fun cleanupEgl(
        egl: EGL10,
        display: EGLDisplay,
        surface: EGLSurface,
        context: EGLContext,
    ) {
        egl.eglMakeCurrent(display, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
        egl.eglDestroySurface(display, surface)
        egl.eglDestroyContext(display, context)
        egl.eglTerminate(display)
    }

    private fun createProgram(vertSrc: String, fragSrc: String): Int {
        val vs = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        if (vs == 0) return 0
        val fs = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        if (fs == 0) {
            GLES20.glDeleteShader(vs)
            return 0
        }
        val program = GLES20.glCreateProgram()
        if (program == 0) {
            GLES20.glDeleteShader(vs)
            GLES20.glDeleteShader(fs)
            return 0
        }
        GLES20.glAttachShader(program, vs)
        GLES20.glAttachShader(program, fs)
        GLES20.glLinkProgram(program)
        GLES20.glDeleteShader(vs)
        GLES20.glDeleteShader(fs)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] == 0) {
            GLES20.glDeleteProgram(program)
            return 0
        }
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        if (shader == 0) return 0
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            GLES20.glDeleteShader(shader)
            return 0
        }
        return shader
    }

    companion object {
        private const val VERTEX_SHADER =
            "attribute vec2 p; void main() { gl_Position = vec4(p, 0.0, 1.0); }"

        private const val FRAGMENT_SHADER = """
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform float size, phase, rawTime, turbulence, pulse;
uniform float u_connecting, u_listening, u_thinking, u_speaking, u_error, u_muted;
uniform vec3 deep, mid, light;

#ifdef GL_FRAGMENT_PRECISION_HIGH
float hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
#else
float hash(vec2 p) {
  vec3 p3 = fract(vec3(p.xyx) * 0.1031);
  p3 += dot(p3, p3.yzx + 33.33);
  return fract((p3.x + p3.y) * p3.z);
}
#endif
float noise(vec2 p) {
  vec2 i = floor(p), f = fract(p), u = f * f * (3.0 - 2.0 * f);
  return mix(mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
             mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0, 1.0)), u.x), u.y);
}
float fbm(vec2 p) {
  float sum = 0.0, weight = 0.5;
  for (int i = 0; i < 3; i++) {
    sum += noise(p) * weight;
    p = p * 2.03 + 17.0;
    weight *= 0.5;
  }
  return sum;
}

void main() {
  vec2 uv = (gl_FragCoord.xy * 2.0 - size) / size;
  float radius = 0.99;
  float edge = 1.0 - smoothstep(radius - 0.024, radius, length(uv));
  vec2 s = uv / radius;
  float r = length(s);
  float z = sqrt(max(0.0, 1.0 - dot(s, s)));
  vec2 q = s / (1.0 + z) * 1.35;

  if (u_thinking > 0.001) {
    float twist = u_thinking * ((1.15 - r) * 1.65 + rawTime * 0.78);
    float ct = cos(twist);
    float st = sin(twist);
    q = mat2(ct, -st, st, ct) * q;
  }

  vec2 warp = vec2(fbm(q + phase * 0.5), fbm(q + vec2(5.2, 1.3) - phase * 0.4));
  float cloud = fbm(q + warp * (1.4 + turbulence * 1.4) + vec2(0.0, phase * 0.6));

  vec3 dCol = mix(deep, vec3(0.50, 0.07, 0.13), u_error * 0.85);
  vec3 mCol = mix(mid, vec3(0.88, 0.21, 0.24), u_error * 0.85);
  vec3 lCol = mix(light, vec3(1.0, 0.76, 0.73), u_error * 0.82);

  vec3 colour = mix(dCol, mCol, smoothstep(0.2, 0.7, cloud + s.y * 0.2));
  colour = mix(colour, lCol, smoothstep(0.36, 0.86, cloud + s.y * 0.3));

  if (u_connecting > 0.001) {
    float angle = atan(s.y, s.x);
    float sweep = pow(0.5 + 0.5 * cos(angle - rawTime * 3.2), 3.0);
    float sonar = 0.5 + 0.5 * sin(r * 13.0 - rawTime * 4.8);
    float ringMask = smoothstep(0.2, 0.92, r) * (1.0 - smoothstep(0.8, 1.0, r));
    colour = mix(colour, lCol, clamp((sweep * 0.52 + sonar * 0.32) * ringMask * u_connecting, 0.0, 0.65));
  }

  if (u_listening > 0.001) {
    float listenStrength = u_listening * (1.0 - u_muted * 0.65);
    float inwardWave = 0.5 + 0.5 * sin(r * 12.0 + rawTime * 4.2);
    float coreFocus = exp(-r * r * 4.5);
    colour = mix(colour, lCol, clamp(listenStrength * (inwardWave * 0.16 + coreFocus * 0.14), 0.0, 0.4));
    colour = mix(colour, colour * 0.78, u_listening * u_muted * 0.45);
  }

  if (u_thinking > 0.001) {
    vec2 orbA = vec2(cos(rawTime * 2.1), sin(rawTime * 2.1)) * 0.38;
    vec2 orbB = vec2(cos(-rawTime * 1.6 + 2.1), sin(-rawTime * 1.6 + 2.1)) * 0.44;
    float caustic = exp(-dot(s - orbA, s - orbA) * 7.5)
                  + exp(-dot(s - orbB, s - orbB) * 6.5);
    colour = mix(colour, lCol, clamp(caustic * 0.38 * u_thinking, 0.0, 0.52));
  }

  if (u_speaking > 0.001) {
    float voiceWave = 0.5 + 0.5 * sin(r * 11.5 - rawTime * 8.4);
    float coreBloom = exp(-r * r * 2.8) * (0.3 + pulse * 0.7);
    colour = mix(colour, lCol, clamp((voiceWave * 0.24 * (0.4 + pulse * 0.6) + coreBloom * 0.42) * u_speaking, 0.0, 0.72));
  }

  if (u_error > 0.001) {
    float vignette = smoothstep(0.45, 1.0, r);
    colour = mix(colour, vec3(0.28, 0.03, 0.06), vignette * 0.35 * u_error);
  }

  float rimBoost = 0.18 + u_listening * (1.0 - u_muted) * 0.08 + u_speaking * pulse * 0.14;
  colour += pow(1.0 - z, 3.0) * rimBoost;
  gl_FragColor = vec4(colour * edge, edge);
}
"""
    }
}

@Composable
private fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

/**
 * Shared persistent Voice Orb controller so a single OpenGL [ZunoVoiceOrb] stays mounted and
 * morphs continuously across [HomeScreen] and [VoiceModeScreen] (`HomeAudioOnly`).
 */
@Stable
class SharedVoiceOrbController {
    var anchorCenterInRoot by mutableStateOf<Offset?>(null)
        private set
    var anchorSizePx by mutableFloatStateOf(0f)
        private set

    var orbState by mutableStateOf(VoiceOrbState.Idle)
    var isMuted by mutableStateOf(false)
    var audioLevel by mutableStateOf<(() -> Float)?>(null)
    var scaleMultiplier by mutableFloatStateOf(1f)
    var isVisible by mutableStateOf(false)

    fun updateAnchor(centerInRoot: Offset, sizePx: Float) {
        if (sizePx <= 0f) return
        anchorCenterInRoot = centerInRoot
        anchorSizePx = sizePx
    }

    fun clearAnchor() {
        anchorCenterInRoot = null
        anchorSizePx = 0f
    }
}

private val SharedOrbBaseSize = 204.dp

/**
 * Full-bleed backdrop layer hosting the single persistent [ZunoVoiceOrb] on [ZunoColors.BgCanvas].
 * Renders behind route chrome so drawers, sheets, dialogs, and captions layer naturally on top.
 */
@Composable
fun SharedVoiceOrbLayer(
    controller: SharedVoiceOrbController,
    mounted: Boolean,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val baseSizePx = with(density) { SharedOrbBaseSize.toPx() }
    var layerOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ZunoColors.BgCanvas)
            .onGloballyPositioned { coords ->
                layerOriginInRoot = coords.positionInRoot()
            },
    ) {
        if (mounted) {
            val targetCenter = controller.anchorCenterInRoot
            val targetSizePx = controller.anchorSizePx

            val animCenterX = remember { Animatable(0f) }
            val animCenterY = remember { Animatable(0f) }
            val animSizePx = remember { Animatable(baseSizePx) }
            var hasPositioned by remember { mutableStateOf(false) }

            LaunchedEffect(targetCenter, targetSizePx) {
                if (targetCenter == null || targetSizePx <= 0f) return@LaunchedEffect
                if (!hasPositioned) {
                    animCenterX.snapTo(targetCenter.x)
                    animCenterY.snapTo(targetCenter.y)
                    animSizePx.snapTo(targetSizePx)
                    hasPositioned = true
                } else {
                    val moveSpec = spring<Float>(
                        dampingRatio = 0.86f,
                        stiffness = Spring.StiffnessMediumLow,
                    )
                    launch { animCenterX.animateTo(targetCenter.x, moveSpec) }
                    launch { animCenterY.animateTo(targetCenter.y, moveSpec) }
                    launch { animSizePx.animateTo(targetSizePx, moveSpec) }
                }
            }

            val orbAlpha by animateFloatAsState(
                targetValue = if (hasPositioned && controller.isVisible) 1f else 0f,
                animationSpec = tween(durationMillis = 200),
                label = "sharedOrbAlpha",
            )

            Box(
                modifier = Modifier
                    .size(SharedOrbBaseSize)
                    .graphicsLayer {
                        val sizeScale = if (baseSizePx > 0f) animSizePx.value / baseSizePx else 1f
                        val finalScale = sizeScale * controller.scaleMultiplier
                        translationX = (animCenterX.value - layerOriginInRoot.x) - baseSizePx / 2f
                        translationY = (animCenterY.value - layerOriginInRoot.y) - baseSizePx / 2f
                        scaleX = finalScale
                        scaleY = finalScale
                        alpha = orbAlpha
                    },
                contentAlignment = Alignment.Center,
            ) {
                ZunoVoiceOrb(
                    state = controller.orbState,
                    size = SharedOrbBaseSize,
                    audioLevel = controller.audioLevel,
                    isMuted = controller.isMuted,
                )
            }
        }
    }
}

@Preview(backgroundColor = 0xFF121212, showBackground = true, widthDp = 620, heightDp = 170)
@Composable
private fun ZunoVoiceOrbPreview() {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.background(ZunoColors.BgCanvas)) {
        listOf(
            VoiceOrbState.Idle,
            VoiceOrbState.Listening,
            VoiceOrbState.Thinking,
            VoiceOrbState.Speaking,
        ).forEach { ZunoVoiceOrb(it, size = 140.dp) }
    }
}
