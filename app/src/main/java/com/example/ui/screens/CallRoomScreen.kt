package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PhoneMissed
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.CallRole
import com.example.model.CallRoomDemoScripts
import com.example.model.DemoInjectLine
import com.example.model.FraudShieldStatus
import com.example.model.PeerCallStatus
import com.example.model.RoomTranscriptLine
import com.example.model.SpeechLanguage
import com.example.ui.components.AcousticWaveformCanvas
import com.example.ui.components.CyberCard
import com.example.ui.components.LiveFraudShieldBanner
import com.example.ui.components.PulsingStatusPill
import com.example.ui.components.VaaniTopHeader
import com.example.ui.components.formatCallDuration
import com.example.ui.theme.VaaniTheme
import com.example.viewmodel.CallRoomUiState

@Composable
fun CallRoomScreen(
    uiState: CallRoomUiState,
    isUsingCustomApiKey: Boolean,
    onSettingsClick: () -> Unit,
    onJoinRole: (CallRole) -> Unit,
    onLeaveRole: () -> Unit,
    onCallPeer2: () -> Unit,
    onAcceptIncomingCall: () -> Unit,
    onDeclineIncomingCall: () -> Unit,
    onToggleMute: () -> Unit,
    onHangUpCall: () -> Unit,
    onToggleLiveSpeech: () -> Unit,
    onSelectLanguage: (SpeechLanguage) -> Unit,
    onMicPermissionDenied: () -> Unit,
    onDismissError: () -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onInjectDemoLine: (DemoInjectLine) -> Unit,
    onSimulateNextScamLine: () -> Unit,
    onResetShield: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingMicAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = pendingMicAction
        pendingMicAction = null
        if (granted) {
            action?.invoke()
        } else {
            onMicPermissionDenied()
        }
    }

    val runWithMicPermission: (() -> Unit) -> Unit = { action ->
        runCatching {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                action()
            } else {
                pendingMicAction = action
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }.onFailure {
            onMicPermissionDenied()
        }
    }

    val headerAccent = when (uiState.fraudAnalysis.status) {
        FraudShieldStatus.FRAUD -> VaaniTheme.colors.danger
        FraudShieldStatus.SUSPICIOUS -> VaaniTheme.colors.warning
        FraudShieldStatus.SAFE -> if (uiState.callStatus == PeerCallStatus.CONNECTED) {
            VaaniTheme.colors.safeBright
        } else {
            VaaniTheme.colors.cyber
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 760.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                VaaniTopHeader(
                    title = "Live Call Room",
                    subtitle = "2-Phone WebRTC P2P + Gemini Fraud Shield",
                    badgeText = uiState.callStatus.displayLabel.uppercase(),
                    badgeColor = headerAccent,
                    isUsingCustomApiKey = isUsingCustomApiKey,
                    onSettingsClick = onSettingsClick
                )
            }

            // Prominent Top Live Fraud Shield Card (always above the fold)
            item {
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    LiveFraudShieldBanner(
                        analysis = uiState.fraudAnalysis,
                        isAnalyzing = uiState.isAnalyzing
                    )
                }
            }

            // Error Alert Banner (Mic denied / caller-2 offline / PeerJS signaling error)
            if (!uiState.errorMessage.isNullOrBlank()) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        ErrorAlertCard(
                            message = uiState.errorMessage,
                            onDismiss = onDismissError
                        )
                    }
                }
            }

            // Incoming Call Alert for caller-2 (Accept / Decline)
            if (uiState.callStatus == PeerCallStatus.INCOMING) {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        IncomingWebRtcCallCard(
                            remotePeerId = uiState.incomingCallerPeerId ?: CallRole.CALLER_1.peerId,
                            onAccept = { runWithMicPermission(onAcceptIncomingCall) },
                            onDecline = onDeclineIncomingCall
                        )
                    }
                }
            }

            if (isWideScreen) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            PeerRoleAndCallControlCard(
                                uiState = uiState,
                                onJoinRole = onJoinRole,
                                onLeaveRole = onLeaveRole,
                                onCallPeer2 = { runWithMicPermission(onCallPeer2) },
                                onToggleMute = onToggleMute,
                                onHangUpCall = onHangUpCall,
                                onToggleLiveSpeech = { runWithMicPermission(onToggleLiveSpeech) },
                                onSelectLanguage = onSelectLanguage
                            )
                            DemoModeCard(
                                demoModeEnabled = uiState.demoModeEnabled,
                                onToggleDemoMode = onToggleDemoMode,
                                onInjectDemoLine = onInjectDemoLine,
                                onResetShield = onResetShield
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            LiveTranscriptFeedCard(
                                lines = uiState.transcriptLines,
                                partialText = uiState.partialSpeechText,
                                activeSpeaker = uiState.selectedRole?.shortId ?: "caller-1",
                                isSpeechListening = uiState.isSpeechListening,
                                onSimulateNextScamLine = onSimulateNextScamLine,
                                onReset = onResetShield
                            )
                        }
                    }
                }
            } else {
                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        PeerRoleAndCallControlCard(
                            uiState = uiState,
                            onJoinRole = onJoinRole,
                            onLeaveRole = onLeaveRole,
                            onCallPeer2 = { runWithMicPermission(onCallPeer2) },
                            onToggleMute = onToggleMute,
                            onHangUpCall = onHangUpCall,
                            onToggleLiveSpeech = { runWithMicPermission(onToggleLiveSpeech) },
                            onSelectLanguage = onSelectLanguage
                        )
                    }
                }

                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        DemoModeCard(
                            demoModeEnabled = uiState.demoModeEnabled,
                            onToggleDemoMode = onToggleDemoMode,
                            onInjectDemoLine = onInjectDemoLine,
                            onResetShield = onResetShield
                        )
                    }
                }

                item {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        LiveTranscriptFeedCard(
                            lines = uiState.transcriptLines,
                            partialText = uiState.partialSpeechText,
                            activeSpeaker = uiState.selectedRole?.shortId ?: "caller-1",
                            isSpeechListening = uiState.isSpeechListening,
                            onSimulateNextScamLine = onSimulateNextScamLine,
                            onReset = onResetShield
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorAlertCard(
    message: String,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("call_room_error_banner"),
        shape = MaterialTheme.shapes.medium,
        color = VaaniTheme.colors.warningContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, VaaniTheme.colors.warning.copy(alpha = 0.75f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = "Connection error",
                tint = VaaniTheme.colors.warning,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Dismiss error",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun IncomingWebRtcCallCard(
    remotePeerId: String,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("incoming_call_alert_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = VaaniTheme.colors.safeContainer.copy(alpha = 0.85f),
        border = BorderStroke(2.dp, VaaniTheme.colors.safeBright),
        shadowElevation = 10.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(VaaniTheme.colors.safe.copy(alpha = 0.25f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhoneInTalk,
                        contentDescription = "Incoming WebRTC call",
                        tint = VaaniTheme.colors.safeBright,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Incoming Call…",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "From: $remotePeerId",
                        style = MaterialTheme.typography.bodySmall,
                        color = VaaniTheme.colors.safeBright
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAccept,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("accept_incoming_call_button"),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaaniTheme.colors.safe,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.Call,
                        contentDescription = "Accept Call",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Accept Call", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onDecline,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("decline_incoming_call_button"),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VaaniTheme.colors.danger,
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Filled.PhoneMissed,
                        contentDescription = "Decline Call",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Decline", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun PeerRoleAndCallControlCard(
    uiState: CallRoomUiState,
    onJoinRole: (CallRole) -> Unit,
    onLeaveRole: () -> Unit,
    onCallPeer2: () -> Unit,
    onToggleMute: () -> Unit,
    onHangUpCall: () -> Unit,
    onToggleLiveSpeech: () -> Unit,
    onSelectLanguage: (SpeechLanguage) -> Unit
) {
    val isConnected = uiState.callStatus == PeerCallStatus.CONNECTED
    val isCalling = uiState.callStatus == PeerCallStatus.CALLING
    val isReady = uiState.callStatus == PeerCallStatus.READY || uiState.callStatus == PeerCallStatus.ENDED

    val statusColor = when (uiState.callStatus) {
        PeerCallStatus.CONNECTED -> VaaniTheme.colors.safeBright
        PeerCallStatus.CALLING, PeerCallStatus.INCOMING, PeerCallStatus.REGISTERING -> VaaniTheme.colors.warning
        PeerCallStatus.READY -> VaaniTheme.colors.cyber
        PeerCallStatus.ENDED -> VaaniTheme.colors.dangerBright
        PeerCallStatus.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    CyberCard(
        borderColor = statusColor.copy(alpha = 0.5f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Two-Phone WebRTC Call Room",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "PeerJS P2P Audio • Zero Backend Setup",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            PulsingStatusPill(
                text = if (isConnected) {
                    "CONNECTED • ${formatCallDuration(uiState.callDurationSeconds)}"
                } else {
                    uiState.callStatus.displayLabel.uppercase()
                },
                accentColor = statusColor,
                isPulsing = isConnected || isCalling || uiState.callStatus == PeerCallStatus.INCOMING
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Two One-Tap Role Buttons
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CallRole.entries.forEach { role ->
                val isSelected = uiState.selectedRole == role
                val roleAccent = if (role == CallRole.CALLER_1) VaaniTheme.colors.cyber else VaaniTheme.colors.safeBright
                Surface(
                    onClick = { onJoinRole(role) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("join_role_${role.shortId}"),
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) roleAccent.copy(alpha = 0.18f) else VaaniTheme.colors.surfaceElevated,
                    border = BorderStroke(
                        width = if (isSelected) 1.6.dp else 1.dp,
                        color = if (isSelected) roleAccent else VaaniTheme.colors.border
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = role.joinButtonLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) roleAccent else MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "ID: ${role.peerId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = roleAccent.copy(alpha = if (isSelected) 0.28f else 0.12f)
                        ) {
                            Text(
                                text = if (isSelected) "JOINED" else "JOIN",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = roleAccent,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }

        // Active Role Call Controls
        if (uiState.selectedRole != null) {
            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = VaaniTheme.colors.border)
            Spacer(modifier = Modifier.height(12.dp))

            if (isConnected) {
                AcousticWaveformCanvas(
                    isActive = !uiState.isMuted,
                    audioLevel = if (uiState.isSpeechListening) uiState.micAudioLevel.coerceAtLeast(0.4f) else 0.45f,
                    waveColor = statusColor
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Primary Action Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (uiState.selectedRole == CallRole.CALLER_1 && isReady) {
                    Button(
                        onClick = onCallPeer2,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("call_caller_2_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaaniTheme.colors.safe,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Call,
                            contentDescription = "Call caller-2",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Call caller-2", fontWeight = FontWeight.Bold)
                    }
                }

                if (isConnected || isCalling) {
                    OutlinedButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("mute_unmute_button"),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(
                            1.dp,
                            if (uiState.isMuted) VaaniTheme.colors.warning else VaaniTheme.colors.border
                        )
                    ) {
                        Icon(
                            imageVector = if (uiState.isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                            contentDescription = if (uiState.isMuted) "Unmute microphone" else "Mute microphone",
                            tint = if (uiState.isMuted) VaaniTheme.colors.warning else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (uiState.isMuted) "Unmute" else "Mute",
                            color = if (uiState.isMuted) VaaniTheme.colors.warning else MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Button(
                        onClick = onHangUpCall,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 50.dp)
                            .testTag("hang_up_webrtc_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaaniTheme.colors.danger,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CallEnd,
                            contentDescription = "End call",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("End Call", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Secondary Row: Live STT Mic Toggle + Language + Leave Room
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onToggleLiveSpeech,
                    modifier = Modifier
                        .heightIn(min = 42.dp)
                        .testTag("toggle_room_stt_button"),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    border = BorderStroke(
                        1.dp,
                        if (uiState.isSpeechListening) VaaniTheme.colors.safeBright else VaaniTheme.colors.border
                    )
                ) {
                    Icon(
                        imageVector = if (uiState.isSpeechListening) Icons.Filled.Mic else Icons.Filled.MicOff,
                        contentDescription = "Toggle speech recognition",
                        tint = if (uiState.isSpeechListening) VaaniTheme.colors.safeBright else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (uiState.isSpeechListening) "STT On" else "Start STT",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (uiState.isSpeechListening) VaaniTheme.colors.safeBright else MaterialTheme.colorScheme.onBackground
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
                                .height(30.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VaaniTheme.colors.cyberContainer,
                                selectedLabelColor = VaaniTheme.colors.cyber
                            )
                        )
                    }
                    IconButton(
                        onClick = onLeaveRole,
                        modifier = Modifier
                            .size(38.dp)
                            .testTag("leave_call_room_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Leave role",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        if (!uiState.statusNote.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = uiState.statusNote,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DemoModeCard(
    demoModeEnabled: Boolean,
    onToggleDemoMode: (Boolean) -> Unit,
    onInjectDemoLine: (DemoInjectLine) -> Unit,
    onResetShield: () -> Unit
) {
    CyberCard(
        borderColor = if (demoModeEnabled) VaaniTheme.colors.cyber.copy(alpha = 0.6f) else VaaniTheme.colors.border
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
                    imageVector = Icons.Filled.Science,
                    contentDescription = "Demo Mode",
                    tint = VaaniTheme.colors.cyber,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Demo Mode (Stage / Noisy Room)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "3 quick-inject lines: Safe → Freeze Threat → OTP/CVV",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = demoModeEnabled,
                onCheckedChange = onToggleDemoMode,
                modifier = Modifier.testTag("demo_mode_toggle"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.background,
                    checkedTrackColor = VaaniTheme.colors.cyber
                )
            )
        }

        AnimatedVisibility(
            visible = demoModeEnabled,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CallRoomDemoScripts.quickInjectLines.forEach { line ->
                    val accent = when (line.stageTag) {
                        "FRAUD" -> VaaniTheme.colors.dangerBright
                        "SUSPICIOUS" -> VaaniTheme.colors.warning
                        else -> VaaniTheme.colors.safeBright
                    }
                    OutlinedButton(
                        onClick = { onInjectDemoLine(line) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("demo_inject_${line.id}"),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = accent.copy(alpha = 0.10f),
                            contentColor = accent
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Bolt,
                                    contentDescription = line.shortLabel,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = line.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = line.stageTag,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onResetShield,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .testTag("demo_reset_button"),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Reset demo",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reset Transcript & Shield")
                }
            }
        }
    }
}

@Composable
private fun LiveTranscriptFeedCard(
    lines: List<RoomTranscriptLine>,
    partialText: String,
    activeSpeaker: String,
    isSpeechListening: Boolean,
    onSimulateNextScamLine: () -> Unit,
    onReset: () -> Unit
) {
    CyberCard {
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
                    imageVector = Icons.Filled.RecordVoiceOver,
                    contentDescription = "Live conversation transcript",
                    tint = VaaniTheme.colors.cyber,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "Live Conversation Transcript",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isSpeechListening) "Streaming speech → Gemini AI" else "Labeled by caller-1 & caller-2",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (lines.isNotEmpty()) {
                IconButton(
                    onClick = onReset,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("clear_room_transcript_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Clear transcript",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Stage fallback button ("Simulate Next Scam Line")
        Button(
            onClick = onSimulateNextScamLine,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("simulate_next_scam_line_button"),
            shape = MaterialTheme.shapes.medium,
            colors = ButtonDefaults.buttonColors(
                containerColor = VaaniTheme.colors.cyberContainer,
                contentColor = VaaniTheme.colors.cyber
            ),
            border = BorderStroke(1.dp, VaaniTheme.colors.cyber.copy(alpha = 0.6f))
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Simulate Next Scam Line",
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Simulate Next Scam Line",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (lines.isEmpty() && partialText.isBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = VaaniTheme.colors.surfaceElevated,
                border = BorderStroke(1.dp, VaaniTheme.colors.border)
            ) {
                Text(
                    text = "No spoken lines captured yet. Connect a WebRTC call between caller-1 and caller-2, or tap \"Simulate Next Scam Line\" / Demo Mode to test real-time Gemini fraud detection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lines.forEach { line ->
                    val speakerAccent = if (line.speaker == "caller-1") {
                        VaaniTheme.colors.cyber
                    } else {
                        VaaniTheme.colors.safeBright
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = VaaniTheme.colors.surfaceElevated,
                        border = BorderStroke(1.dp, speakerAccent.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (line.isRemote) "${line.speaker} (remote)" else line.speaker,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = speakerAccent
                                )
                                Text(
                                    text = line.timestampLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = line.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }

                if (partialText.isNotBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = VaaniTheme.colors.cyberContainer.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, VaaniTheme.colors.cyber.copy(alpha = 0.55f))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(
                                text = "$activeSpeaker (speaking…)",
                                style = MaterialTheme.typography.labelSmall,
                                color = VaaniTheme.colors.cyber,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = partialText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }
        }
    }
}
