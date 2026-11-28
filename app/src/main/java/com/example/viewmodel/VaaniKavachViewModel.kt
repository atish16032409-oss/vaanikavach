package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.InstantCallScamDetector
import com.example.ai.ScamAnalysisService
import com.example.data.VaaniKavachStore
import com.example.model.AnalysisUiState
import com.example.model.AudioUploadUiState
import com.example.model.BuiltInSampleScripts
import com.example.model.CallThreatAnalysis
import com.example.model.CyberCellStats
import com.example.model.FamilyAlertLog
import com.example.model.FamilyContact
import com.example.model.IncidentReport1930
import com.example.model.InterceptLogEntry
import com.example.model.NavTab
import com.example.model.ReportGenState
import com.example.model.SampleCallScript
import com.example.model.ScamCategory
import com.example.model.SpeechLanguage
import com.example.model.ThreatVerdict
import com.example.speech.LiveSpeechController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class VaaniUiState(
    val selectedTab: NavTab = NavTab.CALL_ROOM,
    val callerName: String = "Unknown Caller",
    val callerNumber: String = "+91 98XXX XXXXX",
    val callerTag: String = "Incoming Unverified • India",
    val isCallActive: Boolean = false,
    val isListening: Boolean = false,
    val isLiveSimulatingCall: Boolean = false,
    val callDurationSeconds: Int = 0,
    val speechLanguage: SpeechLanguage = SpeechLanguage.ENGLISH_INDIA,
    val micAudioLevel: Float = 0f,
    val speechStatusMessage: String? = null,
    val transcriptText: String = "",
    val partialSpeechText: String = "",
    val selectedScriptId: String? = null,
    val analysisState: AnalysisUiState = AnalysisUiState.Idle,
    val livePreviewAnalysis: CallThreatAnalysis? = null,
    val lastThreatAnalysis: CallThreatAnalysis? = null,
    val isOverlayAlertVisible: Boolean = false,
    val autoAlertTriggeredForCurrentCall: Boolean = false,
    val callBlockedBanner: String? = null,
    val audioUploadState: AudioUploadUiState = AudioUploadUiState.Idle,

    // Gemini API Settings
    val customGeminiApiKey: String = "",
    val isSettingsDialogOpen: Boolean = false,

    // Family & 1930 state
    val autoAlertEnabled: Boolean = true,
    val familyContact: FamilyContact = FamilyContact(),
    val familyAlertLogs: List<FamilyAlertLog> = emptyList(),
    val reportGenState: ReportGenState = ReportGenState.Idle,
    val savedReports: List<IncidentReport1930> = emptyList(),

    // Cyber Cell Dashboard state
    val stats: CyberCellStats = CyberCellStats(),
    val recentIntercepts: List<InterceptLogEntry> = defaultNetworkIntercepts(),
    val federatedActiveNodes: Int = 14820,
    val federatedLastSyncLabel: String = "Synced just now"
) {
    val isUsingCustomApiKey: Boolean
        get() = customGeminiApiKey.isNotBlank()
}

private fun defaultNetworkIntercepts(): List<InterceptLogEntry> = listOf(
    InterceptLogEntry(
        id = "net-1",
        callerNumber = "+91 98214 XXXXX",
        scamCategory = ScamCategory.DIGITAL_ARREST,
        verdict = ThreatVerdict.SCAM_DANGER,
        riskScore = 96,
        timestampLabel = "Mumbai Cluster • 4m ago",
        isUserDeviceScan = false
    ),
    InterceptLogEntry(
        id = "net-2",
        callerNumber = "+91 87990 XXXXX",
        scamCategory = ScamCategory.KYC_OTP,
        verdict = ThreatVerdict.SCAM_DANGER,
        riskScore = 91,
        timestampLabel = "Delhi NCR • 11m ago",
        isUserDeviceScan = false
    ),
    InterceptLogEntry(
        id = "net-3",
        callerNumber = "+91 70451 XXXXX",
        scamCategory = ScamCategory.VOICE_DEEPFAKE,
        verdict = ThreatVerdict.SCAM_DANGER,
        riskScore = 88,
        timestampLabel = "Bengaluru • 19m ago",
        isUserDeviceScan = false
    )
)

class VaaniKavachViewModel(application: Application) : AndroidViewModel(application) {

    private val store = VaaniKavachStore(application.applicationContext)
    private val aiService = ScamAnalysisService()

    private val _uiState = MutableStateFlow(VaaniUiState())
    val uiState: StateFlow<VaaniUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private var analysisJob: Job? = null
    private var partialDebounceJob: Job? = null
    private var liveDemoJob: Job? = null
    private var audioAnalysisJob: Job? = null
    private var federatedHeartbeatJob: Job? = null

    private val speechController = LiveSpeechController(
        context = application.applicationContext,
        onPartialText = { partial ->
            var combined = ""
            var callerNum = ""
            _uiState.update { current ->
                combined = buildString {
                    append(current.transcriptText.trim())
                    if (partial.isNotBlank()) {
                        if (isNotEmpty()) append(' ')
                        append(partial.trim())
                    }
                }.trim()
                callerNum = current.callerNumber
                current.copy(partialSpeechText = partial)
            }
            applyInstantPreScan(combined, callerNum)
            scheduleDebouncedLiveAiScan(combined)
        },
        onFinalText = { finalChunk ->
            var updatedTranscript = ""
            var callerNum = ""
            _uiState.update { current ->
                val merged = if (current.transcriptText.isBlank()) {
                    finalChunk
                } else {
                    "${current.transcriptText.trim()} $finalChunk"
                }
                updatedTranscript = merged
                callerNum = current.callerNumber
                current.copy(
                    transcriptText = merged,
                    partialSpeechText = ""
                )
            }
            applyInstantPreScan(updatedTranscript, callerNum)
            if (updatedTranscript.length >= 4) {
                partialDebounceJob?.cancel()
                analyzeCurrentTranscript(autoTriggered = true)
            }
        },
        onRmsChanged = { rms ->
            _uiState.update { it.copy(micAudioLevel = rms) }
        },
        onListeningStateChanged = { listening ->
            _uiState.update { it.copy(isListening = listening) }
        },
        onStatusMessage = { msg ->
            _uiState.update { it.copy(speechStatusMessage = msg) }
        }
    )

    init {
        viewModelScope.launch {
            store.stateFlow.collect { persisted ->
                _uiState.update {
                    it.copy(
                        autoAlertEnabled = persisted.autoAlertEnabled,
                        familyContact = persisted.familyContact,
                        stats = persisted.stats,
                        savedReports = persisted.savedReports,
                        customGeminiApiKey = persisted.customGeminiApiKey
                    )
                }
            }
        }
        startFederatedPulse()
    }

    private fun startFederatedPulse() {
        federatedHeartbeatJob?.cancel()
        federatedHeartbeatJob = viewModelScope.launch {
            val deltas = listOf(12, -5, 19, 8, -3, 24)
            var idx = 0
            while (isActive) {
                delay(6_000L)
                val delta = deltas[idx % deltas.size]
                idx++
                _uiState.update {
                    it.copy(
                        federatedActiveNodes = (it.federatedActiveNodes + delta).coerceAtLeast(14500),
                        federatedLastSyncLabel = "Synced ${SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())}"
                    )
                }
            }
        }
    }

    fun openSettingsDialog() {
        _uiState.update { it.copy(isSettingsDialogOpen = true) }
    }

    fun dismissSettingsDialog() {
        _uiState.update { it.copy(isSettingsDialogOpen = false) }
    }

    fun saveCustomGeminiApiKey(apiKey: String) {
        viewModelScope.launch {
            store.saveCustomGeminiApiKey(apiKey.trim())
            _uiState.update { it.copy(isSettingsDialogOpen = false) }
        }
    }

    fun clearCustomGeminiApiKey() {
        viewModelScope.launch {
            store.saveCustomGeminiApiKey("")
            _uiState.update { it.copy(isSettingsDialogOpen = false) }
        }
    }

    fun dismissOverlayAlert() {
        _uiState.update { it.copy(isOverlayAlertVisible = false) }
    }

    fun selectTab(tab: NavTab) {
        _uiState.update { it.copy(selectedTab = tab) }
    }

    fun setSpeechLanguage(language: SpeechLanguage) {
        _uiState.update { it.copy(speechLanguage = language) }
        if (_uiState.value.isListening) {
            speechController.stopListening()
            speechController.startListening(language)
        }
    }

    fun startCallAndListen() {
        liveDemoJob?.cancel()
        partialDebounceJob?.cancel()
        _uiState.update {
            it.copy(
                isCallActive = true,
                isLiveSimulatingCall = false,
                callBlockedBanner = null,
                isOverlayAlertVisible = false,
                autoAlertTriggeredForCurrentCall = false,
                speechStatusMessage = "Connecting VaaniKavach Live Shield…"
            )
        }
        startCallTimer()
        runCatching {
            speechController.startListening(_uiState.value.speechLanguage)
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isListening = false,
                    micAudioLevel = 0f,
                    speechStatusMessage = err.localizedMessage
                        ?: "Live speech recognition unavailable on this device. Tap a 1-Tap Live Call Test below."
                )
            }
        }
    }

    /**
     * Streams a realistic working live call (Digital Arrest, OTP/KYC Bank Scam, or Safe Family Call)
     * chunk-by-chunk with live waveform + instant sub-second Risk % + real Gemini AI verification.
     */
    fun startLiveDemoCall(script: SampleCallScript) {
        speechController.stopListening()
        liveDemoJob?.cancel()
        partialDebounceJob?.cancel()
        analysisJob?.cancel()

        _uiState.update {
            it.copy(
                callerName = script.callerName,
                callerNumber = script.callerNumber,
                callerTag = script.callerTag,
                isCallActive = true,
                isListening = false,
                isLiveSimulatingCall = true,
                isOverlayAlertVisible = false,
                transcriptText = "",
                partialSpeechText = "",
                selectedScriptId = script.id,
                analysisState = AnalysisUiState.Idle,
                livePreviewAnalysis = null,
                autoAlertTriggeredForCurrentCall = false,
                callBlockedBanner = null,
                micAudioLevel = 0.65f,
                speechStatusMessage = "Live call connected — VaaniKavach listening in real time…"
            )
        }
        startCallTimer()

        val sentences = script.transcript
            .split(Regex("(?<=[.!?।])\\s+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .ifEmpty { listOf(script.transcript) }

        liveDemoJob = viewModelScope.launch {
            val builder = StringBuilder()
            var aiTriggeredEarly = false
            val waveLevels = listOf(0.55f, 0.88f, 0.72f, 0.94f, 0.64f)

            sentences.forEachIndexed { index, sentence ->
                if (!isActive) return@launch
                if (builder.isNotEmpty()) builder.append(' ')
                builder.append(sentence)
                val currentText = builder.toString()

                _uiState.update {
                    it.copy(
                        transcriptText = currentText,
                        partialSpeechText = "",
                        micAudioLevel = waveLevels[index % waveLevels.size],
                        speechStatusMessage = if (index < sentences.lastIndex) {
                            "Live caller speaking… analyzing in real time"
                        } else {
                            "Live transcript captured — Gemini AI verified"
                        }
                    )
                }

                // Instant <5ms Risk % + FAKE / SAFE verdict on the very first sentence (<0.5s!)
                val preview = applyInstantPreScan(currentText, script.callerNumber)

                // Trigger fast Gemini AI verification as soon as strong signal arrives or on 2nd sentence
                if (!aiTriggeredEarly && (index == 1 || (preview != null && preview.riskScore > 70) || index == sentences.lastIndex)) {
                    aiTriggeredEarly = true
                    analyzeCurrentTranscript(autoTriggered = true)
                }

                if (index < sentences.lastIndex) {
                    delay(480L)
                }
            }

            // Final authoritative Gemini AI pass over complete transcript
            _uiState.update { it.copy(isLiveSimulatingCall = false, micAudioLevel = 0.25f) }
            analyzeCurrentTranscript(autoTriggered = true)
        }
    }

    private fun applyInstantPreScan(transcript: String, callerNumber: String): CallThreatAnalysis? {
        val instant = InstantCallScamDetector.evaluate(transcript, callerNumber) ?: return null
        val isCritical = instant.riskScore > 70
        val currentState = _uiState.value
        val wasAlreadyCritical = (currentState.livePreviewAnalysis?.riskScore ?: 0) > 70

        if (isCritical && !wasAlreadyCritical) {
            triggerDangerHaptic()
        }

        _uiState.update { state ->
            state.copy(
                livePreviewAnalysis = instant,
                lastThreatAnalysis = if (state.analysisState is AnalysisUiState.Result && state.lastThreatAnalysis?.isAiVerified == true && state.lastThreatAnalysis.transcriptSnapshot == transcript) {
                    state.lastThreatAnalysis
                } else {
                    instant
                },
                isOverlayAlertVisible = if (isCritical) true else state.isOverlayAlertVisible
            )
        }
        return instant
    }

    private fun scheduleDebouncedLiveAiScan(combinedText: String) {
        if (combinedText.length < 10) return
        partialDebounceJob?.cancel()
        partialDebounceJob = viewModelScope.launch {
            delay(550L)
            analyzeCurrentTranscript(autoTriggered = true)
        }
    }

    fun stopListeningOnly() {
        liveDemoJob?.cancel()
        partialDebounceJob?.cancel()
        speechController.stopListening()
        _uiState.update {
            it.copy(
                isListening = false,
                isLiveSimulatingCall = false,
                micAudioLevel = 0f,
                speechStatusMessage = "Mic paused. You can edit the transcript or run AI Scan."
            )
        }
    }

    fun endAndBlockCall() {
        liveDemoJob?.cancel()
        partialDebounceJob?.cancel()
        speechController.stopListening()
        timerJob?.cancel()
        val state = _uiState.value
        val activeAnalysis = state.lastThreatAnalysis ?: state.livePreviewAnalysis
        val activeCategory = activeAnalysis?.scamCategory
        val wasScam = (activeAnalysis?.riskScore ?: 0) > 70 ||
            (activeAnalysis != null && activeAnalysis.verdict != ThreatVerdict.SAFE)

        _uiState.update {
            it.copy(
                isCallActive = false,
                isListening = false,
                isLiveSimulatingCall = false,
                isOverlayAlertVisible = false,
                micAudioLevel = 0f,
                speechStatusMessage = null,
                callBlockedBanner = if (wasScam) {
                    "Call disconnected & ${state.callerNumber} blocked on VaaniKavach Shield."
                } else {
                    "Call ended safely."
                }
            )
        }
        if (wasScam && activeCategory != null && activeCategory != ScamCategory.SAFE_CALL) {
            viewModelScope.launch {
                store.recordBlockedScam(activeCategory)
            }
        }
    }

    fun updateTranscriptText(text: String) {
        val callerNum = _uiState.value.callerNumber
        _uiState.update {
            it.copy(
                transcriptText = text,
                selectedScriptId = null
            )
        }
        if (text.trim().length >= 4) {
            applyInstantPreScan(text.trim(), callerNum)
        }
    }

    fun clearCallSession() {
        liveDemoJob?.cancel()
        partialDebounceJob?.cancel()
        speechController.stopListening()
        timerJob?.cancel()
        analysisJob?.cancel()
        _uiState.update {
            it.copy(
                callerName = "Unknown Caller",
                callerNumber = "+91 98XXX XXXXX",
                callerTag = "Incoming Unverified • India",
                isCallActive = false,
                isListening = false,
                isLiveSimulatingCall = false,
                isOverlayAlertVisible = false,
                callDurationSeconds = 0,
                micAudioLevel = 0f,
                speechStatusMessage = null,
                transcriptText = "",
                partialSpeechText = "",
                selectedScriptId = null,
                analysisState = AnalysisUiState.Idle,
                livePreviewAnalysis = null,
                autoAlertTriggeredForCurrentCall = false,
                callBlockedBanner = null
            )
        }
    }

    fun selectSampleScript(script: SampleCallScript) {
        liveDemoJob?.cancel()
        partialDebounceJob?.cancel()
        speechController.stopListening()
        _uiState.update {
            it.copy(
                callerName = script.callerName,
                callerNumber = script.callerNumber,
                callerTag = script.callerTag,
                isCallActive = true,
                isListening = false,
                isLiveSimulatingCall = false,
                isOverlayAlertVisible = false,
                transcriptText = script.transcript,
                partialSpeechText = "",
                selectedScriptId = script.id,
                autoAlertTriggeredForCurrentCall = false,
                callBlockedBanner = null,
                speechStatusMessage = "Loaded sample script: ${script.title}"
            )
        }
        startCallTimer()
        applyInstantPreScan(script.transcript, script.callerNumber)
        analyzeCurrentTranscript(autoTriggered = false)
    }

    fun analyzeCurrentTranscript(autoTriggered: Boolean = false) {
        val state = _uiState.value
        val fullTranscript = buildString {
            append(state.transcriptText.trim())
            if (state.partialSpeechText.isNotBlank()) {
                if (isNotEmpty()) append(' ')
                append(state.partialSpeechText.trim())
            }
        }.trim()

        if (fullTranscript.length < 4) {
            if (!autoTriggered) {
                _uiState.update {
                    it.copy(
                        analysisState = AnalysisUiState.Error(
                            "Speak into the microphone, paste a call transcript, or tap a 1-Tap Live Call Test first."
                        )
                    )
                }
            }
            return
        }

        // Instant <5ms pre-scan ensures user sees Risk % and FAKE/SAFE status within a second
        applyInstantPreScan(fullTranscript, state.callerNumber)

        analysisJob?.cancel()
        analysisJob = viewModelScope.launch {
            _uiState.update { it.copy(analysisState = AnalysisUiState.Analyzing) }
            val result = aiService.analyzeTranscript(
                callerNumber = state.callerNumber,
                callerLabel = state.callerName,
                transcript = fullTranscript,
                customApiKey = state.customGeminiApiKey
            )

            result.fold(
                onSuccess = { analysis ->
                    val verifiedAnalysis = analysis.copy(isAiVerified = true)
                    val timeLabel = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                    val newIntercept = InterceptLogEntry(
                        id = UUID.randomUUID().toString(),
                        callerNumber = verifiedAnalysis.callerNumber,
                        scamCategory = verifiedAnalysis.scamCategory,
                        verdict = verifiedAnalysis.verdict,
                        riskScore = verifiedAnalysis.riskScore,
                        timestampLabel = "This Device • $timeLabel",
                        isUserDeviceScan = true
                    )

                    val isCriticalScam = verifiedAnalysis.riskScore > 70
                    val shouldTriggerFamilyAlert =
                        isCriticalScam &&
                            _uiState.value.autoAlertEnabled &&
                            !_uiState.value.autoAlertTriggeredForCurrentCall

                    if (isCriticalScam) {
                        triggerDangerHaptic()
                        store.recordBlockedScam(verifiedAnalysis.scamCategory)
                    }

                    val newFamilyAlert = if (shouldTriggerFamilyAlert) {
                        FamilyAlertLog(
                            id = UUID.randomUUID().toString(),
                            recipientName = _uiState.value.familyContact.name,
                            callerNumber = verifiedAnalysis.callerNumber,
                            scamCategory = verifiedAnalysis.scamType,
                            riskScore = verifiedAnalysis.riskScore,
                            timestampLabel = timeLabel
                        )
                    } else null

                    _uiState.update { current ->
                        current.copy(
                            analysisState = AnalysisUiState.Result(verifiedAnalysis),
                            livePreviewAnalysis = verifiedAnalysis,
                            lastThreatAnalysis = verifiedAnalysis,
                            isOverlayAlertVisible = isCriticalScam,
                            autoAlertTriggeredForCurrentCall =
                                current.autoAlertTriggeredForCurrentCall || shouldTriggerFamilyAlert,
                            familyAlertLogs = if (newFamilyAlert != null) {
                                listOf(newFamilyAlert) + current.familyAlertLogs
                            } else {
                                current.familyAlertLogs
                            },
                            recentIntercepts = (listOf(newIntercept) + current.recentIntercepts).take(12)
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            analysisState = AnalysisUiState.Error(
                                error.message ?: "Unable to verify with Gemini AI right now."
                            )
                        )
                    }
                }
            )
        }
    }

    fun clearAudioUploadState() {
        audioAnalysisJob?.cancel()
        _uiState.update { it.copy(audioUploadState = AudioUploadUiState.Idle) }
    }

    fun analyzeUploadedAudioUri(uri: Uri) {
        audioAnalysisJob?.cancel()
        audioAnalysisJob = viewModelScope.launch {
            val ctx = getApplication<Application>().applicationContext
            val resolver = ctx.contentResolver

            val meta = withContext(Dispatchers.IO) {
                var displayName = "voice_clip.mp3"
                var byteSize = -1L
                runCatching {
                    resolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (cursor.moveToFirst()) {
                            if (nameIdx >= 0) {
                                displayName = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: displayName
                            }
                            if (sizeIdx >= 0) {
                                byteSize = cursor.getLong(sizeIdx)
                            }
                        }
                    }
                }
                val mime = resolver.getType(uri) ?: if (displayName.lowercase(Locale.US).endsWith(".wav")) {
                    "audio/wav"
                } else {
                    "audio/mpeg"
                }
                Triple(displayName, byteSize, mime)
            }

            val fileName = meta.first
            val reportedSize = meta.second
            val mimeType = meta.third
            val lowerName = fileName.lowercase(Locale.US)
            val isSupportedFormat = lowerName.endsWith(".mp3") ||
                lowerName.endsWith(".wav") ||
                mimeType.lowercase(Locale.US).contains("mpeg") ||
                mimeType.lowercase(Locale.US).contains("mp3") ||
                mimeType.lowercase(Locale.US).contains("wav") ||
                mimeType.lowercase(Locale.US).startsWith("audio/")

            if (!isSupportedFormat) {
                _uiState.update {
                    it.copy(
                        audioUploadState = AudioUploadUiState.Error(
                            fileName = fileName,
                            message = "Unsupported file format. Please select a short .mp3 or .wav audio clip."
                        )
                    )
                }
                return@launch
            }

            val initialSizeLabel = formatFileSize(reportedSize)
            _uiState.update {
                it.copy(
                    audioUploadState = AudioUploadUiState.Analyzing(
                        fileName = fileName,
                        fileSizeLabel = initialSizeLabel,
                        mimeType = mimeType
                    )
                )
            }

            val bytesResult = withContext(Dispatchers.IO) {
                runCatching {
                    val maxReadBytes = 18 * 1024 * 1024
                    resolver.openInputStream(uri)?.use { input ->
                        val buffer = ByteArray(16 * 1024)
                        val out = ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            total += read
                            if (total > maxReadBytes) {
                                throw IllegalArgumentException("Audio clip exceeds 18 MB limit. Please upload a shorter .mp3 or .wav voice clip.")
                            }
                            out.write(buffer, 0, read)
                        }
                        out.toByteArray()
                    } ?: throw IllegalStateException("Could not open the selected audio file.")
                }
            }

            val audioBytes = bytesResult.getOrElse { err ->
                _uiState.update {
                    it.copy(
                        audioUploadState = AudioUploadUiState.Error(
                            fileName = fileName,
                            message = err.message ?: "Unable to read the selected audio clip."
                        )
                    )
                }
                return@launch
            }

            val actualSizeLabel = formatFileSize(audioBytes.size.toLong())
            _uiState.update {
                it.copy(
                    audioUploadState = AudioUploadUiState.Analyzing(
                        fileName = fileName,
                        fileSizeLabel = actualSizeLabel,
                        mimeType = mimeType
                    )
                )
            }

            val result = aiService.analyzeAudioClip(
                audioBytes = audioBytes,
                mimeType = mimeType,
                fileName = fileName,
                fileSizeLabel = actualSizeLabel,
                customApiKey = _uiState.value.customGeminiApiKey
            )

            result.fold(
                onSuccess = { audioResult ->
                    val timeLabel = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
                    val isCritical = audioResult.scamRiskScore > 70
                    val intercept = InterceptLogEntry(
                        id = UUID.randomUUID().toString(),
                        callerNumber = "Audio: ${audioResult.fileName}",
                        scamCategory = audioResult.scamCategory,
                        verdict = audioResult.verdict,
                        riskScore = audioResult.scamRiskScore,
                        timestampLabel = "Voice Clip • $timeLabel",
                        isUserDeviceScan = true
                    )

                    if (isCritical || audioResult.deepfakeConfidence > 70) {
                        triggerDangerHaptic()
                        store.recordBlockedScam(audioResult.scamCategory)
                    }

                    val bridgedAnalysis = CallThreatAnalysis(
                        riskScore = audioResult.scamRiskScore,
                        verdict = audioResult.verdict,
                        scamType = audioResult.scamType,
                        scamCategory = audioResult.scamCategory,
                        deepfakeRisk = audioResult.deepfakeRisk,
                        redFlags = audioResult.redFlags,
                        advice = audioResult.advice,
                        callerNumber = "Uploaded Clip (${audioResult.fileName})",
                        transcriptSnapshot = audioResult.transcriptExcerpt
                    )

                    _uiState.update { current ->
                        current.copy(
                            audioUploadState = AudioUploadUiState.Result(audioResult),
                            lastThreatAnalysis = if (isCritical) bridgedAnalysis else current.lastThreatAnalysis,
                            isOverlayAlertVisible = if (isCritical) true else current.isOverlayAlertVisible,
                            recentIntercepts = (listOf(intercept) + current.recentIntercepts).take(12)
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            audioUploadState = AudioUploadUiState.Error(
                                fileName = fileName,
                                message = err.message ?: "Deepfake Voice Guard analysis failed."
                            )
                        )
                    }
                }
            )
        }
    }

    private fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "Audio Clip"
        val kb = bytes / 1024.0
        return if (kb >= 1024.0) {
            String.format(Locale.US, "%.1f MB", kb / 1024.0)
        } else {
            String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
        }
    }

    fun recordManualFamilyAlert() {
        val state = _uiState.value
        val analysis = state.lastThreatAnalysis
        val timeLabel = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())
        val alert = FamilyAlertLog(
            id = UUID.randomUUID().toString(),
            recipientName = state.familyContact.name,
            callerNumber = analysis?.callerNumber ?: state.callerNumber,
            scamCategory = analysis?.scamType ?: "High-Risk Scam Call",
            riskScore = analysis?.riskScore ?: 85,
            timestampLabel = timeLabel
        )
        _uiState.update {
            it.copy(
                autoAlertTriggeredForCurrentCall = true,
                familyAlertLogs = listOf(alert) + it.familyAlertLogs,
                callBlockedBanner = "Emergency alert prepared for ${state.familyContact.name} (${state.familyContact.phone})."
            )
        }
    }

    fun toggleAutoAlert(enabled: Boolean) {
        viewModelScope.launch {
            store.setAutoAlertEnabled(enabled)
        }
    }

    fun saveFamilyContact(name: String, phone: String, relation: String) {
        viewModelScope.launch {
            store.updateFamilyContact(
                FamilyContact(
                    name = name,
                    phone = phone,
                    relation = relation
                )
            )
        }
    }

    fun open1930ReportFlowFromLiveGuard() {
        _uiState.update {
            it.copy(
                isOverlayAlertVisible = false,
                selectedTab = NavTab.FAMILY_1930
            )
        }
        generate1930IncidentReport()
    }

    fun generate1930IncidentReport() {
        val state = _uiState.value
        val analysis = state.lastThreatAnalysis
        val callerNumber = analysis?.callerNumber
            ?: state.callerNumber.takeIf { it.isNotBlank() && !it.contains("XXX") }
            ?: BuiltInSampleScripts.all.first().callerNumber
        val category = analysis?.scamType ?: "Digital Arrest / Telecom Fraud"
        val riskScore = analysis?.riskScore ?: 89
        val transcript = analysis?.transcriptSnapshot?.takeIf { it.isNotBlank() }
            ?: state.transcriptText.takeIf { it.isNotBlank() }
            ?: BuiltInSampleScripts.all.first().transcript
        val redFlags = analysis?.redFlags ?: listOf(
            "Impersonation of official law enforcement / bank authority",
            "Urgency and secrecy coercion ('do not hang up or tell family')",
            "Unauthorized demand for OTP / RTGS / UPI transfer"
        )

        viewModelScope.launch {
            _uiState.update { it.copy(reportGenState = ReportGenState.Generating) }
            val result = aiService.generateIncidentReport(
                callerNumber = callerNumber,
                scamCategory = category,
                riskScore = riskScore,
                transcript = transcript,
                redFlags = redFlags,
                customApiKey = state.customGeminiApiKey
            )
            result.fold(
                onSuccess = { report ->
                    store.saveIncidentReport(report)
                    _uiState.update { it.copy(reportGenState = ReportGenState.Generated(report)) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            reportGenState = ReportGenState.Error(
                                err.message ?: "Could not generate 1930 report."
                            )
                        )
                    }
                }
            )
        }
    }

    fun buildShareableReportText(report: IncidentReport1930): String = buildString {
        appendLine("VAANIKAVACH CYBER INCIDENT REPORT")
        appendLine("Reference ID: ${report.referenceId}")
        appendLine("Target Portal: ${report.portalTarget}")
        appendLine("Timestamp: ${report.createdAtLabel}")
        appendLine("Suspected Caller: ${report.callerNumber}")
        appendLine("Scam Category: ${report.scamCategory} (AI Risk: ${report.riskScore}/100)")
        appendLine()
        appendLine("Incident Summary:")
        appendLine(report.incidentSummary)
        appendLine()
        if (report.evidenceHighlights.isNotEmpty()) {
            appendLine("Key Evidence:")
            report.evidenceHighlights.forEach { appendLine("- $it") }
            appendLine()
        }
        if (report.transcriptExcerpt.isNotBlank()) {
            appendLine("Transcript Excerpt:")
            appendLine("\"${report.transcriptExcerpt}\"")
        }
    }

    fun buildFamilySosSmsBody(): String {
        val state = _uiState.value
        val last = state.lastThreatAnalysis
        return if (last != null && last.riskScore > 70) {
            "VaaniKavach SCAM ALERT: A high-risk ${last.scamType} call (Risk ${last.riskScore}/100) from ${last.callerNumber} was detected on my phone. Please call me right away!"
        } else if (last != null && last.verdict != ThreatVerdict.SAFE) {
            "VaaniKavach Shield Alert: A suspicious ${last.scamType} call (Risk ${last.riskScore}/100) from ${last.callerNumber} was flagged on my phone."
        } else {
            "VaaniKavach Family Shield Test Alert: You (${state.familyContact.name}) are configured as my emergency guardian for scam & deepfake call alerts."
        }
    }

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

    @Suppress("DEPRECATION")
    private fun triggerDangerHaptic() {
        runCatching {
            val ctx = getApplication<Application>().applicationContext
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = ctx.getSystemService(VibratorManager::class.java)
                manager?.defaultVibrator
            } else {
                ctx.getSystemService(Vibrator::class.java)
            }
            if (vibrator?.hasVibrator() == true) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(
                        VibrationEffect.createWaveform(longArrayOf(0, 140, 80, 180), -1)
                    )
                } else {
                    vibrator.vibrate(250L)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        analysisJob?.cancel()
        partialDebounceJob?.cancel()
        liveDemoJob?.cancel()
        audioAnalysisJob?.cancel()
        federatedHeartbeatJob?.cancel()
        speechController.release()
    }
}
