package com.example.ai

import com.example.model.CallThreatAnalysis
import com.example.model.DeepfakeRiskLevel
import com.example.model.ScamCategory
import com.example.model.ThreatVerdict
import java.util.Locale

/**
 * Sub-second (<10ms) on-device Indian cyber-fraud pre-scanner for live microphone
 * partial speech and active calls. Immediately computes an estimated scam risk percentage,
 * verdict, and red flags within milliseconds while Firebase AI Logic (Gemini) performs
 * authoritative cloud verification in parallel.
 */
object InstantCallScamDetector {

    private data class WeightedRule(
        val keywords: List<String>,
        val weight: Int,
        val flag: String
    )

    private val digitalArrestRules = listOf(
        WeightedRule(
            keywords = listOf("digital arrest", "digitally arrested", "house arrest", "online arrest"),
            weight = 52,
            flag = "Illegal 'Digital Arrest' threat (Indian police never conduct digital arrests)"
        ),
        WeightedRule(
            keywords = listOf("cbi", "cyber crime", "cyber cell", "mumbai police", "delhi police", "crime branch", "narcotics", "ncb", "enforcement directorate", "customs officer", "inspector", "supreme court", "trai"),
            weight = 34,
            flag = "Impersonation of CBI / Cyber Crime / Police / Government authority"
        ),
        WeightedRule(
            keywords = listOf("warrant", "non-bailable", "non bailable", "fir", "arrest", "case registered", "money laundering", "illegal passport", "drugs", "mdma", "fedex", "dhl", "parcel", "courier"),
            weight = 32,
            flag = "Fear coercion using fake parcel, drugs, FIR, or arrest warrant claims"
        ),
        WeightedRule(
            keywords = listOf("safe custody", "rbi account", "rtgs", "neft", "verification account", "transfer money", "bank balance", "skype", "video call", "stay on camera"),
            weight = 30,
            flag = "Demands urgent fund transfer or live video surveillance for 'verification'"
        )
    )

    private val otpKycRules = listOf(
        WeightedRule(
            keywords = listOf("otp", "one time password", "6 digit", "6-digit", "4 digit", "4-digit", "verification code", "security code", "pin bata", "otp bata", "otp share", "share otp", "tell me otp"),
            weight = 52,
            flag = "Direct demand for confidential OTP / verification code"
        ),
        WeightedRule(
            keywords = listOf("kyc", "pan card", "pan update", "aadhaar update", "aadhar update", "re-kyc", "account block", "account freeze", "account suspend", "permanently block", "sim block", "card block", "yono", "net banking"),
            weight = 34,
            flag = "False urgency threatening immediate bank, PAN, KYC, or SIM suspension"
        ),
        WeightedRule(
            keywords = listOf("anydesk", "teamviewer", "quicksupport", "rustdesk", "screen share", "remote access", "apk", "download app", "install app", "link click"),
            weight = 44,
            flag = "Attempts remote device takeover via screen-sharing app or malicious link"
        ),
        WeightedRule(
            keywords = listOf("cvv", "expiry date", "card number", "upi pin", "mpin", "atm pin", "refund link", "cashback", "collect request", "scan qr", "lottery", "prize"),
            weight = 40,
            flag = "Requests sensitive banking credentials, UPI PIN, or QR scan"
        )
    )

    private val voiceCloneRules = listOf(
        WeightedRule(
            keywords = listOf("accident", "hospital", "emergency", "police station", "jail", "bail", "settlement", "stuck", "injured"),
            weight = 34,
            flag = "High-stress family emergency story designed to trigger panic"
        ),
        WeightedRule(
            keywords = listOf("awaaz alag", "voice sounds different", "phone toot", "new number", "dusre number", "another number", "broken phone", "lost phone"),
            weight = 36,
            flag = "Classic voice-clone excuse explaining altered voice or unknown number"
        ),
        WeightedRule(
            keywords = listOf("upi", "paytm", "gpay", "phonepe", "rupees", "paise bhej", "send money", "transfer", "lakh", "thousand", "45,000", "50,000"),
            weight = 28,
            flag = "Urgent unverified money transfer demand via UPI or bank transfer"
        )
    )

    private val secrecyCoercionRule = WeightedRule(
        keywords = listOf("mat batana", "don't tell", "do not tell", "phone mat kaat", "call mat kat", "don't hang up", "do not hang up", "kisi ko mat", "secret", "confidential", "turant", "immediately", "abhi"),
        weight = 20,
        flag = "Isolation & urgency pressure ('don't hang up or inform family')"
    )

    private val safeSignals = listOf(
        "ghar", "office", "sabzi", "dahi", "chai", "dinner", "lunch", "breakfast",
        "dawai", "medicine", "school", "college", "meeting", "traffic", "pahunch",
        "reached", "home", "family", "maa", "mom", "papa", "dad", "bhai", "sister",
        "kaise ho", "how are you", "good morning", "good evening", "see you", "kal milte",
        "thank you", "birthday", "movie", "weather", "rain", "train", "bus"
    )

    /**
     * Evaluates the live transcript in under 5ms. Returns null if the transcript is too short
     * (fewer than 3 characters) to score meaningfully.
     */
    fun evaluate(
        transcript: String,
        callerNumber: String
    ): CallThreatAnalysis? {
        val cleaned = transcript.trim()
        if (cleaned.length < 3) return null

        val lower = cleaned.lowercase(Locale.US)

        var digitalScore = 0
        val digitalFlags = mutableListOf<String>()
        digitalArrestRules.forEach { rule ->
            if (rule.keywords.any { lower.contains(it) }) {
                digitalScore += rule.weight
                digitalFlags += rule.flag
            }
        }

        var otpScore = 0
        val otpFlags = mutableListOf<String>()
        otpKycRules.forEach { rule ->
            if (rule.keywords.any { lower.contains(it) }) {
                otpScore += rule.weight
                otpFlags += rule.flag
            }
        }

        var voiceScore = 0
        val voiceFlags = mutableListOf<String>()
        voiceCloneRules.forEach { rule ->
            if (rule.keywords.any { lower.contains(it) }) {
                voiceScore += rule.weight
                voiceFlags += rule.flag
            }
        }

        val hasSecrecy = secrecyCoercionRule.keywords.any { lower.contains(it) }
        val secrecyBoost = if (hasSecrecy) secrecyCoercionRule.weight else 0

        val maxThreatRaw = maxOf(digitalScore, otpScore, voiceScore)

        // If no scam trigger matched yet, score as Safe / Low-risk monitoring
        if (maxThreatRaw == 0) {
            val safeHits = safeSignals.count { lower.contains(it) }
            val wordCount = cleaned.split(Regex("\\s+")).size
            val baseRisk = when {
                hasSecrecy -> 38
                safeHits >= 2 -> 6
                safeHits == 1 -> 9
                wordCount >= 4 -> 12
                else -> 14
            }
            val verdict = if (baseRisk >= 35) ThreatVerdict.SUSPICIOUS else ThreatVerdict.SAFE
            val flags = if (hasSecrecy) listOf(secrecyCoercionRule.flag) else emptyList()
            val advice = if (verdict == ThreatVerdict.SAFE) {
                "Call looks safe so far — still never share OTP or UPI PIN. / Call surakshit lag rahi hai, phir bhi OTP ya PIN kisi ko na batayein."
            } else {
                "Caller is creating urgency; verify before sharing any details. / Caller jaldi karwa raha hai, bina verify kiye koi jankari na dein."
            }
            return CallThreatAnalysis(
                riskScore = baseRisk,
                verdict = verdict,
                scamType = if (verdict == ThreatVerdict.SAFE) "Safe" else "OTP/KYC Vishing",
                scamCategory = if (verdict == ThreatVerdict.SAFE) ScamCategory.SAFE_CALL else ScamCategory.KYC_OTP,
                deepfakeRisk = DeepfakeRiskLevel.LOW,
                redFlags = flags,
                advice = advice,
                callerNumber = callerNumber,
                transcriptSnapshot = cleaned,
                isAiVerified = false
            )
        }

        val (category, scamType, matchedFlags, deepfakeRisk) = when {
            digitalScore >= otpScore && digitalScore >= voiceScore -> {
                val flags = (digitalFlags + if (hasSecrecy) listOf(secrecyCoercionRule.flag) else emptyList()).take(3)
                Quad(
                    ScamCategory.DIGITAL_ARREST,
                    "Digital Arrest",
                    flags,
                    if (digitalScore + secrecyBoost >= 75) DeepfakeRiskLevel.MEDIUM else DeepfakeRiskLevel.LOW
                )
            }
            otpScore >= voiceScore -> {
                val flags = (otpFlags + if (hasSecrecy) listOf(secrecyCoercionRule.flag) else emptyList()).take(3)
                Quad(
                    ScamCategory.KYC_OTP,
                    "OTP/KYC Vishing",
                    flags,
                    if (otpScore + secrecyBoost >= 80) DeepfakeRiskLevel.MEDIUM else DeepfakeRiskLevel.LOW
                )
            }
            else -> {
                val flags = (voiceFlags + if (hasSecrecy) listOf(secrecyCoercionRule.flag) else emptyList()).take(3)
                Quad(
                    ScamCategory.VOICE_DEEPFAKE,
                    "Voice Clone/Impersonation",
                    flags,
                    if (voiceScore + secrecyBoost >= 60) DeepfakeRiskLevel.HIGH else DeepfakeRiskLevel.MEDIUM
                )
            }
        }

        // Scale nicely into realistic 0..98% range; strong single-phrase OTP or Digital Arrest hits > 75% immediately
        val combined = (maxThreatRaw + secrecyBoost).coerceAtLeast(35)
        val riskScore = when {
            combined >= 90 -> 96
            combined >= 70 -> (84 + (combined - 70) / 2).coerceAtMost(95)
            combined >= 50 -> (74 + (combined - 50) / 2).coerceAtMost(83)
            else -> combined.coerceIn(38, 69)
        }

        val verdict = when {
            riskScore > 70 -> ThreatVerdict.SCAM_DANGER
            riskScore >= 35 -> ThreatVerdict.SUSPICIOUS
            else -> ThreatVerdict.SAFE
        }

        val advice = when (category) {
            ScamCategory.DIGITAL_ARREST ->
                "FAKE CALL: Indian Police/CBI never do Digital Arrest — hang up & dial 1930! / Yeh FAKE CALL hai, turant kaatein aur 1930 par report karein!"
            ScamCategory.KYC_OTP ->
                "FAKE CALL: Never share OTP, PIN, or install AnyDesk — hang up now! / Yeh FAKE CALL hai, OTP ya AnyDesk bilkul mat dein aur call kaatein!"
            ScamCategory.VOICE_DEEPFAKE ->
                "POSSIBLE AI VOICE SCAM: Hang up and call your family member directly! / Nakli awaaz ho sakti hai, call kaat kar family ko khud phone karein!"
            ScamCategory.SAFE_CALL ->
                "Call looks safe. / Call surakshit lag rahi hai."
        }

        return CallThreatAnalysis(
            riskScore = riskScore,
            verdict = verdict,
            scamType = scamType,
            scamCategory = category,
            deepfakeRisk = deepfakeRisk,
            redFlags = matchedFlags,
            advice = advice,
            callerNumber = callerNumber,
            transcriptSnapshot = cleaned,
            isAiVerified = false
        )
    }

    /**
     * Sub-second pre-scan specifically mapped to the Two-Participant Call Room Fraud Shield
     * thresholds: SAFE (0-30), SUSPICIOUS (31-69), FRAUD (70-100).
     */
    fun evaluateCallRoom(conversationTranscript: String): com.example.model.CallRoomFraudAnalysis? {
        val base = evaluate(conversationTranscript, "Call Room") ?: return null
        val lower = conversationTranscript.lowercase(Locale.US)
        val extraGiftCrypto = listOf("gift card", "crypto", "bitcoin", "usdt", "wire transfer")
            .any { lower.contains(it) }
        val adjustedScore = if (extraGiftCrypto) (base.riskScore + 28).coerceAtMost(98) else base.riskScore
        val status = when {
            adjustedScore >= 70 -> com.example.model.FraudShieldStatus.FRAUD
            adjustedScore >= 31 -> com.example.model.FraudShieldStatus.SUSPICIOUS
            else -> com.example.model.FraudShieldStatus.SAFE
        }
        val flags = buildList {
            addAll(base.redFlags)
            if (extraGiftCrypto) add("Urgent gift-card or cryptocurrency transfer request")
        }.distinct().take(4)

        val reason = when (status) {
            com.example.model.FraudShieldStatus.FRAUD ->
                "High-risk fraud cues detected (${base.scamType}): ${flags.firstOrNull() ?: "coercive financial demand"}."
            com.example.model.FraudShieldStatus.SUSPICIOUS ->
                "Suspicious urgency or account-threat language detected; verifying with Gemini AI."
            com.example.model.FraudShieldStatus.SAFE ->
                "Conversation currently reads as a normal greeting with no scam indicators."
        }

        val action = when (status) {
            com.example.model.FraudShieldStatus.FRAUD ->
                "Hang up immediately! Never share OTP, PIN, CVV, install remote-access apps, or transfer money."
            com.example.model.FraudShieldStatus.SUSPICIOUS ->
                "Do not share banking details or codes. Verify the caller through an official number."
            com.example.model.FraudShieldStatus.SAFE ->
                "Call appears safe so far. Keep sensitive codes private."
        }

        return com.example.model.CallRoomFraudAnalysis(
            status = status,
            riskScore = adjustedScore,
            redFlags = flags,
            reason = reason,
            recommendedAction = action,
            isAiVerified = false
        )
    }

    private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
}
