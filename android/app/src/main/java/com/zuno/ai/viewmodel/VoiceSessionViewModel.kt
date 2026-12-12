package com.zuno.ai.viewmodel

import android.app.Application
import android.content.Context
import android.media.AudioManager
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.twilio.audioswitch.AudioDevice
import com.zuno.ai.avatar.audio.AvatarSpeechSink
import com.zuno.ai.avatar.audio.LiveKitAvatarAudioTap
import com.zuno.ai.data.AudioAlertUi
import com.zuno.ai.data.LessonCheckpointAckUi
import com.zuno.ai.data.LessonEvaluation
import com.zuno.ai.data.LessonPillUi
import com.zuno.ai.data.LessonSessionTicket
import com.zuno.ai.data.LessonStageKind
import com.zuno.ai.data.LessonStageUi
import com.zuno.ai.data.LessonTurnUi
import com.zuno.ai.data.LivekitTicket
import com.zuno.ai.data.OnboardingVoiceTurnEvent
import com.zuno.ai.data.PronunciationEvalUi
import com.zuno.ai.data.RescuePayloadUi
import com.zuno.ai.data.RoleplaySessionTicket
import com.zuno.ai.data.WritingEvalUi
import com.zuno.ai.data.toAudioAlertUi
import com.zuno.ai.data.toLessonCheckpointAckUi
import com.zuno.ai.data.toLessonEvaluation
import com.zuno.ai.data.toLessonStageUi
import com.zuno.ai.data.toLessonTurnUi
import com.zuno.ai.data.toOnboardingVoiceTurnEvent
import com.zuno.ai.data.toPronunciationEvalUi
import com.zuno.ai.data.toRescuePayloadUi
import com.zuno.ai.data.toWritingEvalUi
import com.zuno.ai.model.AgentState
import com.zuno.ai.model.ChatMessage
import com.zuno.ai.model.Speaker
import com.zuno.ai.service.SessionExpiredException
import com.zuno.ai.service.TokenService
import io.livekit.android.AudioOptions
import io.livekit.android.AudioType
import io.livekit.android.LiveKit
import io.livekit.android.LiveKitOverrides
import io.livekit.android.RoomOptions
import io.livekit.android.events.RoomEvent
import io.livekit.android.room.Room
import io.livekit.android.room.track.DataPublishReliability
import io.livekit.android.room.track.LocalAudioTrackOptions
import io.livekit.android.room.track.RemoteAudioTrack
import io.livekit.android.room.track.Track
import io.livekit.android.room.track.VideoTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.math.sqrt
import kotlin.random.Random

class VoiceSessionViewModel(application: Application) : AndroidViewModel(application) {

    private val _agentState = MutableStateFlow(AgentState.DISCONNECTED)
    val agentState: StateFlow<AgentState> = _agentState.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _isMuted = MutableStateFlow(false)
    val isMuted: StateFlow<Boolean> = _isMuted.asStateFlow()

    private val _activeSpeaker = MutableStateFlow<Speaker?>(null)
    val activeSpeaker: StateFlow<Speaker?> = _activeSpeaker.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _roomName = MutableStateFlow("")
    val roomName: StateFlow<String> = _roomName.asStateFlow()

    private val _latencyMs = MutableStateFlow<Int?>(null)
    val latencyMs: StateFlow<Int?> = _latencyMs.asStateFlow()

    // ── Hybrid Course Session Data-Channel State ─────────────────────────────
    private val _lessonStage = MutableStateFlow<LessonStageUi?>(null)
    val lessonStage: StateFlow<LessonStageUi?> = _lessonStage.asStateFlow()

    private val _pronunciationEval = MutableStateFlow<PronunciationEvalUi?>(null)
    val pronunciationEval: StateFlow<PronunciationEvalUi?> = _pronunciationEval.asStateFlow()

    private val _writingEval = MutableStateFlow<WritingEvalUi?>(null)
    val writingEval: StateFlow<WritingEvalUi?> = _writingEval.asStateFlow()

    private val _audioAlert = MutableStateFlow<AudioAlertUi?>(null)
    val audioAlert: StateFlow<AudioAlertUi?> = _audioAlert.asStateFlow()

    private val _lessonCheckpointAck = MutableStateFlow<LessonCheckpointAckUi?>(null)
    val lessonCheckpointAck: StateFlow<LessonCheckpointAckUi?> = _lessonCheckpointAck.asStateFlow()

    private val _rescuePayload = MutableStateFlow<RescuePayloadUi?>(null)
    val rescuePayload: StateFlow<RescuePayloadUi?> = _rescuePayload.asStateFlow()

    private val _completedLessonEvaluation = MutableStateFlow<LessonEvaluation?>(null)
    val completedLessonEvaluation: StateFlow<LessonEvaluation?> = _completedLessonEvaluation.asStateFlow()

    private val _lessonTurns = MutableStateFlow<List<LessonTurnUi>>(emptyList())
    val lessonTurns: StateFlow<List<LessonTurnUi>> = _lessonTurns.asStateFlow()

    private val _isQuietMode = MutableStateFlow(false)
    val isQuietMode: StateFlow<Boolean> = _isQuietMode.asStateFlow()

    private val _isReconnecting = MutableStateFlow(false)
    val isReconnecting: StateFlow<Boolean> = _isReconnecting.asStateFlow()

    private val _hasConnectionLost = MutableStateFlow(false)
    val hasConnectionLost: StateFlow<Boolean> = _hasConnectionLost.asStateFlow()

    private val _reconnectedBanner = MutableStateFlow<String?>(null)
    val reconnectedBanner: StateFlow<String?> = _reconnectedBanner.asStateFlow()
    private var reconnectedBannerJob: Job? = null

    @Volatile
    private var lastEventSeq: Int = 0
    @Volatile
    private var activeLessonMode: Boolean = false
    @Volatile
    private var manualDisconnect: Boolean = false
    @Volatile
    private var autoMutedForWrite: Boolean = false

    private val _onboardingEvents = MutableSharedFlow<OnboardingVoiceTurnEvent>(extraBufferCapacity = 8)
    val onboardingEvents: SharedFlow<OnboardingVoiceTurnEvent> = _onboardingEvents.asSharedFlow()

    /** Normalized (0..1) loudness of the user's mic and the agent's voice. Poll `.value`; updated ~20×/s. */
    private val _userAudioLevel = MutableStateFlow(0f)
    val userAudioLevel: StateFlow<Float> = _userAudioLevel.asStateFlow()
    private val _agentAudioLevel = MutableStateFlow(0f)
    val agentAudioLevel: StateFlow<Float> = _agentAudioLevel.asStateFlow()

    // ── Video & 1:1 Peer Call Room State ────────────────────────────────────
    private val _isCameraEnabled = MutableStateFlow(false)
    val isCameraEnabled: StateFlow<Boolean> = _isCameraEnabled.asStateFlow()

    private val _isSpeakerOn = MutableStateFlow(true)
    val isSpeakerOn: StateFlow<Boolean> = _isSpeakerOn.asStateFlow()

    private val _localVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val localVideoTrack: StateFlow<VideoTrack?> = _localVideoTrack.asStateFlow()

    private val _remoteVideoTrack = MutableStateFlow<VideoTrack?>(null)
    val remoteVideoTrack: StateFlow<VideoTrack?> = _remoteVideoTrack.asStateFlow()

    private val _partnerJoined = MutableStateFlow(false)
    val partnerJoined: StateFlow<Boolean> = _partnerJoined.asStateFlow()

    val activeRoom: Room? get() = currentRoom

    /** Real-time PCM audio sink driving dynamic client-side tutor avatar lip-sync. */
    val avatarSpeechSink = AvatarSpeechSink()
    private val avatarAudioTap = LiveKitAvatarAudioTap(avatarSpeechSink)

    private var currentRoom: Room? = null
    private var eventJob: Job? = null
    private var connectJob: Job? = null
    private var levelJob: Job? = null
    @Volatile
    private var desiredCameraEnabled = false

    /**
     * Joins a LiveKit room for Free Talk or Roleplay using the user's Cartesia multilingual tutor voice.
     */
    fun connect(
        sessionToken: String? = null,
        onSessionExpired: () -> Unit = {},
        conversationId: String? = null,
        language: String? = null,
        speakLastReply: Boolean = false,
        enableCamera: Boolean = false,
    ) {
        if (_agentState.value != AgentState.DISCONNECTED) return
        if (sessionToken == null) {
            _errorMessage.value = "Please sign in to start a voice session."
            return
        }
        resetLessonState()
        _errorMessage.value = null
        desiredCameraEnabled = enableCamera
        _isCameraEnabled.value = enableCamera
        _agentState.value = AgentState.CONNECTING

        connectJob = viewModelScope.launch {
            try {
                val tokenResult = TokenService.fetchToken(
                    sessionToken = sessionToken,
                    language = language,
                    conversationId = conversationId,
                    speakLastReply = speakLastReply,
                    context = getApplication(),
                )
                joinRoom(tokenResult.url, tokenResult.token, tokenResult.room)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SessionExpiredException) {
                _errorMessage.value = e.message
                disconnectInternal()
                onSessionExpired()
            } catch (e: Exception) {
                Log.e(TAG, "Connection failed", e)
                _errorMessage.value = e.message ?: "Connection failed. Please check network."
                disconnectInternal()
            }
        }
    }

    /**
     * Joins a LiveKit room in `mode = "onboarding"` (`5b`–`5d` guided onboarding).
     */
    fun connectOnboarding(
        sessionToken: String?,
        step: String,
        targetLanguage: String,
        nativeLanguage: String,
        accent: String? = null,
        name: String? = null,
        level: String? = null,
        onSessionExpired: () -> Unit = {},
    ) {
        if (_agentState.value != AgentState.DISCONNECTED) {
            disconnectInternal()
        }
        if (sessionToken == null) {
            _errorMessage.value = "Please sign in to start onboarding."
            return
        }
        resetLessonState()
        _messages.value = emptyList()
        _errorMessage.value = null
        desiredCameraEnabled = false
        _isCameraEnabled.value = false
        _agentState.value = AgentState.CONNECTING

        connectJob = viewModelScope.launch {
            try {
                val tokenResult = TokenService.fetchOnboardingToken(
                    sessionToken = sessionToken,
                    step = step,
                    targetLanguage = targetLanguage,
                    nativeLanguage = nativeLanguage,
                    accent = accent,
                    name = name,
                    level = level,
                    context = getApplication(),
                )
                joinRoom(tokenResult.url, tokenResult.token, tokenResult.room)
            } catch (e: CancellationException) {
                throw e
            } catch (e: SessionExpiredException) {
                _errorMessage.value = e.message
                disconnectInternal()
                onSessionExpired()
            } catch (e: Exception) {
                Log.e(TAG, "Onboarding voice connection failed", e)
                _errorMessage.value = e.message ?: "Connection failed. Please check network."
                disconnectInternal()
            }
        }
    }

    fun clearMessages() {
        _messages.value = emptyList()
    }

    fun sendOnboardingAction(action: String, extras: Map<String, Any?> = emptyMap()) {
        val room = currentRoom ?: return
        viewModelScope.launch {
            try {
                val packet = JSONObject().apply {
                    put("type", "onboarding_action")
                    put("action", action)
                    extras.forEach { (k, v) -> if (v != null) put(k, v) }
                }.toString().toByteArray(Charsets.UTF_8)
                room.localParticipant.publishData(packet, DataPublishReliability.RELIABLE)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to send onboarding_action ($action)", e)
            }
        }
    }
    fun connectLesson(ticket: LessonSessionTicket, startMuted: Boolean = ticket.quietMode) {
        val preservingForReconnect = _hasConnectionLost.value
        if (_agentState.value != AgentState.DISCONNECTED) {
            disconnectInternal(preserveLessonUi = preservingForReconnect)
        }
        if (!preservingForReconnect) {
            resetLessonState()
        }
        activeLessonMode = true
        manualDisconnect = false
        _hasConnectionLost.value = false
        _isReconnecting.value = false
        _isQuietMode.value = startMuted
        _errorMessage.value = null
        desiredCameraEnabled = false
        _isCameraEnabled.value = false
        _agentState.value = AgentState.CONNECTING

        connectJob = viewModelScope.launch {
            try {
                joinRoom(ticket.url, ticket.token, ticket.room, enableMic = !startMuted)
                if (startMuted) {
                    sendInputMode(quiet = true, micMuted = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Lesson connection failed", e)
                _errorMessage.value = e.message ?: "Connection failed. Please check network."
                _hasConnectionLost.value = true
                disconnectInternal(preserveLessonUi = true)
            }
        }
    }

    fun connectRoleplay(ticket: RoleplaySessionTicket) {
        if (_agentState.value != AgentState.DISCONNECTED) {
            disconnectInternal()
        }
        resetLessonState()
        val firstGoal = ticket.goals.firstOrNull()
        val goalLabel = if (firstGoal != null) {
            "Goal 1 of ${ticket.goals.size} · ${firstGoal.label}".trim(' ', '·')
        } else {
            ticket.roleplay.title
        }
        _lessonStage.value = LessonStageUi(
            stage = LessonStageKind.Roleplay,
            pill = LessonPillUi(
                icon = "users",
                role = ticket.roleplay.aiRole,
                goal = goalLabel,
                contextNote = ticket.roleplay.title,
            ),
            card = null,
            recallPrompt = null,
            rescueChips = listOf("hint", "translate", "slow"),
            roleplayGoals = ticket.goals,
        )
        _errorMessage.value = null
        desiredCameraEnabled = false
        _isCameraEnabled.value = false
        _agentState.value = AgentState.CONNECTING

        connectJob = viewModelScope.launch {
            try {
                joinRoom(ticket.url, ticket.token, ticket.room)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Roleplay connection failed", e)
                _errorMessage.value = e.message ?: "Connection failed. Please check network."
                disconnectInternal()
            }
        }
    }

    fun connectPeerCall(ticket: LivekitTicket, enableCamera: Boolean = false) {
        if (_agentState.value != AgentState.DISCONNECTED) {
            disconnectInternal()
        }
        resetLessonState()
        _messages.value = emptyList()
        _partnerJoined.value = false
        _errorMessage.value = null
        desiredCameraEnabled = enableCamera
        _isCameraEnabled.value = enableCamera
        _agentState.value = AgentState.CONNECTING

        connectJob = viewModelScope.launch {
            try {
                joinRoom(ticket.url, ticket.token, ticket.room, isPeerRoom = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Peer call connection failed", e)
                _errorMessage.value = e.message ?: "Connection failed. Please check network."
                disconnectInternal()
            }
        }
    }

    private suspend fun joinRoom(
        url: String,
        token: String,
        roomName: String,
        isPeerRoom: Boolean = false,
        enableMic: Boolean = true,
    ) {
        _roomName.value = roomName
        val room = LiveKit.create(
            appContext = getApplication(),
            options = RoomOptions(
                audioTrackCaptureDefaults = LocalAudioTrackOptions(
                    noiseSuppression = true,
                    echoCancellation = true,
                    autoGainControl = true,
                    typingNoiseDetection = true,
                ),
            ),
            overrides = LiveKitOverrides(
                audioOptions = AudioOptions(
                    audioOutputType = AudioType.CallAudioType(),
                ),
            ),
        )
        currentRoom = room

        eventJob = viewModelScope.launch {
            room.events.events.collect { event ->
                handleRoomEvent(event, isPeerRoom)
            }
        }

        room.connect(url, token)
        // Route audio output (headset or speakerphone) BEFORE starting mic capture so hardware AEC
        // converges on the final route without a mid-capture audio switch glitch.
        _isSpeakerOn.value = true
        applySpeakerRouting(room, speakerOn = true, preferHeadset = true)
        if (enableMic) {
            runCatching { room.localParticipant.setMicrophoneEnabled(true) }
                .onSuccess { _isMuted.value = false }
                .onFailure { err ->
                    Log.w(TAG, "Mic unavailable on join — continuing in quiet/muted mode", err)
                    _isMuted.value = true
                    _isQuietMode.value = true
                }
        } else {
            runCatching { room.localParticipant.setMicrophoneEnabled(false) }
            _isMuted.value = true
        }
        if (desiredCameraEnabled) {
            runCatching { room.localParticipant.setCameraEnabled(true) }
                .onSuccess {
                    _isCameraEnabled.value = desiredCameraEnabled
                }
                .onFailure { err ->
                    Log.w(TAG, "Failed to enable camera on join", err)
                    desiredCameraEnabled = false
                    _isCameraEnabled.value = false
                }
        } else {
            _isCameraEnabled.value = false
        }
        refreshVideoTracks(room)
        levelJob = viewModelScope.launch { pollAudioLevels(room) }
        if (_agentState.value == AgentState.CONNECTING) {
            _agentState.value = AgentState.IDLE
        }
        if (isPeerRoom && room.remoteParticipants.values.any { !it.identity?.value.orEmpty().startsWith("agent-") }) {
            _partnerJoined.value = true
        }
    }

    fun clearCompletedLessonEvaluation() {
        _completedLessonEvaluation.value = null
    }

    fun dismissAudioAlert() {
        _audioAlert.value = null
    }

    fun dismissKeyboardTipInSession() {
        _writingEval.update { it?.copy(showKeyboardTip = false) }
        sendLessonAction("dismiss_keyboard_tip")
    }

    private fun resetLessonState() {
        _lessonStage.value = null
        _pronunciationEval.value = null
        _writingEval.value = null
        _audioAlert.value = null
        _lessonCheckpointAck.value = null
        _rescuePayload.value = null
        _completedLessonEvaluation.value = null
        _lessonTurns.value = emptyList()
        _isQuietMode.value = false
        _isReconnecting.value = false
        _hasConnectionLost.value = false
        autoMutedForWrite = false
        lastEventSeq = 0
    }

    /** Hangs up synchronously, so a new call can be started right away. */
    fun disconnect() {
        manualDisconnect = true
        activeLessonMode = false
        disconnectInternal(preserveLessonUi = false)
    }

    private fun disconnectInternal(preserveLessonUi: Boolean = false) {
        connectJob?.cancel()
        connectJob = null
        eventJob?.cancel()
        eventJob = null
        levelJob?.cancel()
        levelJob = null
        _userAudioLevel.value = 0f
        _agentAudioLevel.value = 0f
        desiredCameraEnabled = false
        _isCameraEnabled.value = false
        _isSpeakerOn.value = true
        _localVideoTrack.value = null
        _remoteVideoTrack.value = null
        _partnerJoined.value = false
        _isReconnecting.value = false
        avatarAudioTap.detachAll()
        currentRoom?.let { room ->
            try {
                room.disconnect()
                room.release()
            } catch (e: Exception) {
                Log.w(TAG, "Error disconnecting room", e)
            }
        }
        currentRoom = null
        _agentState.value = AgentState.DISCONNECTED
        _activeSpeaker.value = null
        _latencyMs.value = null
        if (!preserveLessonUi) {
            _lessonStage.value = null
            _pronunciationEval.value = null
            _writingEval.value = null
            _audioAlert.value = null
            _lessonCheckpointAck.value = null
            _rescuePayload.value = null
            _lessonTurns.value = emptyList()
            _isQuietMode.value = false
            _hasConnectionLost.value = false
            reconnectedBannerJob?.cancel()
            _reconnectedBanner.value = null
            lastEventSeq = 0
        }
    }

    fun toggleMute() {
        val room = currentRoom ?: return
        viewModelScope.launch {
            try {
                val nextMuted = !_isMuted.value
                autoMutedForWrite = false
                room.localParticipant.setMicrophoneEnabled(!nextMuted)
                _isMuted.value = nextMuted
                if (activeLessonMode) {
                    val nextQuiet = nextMuted
                    _isQuietMode.value = nextQuiet
                    sendInputMode(quiet = nextQuiet, micMuted = nextMuted)
                } else {
                    sendInputMode(quiet = false, micMuted = nextMuted)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to toggle microphone", e)
            }
        }
    }

    fun setQuietMode(enabled: Boolean) {
        _isQuietMode.value = enabled
        val room = currentRoom ?: return
        viewModelScope.launch {
            runCatching {
                room.localParticipant.setMicrophoneEnabled(!enabled)
                _isMuted.value = enabled
            }
            sendInputMode(quiet = enabled, micMuted = enabled)
        }
    }

    private fun sendInputMode(quiet: Boolean, micMuted: Boolean) {
        val room = currentRoom ?: return
        viewModelScope.launch {
            runCatching {
                val packet = JSONObject().apply {
                    put("type", "set_input_mode")
                    put("mode", if (quiet) "quiet" else "hybrid")
                    put("micMuted", micMuted)
                    put("speakerMuted", !_isSpeakerOn.value)
                }.toString().toByteArray(Charsets.UTF_8)
                room.localParticipant.publishData(packet, DataPublishReliability.RELIABLE)
            }
        }
    }

    fun sendTextTurn(text: String, source: String = "typed") {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val room = currentRoom ?: return
        val clientTurnId = java.util.UUID.randomUUID().toString()
        _audioAlert.value = null
        _writingEval.value = null
        viewModelScope.launch {
            try {
                val packet = JSONObject().apply {
                    put("type", "lesson_text_turn")
                    put("clientTurnId", clientTurnId)
                    put("text", clean)
                    put("source", source)
                }.toString().toByteArray(Charsets.UTF_8)
                room.localParticipant.publishData(packet, DataPublishReliability.RELIABLE)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to send lesson_text_turn", e)
            }
        }
    }

    private fun sendSyncState() {
        val room = currentRoom ?: return
        viewModelScope.launch {
            runCatching {
                val packet = JSONObject().apply {
                    put("type", "sync_state")
                    put("lastSeq", lastEventSeq)
                }.toString().toByteArray(Charsets.UTF_8)
                room.localParticipant.publishData(packet, DataPublishReliability.RELIABLE)
            }
        }
    }

    /**
     * Temporarily pauses local mic transmission while a local coach-phrase TTS preview plays,
     * preventing the AI Friend from hearing and replying to the preview audio.
     */
    fun setMicPausedForAudioPreview(paused: Boolean) {
        val room = currentRoom ?: return
        if (_isMuted.value) return
        viewModelScope.launch {
            runCatching {
                room.localParticipant.setMicrophoneEnabled(!paused)
            }
        }
    }

    fun toggleCamera(enable: Boolean? = null) {
        val next = enable ?: !desiredCameraEnabled
        desiredCameraEnabled = next
        _isCameraEnabled.value = next
        val room = currentRoom ?: return
        viewModelScope.launch {
            try {
                room.localParticipant.setCameraEnabled(next)
                refreshVideoTracks(room)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to toggle camera", e)
                val pub = room.localParticipant.getTrackPublication(Track.Source.CAMERA)
                val actual = pub?.track != null && !pub.muted
                desiredCameraEnabled = actual
                _isCameraEnabled.value = actual
            }
        }
    }

    fun toggleSpeaker() {
        val room = currentRoom ?: return
        val next = !_isSpeakerOn.value
        _isSpeakerOn.value = next
        applySpeakerRouting(room, speakerOn = next, preferHeadset = false)
    }

    private fun applySpeakerRouting(room: Room, speakerOn: Boolean, preferHeadset: Boolean) {
        runCatching {
            room.setSpeakerMute(false)
            val audioHandler = room.audioSwitchHandler
            if (audioHandler != null) {
                val devices = audioHandler.availableAudioDevices
                val target = if (preferHeadset && devices.any { it is AudioDevice.BluetoothHeadset || it is AudioDevice.WiredHeadset }) {
                    devices.firstOrNull { it is AudioDevice.BluetoothHeadset }
                        ?: devices.firstOrNull { it is AudioDevice.WiredHeadset }
                } else if (speakerOn) {
                    devices.firstOrNull { it is AudioDevice.Speakerphone }
                } else {
                    devices.firstOrNull { it is AudioDevice.BluetoothHeadset }
                        ?: devices.firstOrNull { it is AudioDevice.WiredHeadset }
                        ?: devices.firstOrNull { it is AudioDevice.Earpiece }
                }
                if (target != null) {
                    audioHandler.selectDevice(target)
                }
            } else {
                val am = getApplication<Application>().getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                @Suppress("DEPRECATION")
                am?.isSpeakerphoneOn = speakerOn
            }
        }
    }

    fun sendPingPartner() {
        val room = currentRoom ?: return
        viewModelScope.launch {
            try {
                val packet = JSONObject().apply { put("type", "ping_partner") }.toString().toByteArray(Charsets.UTF_8)
                room.localParticipant.publishData(packet, DataPublishReliability.RELIABLE)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to send ping_partner", e)
            }
        }
    }

    private fun refreshVideoTracks(room: Room) {
        val local = room.localParticipant.getTrackPublication(Track.Source.CAMERA)?.track as? VideoTrack
        _localVideoTrack.value = if (_isCameraEnabled.value) local else null
        val remote = room.remoteParticipants.values
            .firstNotNullOfOrNull { it.getTrackPublication(Track.Source.CAMERA)?.track as? VideoTrack }
        _remoteVideoTrack.value = remote
        syncRemoteAudioSinks(room)
    }

    private fun syncRemoteAudioSinks(room: Room) {
        val tracks = buildList {
            for (participant in room.remoteParticipants.values) {
                for (pub in participant.trackPublications.values) {
                    val audioTrack = pub.track as? RemoteAudioTrack
                    if (audioTrack != null) add(audioTrack)
                }
            }
        }
        avatarAudioTap.syncRemoteTracks(tracks)
    }

    fun interrupt() {
        val room = currentRoom ?: return
        viewModelScope.launch {
            try {
                val payload = JSONObject().apply {
                    put("type", "interrupt")
                }.toString().toByteArray(Charsets.UTF_8)
                room.localParticipant.publishData(payload, DataPublishReliability.RELIABLE)
                if (_agentState.value == AgentState.SPEAKING) {
                    _agentState.value = AgentState.LISTENING
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to send interrupt signal", e)
            }
        }
    }

    fun sendLessonAction(action: String, payloadText: String? = null) {
        if (action == "next_step") {
            _writingEval.value = null
        }
        val room = currentRoom ?: return
        viewModelScope.launch {
            try {
                val packet = JSONObject().apply {
                    put("type", "lesson_action")
                    put("action", action)
                    payloadText?.let { put("payload", it) }
                }.toString().toByteArray(Charsets.UTF_8)
                room.localParticipant.publishData(packet, DataPublishReliability.RELIABLE)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to send lesson_action ($action)", e)
            }
        }
    }

    /** Requests an inline translation bound to a specific [turnId] bubble during a live call. */
    fun sendTranslateAction(turnId: String, text: String) {
        val payload = JSONObject()
            .put("turnId", turnId)
            .put("text", text)
            .toString()
        sendLessonAction("translate", payload)
    }

    private fun handleRoomEvent(event: RoomEvent, isPeerRoom: Boolean = false) {
        val room = currentRoom
        when (event) {
            is RoomEvent.Connected -> {
                _agentState.value = AgentState.IDLE
                if (room != null) refreshVideoTracks(room)
            }
            is RoomEvent.ParticipantConnected -> {
                if (isPeerRoom && !event.participant.identity?.value.orEmpty().startsWith("agent-")) {
                    _partnerJoined.value = true
                }
            }
            is RoomEvent.ParticipantDisconnected -> {
                if (room != null) refreshVideoTracks(room)
            }
            is RoomEvent.TrackPublished,
            is RoomEvent.TrackUnpublished,
            is RoomEvent.TrackSubscribed,
            is RoomEvent.TrackUnsubscribed,
            is RoomEvent.TrackMuted,
            is RoomEvent.TrackUnmuted -> {
                if (room != null) refreshVideoTracks(room)
            }
            is RoomEvent.ActiveSpeakersChanged -> {
                val localIdentity = currentRoom?.localParticipant?.identity?.value
                val userSpeaking = event.speakers.any { it.identity?.value == localIdentity }
                val agentSpeaking = event.speakers.any { it.identity?.value != null && it.identity?.value != localIdentity }

                when {
                    userSpeaking -> {
                        _activeSpeaker.value = Speaker.USER
                        _agentState.value = AgentState.LISTENING
                    }
                    agentSpeaking -> {
                        _activeSpeaker.value = Speaker.AGENT
                        _agentState.value = AgentState.SPEAKING
                    }
                    else -> {
                        _activeSpeaker.value = null
                        if (_agentState.value == AgentState.LISTENING || _agentState.value == AgentState.SPEAKING) {
                            _agentState.value = AgentState.IDLE
                        }
                    }
                }
            }
            is RoomEvent.Reconnecting -> {
                _isReconnecting.value = true
                _reconnectedBanner.value = null
            }
            is RoomEvent.Reconnected -> {
                _isReconnecting.value = false
                _hasConnectionLost.value = false
                if (activeLessonMode) {
                    sendSyncState()
                    val stageNum = _lessonStage.value?.stageNumber ?: 1
                    _reconnectedBanner.value = "Reconnected · Synced at Stage $stageNum"
                    reconnectedBannerJob?.cancel()
                    reconnectedBannerJob = viewModelScope.launch {
                        delay(3_500L)
                        _reconnectedBanner.value = null
                    }
                }
            }
            is RoomEvent.DataReceived -> {
                try {
                    val text = String(event.data, Charsets.UTF_8)
                    val json = JSONObject(text)
                    val seq = json.optInt("seq", 0)
                    if (seq > lastEventSeq) lastEventSeq = seq
                    when (json.optString("type")) {
                        "agent_state" -> {
                            val stateStr = json.optString("state").lowercase()
                            when {
                                stateStr.contains("listening") -> _agentState.value = AgentState.LISTENING
                                stateStr.contains("thinking") -> _agentState.value = AgentState.THINKING
                                stateStr.contains("speaking") -> _agentState.value = AgentState.SPEAKING
                                else -> _agentState.value = AgentState.IDLE
                            }
                        }
                        "transcript" -> {
                            val speakerStr = json.optString("speaker")
                            val speakerId = json.optString("speakerId").takeIf { it.isNotBlank() }
                            val speakerName = json.optString("speakerName").takeIf { it.isNotBlank() }
                            val segmentId = json.optString("segmentId").takeIf { it.isNotBlank() }
                            val localId = currentRoom?.localParticipant?.identity?.value
                            val speaker = when {
                                speakerId != null && localId != null ->
                                    if (speakerId == localId) Speaker.USER else Speaker.AGENT
                                speakerStr == "user" -> Speaker.USER
                                else -> Speaker.AGENT
                            }
                            val rawText = json.optString("text")
                            val messageText = if (speaker == Speaker.AGENT) stripVoiceTags(rawText) else rawText
                            val isFinal = json.optBoolean("is_final", true)
                            addOrUpdateMessage(
                                speaker = speaker,
                                text = messageText,
                                isFinal = isFinal,
                                segmentId = segmentId,
                                senderId = speakerId,
                                senderName = speakerName,
                            )
                        }
                        "metrics" -> {
                            val total = json.optInt("total_ms", -1)
                            if (total > 0) {
                                _latencyMs.value = total
                            }
                        }
                        "lesson_stage" -> {
                            val nextStage = json.toLessonStageUi()
                            _lessonStage.value = nextStage
                            _pronunciationEval.value = null
                            _writingEval.value = null
                            _rescuePayload.value = null
                            _audioAlert.value = null
                            _isQuietMode.value = nextStage.quietMode
                            syncMicForLessonStage(nextStage)
                        }
                        "lesson_turn" -> {
                            val turn = json.toLessonTurnUi()
                            if (turn.text.isNotBlank() || turn.textHidden) {
                                _lessonTurns.update { current ->
                                    val idx = current.indexOfFirst { it.id == turn.id }
                                    if (idx >= 0) {
                                        current.toMutableList().apply { set(idx, turn) }
                                    } else {
                                        (current + turn).takeLast(60)
                                    }
                                }
                            }
                        }
                        "lesson_turn_update" -> {
                            val targetId = json.optString("id")
                            val newLabel = json.optString("senderLabel").takeIf { it.isNotBlank() }
                            val newTranslation = json.optString("translation").takeIf { it.isNotBlank() }
                            val newText = json.optString("text").takeIf { it.isNotBlank() }
                            val hasFinal = json.has("isFinal")
                            val newIsFinal = json.optBoolean("isFinal", true)
                            val hasTextHidden = json.has("textHidden")
                            val newTextHidden = json.optBoolean("textHidden", false)
                            if (targetId.isNotBlank()) {
                                _lessonTurns.update { current ->
                                    current.map { t ->
                                        if (t.id == targetId) {
                                            t.copy(
                                                senderLabel = newLabel ?: t.senderLabel,
                                                translation = newTranslation ?: t.translation,
                                                text = newText ?: t.text,
                                                isFinal = if (hasFinal) newIsFinal else t.isFinal,
                                                textHidden = if (hasTextHidden) newTextHidden else t.textHidden,
                                                wordLookupEnabled = if (hasTextHidden && !newTextHidden && !t.isUser) true else t.wordLookupEnabled,
                                            )
                                        } else {
                                            t
                                        }
                                    }
                                }
                            }
                        }
                        "pronunciation_eval" -> {
                            _pronunciationEval.value = json.toPronunciationEvalUi()
                        }
                        "writing_eval" -> {
                            _writingEval.value = json.toWritingEvalUi()
                        }
                        "audio_alert" -> {
                            _audioAlert.value = json.toAudioAlertUi()
                        }
                        "lesson_checkpoint" -> {
                            _lessonCheckpointAck.value = json.toLessonCheckpointAckUi()
                        }
                        "rescue_payload" -> {
                            val rescue = json.toRescuePayloadUi()
                            if (rescue.action == "translate" && !rescue.turnId.isNullOrBlank() && rescue.text.isNotBlank()) {
                                _messages.update { list ->
                                    list.map { msg ->
                                        if (msg.id == rescue.turnId) msg.copy(translation = rescue.text) else msg
                                    }
                                }
                                _lessonTurns.update { list ->
                                    list.map { t ->
                                        if (t.id == rescue.turnId) t.copy(translation = rescue.text) else t
                                    }
                                }
                            } else {
                                _rescuePayload.value = rescue
                            }
                        }
                        "lesson_complete" -> {
                            val lessonId = json.optString("lessonId")
                            val evalObj = json.optJSONObject("evaluation") ?: JSONObject()
                            _completedLessonEvaluation.value = evalObj.toLessonEvaluation(lessonId)
                        }
                        "onboarding_turn" -> {
                            _onboardingEvents.tryEmit(json.toOnboardingVoiceTurnEvent())
                        }
                        "partner_joined" -> {
                            _partnerJoined.value = true
                        }
                    }
                } catch (e: Exception) {
                    Log.d(TAG, "Ignored non-json or unparsed data channel packet", e)
                }
            }
            is RoomEvent.Disconnected -> {
                _isReconnecting.value = false
                if (activeLessonMode && !manualDisconnect && _completedLessonEvaluation.value == null) {
                    _hasConnectionLost.value = true
                }
                _agentState.value = AgentState.DISCONNECTED
                _activeSpeaker.value = null
                _latencyMs.value = null
            }
            else -> Unit
        }
    }

    private suspend fun pollAudioLevels(room: Room) {
        var smoothUser = 0f
        var smoothAgent = 0f
        while (true) {
            val rawUser = if (_isMuted.value) 0f else room.localParticipant.audioLevel
            val rawAgent = room.remoteParticipants.values.maxOfOrNull { it.audioLevel } ?: 0f
            val targetUser = normalizeLevel(rawUser)
            val targetAgent = normalizeLevel(rawAgent)
            smoothUser = smoothLevel(smoothUser, targetUser)
            smoothAgent = smoothLevel(smoothAgent, targetAgent)
            _userAudioLevel.value = smoothUser
            _agentAudioLevel.value = smoothAgent
            delay(LEVEL_POLL_MS)
        }
    }

    /**
     * Suppresses ambient room-hum below [AUDIO_NOISE_FLOOR], then lifts LiveKit speech levels
     * (mostly 0..0.3) into a responsive 0..1 range.
     */
    private fun normalizeLevel(raw: Float): Float {
        val gated = ((raw - AUDIO_NOISE_FLOOR) / (1f - AUDIO_NOISE_FLOOR)).coerceAtLeast(0f)
        return (sqrt(gated) * 1.6f).coerceIn(0f, 1f)
    }

    private fun smoothLevel(prev: Float, target: Float): Float {
        val alpha = if (target >= prev) 0.45f else 0.25f
        val next = prev + (target - prev) * alpha
        return if (next < 0.01f && target == 0f) 0f else next
    }

    private fun addOrUpdateMessage(
        speaker: Speaker,
        text: String,
        isFinal: Boolean,
        segmentId: String? = null,
        senderId: String? = null,
        senderName: String? = null,
    ) {
        if (text.isBlank()) return
        _messages.update { currentList ->
            val matchIdx = if (segmentId != null) {
                currentList.indexOfLast { it.segmentId == segmentId }
            } else {
                currentList.indexOfLast {
                    it.speaker == speaker && !it.isFinal && it.senderId == senderId
                }.takeIf { it == currentList.lastIndex } ?: -1
            }
            if (matchIdx >= 0) {
                val existing = currentList[matchIdx]
                val updated = currentList.toMutableList()
                updated[matchIdx] = existing.copy(
                    speaker = speaker,
                    text = text,
                    isFinal = isFinal,
                    timestamp = System.currentTimeMillis(),
                    segmentId = segmentId ?: existing.segmentId,
                    senderId = senderId ?: existing.senderId,
                    senderName = senderName ?: existing.senderName,
                )
                updated
            } else {
                currentList + ChatMessage(
                    id = segmentId ?: "${System.currentTimeMillis()}-${Random.nextInt(1000, 9999)}",
                    speaker = speaker,
                    text = text,
                    isFinal = isFinal,
                    timestamp = System.currentTimeMillis(),
                    segmentId = segmentId,
                    senderId = senderId,
                    senderName = senderName,
                )
            }
        }
    }

    private fun syncMicForLessonStage(stage: LessonStageUi) {
        val room = currentRoom ?: return
        val writeRequired = stage.inputMode == "write_required"
        if (writeRequired && !_isMuted.value) {
            autoMutedForWrite = true
            _isMuted.value = true
            viewModelScope.launch {
                runCatching { room.localParticipant.setMicrophoneEnabled(false) }
            }
        } else if (!writeRequired && autoMutedForWrite && !stage.quietMode) {
            autoMutedForWrite = false
            _isMuted.value = false
            viewModelScope.launch {
                runCatching { room.localParticipant.setMicrophoneEnabled(true) }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        disconnectInternal()
    }

    companion object {
        private const val TAG = "VoiceSessionViewModel"
        private const val LEVEL_POLL_MS = 50L
        private const val AUDIO_NOISE_FLOOR = 0.015f

        private fun stripVoiceTags(text: String): String {
            return text
                .replace(Regex("<lang\\b[^>]*>([\\s\\S]*?)</lang>", RegexOption.IGNORE_CASE), "$1")
                .replace(Regex("\\[[a-zA-Z]{2,3}(?:-[a-zA-Z0-9]+)?\\]([\\s\\S]*?)\\[/[^\\]]+\\]", RegexOption.IGNORE_CASE), "$1")
                .replace(Regex("</?lang\\b[^>]*>", RegexOption.IGNORE_CASE), "")
                .replace(Regex("\\s{2,}"), " ")
                .trim()
        }
    }
}
