package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CallRoomFraudAnalysis
import com.example.model.FraudShieldStatus
import com.example.ui.theme.VaaniTheme

/**
 * Prominent top Live Fraud Shield Card that smoothly transitions colors and animations:
 * - Green ("SAFE", 0-30)
 * - Amber/Orange ("SUSPICIOUS", 31-69)
 * - Flashing Red Alert ("FRAUD DETECTED", 70-100) with warning badge, red flags, reason & action
 */
@Composable
fun LiveFraudShieldBanner(
    analysis: CallRoomFraudAnalysis,
    isAnalyzing: Boolean,
    modifier: Modifier = Modifier
) {
    val isFraud = analysis.status == FraudShieldStatus.FRAUD
    val isSuspicious = analysis.status == FraudShieldStatus.SUSPICIOUS

    val infiniteTransition = rememberInfiniteTransition(label = "fraudBannerFlash")
    val flashFraction by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 460, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fraudFlashFraction"
    )

    val targetAccent = when (analysis.status) {
        FraudShieldStatus.SAFE -> VaaniTheme.colors.safeBright
        FraudShieldStatus.SUSPICIOUS -> VaaniTheme.colors.warning
        FraudShieldStatus.FRAUD -> VaaniTheme.colors.danger
    }

    val targetContainer = when (analysis.status) {
        FraudShieldStatus.SAFE -> VaaniTheme.colors.safeContainer.copy(alpha = 0.52f)
        FraudShieldStatus.SUSPICIOUS -> VaaniTheme.colors.warningContainer.copy(alpha = 0.56f)
        FraudShieldStatus.FRAUD -> VaaniTheme.colors.dangerContainer.copy(alpha = 0.88f)
    }

    val accentColor by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 350),
        label = "shieldAccentColor"
    )

    val containerColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = tween(durationMillis = 350),
        label = "shieldContainerColor"
    )

    val borderAlpha = if (isFraud) {
        (0.55f + 0.45f * flashFraction).coerceIn(0f, 1f)
    } else {
        0.58f
    }

    val headerStripAlpha = if (isFraud) {
        (0.76f + 0.24f * flashFraction).coerceIn(0f, 1f)
    } else if (isSuspicious) {
        0.26f
    } else {
        0.18f
    }

    val statusIcon = when (analysis.status) {
        FraudShieldStatus.SAFE -> Icons.Filled.VerifiedUser
        FraudShieldStatus.SUSPICIOUS -> Icons.Filled.Warning
        FraudShieldStatus.FRAUD -> Icons.Filled.GppBad
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_fraud_shield_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = containerColor,
        border = BorderStroke(if (isFraud) 2.2.dp else 1.2.dp, accentColor.copy(alpha = borderAlpha)),
        shadowElevation = if (isFraud) 14.dp else 2.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top Status Header Strip (flashes bright crimson on FRAUD DETECTED)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accentColor.copy(alpha = headerStripAlpha))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = analysis.status.label,
                        tint = if (isFraud) Color.White else accentColor,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = analysis.status.label,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (isFraud) Color.White else accentColor
                        )
                        Text(
                            text = when (analysis.status) {
                                FraudShieldStatus.SAFE -> "LIVE FRAUD SHIELD • SCORE 0-30"
                                FraudShieldStatus.SUSPICIOUS -> "ELEVATED RISK • SCORE 31-69"
                                FraudShieldStatus.FRAUD -> "CRITICAL WARNING • HANG UP NOW"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isFraud) Color.White.copy(alpha = 0.92f) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Gemini verification indicator pill
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isAnalyzing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(11.dp),
                                color = VaaniTheme.colors.cyber,
                                strokeWidth = 1.8.dp
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "GEMINI SCAN",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaaniTheme.colors.cyber
                            )
                        } else if (analysis.isAiVerified) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Gemini AI Verified",
                                tint = VaaniTheme.colors.safeBright,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "GEMINI AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaaniTheme.colors.safeBright
                            )
                        } else {
                            Icon(
                                imageVector = if (analysis.riskScore > 0) Icons.Filled.Bolt else Icons.Filled.Shield,
                                contentDescription = "Shield status",
                                tint = accentColor,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (analysis.riskScore > 0) "LIVE PRE-SCAN" else "ACTIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor
                            )
                        }
                    }
                }
            }

            // Main Body: Risk Score Ring + Reason + Recommended Action + Red Flags
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                MaterialTheme.colorScheme.surface.copy(alpha = if (isFraud) 0.45f else 0.72f)
                            )
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RiskScoreRing(
                        score = analysis.riskScore,
                        accentColor = if (isFraud) VaaniTheme.colors.dangerBright else accentColor,
                        size = 84.dp,
                        modifier = Modifier.testTag("call_room_risk_ring")
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = analysis.reason,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isFraud) Color.White else MaterialTheme.colorScheme.onBackground
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.42f))
                        ) {
                            Text(
                                text = "Action: ${analysis.recommendedAction}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (isFraud) Color.White else accentColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (analysis.redFlags.isNotEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.58f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "DETECTED RED FLAGS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isFraud) VaaniTheme.colors.dangerBright else accentColor
                            )
                            analysis.redFlags.forEach { flag ->
                                Row(verticalAlignment = Alignment.Top) {
                                    Text(
                                        text = "• ",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isFraud) VaaniTheme.colors.dangerBright else accentColor
                                    )
                                    Text(
                                        text = flag,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
