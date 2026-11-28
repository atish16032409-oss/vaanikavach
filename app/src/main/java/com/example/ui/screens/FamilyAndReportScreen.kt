package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FamilyContact
import com.example.model.IncidentReport1930
import com.example.model.ReportGenState
import com.example.ui.components.CyberCard
import com.example.ui.components.PulsingStatusPill
import com.example.ui.components.VaaniTopHeader
import com.example.ui.theme.VaaniTheme
import com.example.viewmodel.VaaniUiState

@Composable
fun FamilyAndReportScreen(
    uiState: VaaniUiState,
    onSettingsClick: () -> Unit,
    onToggleAutoAlert: (Boolean) -> Unit,
    onUpdateFamilyContact: (String, String, String) -> Unit,
    onGenerate1930Report: () -> Unit,
    buildShareableReportText: (IncidentReport1930) -> String,
    buildFamilySosSmsBody: () -> String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showEditContactDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            VaaniTopHeader(
                title = stringResource(R.string.family_title),
                subtitle = "Guardian SOS & National Cyber Helpline",
                badgeText = if (uiState.autoAlertEnabled) "GUARDIAN ON" else "GUARDIAN PAUSED",
                badgeColor = if (uiState.autoAlertEnabled) VaaniTheme.colors.safe else VaaniTheme.colors.warning,
                isUsingCustomApiKey = uiState.isUsingCustomApiKey,
                onSettingsClick = onSettingsClick
            )
        }

        // Auto-Alert Family Member Card
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                CyberCard(
                    borderColor = if (uiState.autoAlertEnabled) {
                        VaaniTheme.colors.safe.copy(alpha = 0.55f)
                    } else {
                        VaaniTheme.colors.border
                    }
                ) {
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
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(VaaniTheme.colors.safeContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.FamilyRestroom,
                                    contentDescription = "Family Guardian Icon",
                                    tint = VaaniTheme.colors.safeBright,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.auto_alert_label),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = stringResource(R.string.auto_alert_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Switch(
                            checked = uiState.autoAlertEnabled,
                            onCheckedChange = onToggleAutoAlert,
                            modifier = Modifier.testTag("auto_alert_family_toggle"),
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = VaaniTheme.colors.safe,
                                uncheckedBorderColor = VaaniTheme.colors.border,
                                uncheckedTrackColor = VaaniTheme.colors.surfaceElevated
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = VaaniTheme.colors.borderSubtle)
                    Spacer(modifier = Modifier.height(14.dp))

                    // Sample / Configured Trusted Contact: Son - Atish
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = VaaniTheme.colors.surfaceElevated,
                        border = BorderStroke(1.dp, VaaniTheme.colors.border)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(VaaniTheme.colors.cyberContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Person,
                                    contentDescription = "Trusted family member avatar",
                                    tint = VaaniTheme.colors.cyber,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = uiState.familyContact.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = uiState.familyContact.phone,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = VaaniTheme.colors.safeBright
                                )
                                Text(
                                    text = uiState.familyContact.relation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = { showEditContactDialog = true },
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .testTag("edit_family_contact_button"),
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, VaaniTheme.colors.border)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Edit,
                                    contentDescription = "Edit contact",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.btn_edit_contact))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            val smsIntent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("smsto:${uiState.familyContact.phone}")
                                putExtra("sms_body", buildFamilySosSmsBody())
                            }
                            runCatching {
                                context.startActivity(smsIntent)
                            }.onFailure {
                                Toast.makeText(
                                    context,
                                    "SOS preview ready for ${uiState.familyContact.name}",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("send_test_sos_button"),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, VaaniTheme.colors.cyber.copy(alpha = 0.6f))
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Send,
                            contentDescription = "Send SOS alert",
                            tint = VaaniTheme.colors.cyber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${stringResource(R.string.btn_send_sos)} to ${uiState.familyContact.name}",
                            color = VaaniTheme.colors.cyber,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    // Recent Auto-Alerts triggered during Live Guard
                    if (uiState.familyAlertLogs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "RECENT AUTO-ALERTS DISPATCHED",
                            style = MaterialTheme.typography.labelSmall,
                            color = VaaniTheme.colors.safeBright
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        uiState.familyAlertLogs.take(3).forEach { log ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = VaaniTheme.colors.safe,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Alerted ${log.recipientName} • ${log.scamCategory} (${log.riskScore}%)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = log.timestampLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // One-Tap 1930 / Sanchar Saathi Incident Report Generator
        item {
            Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                CyberCard(
                    borderColor = VaaniTheme.colors.danger.copy(alpha = 0.55f),
                    containerColor = VaaniTheme.colors.dangerContainer.copy(alpha = 0.35f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(VaaniTheme.colors.danger.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Gavel,
                                contentDescription = "Cyber Crime Portal Icon",
                                tint = VaaniTheme.colors.dangerBright,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.report_1930_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Auto-draft official cyber fraud & Chakshu telecom complaint from live call evidence.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    val isGenerating = uiState.reportGenState is ReportGenState.Generating
                    Button(
                        onClick = onGenerate1930Report,
                        enabled = !isGenerating,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("report_1930_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VaaniTheme.colors.danger,
                            contentColor = Color.White
                        )
                    ) {
                        if (isGenerating) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Drafting Official 1930 Report…",
                                style = MaterialTheme.typography.labelLarge
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Report,
                                contentDescription = "Generate 1930 Report",
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.report_1930_btn),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    if (uiState.reportGenState is ReportGenState.Error) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = uiState.reportGenState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = VaaniTheme.colors.warning
                        )
                    }
                }
            }
        }

        // Active Generated Incident Report Card
        val activeReport = (uiState.reportGenState as? ReportGenState.Generated)?.report
        if (activeReport != null) {
            item {
                AnimatedVisibility(visible = true) {
                    Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                        PreFilledReportCard(
                            report = activeReport,
                            onCopy = {
                                val text = buildShareableReportText(activeReport)
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("VaaniKavach 1930 Report", text))
                                Toast.makeText(context, "1930 Report copied to clipboard", Toast.LENGTH_SHORT).show()
                            },
                            onShare = {
                                val text = buildShareableReportText(activeReport)
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "Cyber Crime 1930 Report - ${activeReport.referenceId}")
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(shareIntent, "Share 1930 Incident Report"))
                            },
                            onDial1930 = {
                                val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930"))
                                runCatching { context.startActivity(dialIntent) }
                            }
                        )
                    }
                }
            }
        }

        // Saved Reports History
        if (uiState.savedReports.isNotEmpty()) {
            item {
                Text(
                    text = "Saved 1930 / Chakshu Drafts",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
            items(uiState.savedReports, key = { it.referenceId }) { saved ->
                Box(modifier = Modifier.padding(horizontal = 16.dp)) {
                    SavedReportRowCard(
                        report = saved,
                        onCopy = {
                            val text = buildShareableReportText(saved)
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("VaaniKavach 1930 Report", text))
                            Toast.makeText(context, "Copied ${saved.referenceId}", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    if (showEditContactDialog) {
        EditFamilyContactDialog(
            contact = uiState.familyContact,
            onDismiss = { showEditContactDialog = false },
            onSave = { name, phone, relation ->
                onUpdateFamilyContact(name, phone, relation)
                showEditContactDialog = false
            }
        )
    }
}

@Composable
private fun PreFilledReportCard(
    report: IncidentReport1930,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDial1930: () -> Unit
) {
    CyberCard(
        borderColor = VaaniTheme.colors.safe.copy(alpha = 0.65f),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PulsingStatusPill(
                text = "PRE-FILLED REPORT READY",
                accentColor = VaaniTheme.colors.safeBright,
                isPulsing = false
            )
            Text(
                text = report.referenceId,
                style = MaterialTheme.typography.labelSmall,
                color = VaaniTheme.colors.cyber
            )
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = report.portalTarget,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Suspected Caller: ${report.callerNumber}  •  ${report.scamCategory} (${report.riskScore}% Risk)",
            style = MaterialTheme.typography.labelMedium,
            color = VaaniTheme.colors.dangerBright
        )

        Spacer(modifier = Modifier.height(12.dp))
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = VaaniTheme.colors.surfaceElevated,
            border = BorderStroke(1.dp, VaaniTheme.colors.border)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "OFFICIAL INCIDENT NARRATIVE",
                    style = MaterialTheme.typography.labelSmall,
                    color = VaaniTheme.colors.cyber
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = report.incidentSummary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                if (report.evidenceHighlights.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "EXTRACTED EVIDENCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = VaaniTheme.colors.warning
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    report.evidenceHighlights.forEach { bullet ->
                        Row(
                            modifier = Modifier.padding(vertical = 2.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "• ",
                                style = MaterialTheme.typography.bodySmall,
                                color = VaaniTheme.colors.warning
                            )
                            Text(
                                text = bullet,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onDial1930,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("dial_1930_button"),
                shape = MaterialTheme.shapes.small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaaniTheme.colors.safe,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = "Dial 1930",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.btn_dial_1930), style = MaterialTheme.typography.labelLarge)
            }
            OutlinedButton(
                onClick = onCopy,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("copy_report_button"),
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, VaaniTheme.colors.cyber)
            ) {
                Icon(
                    imageVector = Icons.Filled.ContentCopy,
                    contentDescription = "Copy report",
                    tint = VaaniTheme.colors.cyber,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Copy", color = VaaniTheme.colors.cyber)
            }
            OutlinedButton(
                onClick = onShare,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("share_report_button"),
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, VaaniTheme.colors.border)
            ) {
                Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = "Share report",
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SavedReportRowCard(
    report: IncidentReport1930,
    onCopy: () -> Unit
) {
    CyberCard(borderColor = VaaniTheme.colors.borderSubtle) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = "Saved draft",
                tint = VaaniTheme.colors.safe,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${report.referenceId} • ${report.scamCategory}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${report.callerNumber} • ${report.createdAtLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onCopy) {
                Text("Copy", color = VaaniTheme.colors.cyber)
            }
        }
    }
}

@Composable
private fun EditFamilyContactDialog(
    contact: FamilyContact,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(contact.name) }
    var phone by remember { mutableStateOf(contact.phone) }
    var relation by remember { mutableStateOf(contact.relation) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = "Edit Family Guardian",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Contact Name (e.g., Son - Atish)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = relation,
                    onValueChange = { relation = it },
                    label = { Text("Guardian Role") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, relation) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = VaaniTheme.colors.safe,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Text("Save Guardian", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
