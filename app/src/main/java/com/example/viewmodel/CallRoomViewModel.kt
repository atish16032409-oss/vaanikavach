package com.example.viewmodel

import android.app.Application
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.InstantCallScamDetector
import com.example.ai.ScamAnalysisService
import com.example.model.CallRole
import com.example.model.CallRoomDemoScripts
import com.example.model.CallRoomFraudAnalysis
import com.example.model.DemoInjectLine
import com.example.model.FraudShieldStatus
import com.example.model.PeerCallStatus
import com.example.model.RoomTranscriptLine
import com.example.model.SpeechLanguage
import com.example.speech.LiveSpeechController
import com.example.webrtc.PeerJsBridgeListener
import com.example.webrtc.PeerJsCallController
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class CallRoomUiState(
    val selectedRole: CallRole? = null,
    val callStatus: PeerCallStatus = PeerCallStatus.IDLE,
    val incomingCallerPeerId: String? = null,
    val isMuted: Boolean = false,
    val callDurationSeconds: Int = 0,
    val isSpeechListening: Boolean = false,
    val micAudioLevel: Float = 0f,
    val partialSpeechText: String = "",
    val speechLanguage: SpeechLanguage = SpeechLanguage.ENGLISH_INDIA,
    val transcriptLines: List<RoomTranscriptLine> = emptyList(),
    val fraudAnalysis: CallRoomFraudAnalysis = CallRoomFraudAnalysis(),
    val isAnalyzing: Boolean = false,
    val demoModeEnabled: Boolean = false,
    val simulatedLineCursor: Int = 0,
    val errorMessage: String? = null,
    val statusNote: String? = null
)

class CallRoomViewModel(application: Application) : AndroidViewModel(application) {

    private val aiService = ScamAnalysisService()
    val peerController = PeerJsCallController()

    private val _uiState = MutableStateFlow(CallRoomUiState())
    val uiState: StateFlow<CallRoomUiState> = _uiState.asStateFlow()

    private var customGeminiApiKey: String = ""
    private var timerJob: Job? = null
    private var analysisJob: Job? = null
    private var periodicScanJob: Job? = null
    private var lastAnalyzedSnapshot: String = ""

    private val speechController = LiveSpeechController(
        context = application.applicationContext,
        onPartialText = { partial ->
            _uiState.update { it.copy(partialSpeechText = partial) }
            val previewTranscript = buildFullTranscriptText(
                lines = _uiState.value.transcriptLines,
                partialSpeaker = activeSpeakerLabel(),
                partialText = partial
            )
            applyInstantPreScan(previewTranscript)
            scheduleThreeSecondScanIfNeeded()
        },
        onFinalText = { finalChunk ->
            val speaker = activeSpeakerLabel()
            appendTranscriptLine(
                speaker = speaker,
                text = finalChunk,
                isRemote = false,
                broadcastToPeer = true
            )
            _uiState.update { it.copy(partialSpeechText = "") }
            triggerGeminiAnalysis(force = true)
        },
        onRmsChanged = { rms ->
            _uiState.update { it.copy(micAudioLevel = rms) }
        },
        onListeningStateChanged = { listening ->
            _uiState.update { it.copy(isSpeechListening = listening) }
        },
        onStatusMessage = { msg ->
            if (!msg.isNullOrBlank()) {
                _uiState.update { it.copy(statusNote = msg) }
            }
        }
    )

    init {
        peerController.listener = object : PeerJsBridgeListener {
            override fun onPeerReady(peerId: String) {
                _uiState.update {
                    it.copy(
                        callStatus = PeerCallStatus.READY,
                        errorMessage = null,
                        statusNote = "Registered on PeerJS as $peerId"
                    )
                }
            }

            override fun onOutgoingCallStarted(targetPeerId: String) {
                _uiState.update {
                    it.copy(
                        callStatus = PeerCallStatus.CALLING,
                        errorMessage = null,
                        statusNote = "Ringing $targetPeerId via WebRTC…"
                    )
                }
            }

            override fun onIncomingCall(remotePeerId: String) {
                triggerHapticPulse()
                _uiState.update {
                    it.copy(
                        callStatus = PeerCallStatus.INCOMING,
                        incomingCallerPeerId = remotePeerId,
                        errorMessage = null,
                        statusNote = "Incoming WebRTC audio call from $remotePeerId"
                    )
                }
            }

            override fun onCallConnected(remotePeerId: String) {
                _uiState.update {
                    it.copy(
                        callStatus = PeerCallStatus.CONNECTED,
                        incomingCallerPeerId = null,
                        errorMessage = null,
                        statusNote = "Live WebRTC audio connected. Capturing speech & scanning with Gemini AI…"
                    )
                }
                startCallTimer()
                startLiveSpeechRecognition()
            }

            override fun onCallEnded(reason: String) {
                stopCallTimer()
                speechController.stopListening()
                periodicScanJob?.cancel()
                _uiState.update { current ->
                    val nextStatus = if (current.selectedRole != null) {
                        if (reason.contains("Left", ignoreCase = true)) PeerCallStatus.IDLE else PeerCallStatus.ENDED
                    } else {
                        PeerCallStatus.IDLE
                    }
                    current.copy(
                        callStatus = nextStatus,
                        incomingCallerPeerId = null,
                        isMuted = false,
                        isSpeechListening = false,
                        micAudioLevel = 0f,
                        partialSpeechText = "",
                        statusNote = reason
                    )
                }
            }

            override fun onRemoteTranscript(speaker: String, text: String) {
                appendTranscriptLine(
                    speaker = speaker,
                    text = text,
                    isRemote = true,
                    broadcastToPeer = false
                )
                triggerGeminiAnalysis(force = true)
            }

            override fun onMuteStateChanged(isMuted: Boolean) {
                _uiState.update { it.copy(isMuted = isMuted) }
            }

            override fun onPeerError(message: String) {
                _uiState.update { current ->
                    val recoveredStatus = when {
                        current.callStatus == PeerCallStatus.CALLING -> PeerCallStatus.READY
                        current.callStatus == PeerCallStatus.REGISTERING -> PeerCallStatus.IDLE
                        else -> current.callStatus
                    }
                    current.copy(
                        callStatus = recoveredStatus,
                        errorMessage = message
                    )
                }
            }
        }
    }

    fun syncCustomApiKey(apiKey: String) {
        customGeminiApiKey = apiKey
    }

    fun joinAsRole(role: CallRole) {
        speechController.stopListening()
        stopCallTimer()
        _uiState.update {
            it.copy(
                selectedRole = role,
                callStatus = PeerCallStatus.REGISTERING,
                incomingCallerPeerId = null,
                errorMessage = null,
                statusNote = "Registering PeerJS ID ${role.peerId}…"
            )
        }
        peerController.joinRole(role.peerId)
    }

    fun leaveRole() {
        speechController.stopListening()
        stopCallTimer()
        periodicScanJob?.cancel()
        peerController.leaveRoom()
        _uiState.update {
            it.copy(
                selectedRole = null,
                callStatus = PeerCallStatus.IDLE,
                incomingCallerPeerId = null,
                isMuted = false,
                callDurationSeconds = 0,
                isSpeechListening = false,
                partialSpeechText = "",
                errorMessage = null,
                statusNote = "Left WebRTC Call Room."
            )
        }
    }

    fun callPeer2() {
        val state = _uiState.value
        if (state.selectedRole != CallRole.CALLER_1) {
            _uiState.update {
                it.copy(errorMessage = "Tap 'Join as caller-1 (Caller)' first to place a call.")
            }
            return
        }
        _uiState.update {
            it.copy(
                callStatus = PeerCallStatus.CALLING,
                errorMessage = null,
                statusNote = "Calling caller-2 (${CallRole.CALLER_2.peerId})…"
            )
        }
        peerController.startCall(CallRole.CALLER_2.peerId)
    }

    fun acceptIncomingCall() {
        _uiState.update {
            it.copy(
                errorMessage = null,
                statusNote = "Connecting audio stream…"
            )
        }
        peerController.acceptIncomingCall()
    }

    fun declineIncomingCall() {
        peerController.declineIncomingCall()
        _uiState.update {
            it.copy(
                callStatus = PeerCallStatus.READY,
                incomingCallerPeerId = null,
                statusNote = "Incoming call declined. Ready for next call."
            )
        }
    }

    fun toggleMute() {
        val nextMuted = !_uiState.value.isMuted
        peerController.setMuted(nextMuted)
        _uiState.update { it.copy(isMuted = nextMuted) }
    }

    fun hangUpCall() {
        peerController.hangUp()
        stopCallTimer()
        speechController.stopListening()
        periodicScanJob?.cancel()
        _uiState.update {
            it.copy(
                callStatus = if (it.selectedRole != null) PeerCallStatus.ENDED else PeerCallStatus.IDLE,
                isMuted = false,
                isSpeechListening = false,
                partialSpeechText = "",
                statusNote = "Call Ended"
            )
        }
    }

    fun toggleLiveSpeechCapture() {
        if (_uiState.value.isSpeechListening) {
            speechController.stopListening()
            _uiState.update {
                it.copy(
                    isSpeechListening = false,
                    statusNote = "Speech-to-text paused."
                )
            }
        } else {
            startLiveSpeechRecognition()
        }
    }

    fun setSpeechLanguage(lang: SpeechLanguage) {
        _uiState.update { it.copy(speechLanguage = lang) }
        if (_uiState.value.isSpeechListening) {
            speechController.stopListening()
            startLiveSpeechRecognition()
        }
    }

    fun setMicPermissionDeniedError() {
        _uiState.update {
            it.copy(
                errorMessage = "Microphone permission denied. Grant mic permission to make live WebRTC calls or use Demo Mode / Simulate Next Scam Line below."
            )
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun toggleDemoMode(enabled: Boolean) {
        _uiState.update {
            it.copy(
                demoModeEnabled = enabled,
                statusNote = if (enabled) {
                    "Demo Mode active — tap the 3 test lines below for instant SAFE → SUSPICIOUS → FRAUD detection."
                } else {
                    "Demo Mode hidden."
                }
            )
        }
    }

    fun injectDemoLine(line: DemoInjectLine) {
        appendTranscriptLine(
            speaker = line.speaker,
            text = line.text,
            isRemote = false,
            broadcastToPeer = _uiState.value.callStatus == PeerCallStatus.CONNECTED
        )
        triggerGeminiAnalysis(force = true)
    }

    fun simulateNextScamLine() {
        val scriptLines = CallRoomDemoScripts.stageScamFallbackLines
        val idx = _uiState.value.simulatedLineCursor % scriptLines.size
        val (speaker, text) = scriptLines[idx]
        _uiState.update { it.copy(simulatedLineCursor = idx + 1) }
        appendTranscriptLine(
            speaker = speaker,
            text = text,
            isRemote = false,
            broadcastToPeer = _uiState.value.callStatus == PeerCallStatus.CONNECTED
        )
        triggerGeminiAnalysis(force = true)
    }

    fun resetTranscriptAndShield() {
        analysisJob?.cancel()
        periodicScanJob?.cancel()
        lastAnalyzedSnapshot = ""
        _uiState.update {
            it.copy(
                transcriptLines = emptyList(),
                partialSpeechText = "",
                fraudAnalysis = CallRoomFraudAnalysis(),
                isAnalyzing = false,
                simulatedLineCursor = 0,
                errorMessage = null,
                statusNote = "Transcript & Fraud Shield reset."
            )
        }
    }

    private fun startLiveSpeechRecognition() {
        runCatching {
            speechController.startListening(_uiState.value.speechLanguage)
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isSpeechListening = false,
                    statusNote = err.localizedMessage
                        ?: "Live speech capture unavailable on this device. Use 'Simulate Next Scam Line' or Demo Mode."
                )
            }
        }
    }

    private fun activeSpeakerLabel(): String =
        _uiState.value.selectedRole?.shortId ?: "caller-1"

    private fun appendTranscriptLine(
        speaker: String,
        text: String,
        isRemote: Boolean,
        broadcastToPeer: Boolean
    ) {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return

        val timeLabel = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val newLine = RoomTranscriptLine(
            id = UUID.randomUUID().toString(),
            speaker = speaker,
            text = cleaned,
            timestampLabel = timeLabel,
            isRemote = isRemote
        )

        var updatedTranscript = ""
        _uiState.update { current ->
            val updatedList = current.transcriptLines + newLine
            updatedTranscript = buildFullTranscriptText(updatedList, null, "")
            current.copy(transcriptLines = updatedList)
        }

        if (broadcastToPeer) {
            peerController.sendTranscriptLine(speaker, cleaned)
        }

        applyInstantPreScan(updatedTranscript)
    }

    private fun applyInstantPreScan(fullTranscript: String) {
        val preScan = InstantCallScamDetector.evaluateCallRoom(fullTranscript) ?: return
        val wasFraud = _uiState.value.fraudAnalysis.status == FraudShieldStatus.FRAUD
        if (preScan.status == FraudShieldStatus.FRAUD && !wasFraud) {
            triggerHapticPulse()
        }
        _uiState.update { current ->
            // Keep AI verified if exact same transcript was already verified
            if (current.fraudAnalysis.isAiVerified && lastAnalyzedSnapshot == fullTranscript) {
                current
            } else {
                current.copy(fraudAnalysis = preScan)
            }
        }
    }

    private fun scheduleThreeSecondScanIfNeeded() {
        if (periodicScanJob?.isActive == true) return
        periodicScanJob = viewModelScope.launch {
            delay(3_000L)
            triggerGeminiAnalysis(force = false)
        }
    }

    private fun triggerGeminiAnalysis(force: Boolean) {
        val state = _uiState.value
        val fullTranscript = buildFullTranscriptText(
            lines = state.transcriptLines,
            partialSpeaker = activeSpeakerLabel(),
            partialText = state.partialSpeechText
        )
        if (fullTranscript.length < 6) return
        if (!force && fullTranscript == lastAnalyzedSnapshot) return

        lastAnalyzedSnapshot = fullTranscript
        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            _uiState.update { it.copy(isAnalyzing = true) }
            val result = aiService.analyzeCallRoomConversation(
                conversationTranscript = fullTranscript,
                customApiKey = customGeminiApiKey
            )
            result.fold(
                onSuccess = { analysis ->
                    if (analysis.status == FraudShieldStatus.FRAUD) {
                        triggerHapticPulse()
                    }
                    _uiState.update {
                        it.copy(
                            fraudAnalysis = analysis,
                            isAnalyzing = false,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isAnalyzing = false,
                            errorMessage = err.message ?: "Gemini fraud scan failed."
                        )
                    }
                }
            )
        }
    }

    private fun buildFullTranscriptText(
        lines: List<RoomTranscriptLine>,
        partialSpeaker: String?,
        partialText: String
    ): String = buildString {
        lines.forEach { line ->
            appendLine("${line.speaker}: ${line.text}")
        }
        if (partialText.isNotBlank() && !partialSpeaker.isNullOrBlank()) {
            appendLine("$partialSpeaker: ${partialText.trim()}")
        }
    }.trim()

    private fun startCallTimer() {
        timerJob?.cancel()
        _uiState.update { it.copy(callDurationSeconds = 0) }
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1_000L)
                _uiState.update { it.copy(callDurationSeconds = it.callDurationSeconds + 1) }
            }
        }
    }

    private fun stopCallTimer() {
        timerJob?.cancel()
    }

    @Suppress("DEPRECATION")
    private fun triggerHapticPulse() {
        runCatching {
            val ctx = getApplication<Application>().applicationContext
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                ctx.getSystemService(Vibrator::class.java)
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(
                        VibrationEffect.createWaveform(longArrayOf(0, 120, 70, 160), -1)
                    )
                } else {
                    vibrator.vibrate(220L)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        analysisJob?.cancel()
        periodicScanJob?.cancel()
        speechController.release()
        peerController.leaveRoom()
    }
}
