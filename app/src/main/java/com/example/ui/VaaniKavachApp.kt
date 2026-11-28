package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.PhoneInTalk
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.NavTab
import com.example.ui.components.GeminiApiSettingsDialog
import com.example.ui.screens.CallRoomScreen
import com.example.ui.screens.CyberCellDashboardScreen
import com.example.ui.screens.FamilyAndReportScreen
import com.example.ui.screens.LiveGuardScreen
import com.example.ui.theme.VaaniTheme
import com.example.viewmodel.CallRoomUiState
import com.example.viewmodel.CallRoomViewModel
import com.example.viewmodel.VaaniKavachViewModel
import com.example.viewmodel.VaaniUiState
import com.example.webrtc.PeerJsWebRtcHost

@Composable
fun VaaniKavachApp(
    viewModel: VaaniKavachViewModel = viewModel(),
    callRoomViewModel: CallRoomViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val callRoomUiState by callRoomViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.customGeminiApiKey) {
        callRoomViewModel.syncCustomApiKey(uiState.customGeminiApiKey)
    }

    // Return to Call Room when pressing system Back from secondary tabs
    BackHandler(enabled = uiState.selectedTab != NavTab.CALL_ROOM) {
        viewModel.selectTab(NavTab.CALL_ROOM)
    }

    // Keep headless PeerJS WebRTC engine mounted persistently across tab switches
    PeerJsWebRtcHost(controller = callRoomViewModel.peerController)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        val useNavigationRail = maxWidth >= 680.dp

        if (useNavigationRail) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0f),
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        Spacer(modifier = Modifier.weight(0.2f))
                        NavTab.entries.forEach { tab ->
                            val selected = uiState.selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                modifier = Modifier.testTag("nav_tab_${tab.route}"),
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = VaaniTheme.colors.safeBright,
                                    selectedTextColor = VaaniTheme.colors.safeBright,
                                    indicatorColor = VaaniTheme.colors.safeContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val maxContentWidth = if (uiState.selectedTab == NavTab.LIVE_GUARD || uiState.selectedTab == NavTab.CALL_ROOM) 1120.dp else 820.dp
                        Box(modifier = Modifier.widthIn(max = maxContentWidth)) {
                            VaaniTabContent(
                                selectedTab = uiState.selectedTab,
                                uiState = uiState,
                                callRoomUiState = callRoomUiState,
                                viewModel = viewModel,
                                callRoomViewModel = callRoomViewModel
                            )
                        }
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0f),
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        NavTab.entries.forEach { tab ->
                            val selected = uiState.selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                modifier = Modifier.testTag("nav_tab_${tab.route}"),
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = VaaniTheme.colors.safeBright,
                                    selectedTextColor = VaaniTheme.colors.safeBright,
                                    indicatorColor = VaaniTheme.colors.safeContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    VaaniTabContent(
                        selectedTab = uiState.selectedTab,
                        uiState = uiState,
                        callRoomUiState = callRoomUiState,
                        viewModel = viewModel,
                        callRoomViewModel = callRoomViewModel
                    )
                }
            }
        }
    }

    if (uiState.isSettingsDialogOpen) {
        GeminiApiSettingsDialog(
            currentApiKey = uiState.customGeminiApiKey,
            onDismiss = viewModel::dismissSettingsDialog,
            onSaveApiKey = viewModel::saveCustomGeminiApiKey,
            onUseBuiltInEngine = viewModel::clearCustomGeminiApiKey
        )
    }
}

@Composable
private fun VaaniTabContent(
    selectedTab: NavTab,
    uiState: VaaniUiState,
    callRoomUiState: CallRoomUiState,
    viewModel: VaaniKavachViewModel,
    callRoomViewModel: CallRoomViewModel
) {
    when (selectedTab) {
        NavTab.CALL_ROOM -> CallRoomScreen(
            uiState = callRoomUiState,
            isUsingCustomApiKey = uiState.isUsingCustomApiKey,
            onSettingsClick = viewModel::openSettingsDialog,
            onJoinRole = callRoomViewModel::joinAsRole,
            onLeaveRole = callRoomViewModel::leaveRole,
            onCallPeer2 = callRoomViewModel::callPeer2,
            onAcceptIncomingCall = callRoomViewModel::acceptIncomingCall,
            onDeclineIncomingCall = callRoomViewModel::declineIncomingCall,
            onToggleMute = callRoomViewModel::toggleMute,
            onHangUpCall = callRoomViewModel::hangUpCall,
            onToggleLiveSpeech = callRoomViewModel::toggleLiveSpeechCapture,
            onSelectLanguage = callRoomViewModel::setSpeechLanguage,
            onMicPermissionDenied = callRoomViewModel::setMicPermissionDeniedError,
            onDismissError = callRoomViewModel::dismissError,
            onToggleDemoMode = callRoomViewModel::toggleDemoMode,
            onInjectDemoLine = callRoomViewModel::injectDemoLine,
            onSimulateNextScamLine = callRoomViewModel::simulateNextScamLine,
            onResetShield = callRoomViewModel::resetTranscriptAndShield
        )

        NavTab.LIVE_GUARD -> LiveGuardScreen(
            uiState = uiState,
            onSettingsClick = viewModel::openSettingsDialog,
            onStartCallAndListen = viewModel::startCallAndListen,
            onStartLiveDemoCall = viewModel::startLiveDemoCall,
            onStopListening = viewModel::stopListeningOnly,
            onEndAndBlockCall = viewModel::endAndBlockCall,
            onClearSession = viewModel::clearCallSession,
            onSelectLanguage = viewModel::setSpeechLanguage,
            onTranscriptChanged = viewModel::updateTranscriptText,
            onAnalyzeTranscript = { viewModel.analyzeCurrentTranscript(autoTriggered = false) },
            onSelectSampleScript = viewModel::selectSampleScript,
            onAudioUriSelected = viewModel::analyzeUploadedAudioUri,
            onClearAudioResult = viewModel::clearAudioUploadState,
            onAlertFamilyClick = viewModel::recordManualFamilyAlert,
            onFile1930Report = viewModel::open1930ReportFlowFromLiveGuard,
            onDismissOverlayAlert = viewModel::dismissOverlayAlert,
            buildFamilySosSmsBody = viewModel::buildFamilySosSmsBody
        )

        NavTab.FAMILY_1930 -> FamilyAndReportScreen(
            uiState = uiState,
            onSettingsClick = viewModel::openSettingsDialog,
            onToggleAutoAlert = viewModel::toggleAutoAlert,
            onUpdateFamilyContact = viewModel::saveFamilyContact,
            onGenerate1930Report = viewModel::generate1930IncidentReport,
            buildShareableReportText = viewModel::buildShareableReportText,
            buildFamilySosSmsBody = viewModel::buildFamilySosSmsBody
        )

        NavTab.CYBER_CELL -> CyberCellDashboardScreen(
            uiState = uiState,
            onSettingsClick = viewModel::openSettingsDialog
        )
    }
}

private fun tabIcon(tab: NavTab, selected: Boolean): ImageVector = when (tab) {
    NavTab.CALL_ROOM -> if (selected) Icons.Filled.PhoneInTalk else Icons.Outlined.PhoneInTalk
    NavTab.LIVE_GUARD -> if (selected) Icons.Filled.Shield else Icons.Outlined.Shield
    NavTab.FAMILY_1930 -> if (selected) Icons.Filled.FamilyRestroom else Icons.Outlined.FamilyRestroom
    NavTab.CYBER_CELL -> if (selected) Icons.Filled.Analytics else Icons.Outlined.Analytics
}
