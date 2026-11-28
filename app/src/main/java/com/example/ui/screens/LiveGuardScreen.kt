package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.AnalysisUiState
import com.example.model.BuiltInSampleScripts
import com.example.model.CallThreatAnalysis
import com.example.model.DeepfakeRiskLevel
import com.example.model.SampleCallScript
import com.example.model.SpeechLanguage
import com.example.model.ThreatVerdict
import com.example.ui.components.AcousticWaveformCanvas
import com.example.ui.components.AudioDeepfakeUploadCard
import com.example.ui.components.CyberCard
import com.example.ui.components.LiveCallInstantVerdictStrip
import com.example.ui.components.PulsingStatusPill
import com.example.ui.components.QuickWorkingCallDemoBar
import com.example.ui.components.RiskScoreRing
import com.example.ui.components.VaaniTopHeader
import com.example.ui.components.formatCallDuration
import com.example.ui.theme.VaaniTheme
import com.example.viewmodel.VaaniUiState

@Composable
fun LiveGuardScreen(
    uiState: VaaniUiState,
    onSettingsClick: () -> Unit,
    onStartCallAndListen: () -> Unit,
    onStartLiveDemoCall: (SampleCallScript) -> Unit,
    onStopListening: () -> Unit,
    onEndAndBlockCall: () -> Unit,
    onClearSession: () -> Unit,
    onSelectLanguage: (SpeechLanguage) -> Unit,
    onTranscriptChanged: (String) -> Unit,
    onAnalyzeTranscript: () -> Unit,
    onSelectSampleScript: (SampleCallScript) -> Unit,
    onAudioUriSelected: (Uri) -> Unit,
    onClearAudioResult: () -> Unit,
    onAlertFamilyClick: () -> Unit,
    onFile1930Report: () -> Unit,
    onDismissOverlayAlert: () -> Unit,
    buildFamilySosSmsBody: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var micPermissionDeniedMsg by remember { mutableStateOf<String?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micPermissionDeniedMsg = null
            onStartCallAndListen()
        } else {
            micPermissionDeniedMsg = context.getString(R.string.mic_permission_needed)
        }
    }

    val verifiedAnalysis = (uiState.analysisState as? AnalysisUiState.Result)?.analysis
    val currentAnalysis = verifiedAnalysis ?: uiState.livePreviewAnalysis
    val currentVerdict = currentAnalysis?.verdict
    val statusColor by animateColorAsState(
        targetValue = when {
            (currentAnalysis?.riskScore ?: 0) > 70 -> VaaniTheme.colors.danger
            currentVerdict == ThreatVerdict.SUSPICIOUS -> VaaniTheme.colors.warning
            currentVerdict == ThreatVerdict.SAFE -> VaaniTheme.colors.safe
            uiState.analysisState is AnalysisUiState.Analyzing -> VaaniTheme.colors.cyber
            uiState.isListening || uiState.isLiveSimulatingCall -> VaaniTheme.colors.safeBright
            else -> VaaniTheme.colors.cyber
        },
        label = "shieldAccent"
    )

    val headerBadge = when {
        (currentAnalysis?.riskScore ?: 0) > 70 -> stringResource(R.string.status_danger)
        currentVerdict == ThreatVerdict.SUSPICIOUS -> stringResource(R.string.status_suspicious)
        currentVerdict == ThreatVerdict.SAFE -> stringResource(R.string.status_safe)
        uiState.analysisState is AnalysisUiState.Analyzing -> stringResource(R.string.status_analyzing)
        uiState.isListening || uiState.isLiveSimulatingCall -> stringResource(R.string.status_listening)
        else -> stringResource(R.string.status_standby)
    }

    val launchFamilyAlertAction: () -> Unit = {
        onAlertFamilyClick()
        val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${uiState.familyContact.phone}")
            putExtra("sms_body", buildFamilySosSmsBody())
        }
        runCatching {
            context.startActivity(smsIntent)
        }.onFailure {
            Toast.makeText(
                context,
                "Emergency alert sent to ${uiState.familyContact.name}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val requestMicAndStart: () -> Unit = {
        runCatching {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                micPermissionDeniedMsg = null
                onStartCallAndListen()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }.onFailure {
            micPermissionDeniedMsg = context.getString(R.string.mic_permission_needed)
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 760.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                VaaniTopHeader(
                    title = stringResource(R.string.app_name),
                    subtitle = stringResource(R.string.app_tagline),
                    badgeText = headerBadge,
                    badgeColor = statusColor,
                    isUsingCustomApiKey = uiState.isUsingCustomApiKey,
                    onSettingsClick = onSettingsClick
                )
            }

            if (isWideScreen) {
                // Laptop / Tablet 2-Column Cybersecurity Command Layout
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Left Column: Live Call Shield + Verdict + Transcript
                        Column(
                            modifier = Modifier.weight(1.05f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            SimulatedCallShieldCard(
                                uiState = uiState,
                                liveAnalysis = currentAnalysis,
                                accentColor = statusColor,
                                micPermissionDeniedMsg = micPermissionDeniedMsg,
                                onStartMicClick = requestMicAndStart,
                                onStartLiveDemoCall = onStartLiveDemoCall,
                                onStopListening = onStopListening,
                                onEndAndBlockCall = onEndAndBlockCall,
                                onClearSession = onClearSession,
                                onSelectLanguage = onSelectLanguage
                            )

                            CallBlockedBannerSection(uiState.callBlockedBanner)

                            LiveAnalysisFeedbackSection(
                                uiState = uiState,
                                onAnalyzeTranscript = onAnalyzeTranscript,
                                onAlertFamily = launchFamilyAlertAction,
                                onEndAndBlockCall = onEndAndBlockCall,
                                onFile1930Report = onFile1930Report
                            )

                            TranscriptAnalysisCard(
                                transcriptText = uiState.transcriptText,
                                partialText = uiState.partialSpeechText,
                                isAnalyzing = uiState.analysisState is AnalysisUiState.Analyzing,
                                onTranscriptChanged = onTranscriptChanged,
                                onAnalyzeTranscript = onAnalyzeTranscript
                            )
                        }

                        // Right Column: Audio Upload / Deepfake Check + Sample Scam Scripts
                        Column(
                            modifier = Modifier.weight(0.95f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            AudioDeepfakeUploadCard(
                                audioUploadState = uiState.audioUploadState,
                                onAudioUriSelected = onAudioUriSelected,
                                onClearAudioResult = onClearAudioResult,
                                onReportTo1930 = onFile1930Report
                            )

                            SampleScriptsSection(
                                selectedScriptId = uiState.selectedScriptId,
                                onSelectSampleScript = onSelectSampleScript
                            )
                        }
                    }
                }
            } else {
                // Mobile-First Stacked Layout
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        SimulatedCallShieldCard(
                            uiState = uiState,
                            liveAnalysis = currentAnalysis,
                            accentColor = statusColor,
                            micPermissionDeniedMsg = micPermissionDeniedMsg,
                            onStartMicClick = requestMicAndStart,
                            onStartLiveDemoCall = onStartLiveDemoCall,
                            onStopListening = onStopListening,
                            onEndAndBlockCall = onEndAndBlockCall,
                            onClearSession = onClearSession,
                            onSelectLanguage = onSelectLanguage
                        )
                    }
                }

                if (!uiState.callBlockedBanner.isNullOrBlank()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                            CallBlockedBannerSection(uiState.callBlockedBanner)
                        }
                    }
                }

                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        LiveAnalysisFeedbackSection(
                            uiState = uiState,
                            onAnalyzeTranscript = onAnalyzeTranscript,
                            onAlertFamily = launchFamilyAlertAction,
                            onEndAndBlockCall = onEndAndBlockCall,
                            onFile1930Report = onFile1930Report
                        )
                    }
                }

                // Audio Upload / Deepfake Check Section inside Live Guard
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        AudioDeepfakeUploadCard(
                            audioUploadState = uiState.audioUploadState,
                            onAudioUriSelected = onAudioUriSelected,
                            onClearAudioResult = onClearAudioResult,
                            onReportTo1930 = onFile1930Report
                        )
                    }
                }

                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        TranscriptAnalysisCard(
                            transcriptText = uiState.transcriptText,
                            partialText = uiState.partialSpeechText,
                            isAnalyzing = uiState.analysisState is AnalysisUiState.Analyzing,
                            onTranscriptChanged = onTranscriptChanged,
                            onAnalyzeTranscript = onAnalyzeTranscript
                        )
                    }
                }

                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        SampleScriptsSection(
                            selectedScriptId = uiState.selectedScriptId,
                            onSelectSampleScript = onSelectSampleScript
                        )
                    }
                }
            }
        }

        // FLASHING RED OVERLAY ALERT BANNER (triggered immediately when risk_score > 70)
        val alertAnalysis = uiState.lastThreatAnalysis
        AnimatedVisibility(
            visible = uiState.isOverlayAlertVisible && alertAnalysis != null && alertAnalysis.riskScore > 70,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 620.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            if (alertAnalysis != null) {
                FlashingScamOverlayBanner(
                    analysis = alertAnalysis,
                    familyContactName = uiState.familyContact.name,
                    onAlertFamily = launchFamilyAlertAction,
                    onReport1930 = onFile1930Report,
                    onHangUpDismiss = {
                        onEndAndBlockCall()
                        onDismissOverlayAlert()
                    },
                    onDismissOnly = onDismissOverlayAlert
                )
            }
        }
    }
}

@Composable
private fun CallBlockedBannerSection(bannerMessage: String?) {
    if (bannerMessage.isNullOrBlank()) return
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = VaaniTheme.colors.safeContainer,
        border = BorderStroke(1.dp, VaaniTheme.colors.safe.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Action confirmation",
                tint = VaaniTheme.colors.safeBright,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = bannerMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun LiveAnalysisFeedbackSection(
    uiState: VaaniUiState,
    onAnalyzeTranscript: () -> Unit,
    onAlertFamily: () -> Unit,
    onEndAndBlockCall: () -> Unit,
    onFile1930Report: () -> Unit
) {
    AnimatedVisibility(
        visible = uiState.analysisState !is AnalysisUiState.Idle,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        when (val state = uiState.analysisState) {
            is AnalysisUiState.Analyzing -> {
                CyberCard(
                    borderColor = VaaniTheme.colors.cyber.copy(alpha = 0.55f),
                    containerColor = VaaniTheme.colors.cyberContainer.copy(alpha = 0.35f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = VaaniTheme.colors.cyber,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "VaaniKavach Gemini AI Scanning…",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Detecting Digital Arrest, OTP/KYC Vishing & Voice Cloning",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            is AnalysisUiState.Result -> {
                ThreatVerdictCard(
                    analysis = state.analysis,
                    autoAlertTriggered = uiState.autoAlertTriggeredForCurrentCall,
                    familyContactName = uiState.familyContact.name,
                    onAlertFamily = onAlertFamily,
                    onEndAndBlockCall = onEndAndBlockCall,
                    onFile1930Report = onFile1930Report
                )
            }

            is AnalysisUiState.Error -> {
                CyberCard(
                    borderColor = VaaniTheme.colors.warning.copy(alpha = 0.6f),
                    containerColor = VaaniTheme.colors.warningContainer.copy(alpha = 0.45f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "Analysis error",
                            tint = VaaniTheme.colors.warning,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AI Scan Interrupted",
                                style = MaterialTheme.typography.titleMedium,
                                color = VaaniTheme.colors.warning
                            )
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onAnalyzeTranscript,
                        modifier = Modifier.testTag("retry_analysis_button")
                    ) {
                        Text("Retry AI Scan")
                    }
                }
            }

            AnalysisUiState.Idle -> Unit
        }
    }
}

@Composable
private fun SampleScriptsSection(
    selectedScriptId: String?,
    onSelectSampleScript: (SampleCallScript) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.sample_scripts_header),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "1-TAP SIMULATE",
                style = MaterialTheme.typography.labelSmall,
                color = VaaniTheme.colors.cyber
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Simulate real Indian scam calls or a safe family call to test VaaniKavach AI instantly.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(12.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            BuiltInSampleScripts.all.forEach { script ->
                SampleScriptItemCard(
                    script = script,
                    isSelected = selectedScriptId == script.id,
                    onClick = { onSelectSampleScript(script) }
                )
            }
        }
    }
}

@Composable
private fun FlashingScamOverlayBanner(
    analysis: CallThreatAnalysis,
    familyContactName: String,
    onAlertFamily: () -> Unit,
    onReport1930: () -> Unit,
    onHangUpDismiss: () -> Unit,
    onDismissOnly: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "scamOverlayFlash")
    val flashFraction by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flashFraction"
    )

    val animatedBorder = VaaniTheme.colors.danger.copy(
        alpha = (0.55f + 0.45f * flashFraction).coerceIn(0f, 1f)
    )
    val animatedHeaderBg = VaaniTheme.colors.danger.copy(
        alpha = (0.80f + 0.20f * flashFraction).coerceIn(0f, 1f)
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("scam_alert_overlay_banner"),
        shape = MaterialTheme.shapes.extraLarge,
        color = VaaniTheme.colors.dangerContainer,
        border = BorderStroke(2.5.dp, animatedBorder),
        shadowElevation = 18.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Flashing Crimson Top Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(animatedHeaderBg)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = "Critical Scam Warning",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "SCAM ALERT: Hang Up Now!",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "RISK ${analysis.riskScore}/100 • ${analysis.scamType.uppercase()} • DEEPFAKE: ${analysis.deepfakeRisk.label.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
                IconButton(
                    onClick = onDismissOnly,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("dismiss_overlay_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Dismiss alert overlay",
                        tint = Color.White
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Bilingual advice
                Text(
                    text = analysis.advice,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )

                // AI Red Flags
                if (analysis.redFlags.isNotEmpty()) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, VaaniTheme.colors.danger.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "AI RED FLAGS DETECTED",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaaniTheme.colors.dangerBright
                            )
                            analysis.redFlags.forEach { flag ->
                                Row(verticalAlignment = Alignment.Top) {
                                    Text(
                                        text = "• ",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = VaaniTheme.colors.dangerBright,
                                        fontWeight = FontWeight.Bold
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

                // Required Action Buttons: Alert Family & Report to 1930
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onAlertFamily,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("overlay_alert_family_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaaniTheme.colors.warning,
                            contentColor = MaterialTheme.colorScheme.onTertiary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NotificationsActive,
                            contentDescription = "Alert Family",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Alert Family",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    Button(
                        onClick = onReport1930,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("overlay_report_1930_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaaniTheme.colors.danger,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Report,
                            contentDescription = "Report to 1930",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Report to 1930",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Quick Hang Up & Block Action
                OutlinedButton(
                    onClick = onHangUpDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .testTag("overlay_hang_up_button"),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.55f))
                ) {
                    Icon(
                        imageVector = Icons.Filled.CallEnd,
                        contentDescription = "Hang up and block",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Hang Up & Block (${familyContactName} notified)",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun SimulatedCallShieldCard(
    uiState: VaaniUiState,
    liveAnalysis: CallThreatAnalysis?,
    accentColor: Color,
    micPermissionDeniedMsg: String?,
    onStartMicClick: () -> Unit,
    onStartLiveDemoCall: (SampleCallScript) -> Unit,
    onStopListening: () -> Unit,
    onEndAndBlockCall: () -> Unit,
    onClearSession: () -> Unit,
    onSelectLanguage: (SpeechLanguage) -> Unit
) {
    val liveScore = liveAnalysis?.riskScore ?: 0
    val deepfakeLabel = liveAnalysis?.deepfakeRisk?.label ?: "Low"
    val scamTypeLabel = liveAnalysis?.scamType ?: if (uiState.isCallActive) "Monitoring…" else "Standby"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.45f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Top Row: Call state + language selector + reset
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.PhoneInTalk,
                            contentDescription = "Call status icon",
                            tint = accentColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.isCallActive) {
                                "ACTIVE • ${formatCallDuration(uiState.callDurationSeconds)}"
                            } else {
                                "INCOMING CALL"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = accentColor
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SpeechLanguage.entries.forEach { lang ->
                            val selected = uiState.speechLanguage == lang
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectLanguage(lang) },
                                label = {
                                    Text(
                                        text = lang.displayName,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier
                                    .padding(start = 4.dp)
                                    .height(30.dp)
                                    .testTag("lang_chip_${lang.name.lowercase()}"),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = VaaniTheme.colors.cyberContainer,
                                    selectedLabelColor = VaaniTheme.colors.cyber,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) VaaniTheme.colors.cyber else VaaniTheme.colors.border
                                )
                            )
                        }
                        IconButton(
                            onClick = onClearSession,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("reset_call_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Reset simulated call",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Caller Identity + Live Risk Score Gauge side-by-side right on the Call Screen!
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(accentColor.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (uiState.isListening) Icons.Filled.GraphicEq else Icons.Filled.Security,
                                contentDescription = "Caller shield emblem",
                                tint = accentColor,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = uiState.callerName,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = uiState.callerNumber,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = MaterialTheme.typography.labelMedium.fontFamily
                                ),
                                color = accentColor
                            )
                            Text(
                                text = uiState.callerTag,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Live Risk Score Gauge directly on the Call Screen
                    RiskScoreRing(
                        score = liveScore,
                        accentColor = accentColor,
                        size = 80.dp,
                        modifier = Modifier.testTag("live_risk_score_gauge")
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Live Scam Type & Deepfake Risk strip on Call Screen
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = VaaniTheme.colors.surfaceElevated,
                        border = BorderStroke(1.dp, VaaniTheme.colors.border)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Text(
                                text = "SCAM TYPE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = scamTypeLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val deepfakeAccent = when (liveAnalysis?.deepfakeRisk) {
                        DeepfakeRiskLevel.HIGH -> VaaniTheme.colors.dangerBright
                        DeepfakeRiskLevel.MEDIUM -> VaaniTheme.colors.warning
                        else -> VaaniTheme.colors.safeBright
                    }
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = VaaniTheme.colors.surfaceElevated,
                        border = BorderStroke(1.dp, VaaniTheme.colors.border)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                            Text(
                                text = "DEEPFAKE RISK",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = deepfakeLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = deepfakeAccent
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Acoustic Live Waveform
                AcousticWaveformCanvas(
                    isActive = uiState.isListening || uiState.isLiveSimulatingCall || uiState.analysisState is AnalysisUiState.Analyzing,
                    audioLevel = if (uiState.isListening || uiState.isLiveSimulatingCall) uiState.micAudioLevel else 0.55f,
                    waveColor = accentColor
                )

                // Instant Sub-Second Verdict & Live Captions Strip right on the Call Screen
                LiveCallInstantVerdictStrip(
                    analysis = liveAnalysis,
                    isGeminiVerifying = uiState.analysisState is AnalysisUiState.Analyzing,
                    isListening = uiState.isListening,
                    isLiveSimulating = uiState.isLiveSimulatingCall,
                    liveTranscript = uiState.transcriptText,
                    partialTranscript = uiState.partialSpeechText,
                    modifier = Modifier.padding(top = 10.dp)
                )

                if (!uiState.speechStatusMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = uiState.speechStatusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!micPermissionDeniedMsg.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = micPermissionDeniedMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = VaaniTheme.colors.warning
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Call Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!uiState.isListening) {
                        Button(
                            onClick = onStartMicClick,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("start_call_listen_button"),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VaaniTheme.colors.safe,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Start microphone",
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.btn_start_call_listen),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    } else {
                        Button(
                            onClick = onStopListening,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp)
                                .testTag("stop_listening_button"),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VaaniTheme.colors.warning,
                                contentColor = MaterialTheme.colorScheme.onTertiary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MicOff,
                                contentDescription = "Pause microphone",
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.btn_stop_listening),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    if (uiState.isCallActive) {
                        Button(
                            onClick = onEndAndBlockCall,
                            modifier = Modifier
                                .heightIn(min = 52.dp)
                                .testTag("end_block_call_button"),
                            shape = MaterialTheme.shapes.medium,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = VaaniTheme.colors.danger,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CallEnd,
                                contentDescription = "End and block call",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 1-Tap Working Live Call Demos (Digital Arrest, OTP Scam, Safe Call)
                QuickWorkingCallDemoBar(
                    selectedScriptId = uiState.selectedScriptId,
                    onStartLiveDemoCall = onStartLiveDemoCall
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThreatVerdictCard(
    analysis: CallThreatAnalysis,
    autoAlertTriggered: Boolean,
    familyContactName: String,
    onAlertFamily: () -> Unit,
    onEndAndBlockCall: () -> Unit,
    onFile1930Report: () -> Unit
) {
    val accentColor = when {
        analysis.riskScore > 70 -> VaaniTheme.colors.danger
        analysis.verdict == ThreatVerdict.SUSPICIOUS -> VaaniTheme.colors.warning
        else -> VaaniTheme.colors.safe
    }
    val containerColor = when {
        analysis.riskScore > 70 -> VaaniTheme.colors.dangerContainer.copy(alpha = 0.65f)
        analysis.verdict == ThreatVerdict.SUSPICIOUS -> VaaniTheme.colors.warningContainer.copy(alpha = 0.5f)
        else -> VaaniTheme.colors.safeContainer.copy(alpha = 0.5f)
    }

    CyberCard(
        borderColor = accentColor.copy(alpha = 0.7f),
        containerColor = containerColor
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PulsingStatusPill(
                text = "${analysis.scamType.uppercase()} • ${analysis.riskScore}/100",
                accentColor = accentColor,
                isPulsing = analysis.riskScore > 70
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f))
            ) {
                Text(
                    text = "DEEPFAKE: ${analysis.deepfakeRisk.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = if (analysis.verdict == ThreatVerdict.SAFE) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = "AI advice",
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = analysis.advice,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (analysis.redFlags.isNotEmpty()) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "DETECTED RED FLAGS",
                style = MaterialTheme.typography.labelSmall,
                color = accentColor
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                analysis.redFlags.forEach { flag ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.4f))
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

        if (autoAlertTriggered) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = VaaniTheme.colors.cyberContainer,
                border = BorderStroke(1.dp, VaaniTheme.colors.cyber.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = "Family alert triggered",
                        tint = VaaniTheme.colors.cyber,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Auto-Alert logged for $familyContactName",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = VaaniTheme.colors.cyber
                    )
                }
            }
        }

        if (analysis.verdict != ThreatVerdict.SAFE) {
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = accentColor.copy(alpha = 0.25f))
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onAlertFamily,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("verdict_alert_family_button"),
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaaniTheme.colors.warning,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.NotificationsActive,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Alert Family", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onFile1930Report,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("verdict_report_1930_button"),
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, accentColor)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Report,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.btn_file_1930),
                        style = MaterialTheme.typography.labelLarge,
                        color = accentColor
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onEndAndBlockCall,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .testTag("verdict_block_button"),
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaaniTheme.colors.danger,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.GppBad,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Hang Up & Block Caller", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun TranscriptAnalysisCard(
    transcriptText: String,
    partialText: String,
    isAnalyzing: Boolean,
    onTranscriptChanged: (String) -> Unit,
    onAnalyzeTranscript: () -> Unit
) {
    CyberCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Live Speech & Script Transcript",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "HINDI / EN-IN",
                style = MaterialTheme.typography.labelSmall,
                color = VaaniTheme.colors.safeBright
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = transcriptText,
            onValueChange = onTranscriptChanged,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 104.dp)
                .testTag("transcript_input_field"),
            placeholder = {
                Text(
                    text = stringResource(R.string.transcript_placeholder),
                    style = MaterialTheme.typography.bodySmall,
                    color = VaaniTheme.colors.textMuted
                )
            },
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onBackground
            ),
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = VaaniTheme.colors.cyber,
                unfocusedBorderColor = VaaniTheme.colors.border,
                focusedContainerColor = VaaniTheme.colors.surfaceElevated,
                unfocusedContainerColor = VaaniTheme.colors.surfaceElevated
            ),
            maxLines = 5
        )

        if (partialText.isNotBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Listening: \"$partialText…\"",
                style = MaterialTheme.typography.bodySmall,
                color = VaaniTheme.colors.cyber
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Button(
            onClick = onAnalyzeTranscript,
            enabled = !isAnalyzing && (transcriptText.isNotBlank() || partialText.isNotBlank()),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("analyze_transcript_button"),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = VaaniTheme.colors.cyber,
                contentColor = MaterialTheme.colorScheme.onSecondary
            )
        ) {
            Icon(
                imageVector = Icons.Filled.Psychology,
                contentDescription = "Analyze with Gemini AI",
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isAnalyzing) "Analyzing…" else stringResource(R.string.btn_analyze_transcript),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun SampleScriptItemCard(
    script: SampleCallScript,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val accent = if (script.isExpectedScam) VaaniTheme.colors.danger else VaaniTheme.colors.safe
    val bg = if (isSelected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface
    val border = if (isSelected) accent else VaaniTheme.colors.border

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("sample_script_${script.id}"),
        shape = MaterialTheme.shapes.medium,
        color = bg,
        border = BorderStroke(1.dp, border)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (script.isExpectedScam) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                    contentDescription = script.title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = script.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${script.subtitle} • ${script.callerNumber}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = accent.copy(alpha = 0.16f)
            ) {
                Text(
                    text = if (script.isExpectedScam) "SCAM" else "SAFE",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
