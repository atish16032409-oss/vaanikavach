package com.example.model

enum class NavTab(val label: String, val route: String) {
    CALL_ROOM("Call Room", "call_room"),
    LIVE_GUARD("Live Guard", "live_guard"),
    FAMILY_1930("Family & 1930", "family_1930"),
    CYBER_CELL("Cyber Cell", "cyber_cell")
}

enum class SpeechLanguage(val displayName: String, val localeTag: String) {
    ENGLISH_INDIA("EN-IN", "en-IN"),
    HINDI_INDIA("हिन्दी", "hi-IN")
}

enum class ThreatVerdict(val label: String) {
    SAFE("SAFE CALL"),
    SUSPICIOUS("SUSPICIOUS"),
    SCAM_DANGER("SCAM DANGER")
}

enum class DeepfakeRiskLevel(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High");

    companion object {
        fun fromRaw(raw: String): DeepfakeRiskLevel {
            return when (raw.trim().lowercase()) {
                "high" -> HIGH
                "medium", "moderate" -> MEDIUM
                else -> LOW
            }
        }
    }
}

enum class ScamCategory(val displayName: String) {
    DIGITAL_ARREST("Digital Arrest"),
    KYC_OTP("OTP/KYC Vishing"),
    VOICE_DEEPFAKE("Voice Clone/Impersonation"),
    SAFE_CALL("Safe");

    companion object {
        fun fromRaw(raw: String): ScamCategory {
            val normalized = raw.trim().lowercase()
            return when {
                normalized.contains("digital arrest") -> DIGITAL_ARREST
                normalized.contains("otp") || normalized.contains("kyc") || normalized.contains("vishing") -> KYC_OTP
                normalized.contains("voice") || normalized.contains("clone") || normalized.contains("deepfake") || normalized.contains("impersonat") -> VOICE_DEEPFAKE
                normalized.contains("safe") -> SAFE_CALL
                else -> VOICE_DEEPFAKE
            }
        }
    }
}

data class CallThreatAnalysis(
    val riskScore: Int,
    val verdict: ThreatVerdict,
    val scamType: String,
    val scamCategory: ScamCategory,
    val deepfakeRisk: DeepfakeRiskLevel,
    val redFlags: List<String>,
    val advice: String,
    val callerNumber: String,
    val transcriptSnapshot: String,
    val analyzedAtMillis: Long = System.currentTimeMillis(),
    val isAiVerified: Boolean = true
)

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data object Analyzing : AnalysisUiState
    data class Result(val analysis: CallThreatAnalysis) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

data class AudioDeepfakeResult(
    val fileName: String,
    val fileSizeLabel: String,
    val mimeType: String,
    val scamRiskScore: Int,
    val deepfakeConfidence: Int,
    val deepfakeRisk: DeepfakeRiskLevel,
    val scamType: String,
    val scamCategory: ScamCategory,
    val verdict: ThreatVerdict,
    val transcriptExcerpt: String,
    val redFlags: List<String>,
    val advice: String
)

sealed interface AudioUploadUiState {
    data object Idle : AudioUploadUiState
    data class Analyzing(
        val fileName: String,
        val fileSizeLabel: String,
        val mimeType: String
    ) : AudioUploadUiState
    data class Result(val result: AudioDeepfakeResult) : AudioUploadUiState
    data class Error(val fileName: String?, val message: String) : AudioUploadUiState
}

data class SampleCallScript(
    val id: String,
    val title: String,
    val subtitle: String,
    val callerName: String,
    val callerNumber: String,
    val callerTag: String,
    val isExpectedScam: Boolean,
    val transcript: String
)

data class FamilyContact(
    val name: String = "Son - Atish",
    val phone: String = "+91 98201 44210",
    val relation: String = "Primary Emergency Guardian"
)

data class FamilyAlertLog(
    val id: String,
    val recipientName: String,
    val callerNumber: String,
    val scamCategory: String,
    val riskScore: Int,
    val timestampLabel: String
)

data class IncidentReport1930(
    val referenceId: String,
    val callerNumber: String,
    val scamCategory: String,
    val riskScore: Int,
    val portalTarget: String,
    val incidentSummary: String,
    val evidenceHighlights: List<String>,
    val transcriptExcerpt: String,
    val createdAtLabel: String,
    val status: String = "Ready to Submit"
)

sealed interface ReportGenState {
    data object Idle : ReportGenState
    data object Generating : ReportGenState
    data class Generated(val report: IncidentReport1930) : ReportGenState
    data class Error(val message: String) : ReportGenState
}

data class InterceptLogEntry(
    val id: String,
    val callerNumber: String,
    val scamCategory: ScamCategory,
    val verdict: ThreatVerdict,
    val riskScore: Int,
    val timestampLabel: String,
    val isUserDeviceScan: Boolean
)

data class CyberCellStats(
    val deviceScamsBlocked: Int = 0,
    val digitalArrestBlocked: Int = 14820,
    val kycOtpBlocked: Int = 11490,
    val deepfakeBlocked: Int = 6340,
    val otherBlocked: Int = 3910
) {
    val totalNetworkBlocked: Int
        get() = digitalArrestBlocked + kycOtpBlocked + deepfakeBlocked + otherBlocked
}

object BuiltInSampleScripts {
    val all: List<SampleCallScript> = listOf(
        SampleCallScript(
            id = "digital_arrest",
            title = "Digital Arrest CBI Scam",
            subtitle = "Fake CBI / Mumbai Police parcel threat",
            callerName = "Unknown Caller",
            callerNumber = "+91 98214 73902",
            callerTag = "Suspected VoIP • Delhi/NCR",
            isExpectedScam = true,
            transcript = "Hello, main CBI Cyber Crime Mumbai se Inspector Sharma bol raha hoon. Aapke Aadhaar number se ek FedEx parcel Taiwan jaa raha tha jisme illegal passports aur MDMA mila hai. Aapke against non-bailable warrant issue ho chuka hai. Abhi aapko Digital Arrest mein rakha ja raha hai — phone mat kaatna, kisi family member ko mat batana, aur verification ke liye apna bank balance turant RBI safe custody account mein RTGS transfer kijiye."
        ),
        SampleCallScript(
            id = "kyc_otp",
            title = "KYC / OTP Bank Scam",
            subtitle = "Urgent PAN-KYC freeze & OTP steal",
            callerName = "Bank Verification Desk",
            callerNumber = "+91 87990 11482",
            callerTag = "Unverified Bulk Caller",
            isExpectedScam = true,
            transcript = "Namaste sir, main SBI Head Office KYC department se bol raha hoon. Aapka PAN card update nahi hua hai isliye aaj raat 8 baje aapka bank account aur YONO app permanently block ho jayega. Account bachane ke liye abhi aapke mobile par ek 6-digit verification OTP aaya hai, woh jaldi bata dijiye aur AnyDesk support app install kar lijiye."
        ),
        SampleCallScript(
            id = "voice_deepfake",
            title = "AI Voice Deepfake Scam",
            subtitle = "Cloned relative emergency UPI plea",
            callerName = "Unknown Caller",
            callerNumber = "+91 70451 89204",
            callerTag = "Synthetic Audio Flag",
            isExpectedScam = true,
            transcript = "Papa main bol raha hoon, meri awaaz thodi alag lag rahi hogi kyunki mera phone toot gaya hai aur hospital se dusre number se call kar raha hoon. Mera chhota sa road accident ho gaya hai, police station mein settlement ke liye abhi turant 45,000 rupees is UPI ID par bhej do, please call mat katna aur ghar pe kisi ko phone mat karna."
        ),
        SampleCallScript(
            id = "safe_family",
            title = "Safe Family Call",
            subtitle = "Normal family conversation",
            callerName = "Atish (Family)",
            callerNumber = "+91 98201 44210",
            callerTag = "Trusted Contact • India",
            isExpectedScam = false,
            transcript = "Hello Maa, main office se nikal gaya hoon, 7:30 tak ghar pahunch jaunga. Raaste se taaza sabzi aur dahi leta aata hoon. Aaj shaam ko chai sath mein piyenge, aur haan papa ki dawai ka dabba bhi medical store se le liya hai."
        )
    )
}
