package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PhoneCallback
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BuiltInSampleScripts
import com.example.model.CallThreatAnalysis
import com.example.model.SampleCallScript
import com.example.model.ThreatVerdict
import com.example.ui.theme.VaaniTheme

/**
 * Displays an instant sub-second Fake vs Safe call verdict, live percentage readout,
 * Gemini verification pill, and live spoken captions directly on the Call Shield card.
 */
@Composable
fun LiveCallInstantVerdictStrip(
    analysis: CallThreatAnalysis?,
    isGeminiVerifying: Boolean,
    isListening: Boolean,
    isLiveSimulating: Boolean,
    liveTranscript: String,
    partialTranscript: String,
    modifier: Modifier = Modifier
) {
    val spokenPreview = buildString {
        if (liveTranscript.isNotBlank()) append(liveTranscript.trim())
        if (partialTranscript.isNotBlank()) {
            if (isNotEmpty()) append(' ')
            append(partialTranscript.trim())
        }
    }.trim()

    if (analysis == null && spokenPreview.isBlank() && !isListening && !isLiveSimulating) return

    val verdictAccent = when {
        analysis == null -> VaaniTheme.colors.cyber
        analysis.riskScore > 70 -> VaaniTheme.colors.danger
        analysis.verdict == ThreatVerdict.SUSPICIOUS -> VaaniTheme.colors.warning
        else -> VaaniTheme.colors.safeBright
    }

    val verdictBg = when {
        analysis == null -> VaaniTheme.colors.cyberContainer.copy(alpha = 0.45f)
        analysis.riskScore > 70 -> VaaniTheme.colors.dangerContainer.copy(alpha = 0.72f)
        analysis.verdict == ThreatVerdict.SUSPICIOUS -> VaaniTheme.colors.warningContainer.copy(alpha = 0.52f)
        else -> VaaniTheme.colors.safeContainer.copy(alpha = 0.55f)
    }

    val headline = when {
        analysis == null -> "LIVE SHIELD ACTIVE • LISTENING…"
        analysis.riskScore > 70 -> "FAKE / SCAM CALL • ${analysis.riskScore}% RISK"
        analysis.verdict == ThreatVerdict.SUSPICIOUS -> "SUSPICIOUS CALL • ${analysis.riskScore}% RISK"
        else -> "SAFE CALL • ${analysis.riskScore}% RISK"
    }

    val verdictIcon = when {
        analysis == null -> Icons.Filled.GraphicEq
        analysis.riskScore > 70 -> Icons.Filled.GppBad
        analysis.verdict == ThreatVerdict.SUSPICIOUS -> Icons.Filled.Warning
        else -> Icons.Filled.VerifiedUser
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_instant_verdict_strip"),
        shape = RoundedCornerShape(12.dp),
        color = verdictBg,
        border = BorderStroke(1.2.dp, verdictAccent.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = verdictIcon,
                        contentDescription = headline,
                        tint = verdictAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (analysis != null && analysis.riskScore > 70) Color.White else verdictAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Verification state badge
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, verdictAccent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isGeminiVerifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(10.dp),
                                color = VaaniTheme.colors.cyber,
                                strokeWidth = 1.6.dp
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "AI VERIFYING",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaaniTheme.colors.cyber
                            )
                        } else if (analysis?.isAiVerified == true) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Gemini AI Verified",
                                tint = VaaniTheme.colors.safeBright,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "AI VERIFIED",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaaniTheme.colors.safeBright
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Bolt,
                                contentDescription = "Instant live detection",
                                tint = VaaniTheme.colors.warning,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = "INSTANT",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaaniTheme.colors.warning
                            )
                        }
                    }
                }
            }

            // Live spoken transcript ticker
            if (spokenPreview.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.5f),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "\"$spokenPreview\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            } else if (isListening) {
                Text(
                    text = "Say words like \"CBI digital arrest\", \"share your 6-digit OTP\", or \"hello maa I reached home\" — instant verdict appears in <1 sec.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (analysis != null && analysis.advice.isNotBlank()) {
                Text(
                    text = analysis.advice,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = if (analysis.riskScore > 70) Color.White else MaterialTheme.colorScheme.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact 1-tap working live call tester embedded right inside the Call Shield card
 * so users can immediately experience real-time OTP, Digital Arrest, and Safe Call detection.
 */
@Composable
fun QuickWorkingCallDemoBar(
    selectedScriptId: String?,
    onStartLiveDemoCall: (SampleCallScript) -> Unit,
    modifier: Modifier = Modifier
) {
    val digitalArrest = BuiltInSampleScripts.all.first { it.id == "digital_arrest" }
    val otpScam = BuiltInSampleScripts.all.first { it.id == "kyc_otp" }
    val safeCall = BuiltInSampleScripts.all.first { it.id == "safe_family" }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.PhoneCallback,
                    contentDescription = "Instant live call test",
                    tint = VaaniTheme.colors.cyber,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "1-TAP LIVE CALL TEST (<1s RESPONSE)",
                    style = MaterialTheme.typography.labelSmall,
                    color = VaaniTheme.colors.cyber,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickDemoCallButton(
                label = "Digital Arrest",
                accent = VaaniTheme.colors.dangerBright,
                isSelected = selectedScriptId == digitalArrest.id,
                testTagName = "quick_live_demo_digital_arrest",
                onClick = { onStartLiveDemoCall(digitalArrest) },
                modifier = Modifier.weight(1f)
            )
            QuickDemoCallButton(
                label = "OTP Scam",
                accent = VaaniTheme.colors.warning,
                isSelected = selectedScriptId == otpScam.id,
                testTagName = "quick_live_demo_otp_scam",
                onClick = { onStartLiveDemoCall(otpScam) },
                modifier = Modifier.weight(1f)
            )
            QuickDemoCallButton(
                label = "Safe Call",
                accent = VaaniTheme.colors.safeBright,
                isSelected = selectedScriptId == safeCall.id,
                testTagName = "quick_live_demo_safe_call",
                onClick = { onStartLiveDemoCall(safeCall) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun QuickDemoCallButton(
    label: String,
    accent: Color,
    isSelected: Boolean,
    testTagName: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTagName),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = accent.copy(alpha = if (isSelected) 0.95f else 0.55f)
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = accent.copy(alpha = if (isSelected) 0.22f else 0.10f),
            contentColor = accent
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
