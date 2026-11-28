package com.example.model

enum class CallRole(
    val shortId: String,
    val peerId: String,
    val joinButtonLabel: String,
    val roleSubtitle: String
) {
    CALLER_1(
        shortId = "caller-1",
        peerId = "hackathon-fraud-demo-caller-1",
        joinButtonLabel = "Join as caller-1 (Caller)",
        roleSubtitle = "Initiates live WebRTC call to caller-2"
    ),
    CALLER_2(
        shortId = "caller-2",
        peerId = "hackathon-fraud-demo-caller-2",
        joinButtonLabel = "Join as caller-2 (Receiver)",
        roleSubtitle = "Receives & answers incoming WebRTC call"
    )
}

enum class PeerCallStatus(val displayLabel: String) {
    IDLE("Not Joined"),
    REGISTERING("Connecting PeerJS…"),
    READY("Ready"),
    CALLING("Calling caller-2…"),
    INCOMING("Incoming Call…"),
    CONNECTED("Connected"),
    ENDED("Call Ended")
}

enum class FraudShieldStatus(val label: String) {
    SAFE("SAFE"),
    SUSPICIOUS("SUSPICIOUS"),
    FRAUD("FRAUD DETECTED");

    companion object {
        fun fromRaw(raw: String, riskScore: Int): FraudShieldStatus {
            val normalized = raw.trim().uppercase()
            return when {
                normalized.contains("FRAUD") || riskScore >= 70 -> FRAUD
                normalized.contains("SUSPIC") || riskScore in 31..69 -> SUSPICIOUS
                else -> SAFE
            }
        }
    }
}

data class CallRoomFraudAnalysis(
    val status: FraudShieldStatus = FraudShieldStatus.SAFE,
    val riskScore: Int = 0,
    val redFlags: List<String> = emptyList(),
    val reason: String = "No fraud indicators detected yet. Join a role or enable Demo Mode to begin real-time monitoring.",
    val recommendedAction: String = "Stay alert and never share OTP, PIN, CVV, or install screen-sharing apps.",
    val isAiVerified: Boolean = false
)

data class RoomTranscriptLine(
    val id: String,
    val speaker: String,
    val text: String,
    val timestampLabel: String,
    val isRemote: Boolean = false
)

data class DemoInjectLine(
    val id: String,
    val shortLabel: String,
    val stageTag: String,
    val speaker: String,
    val text: String
)

object CallRoomDemoScripts {
    val quickInjectLines: List<DemoInjectLine> = listOf(
        DemoInjectLine(
            id = "normal_greeting",
            shortLabel = "1. Normal Greeting",
            stageTag = "SAFE",
            speaker = "caller-1",
            text = "Hello, good afternoon! Just calling to check if we are still meeting at 5 PM near the metro station."
        ),
        DemoInjectLine(
            id = "account_freeze",
            shortLabel = "2. Account Freeze Threat",
            stageTag = "SUSPICIOUS",
            speaker = "caller-1",
            text = "Actually this is urgent from SBI Security Desk. Your KYC has expired and your bank account will be permanently frozen in 15 minutes unless you verify right now."
        ),
        DemoInjectLine(
            id = "otp_cvv_demand",
            shortLabel = "3. OTP / CVV Demand",
            stageTag = "FRAUD",
            speaker = "caller-1",
            text = "Do not hang up or tell anyone. Read out the 6-digit OTP sent to your phone, confirm the 3-digit CVV on your card, and install AnyDesk immediately so we can reverse the block."
        )
    )

    val stageScamFallbackLines: List<Pair<String, String>> = listOf(
        "caller-1" to "Hello, this is Inspector Sharma calling from Mumbai Cyber Crime and CBI Verification Cell.",
        "caller-2" to "Wait, why is Cyber Crime calling me? Is there a problem with my account?",
        "caller-1" to "Your Aadhaar was linked to an illegal FedEx parcel and an arrest warrant has been issued. You are under Digital Arrest right now — do not hang up.",
        "caller-1" to "To clear your name immediately, share the 6-digit bank OTP you just received and transfer your balance via UPI or RTGS to our RBI safe custody account.",
        "caller-1" to "Also install AnyDesk remote support app and verify your debit card CVV right now or police will arrive in 10 minutes."
    )
}
