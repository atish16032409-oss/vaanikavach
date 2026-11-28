package com.example.ai

import android.util.Base64
import android.util.Log
import com.example.model.AudioDeepfakeResult
import com.example.model.CallRoomFraudAnalysis
import com.example.model.CallThreatAnalysis
import com.example.model.DeepfakeRiskLevel
import com.example.model.FraudShieldStatus
import com.example.model.IncidentReport1930
import com.example.model.ScamCategory
import com.example.model.ThreatVerdict
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

private const val TAG = "ScamAnalysisService"
private const val FAST_LIVE_MODEL_NAME = "gemini-3.5-flash-lite"
private const val MODEL_NAME = "gemini-3.8-flash"
private const val TIMEOUT_MS = 45_000L
private const val MAX_INLINE_AUDIO_BYTES = 18 * 1024 * 1024

private const val VAANI_SYSTEM_INSTRUCTION =
    "You are VaaniKavach, an Indian cyber-fraud detection AI. Analyze this Hindi/Hinglish/English call transcript. " +
        "Return JSON with: risk_score (0 to 100), scam_type (Digital Arrest, OTP/KYC Vishing, Voice Clone/Impersonation, or Safe), " +
        "red_flags (list of 2-3 short bullet points), deepfake_risk (Low/Medium/High), and advice (1 short sentence in simple English & Hindi)."

private const val AUDIO_DEEPFAKE_SYSTEM_INSTRUCTION =
    "You are VaaniKavach Deepfake Voice Guard, an Indian cyber-fraud & synthetic voice forensic AI. " +
        "Listen carefully to this uploaded Hindi/Hinglish/English audio clip. Assess BOTH acoustic synthetic voice / AI voice-cloning cues " +
        "(unnatural cadence, robotic prosody, flat breathing, metallic artifacts, voice-change excuses) AND Indian telecom scam intent " +
        "(Digital Arrest, OTP/KYC Vishing, Voice Clone/Impersonation, or Safe). " +
        "Return strictly valid JSON with: scam_risk_score (0 to 100), deepfake_confidence (0 to 100 likelihood of AI/synthetic or spoofed voice), " +
        "deepfake_risk (Low/Medium/High), scam_type (Digital Arrest, OTP/KYC Vishing, Voice Clone/Impersonation, or Safe), " +
        "transcript_excerpt (brief spoken summary or transcription), red_flags (2-3 short bullet points), and advice (1 short sentence in simple English & Hindi)."

private const val REPORT_SYSTEM_INSTRUCTION =
    "You are an Indian Cyber Crime reporting assistant for the National Cyber Crime Reporting Portal (1930 / cybercrime.gov.in) and DoT Sanchar Saathi Chakshu. " +
        "Draft concise, objective, official incident reports suitable for immediate filing by Indian citizens. Return strictly valid JSON matching the schema."

private const val CALL_ROOM_SYSTEM_INSTRUCTION =
    "You are a real-time phone call fraud detection AI. Analyze the live multi-party call transcript between caller-1 and caller-2. " +
        "Flag bank/police/CBI/government impersonation, OTP/PIN/CVV requests, artificial urgency or secrecy pressure, account-freeze/KYC suspension threats, " +
        "remote-access app requests (AnyDesk, TeamViewer, QuickSupport), or urgent money/UPI/gift-card/crypto transfers. " +
        "Return strict JSON with: status ('SAFE' for 0-30, 'SUSPICIOUS' for 31-69, 'FRAUD' for 70-100), risk_score (0 to 100), " +
        "red_flags (short bullet points), reason (1 concise sentence explaining why), and recommended_action (1 crisp protective action)."

class ScamAnalysisService {

    private val threatAnalysisSchema = Schema.obj(
        properties = mapOf(
            "risk_score" to Schema.integer(
                description = "Scam risk score from 0 (completely safe) to 100 (critical scam)."
            ),
            "scam_type" to Schema.enumeration(
                values = listOf(
                    "Digital Arrest",
                    "OTP/KYC Vishing",
                    "Voice Clone/Impersonation",
                    "Safe"
                ),
                description = "Exact scam classification."
            ),
            "red_flags" to Schema.array(
                items = Schema.string(),
                description = "List of 2-3 short bullet points highlighting detected scam tactics, or empty list if Safe."
            ),
            "deepfake_risk" to Schema.enumeration(
                values = listOf("Low", "Medium", "High"),
                description = "Likelihood of AI voice cloning or impersonation."
            ),
            "advice" to Schema.string(
                description = "1 short actionable sentence in simple English & Hindi."
            )
        )
    )

    private val audioDeepfakeSchema = Schema.obj(
        properties = mapOf(
            "scam_risk_score" to Schema.integer(
                description = "Overall scam intent risk score from 0 (safe) to 100 (critical scam)."
            ),
            "deepfake_confidence" to Schema.integer(
                description = "Deepfake Voice Guard synthetic/cloned voice likelihood percentage from 0 (authentic natural human speech) to 100 (highly likely AI-generated or cloned voice)."
            ),
            "deepfake_risk" to Schema.enumeration(
                values = listOf("Low", "Medium", "High"),
                description = "Qualitative deepfake risk bucket."
            ),
            "scam_type" to Schema.enumeration(
                values = listOf(
                    "Digital Arrest",
                    "OTP/KYC Vishing",
                    "Voice Clone/Impersonation",
                    "Safe"
                ),
                description = "Detected Indian cyber-fraud classification."
            ),
            "transcript_excerpt" to Schema.string(
                description = "Concise transcript or spoken content excerpt from the audio clip."
            ),
            "red_flags" to Schema.array(
                items = Schema.string(),
                description = "2 to 3 short bullet points covering synthetic audio cues and scam tactics."
            ),
            "advice" to Schema.string(
                description = "1 short actionable sentence in simple English & Hindi."
            )
        )
    )

    private val incidentReportSchema = Schema.obj(
        properties = mapOf(
            "portalTarget" to Schema.string(
                description = "Recommended official Indian reporting channel, e.g. 'National Cyber Crime Helpline 1930 & DoT Sanchar Saathi (Chakshu)'."
            ),
            "incidentSummary" to Schema.string(
                description = "Formal 3-4 sentence incident narrative ready to submit to Indian Cyber Crime Portal (cybercrime.gov.in / 1930) and Sanchar Saathi Chakshu."
            ),
            "evidenceHighlights" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 bullet-ready factual evidence points extracted from the call transcript and caller metadata."
            )
        )
    )

    private val threatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FAST_LIVE_MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.1f
                maxOutputTokens = 320
                responseMimeType = "application/json"
                responseSchema = threatAnalysisSchema
            },
            systemInstruction = content {
                text(VAANI_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val audioDeepfakeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.2f
                responseMimeType = "application/json"
                responseSchema = audioDeepfakeSchema
            },
            systemInstruction = content {
                text(AUDIO_DEEPFAKE_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val reportModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.2f
                responseMimeType = "application/json"
                responseSchema = incidentReportSchema
            },
            systemInstruction = content {
                text(REPORT_SYSTEM_INSTRUCTION)
            }
        )
    }

    private val callRoomFraudSchema = Schema.obj(
        properties = mapOf(
            "status" to Schema.enumeration(
                values = listOf("SAFE", "SUSPICIOUS", "FRAUD"),
                description = "Fraud verdict: SAFE (0-30), SUSPICIOUS (31-69), or FRAUD (70-100)."
            ),
            "risk_score" to Schema.integer(
                description = "Overall call fraud risk score from 0 to 100."
            ),
            "red_flags" to Schema.array(
                items = Schema.string(),
                description = "Short detected scam red flags, or empty array if SAFE."
            ),
            "reason" to Schema.string(
                description = "1 concise sentence explaining the risk assessment."
            ),
            "recommended_action" to Schema.string(
                description = "1 direct protective instruction for the user."
            )
        )
    )

    private val callRoomFraudModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FAST_LIVE_MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.1f
                maxOutputTokens = 320
                responseMimeType = "application/json"
                responseSchema = callRoomFraudSchema
            },
            systemInstruction = content {
                text(CALL_ROOM_SYSTEM_INSTRUCTION)
            }
        )
    }

    suspend fun analyzeTranscript(
        callerNumber: String,
        callerLabel: String,
        transcript: String,
        customApiKey: String = ""
    ): Result<CallThreatAnalysis> {
        return try {
            val prompt = buildString {
                appendLine("Caller Label: $callerLabel")
                appendLine("Caller Number: $callerNumber")
                appendLine("Live Call Transcript:")
                appendLine(transcript.trim())
            }

            val rawJson = withTimeout(TIMEOUT_MS) {
                if (customApiKey.isNotBlank()) {
                    callGeminiWithCustomKey(
                        apiKey = customApiKey.trim(),
                        modelName = FAST_LIVE_MODEL_NAME,
                        systemInstruction = VAANI_SYSTEM_INSTRUCTION,
                        userPrompt = prompt,
                        responseSchemaJson = buildThreatRestSchema()
                    )
                } else {
                    threatModel.generateContent(prompt).text
                        ?: throw IllegalStateException("VaaniKavach AI returned an empty analysis.")
                }
            }

            val json = JSONObject(rawJson)
            val riskScore = json.optInt("risk_score", 50).coerceIn(0, 100)
            val scamType = json.optString("scam_type", "Safe").ifBlank { "Safe" }
            val category = ScamCategory.fromRaw(scamType)
            val verdict = when {
                riskScore > 70 -> ThreatVerdict.SCAM_DANGER
                riskScore >= 35 || category != ScamCategory.SAFE_CALL -> ThreatVerdict.SUSPICIOUS
                else -> ThreatVerdict.SAFE
            }
            val deepfakeRisk = DeepfakeRiskLevel.fromRaw(json.optString("deepfake_risk", "Low"))

            val redFlagsArray = json.optJSONArray("red_flags")
            val redFlags = buildList {
                if (redFlagsArray != null) {
                    for (i in 0 until redFlagsArray.length()) {
                        val item = redFlagsArray.optString(i).trim()
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }

            val advice = json.optString(
                "advice",
                if (riskScore > 70) {
                    "Hang up immediately and never share OTP or transfer money. / Turant call kaatein aur OTP ya paise na bhejein."
                } else {
                    "Call appears safe, stay alert against OTP requests. / Call surakshit lag rahi hai, phir bhi OTP kisi ko na batayein."
                }
            )

            Result.success(
                CallThreatAnalysis(
                    riskScore = riskScore,
                    verdict = verdict,
                    scamType = scamType,
                    scamCategory = category,
                    deepfakeRisk = deepfakeRisk,
                    redFlags = redFlags,
                    advice = advice,
                    callerNumber = callerNumber,
                    transcriptSnapshot = transcript.trim()
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Scam analysis timed out", e)
            Result.failure(Exception("AI shield scan timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Scam analysis failed", e)
            Result.failure(Exception(e.localizedMessage ?: "AI analysis failed. Check key or connectivity."))
        }
    }

    suspend fun analyzeAudioClip(
        audioBytes: ByteArray,
        mimeType: String,
        fileName: String,
        fileSizeLabel: String,
        customApiKey: String = ""
    ): Result<AudioDeepfakeResult> {
        if (audioBytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("The selected audio file is empty."))
        }
        if (audioBytes.size > MAX_INLINE_AUDIO_BYTES) {
            return Result.failure(
                IllegalArgumentException("Audio clip is too large ($fileSizeLabel). Please upload a shorter .mp3 or .wav clip under 18 MB.")
            )
        }

        val normalizedMime = normalizeAudioMime(mimeType, fileName)
        return try {
            val promptText =
                "Analyze this uploaded voice clip ($fileName, $normalizedMime) for synthetic/AI-cloned voice patterns and Indian cyber-scam intent."

            val rawJson = withTimeout(TIMEOUT_MS) {
                if (customApiKey.isNotBlank()) {
                    callGeminiWithCustomKey(
                        apiKey = customApiKey.trim(),
                        systemInstruction = AUDIO_DEEPFAKE_SYSTEM_INSTRUCTION,
                        userPrompt = promptText,
                        responseSchemaJson = buildAudioDeepfakeRestSchema(),
                        inlineAudioBytes = audioBytes,
                        inlineAudioMimeType = normalizedMime
                    )
                } else {
                    val response = audioDeepfakeModel.generateContent(
                        content {
                            inlineData(audioBytes, normalizedMime)
                            text(promptText)
                        }
                    )
                    response.text
                        ?: throw IllegalStateException("Deepfake Voice Guard returned an empty response.")
                }
            }

            val json = JSONObject(rawJson)
            val scamRiskScore = json.optInt("scam_risk_score", 40).coerceIn(0, 100)
            val deepfakeConfidence = json.optInt("deepfake_confidence", 25).coerceIn(0, 100)
            val deepfakeRisk = DeepfakeRiskLevel.fromRaw(json.optString("deepfake_risk", "Low"))
            val scamType = json.optString("scam_type", "Safe").ifBlank { "Safe" }
            val category = ScamCategory.fromRaw(scamType)
            val verdict = when {
                scamRiskScore > 70 || deepfakeConfidence > 75 -> ThreatVerdict.SCAM_DANGER
                scamRiskScore >= 35 || deepfakeConfidence >= 45 || category != ScamCategory.SAFE_CALL -> ThreatVerdict.SUSPICIOUS
                else -> ThreatVerdict.SAFE
            }
            val transcriptExcerpt = json.optString(
                "transcript_excerpt",
                "Voice clip analyzed for acoustic anomalies and scam intent."
            )
            val redFlagsArray = json.optJSONArray("red_flags")
            val redFlags = buildList {
                if (redFlagsArray != null) {
                    for (i in 0 until redFlagsArray.length()) {
                        val item = redFlagsArray.optString(i).trim()
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }
            val advice = json.optString(
                "advice",
                if (verdict == ThreatVerdict.SCAM_DANGER) {
                    "Do not trust this caller or send money; verify independently. / Is awaaz par bharosa na karein, khud call karke verify karein."
                } else {
                    "Voice clip looks natural with low scam indicators. / Awaaz natural lag rahi hai aur scam khatra kam hai."
                }
            )

            Result.success(
                AudioDeepfakeResult(
                    fileName = fileName,
                    fileSizeLabel = fileSizeLabel,
                    mimeType = normalizedMime,
                    scamRiskScore = scamRiskScore,
                    deepfakeConfidence = deepfakeConfidence,
                    deepfakeRisk = deepfakeRisk,
                    scamType = scamType,
                    scamCategory = category,
                    verdict = verdict,
                    transcriptExcerpt = transcriptExcerpt,
                    redFlags = redFlags,
                    advice = advice
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Audio deepfake analysis timed out", e)
            Result.failure(Exception("Audio analysis timed out. Try a shorter voice clip."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Audio deepfake analysis failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to analyze uploaded audio clip."))
        }
    }

    suspend fun generateIncidentReport(
        callerNumber: String,
        scamCategory: String,
        riskScore: Int,
        transcript: String,
        redFlags: List<String>,
        customApiKey: String = ""
    ): Result<IncidentReport1930> {
        return try {
            val prompt = buildString {
                appendLine("Suspected Fraudulent Number: $callerNumber")
                appendLine("Detected Scam Category: $scamCategory")
                appendLine("AI Risk Score: $riskScore/100")
                appendLine("Detected Red Flags: ${redFlags.joinToString("; ").ifBlank { "Coercive scam call indicators" }}")
                appendLine("Call Transcript Evidence:")
                appendLine(transcript.ifBlank { "Suspected fraudulent call reported via VaaniKavach Live Guard." })
            }

            val rawJson = withTimeout(TIMEOUT_MS) {
                if (customApiKey.isNotBlank()) {
                    callGeminiWithCustomKey(
                        apiKey = customApiKey.trim(),
                        systemInstruction = REPORT_SYSTEM_INSTRUCTION,
                        userPrompt = prompt,
                        responseSchemaJson = buildReportRestSchema()
                    )
                } else {
                    reportModel.generateContent(prompt).text
                        ?: throw IllegalStateException("AI returned an empty incident report.")
                }
            }

            val json = JSONObject(rawJson)
            val portalTarget = json.optString(
                "portalTarget",
                "National Cyber Crime Helpline 1930 & Sanchar Saathi (Chakshu)"
            )
            val summary = json.optString(
                "incidentSummary",
                "Suspected $scamCategory fraud attempt originating from $callerNumber detected by VaaniKavach AI Call Shield."
            )
            val evidenceArray = json.optJSONArray("evidenceHighlights")
            val evidence = buildList {
                if (evidenceArray != null) {
                    for (i in 0 until evidenceArray.length()) {
                        val item = evidenceArray.optString(i).trim()
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }.ifEmpty { redFlags }

            val now = Date()
            val timeLabel = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(now)
            val refId = "VK-1930-${SimpleDateFormat("yyyyMMdd", Locale.US).format(now)}-${Random.nextInt(1000, 9999)}"

            Result.success(
                IncidentReport1930(
                    referenceId = refId,
                    callerNumber = callerNumber,
                    scamCategory = scamCategory,
                    riskScore = riskScore,
                    portalTarget = portalTarget,
                    incidentSummary = summary,
                    evidenceHighlights = evidence,
                    transcriptExcerpt = transcript.take(260),
                    createdAtLabel = timeLabel
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Incident report generation timed out", e)
            Result.failure(Exception("Report generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Incident report generation failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Failed to draft 1930 incident report."))
        }
    }

    private fun normalizeAudioMime(mimeType: String, fileName: String): String {
        val lowerName = fileName.lowercase(Locale.US)
        val lowerMime = mimeType.lowercase(Locale.US)
        return when {
            lowerMime == "audio/wav" || lowerMime == "audio/x-wav" || lowerName.endsWith(".wav") -> "audio/wav"
            lowerMime == "audio/mpeg" || lowerMime == "audio/mp3" || lowerName.endsWith(".mp3") -> "audio/mp3"
            lowerMime.startsWith("audio/") -> lowerMime
            else -> "audio/mp3"
        }
    }

    private suspend fun callGeminiWithCustomKey(
        apiKey: String,
        modelName: String = MODEL_NAME,
        systemInstruction: String,
        userPrompt: String,
        responseSchemaJson: JSONObject,
        inlineAudioBytes: ByteArray? = null,
        inlineAudioMimeType: String? = null
    ): String = withContext(Dispatchers.IO) {
        val endpoint = URL("https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent")
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }

        val userParts = JSONArray()
        if (inlineAudioBytes != null && !inlineAudioMimeType.isNullOrBlank()) {
            val encodedAudio = Base64.encodeToString(inlineAudioBytes, Base64.NO_WRAP)
            userParts.put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", inlineAudioMimeType)
                        .put("data", encodedAudio)
                )
            )
        }
        userParts.put(JSONObject().put("text", userPrompt))

        val body = JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put(
                    "parts",
                    JSONArray().put(JSONObject().put("text", systemInstruction))
                )
            )
            put(
                "contents",
                JSONArray().put(JSONObject().put("parts", userParts))
            )
            put(
                "generationConfig",
                JSONObject().apply {
                    put("temperature", 0.2)
                    put("responseMimeType", "application/json")
                    put("responseSchema", responseSchemaJson)
                }
            )
        }

        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = stream?.let { s ->
                BufferedReader(InputStreamReader(s, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()

            if (code !in 200..299) {
                val errMsg = runCatching {
                    JSONObject(responseText).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty().ifBlank { "Gemini API error (HTTP $code)" }
                throw IllegalStateException(errMsg)
            }

            val root = JSONObject(responseText)
            val candidates = root.optJSONArray("candidates")
            val firstText = candidates
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                ?.trim()

            firstText?.takeIf { it.isNotEmpty() }
                ?: throw IllegalStateException("Gemini API returned an empty candidate response.")
        } finally {
            conn.disconnect()
        }
    }

    private fun buildThreatRestSchema(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put("risk_score", JSONObject().put("type", "INTEGER"))
                put(
                    "scam_type",
                    JSONObject().apply {
                        put("type", "STRING")
                        put(
                            "enum",
                            JSONArray(
                                listOf(
                                    "Digital Arrest",
                                    "OTP/KYC Vishing",
                                    "Voice Clone/Impersonation",
                                    "Safe"
                                )
                            )
                        )
                    }
                )
                put(
                    "red_flags",
                    JSONObject().apply {
                        put("type", "ARRAY")
                        put("items", JSONObject().put("type", "STRING"))
                    }
                )
                put(
                    "deepfake_risk",
                    JSONObject().apply {
                        put("type", "STRING")
                        put("enum", JSONArray(listOf("Low", "Medium", "High")))
                    }
                )
                put("advice", JSONObject().put("type", "STRING"))
            }
        )
        put(
            "required",
            JSONArray(listOf("risk_score", "scam_type", "red_flags", "deepfake_risk", "advice"))
        )
    }

    private fun buildAudioDeepfakeRestSchema(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put("scam_risk_score", JSONObject().put("type", "INTEGER"))
                put("deepfake_confidence", JSONObject().put("type", "INTEGER"))
                put(
                    "deepfake_risk",
                    JSONObject().apply {
                        put("type", "STRING")
                        put("enum", JSONArray(listOf("Low", "Medium", "High")))
                    }
                )
                put(
                    "scam_type",
                    JSONObject().apply {
                        put("type", "STRING")
                        put(
                            "enum",
                            JSONArray(
                                listOf(
                                    "Digital Arrest",
                                    "OTP/KYC Vishing",
                                    "Voice Clone/Impersonation",
                                    "Safe"
                                )
                            )
                        )
                    }
                )
                put("transcript_excerpt", JSONObject().put("type", "STRING"))
                put(
                    "red_flags",
                    JSONObject().apply {
                        put("type", "ARRAY")
                        put("items", JSONObject().put("type", "STRING"))
                    }
                )
                put("advice", JSONObject().put("type", "STRING"))
            }
        )
        put(
            "required",
            JSONArray(
                listOf(
                    "scam_risk_score",
                    "deepfake_confidence",
                    "deepfake_risk",
                    "scam_type",
                    "transcript_excerpt",
                    "red_flags",
                    "advice"
                )
            )
        )
    }

    suspend fun analyzeCallRoomConversation(
        conversationTranscript: String,
        customApiKey: String = ""
    ): Result<CallRoomFraudAnalysis> {
        return try {
            val prompt = buildString {
                appendLine("Live Two-Participant Call Transcript:")
                appendLine(conversationTranscript.trim())
            }

            val rawJson = withTimeout(TIMEOUT_MS) {
                if (customApiKey.isNotBlank()) {
                    callGeminiWithCustomKey(
                        apiKey = customApiKey.trim(),
                        modelName = FAST_LIVE_MODEL_NAME,
                        systemInstruction = CALL_ROOM_SYSTEM_INSTRUCTION,
                        userPrompt = prompt,
                        responseSchemaJson = buildCallRoomFraudRestSchema()
                    )
                } else {
                    callRoomFraudModel.generateContent(prompt).text
                        ?: throw IllegalStateException("Gemini returned an empty fraud analysis.")
                }
            }

            val json = JSONObject(rawJson)
            val riskScore = json.optInt("risk_score", 0).coerceIn(0, 100)
            val status = FraudShieldStatus.fromRaw(json.optString("status", "SAFE"), riskScore)
            val redFlagsArray = json.optJSONArray("red_flags")
            val redFlags = buildList {
                if (redFlagsArray != null) {
                    for (i in 0 until redFlagsArray.length()) {
                        val item = redFlagsArray.optString(i).trim()
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }
            val reason = json.optString(
                "reason",
                when (status) {
                    FraudShieldStatus.FRAUD -> "High-confidence scam tactics detected in the conversation."
                    FraudShieldStatus.SUSPICIOUS -> "Potentially coercive or unusual financial claims detected."
                    FraudShieldStatus.SAFE -> "Conversation appears normal with no fraud cues."
                }
            )
            val action = json.optString(
                "recommended_action",
                when (status) {
                    FraudShieldStatus.FRAUD -> "Hang up immediately. Do not share OTP, PIN, CVV, or transfer funds."
                    FraudShieldStatus.SUSPICIOUS -> "Do not share personal or banking details; verify the caller independently."
                    FraudShieldStatus.SAFE -> "Continue safely, and keep banking codes private."
                }
            )

            Result.success(
                CallRoomFraudAnalysis(
                    status = status,
                    riskScore = riskScore,
                    redFlags = redFlags,
                    reason = reason,
                    recommendedAction = action,
                    isAiVerified = true
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Call room fraud analysis timed out", e)
            Result.failure(Exception("Gemini fraud analysis timed out. Retrying on next line."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Call room fraud analysis failed", e)
            Result.failure(Exception(e.localizedMessage ?: "Gemini fraud analysis failed."))
        }
    }

    private fun buildCallRoomFraudRestSchema(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put(
                    "status",
                    JSONObject().apply {
                        put("type", "STRING")
                        put("enum", JSONArray(listOf("SAFE", "SUSPICIOUS", "FRAUD")))
                    }
                )
                put("risk_score", JSONObject().put("type", "INTEGER"))
                put(
                    "red_flags",
                    JSONObject().apply {
                        put("type", "ARRAY")
                        put("items", JSONObject().put("type", "STRING"))
                    }
                )
                put("reason", JSONObject().put("type", "STRING"))
                put("recommended_action", JSONObject().put("type", "STRING"))
            }
        )
        put(
            "required",
            JSONArray(listOf("status", "risk_score", "red_flags", "reason", "recommended_action"))
        )
    }

    private fun buildReportRestSchema(): JSONObject = JSONObject().apply {
        put("type", "OBJECT")
        put(
            "properties",
            JSONObject().apply {
                put("portalTarget", JSONObject().put("type", "STRING"))
                put("incidentSummary", JSONObject().put("type", "STRING"))
                put(
                    "evidenceHighlights",
                    JSONObject().apply {
                        put("type", "ARRAY")
                        put("items", JSONObject().put("type", "STRING"))
                    }
                )
            }
        )
        put("required", JSONArray(listOf("portalTarget", "incidentSummary", "evidenceHighlights")))
    }
}
