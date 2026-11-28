package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AudioDeepfakeResult
import com.example.model.AudioUploadUiState
import com.example.model.DeepfakeRiskLevel
import com.example.model.ThreatVerdict
import com.example.ui.theme.VaaniTheme

@Composable
fun AudioDeepfakeUploadCard(
    audioUploadState: AudioUploadUiState,
    onAudioUriSelected: (Uri) -> Unit,
    onClearAudioResult: () -> Unit,
    onReportTo1930: () -> Unit,
    modifier: Modifier = Modifier
) {
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onAudioUriSelected(uri)
        }
    }

    val openAudioPicker: () -> Unit = {
        audioPickerLauncher.launch(
            arrayOf(
                "audio/mpeg",
                "audio/mp3",
                "audio/wav",
                "audio/x-wav",
                "audio/vnd.wave",
                "audio/*"
            )
        )
    }

    val cardBorder = when (audioUploadState) {
        is AudioUploadUiState.Analyzing -> VaaniTheme.colors.deepfake.copy(alpha = 0.7f)
        is AudioUploadUiState.Result -> when (audioUploadState.result.verdict) {
            ThreatVerdict.SCAM_DANGER -> VaaniTheme.colors.danger.copy(alpha = 0.7f)
            ThreatVerdict.SUSPICIOUS -> VaaniTheme.colors.warning.copy(alpha = 0.65f)
            ThreatVerdict.SAFE -> VaaniTheme.colors.safe.copy(alpha = 0.65f)
        }
        is AudioUploadUiState.Error -> VaaniTheme.colors.warning.copy(alpha = 0.6f)
        AudioUploadUiState.Idle -> VaaniTheme.colors.deepfake.copy(alpha = 0.45f)
    }

    CyberCard(
        modifier = modifier.testTag("audio_upload_deepfake_card"),
        borderColor = cardBorder
    ) {
        // Section Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    VaaniTheme.colors.deepfakeContainer,
                                    VaaniTheme.colors.cyberContainer
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.GraphicEq,
                        contentDescription = "Deepfake Voice Guard icon",
                        tint = VaaniTheme.colors.deepfake,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Audio Upload / Deepfake Check",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Scan .mp3 or .wav clips for AI voice cloning & scam intent",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (audioUploadState !is AudioUploadUiState.Idle) {
                IconButton(
                    onClick = onClearAudioResult,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("clear_audio_upload_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Reset audio check",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = VaaniTheme.colors.deepfakeContainer
                ) {
                    Text(
                        text = ".MP3 / .WAV",
                        style = MaterialTheme.typography.labelSmall,
                        color = VaaniTheme.colors.deepfake,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Upload Dropzone / Trigger
        val isAnalyzing = audioUploadState is AudioUploadUiState.Analyzing
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .clickable(enabled = !isAnalyzing, onClick = openAudioPicker)
                .testTag("upload_audio_clip_button"),
            shape = MaterialTheme.shapes.medium,
            color = VaaniTheme.colors.surfaceElevated,
            border = BorderStroke(
                1.2.dp,
                if (isAnalyzing) VaaniTheme.colors.deepfake else VaaniTheme.colors.border
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isAnalyzing) Icons.Filled.AudioFile else Icons.Filled.CloudUpload,
                        contentDescription = "Upload voice clip",
                        tint = VaaniTheme.colors.cyber,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = when (audioUploadState) {
                                is AudioUploadUiState.Analyzing -> audioUploadState.fileName
                                is AudioUploadUiState.Result -> audioUploadState.result.fileName
                                else -> "Upload Short Voice Clip (.mp3 / .wav)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (audioUploadState) {
                                is AudioUploadUiState.Analyzing -> "${audioUploadState.fileSizeLabel} • Scanning voice DNA…"
                                is AudioUploadUiState.Result -> "${audioUploadState.result.fileSizeLabel} • Tap to check another clip"
                                else -> "Zero-permission file picker • Up to 18 MB"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = VaaniTheme.colors.cyberContainer
                ) {
                    Text(
                        text = if (isAnalyzing) "SCANNING" else "SELECT",
                        style = MaterialTheme.typography.labelSmall,
                        color = VaaniTheme.colors.cyber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Animated Audio Waveform while Gemini Analyzes Synthetic Patterns & Scam Intent
        AnimatedVisibility(
            visible = audioUploadState is AudioUploadUiState.Analyzing,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PulsingStatusPill(
                        text = "ANALYZING SYNTHETIC VOICE PATTERNS",
                        accentColor = VaaniTheme.colors.deepfake,
                        isPulsing = true
                    )
                    Text(
                        text = "GEMINI AUDIO AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = VaaniTheme.colors.cyber
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = VaaniTheme.colors.deepfakeContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, VaaniTheme.colors.deepfake.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        AcousticWaveformCanvas(
                            isActive = true,
                            audioLevel = 0.88f,
                            waveColor = VaaniTheme.colors.deepfake,
                            modifier = Modifier.testTag("audio_upload_analyzing_waveform")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Inspecting pitch stability, breathing cadence, robotic artifacts & Hindi/English fraud intent…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Error State
        AnimatedVisibility(
            visible = audioUploadState is AudioUploadUiState.Error,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            if (audioUploadState is AudioUploadUiState.Error) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    shape = MaterialTheme.shapes.medium,
                    color = VaaniTheme.colors.warningContainer.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, VaaniTheme.colors.warning.copy(alpha = 0.6f))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Audio analysis error",
                            tint = VaaniTheme.colors.warning,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = audioUploadState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }

        // Result State: Deepfake Voice Guard Confidence Meter alongside Scam Risk Score
        AnimatedVisibility(
            visible = audioUploadState is AudioUploadUiState.Result,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            if (audioUploadState is AudioUploadUiState.Result) {
                AudioDeepfakeResultPanel(
                    result = audioUploadState.result,
                    onUploadAnother = openAudioPicker,
                    onReportTo1930 = onReportTo1930
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AudioDeepfakeResultPanel(
    result: AudioDeepfakeResult,
    onUploadAnother: () -> Unit,
    onReportTo1930: () -> Unit
) {
    val deepfakeColor = when {
        result.deepfakeConfidence >= 65 || result.deepfakeRisk == DeepfakeRiskLevel.HIGH -> VaaniTheme.colors.danger
        result.deepfakeConfidence >= 35 || result.deepfakeRisk == DeepfakeRiskLevel.MEDIUM -> VaaniTheme.colors.warning
        else -> VaaniTheme.colors.safe
    }
    val scamColor = when {
        result.scamRiskScore > 70 -> VaaniTheme.colors.danger
        result.scamRiskScore >= 35 -> VaaniTheme.colors.warning
        else -> VaaniTheme.colors.safe
    }

    val animatedDeepfakeBar by animateFloatAsState(
        targetValue = (result.deepfakeConfidence / 100f).coerceIn(0.04f, 1f),
        animationSpec = spring(stiffness = 130f),
        label = "deepfakeMeterFill"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 14.dp)
            .testTag("audio_deepfake_result_panel"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Side-by-side Dual Meters: Deepfake Voice Guard + Scam Risk Score
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left Meter: Deepfake Voice Guard Confidence Meter
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .testTag("deepfake_voice_guard_meter"),
                shape = MaterialTheme.shapes.medium,
                color = deepfakeColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, deepfakeColor.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "DEEPFAKE VOICE GUARD",
                        style = MaterialTheme.typography.labelSmall,
                        color = deepfakeColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    RiskScoreRing(
                        score = result.deepfakeConfidence,
                        accentColor = deepfakeColor,
                        size = 76.dp
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(VaaniTheme.colors.surfaceHigh)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedDeepfakeBar)
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(deepfakeColor)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${result.deepfakeRisk.label.uppercase()} SYNTHETIC CUE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right Meter: Scam Risk Score
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .testTag("audio_scam_risk_meter"),
                shape = MaterialTheme.shapes.medium,
                color = scamColor.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, scamColor.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "SCAM RISK SCORE",
                        style = MaterialTheme.typography.labelSmall,
                        color = scamColor,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    RiskScoreRing(
                        score = result.scamRiskScore,
                        accentColor = scamColor,
                        size = 76.dp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, scamColor.copy(alpha = 0.45f))
                    ) {
                        Text(
                            text = result.scamType,
                            style = MaterialTheme.typography.labelSmall,
                            color = scamColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Detected Speech Excerpt
        if (result.transcriptExcerpt.isNotBlank()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = VaaniTheme.colors.surfaceElevated,
                border = BorderStroke(1.dp, VaaniTheme.colors.border)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "DETECTED VOICE TRANSCRIPT",
                        style = MaterialTheme.typography.labelSmall,
                        color = VaaniTheme.colors.cyber
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "\"${result.transcriptExcerpt}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }

        // Advice Banner
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = if (result.verdict == ThreatVerdict.SAFE) Icons.Filled.VerifiedUser else Icons.Filled.Warning,
                contentDescription = "Voice guard verdict advice",
                tint = scamColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = result.advice,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Acoustic & Scam Red Flags
        if (result.redFlags.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                result.redFlags.forEach { flag ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = VaaniTheme.colors.surfaceElevated,
                        border = BorderStroke(1.dp, scamColor.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "• $flag",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = VaaniTheme.colors.borderSubtle)

        // Bottom Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onUploadAnother,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, VaaniTheme.colors.cyber.copy(alpha = 0.6f))
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudUpload,
                    contentDescription = null,
                    tint = VaaniTheme.colors.cyber,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Check Another", color = VaaniTheme.colors.cyber)
            }

            if (result.verdict != ThreatVerdict.SAFE) {
                Button(
                    onClick = onReportTo1930,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("audio_report_1930_button"),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaaniTheme.colors.danger,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Report,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Report to 1930", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                    color = VaaniTheme.colors.safeContainer
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Voice verified safe",
                            tint = VaaniTheme.colors.safeBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Voice Verified",
                            style = MaterialTheme.typography.labelLarge,
                            color = VaaniTheme.colors.safeBright
                        )
                    }
                }
            }
        }
    }
}
