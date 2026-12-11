package com.zuno.ai.data

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class VoiceNoteFailureReason {
    TOO_SHORT,
    NO_SPEECH,
}

data class VoiceNoteRecordingResult(
    val file: File,
    val durationSec: Int,
    val waveform: List<Float>,
)

/**
 * Lightweight AAC/M4A voice note recorder for AI Friend pronunciation practice (`08 · Pronunciation`).
 * Captures live amplitude samples for waveform visualization and auto-caps clips at [MAX_DURATION_SEC].
 */
class VoiceNoteRecorder(context: Context) {
    private val appContext = context.applicationContext
    private val dir = File(appContext.cacheDir, "voice_notes").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startedAtMs: Long = 0L
    private var meterJob: Job? = null
    private var peakAmplitude: Int = 0
    private val rawSamples = mutableListOf<Float>()

    var lastFailureReason: VoiceNoteFailureReason? = null
        private set

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _elapsedSec = MutableStateFlow(0)
    val elapsedSec: StateFlow<Int> = _elapsedSec.asStateFlow()

    private val _liveBars = MutableStateFlow<List<Float>>(emptyList())
    val liveBars: StateFlow<List<Float>> = _liveBars.asStateFlow()

    fun start(onAutoStop: (VoiceNoteRecordingResult?) -> Unit = {}): Boolean {
        cancel()
        val file = File(dir, "vn_${UUID.randomUUID()}.m4a")
        return try {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                // VOICE_RECOGNITION applies speech-tuned noise suppression without aggressive AGC clipping.
                setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(24_000)
                setAudioEncodingBitRate(48_000)
                setMaxDuration(MAX_DURATION_SEC * 1000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            outputFile = file
            startedAtMs = System.currentTimeMillis()
            peakAmplitude = 0
            lastFailureReason = null
            rawSamples.clear()
            _elapsedSec.value = 0
            _liveBars.value = emptyList()
            _isRecording.value = true

            meterJob = scope.launch {
                while (isActive && _isRecording.value) {
                    val elapsedMs = System.currentTimeMillis() - startedAtMs
                    val sec = (elapsedMs / 1000L).toInt()
                    _elapsedSec.value = sec
                    val amp = runCatching { recorder?.maxAmplitude ?: 0 }.getOrDefault(0)
                    if (amp > peakAmplitude) peakAmplitude = amp
                    val norm = ((amp / 18_000f).coerceIn(0.08f, 1.0f))
                    rawSamples.add(norm)
                    _liveBars.value = rawSamples.takeLast(20)
                    if (elapsedMs >= MAX_DURATION_SEC * 1000L) {
                        val res = stop()
                        onAutoStop(res)
                        break
                    }
                    delay(80L)
                }
            }
            true
        } catch (e: Exception) {
            Log.w("VoiceNoteRecorder", "Failed to start voice note recording", e)
            runCatching { file.delete() }
            releaseSafely()
            false
        }
    }

    fun stop(): VoiceNoteRecordingResult? {
        if (!_isRecording.value) return null
        meterJob?.cancel()
        meterJob = null
        val file = outputFile
        val elapsedMs = System.currentTimeMillis() - startedAtMs
        val samples = rawSamples.toList()
        val ok = try {
            recorder?.stop()
            true
        } catch (e: Exception) {
            Log.w("VoiceNoteRecorder", "MediaRecorder stop failed", e)
            false
        } finally {
            releaseSafely()
        }
        if (!ok || file == null || !file.exists() || file.length() < 512L || elapsedMs < 400L) {
            runCatching { file?.delete() }
            lastFailureReason = VoiceNoteFailureReason.TOO_SHORT
            return null
        }
        if (peakAmplitude < MIN_SPEECH_AMPLITUDE) {
            runCatching { file.delete() }
            lastFailureReason = VoiceNoteFailureReason.NO_SPEECH
            return null
        }
        lastFailureReason = null
        val durationSec = ((elapsedMs + 500L) / 1000L).toInt().coerceIn(1, MAX_DURATION_SEC)
        return VoiceNoteRecordingResult(
            file = file,
            durationSec = durationSec,
            waveform = downsampleBars(samples, 20),
        )
    }

    fun cancel() {
        meterJob?.cancel()
        meterJob = null
        val file = outputFile
        runCatching { recorder?.stop() }
        releaseSafely()
        runCatching { file?.delete() }
    }

    private fun releaseSafely() {
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        outputFile = null
        rawSamples.clear()
        _isRecording.value = false
        _elapsedSec.value = 0
        _liveBars.value = emptyList()
    }

    private fun downsampleBars(samples: List<Float>, targetCount: Int): List<Float> {
        if (samples.isEmpty()) return List(targetCount) { 0.35f }
        if (samples.size <= targetCount) {
            val pad = List(targetCount - samples.size) { 0.18f }
            return samples + pad
        }
        val chunk = samples.size.toFloat() / targetCount.toFloat()
        return List(targetCount) { idx ->
            val start = (idx * chunk).toInt().coerceIn(0, samples.lastIndex)
            val end = (((idx + 1) * chunk).toInt()).coerceIn(start + 1, samples.size)
            val peak = samples.subList(start, end).maxOrNull() ?: 0.2f
            peak.coerceIn(0.12f, 1.0f)
        }
    }

    companion object {
        const val MAX_DURATION_SEC = 15
        /** Minimum peak MediaRecorder.maxAmplitude (0..32767) required to treat a clip as containing speech. */
        private const val MIN_SPEECH_AMPLITUDE = 600
    }
}
