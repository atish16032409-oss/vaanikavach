package com.example.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.model.SpeechLanguage

private const val TAG = "LiveSpeechController"
private const val MAX_CONSECUTIVE_SILENCE_RETRIES = 2

class LiveSpeechController(
    private val context: Context,
    private val onPartialText: (String) -> Unit,
    private val onFinalText: (String) -> Unit,
    private val onRmsChanged: (Float) -> Unit,
    private val onListeningStateChanged: (Boolean) -> Unit,
    private val onStatusMessage: (String?) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var shouldKeepListening = false
    private var currentLanguage: SpeechLanguage = SpeechLanguage.ENGLISH_INDIA
    private var consecutiveRetries = 0
    private var lastPartialText: String = ""

    fun isAvailable(): Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(context)
    }.getOrDefault(false)

    private fun hasRecordAudioPermission(): Boolean = runCatching {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    fun startListening(language: SpeechLanguage) {
        currentLanguage = language
        consecutiveRetries = 0

        if (!hasRecordAudioPermission()) {
            shouldKeepListening = false
            onListeningStateChanged(false)
            onRmsChanged(0f)
            onStatusMessage("Microphone permission is required for live Hindi/English transcription.")
            return
        }

        if (!isAvailable()) {
            shouldKeepListening = false
            onListeningStateChanged(false)
            onRmsChanged(0f)
            onStatusMessage(
                "Live speech recognition service is unavailable on this device/emulator. Paste a transcript below or tap a sample scam script to test AI Shield."
            )
            return
        }

        shouldKeepListening = true
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            beginRecognitionSession()
        }
    }

    fun stopListening() {
        shouldKeepListening = false
        consecutiveRetries = 0
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            flushBufferedPartialIfAny()
            runCatching {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            }.onFailure { err ->
                Log.w(TAG, "Error stopping SpeechRecognizer", err)
            }
            onListeningStateChanged(false)
            onRmsChanged(0f)
        }
    }

    fun release() {
        shouldKeepListening = false
        consecutiveRetries = 0
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.post {
            destroyRecognizerSafely()
        }
    }

    private fun destroyRecognizerSafely() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }.onFailure { err ->
            Log.w(TAG, "Error destroying SpeechRecognizer", err)
        }
        speechRecognizer = null
    }

    private fun beginRecognitionSession() {
        if (!shouldKeepListening) return

        try {
            if (!hasRecordAudioPermission()) {
                failGracefully("Microphone permission is required for live call transcription.")
                return
            }

            if (speechRecognizer == null) {
                val created = SpeechRecognizer.createSpeechRecognizer(context)
                created.setRecognitionListener(createSafeListener())
                speechRecognizer = created
            } else {
                runCatching { speechRecognizer?.cancel() }
            }

            val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, currentLanguage.localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, currentLanguage.localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            onListeningStateChanged(true)
            onStatusMessage("Connecting mic (${currentLanguage.displayName}) — speak now…")
            speechRecognizer?.startListening(recognizerIntent)
        } catch (t: Throwable) {
            Log.e(TAG, "SpeechRecognizer failed to start", t)
            destroyRecognizerSafely()
            failGracefully(
                "Live microphone recognizer couldn't start on this device/emulator. You can still type/paste a call transcript or tap a sample scam script below."
            )
        }
    }

    private fun createSafeListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            runCatching {
                consecutiveRetries = 0
                onListeningStateChanged(true)
                onStatusMessage("Mic active (${currentLanguage.displayName}) — listening to caller audio…")
            }
        }

        override fun onBeginningOfSpeech() {
            runCatching {
                consecutiveRetries = 0
            }
        }

        override fun onRmsChanged(rmsdB: Float) {
            runCatching {
                if (rmsdB.isFinite()) {
                    val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
                    onRmsChanged(normalized)
                }
            }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            runCatching { onRmsChanged(0.1f) }
        }

        override fun onError(error: Int) {
            runCatching {
                Log.w(TAG, "SpeechRecognizer error code: $error")
                onRmsChanged(0f)
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        flushBufferedPartialIfAny()
                        if (shouldKeepListening && consecutiveRetries < MAX_CONSECUTIVE_SILENCE_RETRIES) {
                            consecutiveRetries++
                            onStatusMessage("Listening (${currentLanguage.displayName}) — waiting for voice…")
                            mainHandler.postDelayed({ beginRecognitionSession() }, 500L)
                        } else {
                            failGracefully(
                                "No voice input detected. Tap a 1-Tap Live Call Test below, or speak again."
                            )
                        }
                    }

                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        failGracefully("Microphone permission is required for live call transcription.")
                    }

                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        if (shouldKeepListening && consecutiveRetries < 1) {
                            consecutiveRetries++
                            destroyRecognizerSafely()
                            mainHandler.postDelayed({ beginRecognitionSession() }, 700L)
                        } else {
                            failGracefully("Speech recognizer is busy. Tap Start Call & Listen to retry.")
                        }
                    }

                    SpeechRecognizer.ERROR_AUDIO -> {
                        destroyRecognizerSafely()
                        failGracefully(
                            "Microphone audio input is unavailable on this device/emulator. Try a sample scam script or paste a transcript below."
                        )
                    }

                    SpeechRecognizer.ERROR_NETWORK,
                    SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                    SpeechRecognizer.ERROR_SERVER -> {
                        failGracefully(
                            "Speech service could not connect (code $error). Check connectivity or test using a sample scam script below."
                        )
                    }

                    else -> {
                        destroyRecognizerSafely()
                        failGracefully(
                            "Live speech recognizer paused (code $error). Tap Start Call & Listen to retry or use a sample script below."
                        )
                    }
                }
            }.onFailure { err ->
                Log.e(TAG, "Exception inside onError", err)
                failGracefully("Live speech recognizer stopped unexpectedly.")
            }
        }

        override fun onResults(results: Bundle?) {
            runCatching {
                consecutiveRetries = 0
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull()?.trim().orEmpty().ifBlank { lastPartialText }
                lastPartialText = ""
                if (best.isNotEmpty()) {
                    onFinalText(best)
                }
                if (shouldKeepListening) {
                    mainHandler.postDelayed({ beginRecognitionSession() }, 350L)
                } else {
                    onListeningStateChanged(false)
                }
            }.onFailure { err ->
                Log.e(TAG, "Exception inside onResults", err)
                failGracefully("Paused listening after processing transcript.")
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            runCatching {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val partial = matches?.firstOrNull()?.trim().orEmpty()
                if (partial.isNotEmpty()) {
                    lastPartialText = partial
                    onPartialText(partial)
                }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun flushBufferedPartialIfAny() {
        val pending = lastPartialText.trim()
        if (pending.isNotEmpty()) {
            lastPartialText = ""
            runCatching { onFinalText(pending) }
        }
    }

    private fun failGracefully(message: String) {
        flushBufferedPartialIfAny()
        shouldKeepListening = false
        consecutiveRetries = 0
        mainHandler.removeCallbacksAndMessages(null)
        onListeningStateChanged(false)
        onRmsChanged(0f)
        onStatusMessage(message)
    }
}
