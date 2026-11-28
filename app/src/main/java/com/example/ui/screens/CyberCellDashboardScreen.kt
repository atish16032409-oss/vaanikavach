package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.InterceptLogEntry
import com.example.model.ThreatVerdict
import com.example.ui.components.CyberCard
import com.example.ui.components.PulsingStatusPill
import com.example.ui.components.VaaniTopHeader
import com.example.ui.theme.VaaniTheme
import com.example.viewmodel.VaaniUiState
import java.text.NumberFormat
import java.util.Locale

@Composable
fun CyberCellDashboardScreen(
    uiState: VaaniUiState,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val numberFormat = NumberFormat.getNumberInstance(Locale("en", "IN"))
    val stats = uiState.stats
    val totalBlocked = stats.totalNetworkBlocked.coerceAtLeast(1)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("cyber_cell_dashboard_list"),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            VaaniTopHeader(
                title = stringResource(R.string.cyber_cell_title),
                subtitle = "India Threat Intelligence & Shield Analytics",
                badgeText = "SHIELD ACTIVE",
                badgeColor = VaaniTheme.colors.safeBright,
                isUsingCustomApiKey = uiState.isUsingCustomApiKey,
                onSettingsClick = onSettingsClick
            )
        }

        // Federated Scam-Brain Hero Banner Card
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                FederatedScamBrainHeroCard(
                    activeNodes = numberFormat.format(uiState.federatedActiveNodes),
                    lastSyncLabel = uiState.federatedLastSyncLabel
                )
            }
        }

        // Primary KPI Grid
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricKpiCard(
                    label = stringResource(R.string.metric_total_blocked),
                    value = numberFormat.format(stats.totalNetworkBlocked),
                    subtext = "Across Indian clusters",
                    icon = Icons.Filled.Block,
                    accent = VaaniTheme.colors.dangerBright,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_total_blocked")
                )
                MetricKpiCard(
                    label = stringResource(R.string.metric_your_blocks),
                    value = stats.deviceScamsBlocked.toString(),
                    subtext = "Live on this device",
                    icon = Icons.Filled.VerifiedUser,
                    accent = VaaniTheme.colors.safeBright,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kpi_device_blocked")
                )
            }
        }

        // Secondary Telemetry Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MetricKpiCard(
                    label = "Deepfake Recall",
                    value = "98.4%",
                    subtext = "Acoustic + LLM fusion",
                    icon = Icons.Filled.Memory,
                    accent = VaaniTheme.colors.deepfake,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    label = "1930 Drafts Ready",
                    value = uiState.savedReports.size.toString(),
                    subtext = "Stored locally",
                    icon = Icons.Filled.Shield,
                    accent = VaaniTheme.colors.cyber,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Top Scam Types Breakdown Chart Card
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                CyberCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.top_scam_types),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "LIVE MIX",
                            style = MaterialTheme.typography.labelSmall,
                            color = VaaniTheme.colors.cyber
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Updates automatically whenever VaaniKavach intercepts a new scam call.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    ScamBreakdownBar(
                        label = "Digital Arrest (CBI / Police / Customs)",
                        count = stats.digitalArrestBlocked,
                        total = totalBlocked,
                        formattedCount = numberFormat.format(stats.digitalArrestBlocked),
                        color = VaaniTheme.colors.danger
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    ScamBreakdownBar(
                        label = "KYC / OTP & Bank Freeze Fraud",
                        count = stats.kycOtpBlocked,
                        total = totalBlocked,
                        formattedCount = numberFormat.format(stats.kycOtpBlocked),
                        color = VaaniTheme.colors.warning
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    ScamBreakdownBar(
                        label = "AI Voice Deepfake Impersonation",
                        count = stats.deepfakeBlocked,
                        total = totalBlocked,
                        formattedCount = numberFormat.format(stats.deepfakeBlocked),
                        color = VaaniTheme.colors.deepfake
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    ScamBreakdownBar(
                        label = "Other Telecom & Parcel Phishing",
                        count = stats.otherBlocked,
                        total = totalBlocked,
                        formattedCount = numberFormat.format(stats.otherBlocked),
                        color = VaaniTheme.colors.cyber
                    )
                }
            }
        }

        // Recent Threat Intercepts Feed
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Threat Intercepts",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "REAL + CLUSTER FEED",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(uiState.recentIntercepts, key = { it.id }) { entry ->
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                InterceptFeedRow(entry = entry)
            }
        }
    }
}

@Composable
private fun FederatedScamBrainHeroCard(
    activeNodes: String,
    lastSyncLabel: String
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("federated_scam_brain_card"),
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(1.dp, VaaniTheme.colors.cyber.copy(alpha = 0.5f)),
        color = MaterialTheme.colorScheme.surface
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_cyber_radar_banner_1795862440540),
                contentDescription = "Federated Scam-Brain acoustic radar background",
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                                MaterialTheme.colorScheme.background.copy(alpha = 0.78f),
                                MaterialTheme.colorScheme.background.copy(alpha = 0.45f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                PulsingStatusPill(
                    text = stringResource(R.string.federated_badge_live),
                    accentColor = VaaniTheme.colors.safeBright,
                    isPulsing = true
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Hub,
                        contentDescription = "Federated Brain network",
                        tint = VaaniTheme.colors.cyber,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.federated_badge_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Privacy-preserving scam signatures synchronized across Indian edge devices without uploading personal call recordings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, VaaniTheme.colors.border)
                    ) {
                        Text(
                            text = "$activeNodes EDGE NODES",
                            style = MaterialTheme.typography.labelSmall,
                            color = VaaniTheme.colors.cyber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, VaaniTheme.colors.border)
                    ) {
                        Text(
                            text = lastSyncLabel.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = VaaniTheme.colors.safeBright,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricKpiCard(
    label: String,
    value: String,
    subtext: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, VaaniTheme.colors.border)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = accent
            )
        }
    }
}

@Composable
private fun ScamBreakdownBar(
    label: String,
    count: Int,
    total: Int,
    formattedCount: String,
    color: Color
) {
    val targetFraction = (count.toFloat() / total.toFloat()).coerceIn(0.05f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = spring(stiffness = 120f),
        label = "scamBar"
    )
    val pct = ((count.toFloat() / total.toFloat()) * 100).toInt()

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$formattedCount ($pct%)",
                style = MaterialTheme.typography.labelMedium,
                color = color
            )
        }
        Spacer(modifier = Modifier.height(7.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(RoundedCornerShape(50))
                .background(VaaniTheme.colors.surfaceHigh)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction)
                    .height(9.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
        }
    }
}

@Composable
private fun InterceptFeedRow(entry: InterceptLogEntry) {
    val accent = when (entry.verdict) {
        ThreatVerdict.SAFE -> VaaniTheme.colors.safe
        ThreatVerdict.SUSPICIOUS -> VaaniTheme.colors.warning
        ThreatVerdict.SCAM_DANGER -> VaaniTheme.colors.danger
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (entry.isUserDeviceScan) accent.copy(alpha = 0.55f) else VaaniTheme.colors.borderSubtle
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (entry.verdict == ThreatVerdict.SAFE) Icons.Filled.VerifiedUser else Icons.Filled.Warning,
                    contentDescription = entry.scamCategory.displayName,
                    tint = accent,
                    modifier = Modifier.size(19.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.scamCategory.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (entry.isUserDeviceScan) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = VaaniTheme.colors.cyberContainer
                        ) {
                            Text(
                                text = "YOUR SCAN",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaaniTheme.colors.cyber,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "${entry.callerNumber} • ${entry.timestampLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${entry.riskScore}%",
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
