package com.zuno.ai.data

import com.zuno.ai.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONObject
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.min
import kotlin.random.Random

sealed interface PresenceEvent {
    data object Connected : PresenceEvent
    data class LearnerOnline(val learner: PeerLearner) : PresenceEvent
    data class LearnerUpdated(val learner: PeerLearner) : PresenceEvent
    data class LearnerOffline(val userId: String) : PresenceEvent
    data class ChannelChanged(val targetLanguage: String) : PresenceEvent
}

/**
 * Persistent foreground WebSocket client for `/api/ws/presence`.
 *
 * Opening the socket marks the user online immediately; closing it on `ON_STOP` (or missing a
 * ping/pong on crash/network drop) marks them offline without waiting for a 2-minute TTL.
 * Reconnects with exponential backoff + jitter while in the foreground.
 */
class PresenceSocketClient(
    private val tokenProvider: () -> String?,
    private val scope: CoroutineScope,
    baseUrl: String = BuildConfig.AUTH_BASE_URL,
) {
    private val wsUrl: String = buildWsUrl(baseUrl)

    private val client: OkHttpClient = OkHttpClient.Builder()
        .pingInterval(20, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _events = MutableSharedFlow<PresenceEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<PresenceEvent> = _events.asSharedFlow()

    private val lock = Any()
    private var desiredConnected = false
    private var socket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var attempt = 0

    fun connect() {
        synchronized(lock) {
            desiredConnected = true
            if (socket != null) return
            reconnectJob?.cancel()
            reconnectJob = null
            attempt = 0
            openLocked()
        }
    }

    fun disconnect() {
        val toClose: WebSocket?
        synchronized(lock) {
            desiredConnected = false
            reconnectJob?.cancel()
            reconnectJob = null
            attempt = 0
            toClose = socket
            socket = null
        }
        _isConnected.value = false
        toClose?.close(1000, "app_backgrounded")
    }

    private fun openLocked() {
        val token = tokenProvider()?.takeIf { it.isNotBlank() } ?: return
        val request = Request.Builder()
            .url(wsUrl)
            .header("Authorization", "Bearer $token")
            .header("X-Timezone", TimeZone.getDefault().id)
            .build()

        val ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                synchronized(lock) {
                    if (socket !== webSocket) {
                        webSocket.close(1000, "stale")
                        return
                    }
                    attempt = 0
                }
                _isConnected.value = true
                _events.tryEmit(PresenceEvent.Connected)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                parseEvent(text)?.let { _events.tryEmit(it) }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                handleDrop(webSocket, stopRetrying = code == 1000)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val unauthorized = response?.code == 401 || response?.code == 403
                handleDrop(webSocket, stopRetrying = unauthorized)
            }
        })
        socket = ws
    }

    private fun handleDrop(webSocket: WebSocket, stopRetrying: Boolean) {
        val shouldRetry: Boolean
        val delayMs: Long
        synchronized(lock) {
            if (socket !== webSocket) return
            socket = null
            _isConnected.value = false
            shouldRetry = desiredConnected && !stopRetrying
            if (shouldRetry) {
                val base = min(30_000L, 1_000L shl min(attempt, 5))
                val jitter = Random.nextLong(0L, 600L)
                delayMs = base + jitter
                attempt++
            } else {
                delayMs = 0L
            }
        }
        if (shouldRetry) {
            val job = scope.launch {
                delay(delayMs)
                synchronized(lock) {
                    if (desiredConnected && socket == null) {
                        openLocked()
                    }
                }
            }
            synchronized(lock) {
                reconnectJob?.cancel()
                reconnectJob = job
            }
        }
    }

    private fun parseEvent(raw: String): PresenceEvent? {
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        return when (json.optString("type")) {
            "presence:online" -> json.optJSONObject("learner")?.let {
                PresenceEvent.LearnerOnline(it.toPeerLearner())
            }
            "presence:updated" -> json.optJSONObject("learner")?.let {
                PresenceEvent.LearnerUpdated(it.toPeerLearner())
            }
            "presence:offline" -> json.optString("userId").takeIf { it.isNotBlank() }?.let {
                PresenceEvent.LearnerOffline(it)
            }
            "channel:changed" -> json.optString("targetLanguage").takeIf { it.isNotBlank() }?.let {
                PresenceEvent.ChannelChanged(it)
            }
            else -> null
        }
    }

    companion object {
        internal fun buildWsUrl(baseUrl: String): String {
            val trimmed = baseUrl.trimEnd('/')
            val wsBase = when {
                trimmed.startsWith("https://") -> "wss://${trimmed.removePrefix("https://")}"
                trimmed.startsWith("http://") -> "ws://${trimmed.removePrefix("http://")}"
                else -> trimmed
            }
            return "$wsBase/api/ws/presence"
        }
    }
}
