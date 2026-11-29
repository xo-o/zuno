package com.zuno.ai.data

import android.content.Context
import android.media.MediaPlayer
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.zuno.ai.avatar.audio.AvatarSpeechSink
import com.zuno.ai.avatar.audio.WavPcmFeeder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/**
 * Plays spoken phrase & coach-note samples synthesized by ElevenLabs (`/api/tts/preview`),
 * caching WAV files locally so repeat taps play instantaneously without extra API calls.
 */
class CartesiaAudioPlayer(
    context: Context,
    private val fetchAudio: suspend (
        text: String,
        language: String?,
        nativeLanguage: String?,
        defaultLanguage: String?,
        voiceKey: String?,
        slow: Boolean,
    ) -> ByteArray,
) {
    private val cacheRoot = File(context.applicationContext.cacheDir, "elevenlabs_tts_v1").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var playJob: Job? = null
    private var wavSyncJob: Job? = null

    @Volatile
    private var avatarSpeechSink: AvatarSpeechSink? = null

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _activeUrlKey = MutableStateFlow<String?>(null)
    val activeUrlKey: StateFlow<String?> = _activeUrlKey.asStateFlow()

    private val _urlPlaybackProgress = MutableStateFlow(0f)
    val urlPlaybackProgress: StateFlow<Float> = _urlPlaybackProgress.asStateFlow()

    private var progressJob: Job? = null

    fun setAvatarSpeechSink(sink: AvatarSpeechSink?) {
        avatarSpeechSink = sink
    }

    fun speak(
        text: String,
        language: String? = null,
        nativeLanguage: String? = null,
        defaultLanguage: String? = null,
        voiceKey: String = "warm",
        slow: Boolean = false,
        onFinished: (() -> Unit)? = null,
    ) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            onFinished?.invoke()
            return
        }
        stop()
        playJob = scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val hash = sha256("$voiceKey|${language.orEmpty()}|${nativeLanguage.orEmpty()}|${defaultLanguage.orEmpty()}|$slow|$trimmed")
                    val cached = File(cacheRoot, "$hash.wav")
                    if (!cached.exists() || cached.length() == 0L) {
                        val bytes = fetchAudio(trimmed, language, nativeLanguage, defaultLanguage, voiceKey, slow)
                        if (bytes.isEmpty()) {
                            cached.delete()
                            return@withContext null
                        }
                        cached.writeBytes(bytes)
                    }
                    cached
                } ?: run {
                    _isSpeaking.value = false
                    onFinished?.invoke()
                    return@launch
                }

                _isSpeaking.value = true
                val mp = MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    setOnCompletionListener {
                        releaseSafely(it)
                        onFinished?.invoke()
                    }
                    setOnErrorListener { player, _, _ ->
                        releaseSafely(player)
                        onFinished?.invoke()
                        true
                    }
                    prepare()
                    start()
                }
                mediaPlayer = mp
                avatarSpeechSink?.let { sink ->
                    wavSyncJob?.cancel()
                    wavSyncJob = scope.launch {
                        WavPcmFeeder.streamWhilePlaying(file, mp, sink)
                    }
                }
            } catch (e: Exception) {
                Log.w("CartesiaAudioPlayer", "TTS preview playback failed", e)
                _isSpeaking.value = false
                onFinished?.invoke()
            }
        }
    }

    fun playCachedAudio(
        cacheKey: String,
        fetchBytes: suspend () -> ByteArray,
        onFinished: (() -> Unit)? = null,
    ) {
        if (cacheKey.isBlank()) {
            onFinished?.invoke()
            return
        }
        stop()
        playJob = scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val hash = sha256("sample|$cacheKey")
                    val cached = File(cacheRoot, "$hash.wav")
                    if (!cached.exists() || cached.length() == 0L) {
                        val bytes = fetchBytes()
                        if (bytes.isEmpty()) {
                            cached.delete()
                            return@withContext null
                        }
                        cached.writeBytes(bytes)
                    }
                    cached
                } ?: run {
                    _isSpeaking.value = false
                    onFinished?.invoke()
                    return@launch
                }

                _isSpeaking.value = true
                val mp = MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    setOnCompletionListener {
                        releaseSafely(it)
                        onFinished?.invoke()
                    }
                    setOnErrorListener { player, _, _ ->
                        releaseSafely(player)
                        onFinished?.invoke()
                        true
                    }
                    prepare()
                    start()
                }
                mediaPlayer = mp
            } catch (e: Exception) {
                Log.w("CartesiaAudioPlayer", "Sample audio playback failed", e)
                _isSpeaking.value = false
                onFinished?.invoke()
            }
        }
    }

    /** Plays a presigned voice note audio URL (or toggles stop if the same [playbackKey] is already playing). */
    fun togglePlayUrl(
        playbackKey: String,
        url: String,
        onFinished: (() -> Unit)? = null,
    ) {
        if (_activeUrlKey.value == playbackKey && _isSpeaking.value) {
            stop()
            onFinished?.invoke()
            return
        }
        if (url.isBlank()) {
            onFinished?.invoke()
            return
        }
        stop()
        _activeUrlKey.value = playbackKey
        _urlPlaybackProgress.value = 0f
        playJob = scope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val hash = sha256("vn|$playbackKey")
                    val cached = File(cacheRoot, "$hash.m4a")
                    if (!cached.exists() || cached.length() == 0L) {
                        val bytes = java.net.URL(url).openStream().use { it.readBytes() }
                        if (bytes.isEmpty()) {
                            cached.delete()
                            return@withContext null
                        }
                        cached.writeBytes(bytes)
                    }
                    cached
                } ?: run {
                    _activeUrlKey.value = null
                    _urlPlaybackProgress.value = 0f
                    _isSpeaking.value = false
                    onFinished?.invoke()
                    return@launch
                }

                _isSpeaking.value = true
                val mp = MediaPlayer().apply {
                    setDataSource(file.absolutePath)
                    setOnCompletionListener {
                        releaseSafely(it)
                        onFinished?.invoke()
                    }
                    setOnErrorListener { player, _, _ ->
                        releaseSafely(player)
                        onFinished?.invoke()
                        true
                    }
                    prepare()
                    start()
                }
                mediaPlayer = mp
                progressJob?.cancel()
                progressJob = scope.launch {
                    while (mediaPlayer === mp) {
                        val dur = runCatching { mp.duration }.getOrDefault(0)
                        val pos = runCatching { mp.currentPosition }.getOrDefault(0)
                        if (dur > 0) {
                            _urlPlaybackProgress.value = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                        }
                        kotlinx.coroutines.delay(50L)
                    }
                }
            } catch (e: Exception) {
                Log.w("CartesiaAudioPlayer", "Voice note playback failed", e)
                _activeUrlKey.value = null
                _urlPlaybackProgress.value = 0f
                _isSpeaking.value = false
                onFinished?.invoke()
            }
        }
    }

    fun stop() {
        playJob?.cancel()
        playJob = null
        wavSyncJob?.cancel()
        wavSyncJob = null
        progressJob?.cancel()
        progressJob = null
        mediaPlayer?.let(::releaseSafely)
        mediaPlayer = null
        _isSpeaking.value = false
        _activeUrlKey.value = null
        _urlPlaybackProgress.value = 0f
    }

    fun release() {
        stop()
        scope.cancel()
    }

    private fun releaseSafely(player: MediaPlayer) {
        wavSyncJob?.cancel()
        wavSyncJob = null
        progressJob?.cancel()
        progressJob = null
        runCatching {
            if (player.isPlaying) player.stop()
        }
        runCatching { player.release() }
        if (mediaPlayer === player) {
            mediaPlayer = null
            _isSpeaking.value = false
            _activeUrlKey.value = null
            _urlPlaybackProgress.value = 0f
        }
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

@Composable
fun rememberCartesiaAudioPlayer(
    fetchAudio: suspend (
        text: String,
        language: String?,
        nativeLanguage: String?,
        defaultLanguage: String?,
        voiceKey: String?,
        slow: Boolean,
    ) -> ByteArray,
): CartesiaAudioPlayer {
    val context = LocalContext.current
    val player = remember(context) { CartesiaAudioPlayer(context, fetchAudio) }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    return player
}
