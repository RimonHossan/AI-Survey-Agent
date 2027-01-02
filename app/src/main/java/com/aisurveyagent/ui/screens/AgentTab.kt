package com.aisurveyagent.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aisurveyagent.core.accessibility.ScreenSnapshot
import com.aisurveyagent.core.agent.SurveyAgentOrchestrator
import com.aisurveyagent.core.overlay.FloatingOverlayService
import com.aisurveyagent.core.overlay.OverlayActionBus
import com.aisurveyagent.core.permissions.PermissionManager
import com.aisurveyagent.core.permissions.SystemReadinessChecker
import com.aisurveyagent.core.service.AgentForegroundService
import com.aisurveyagent.core.service.AgentStateManager
import kotlinx.coroutines.launch

@Composable
fun AgentTab(
    agentStateManager: AgentStateManager,
    overlayActionBus: OverlayActionBus,
    orchestrator: SurveyAgentOrchestrator,
    hasProfile: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val agentState by agentStateManager.state.collectAsState()
    val lastOverlayAction by overlayActionBus.lastAction.collectAsState()
    val proposal by orchestrator.proposal.collectAsState()
    var editableAnswer by rememberSaveable(proposal.proposedAnswer) { mutableStateOf(proposal.proposedAnswer) }
    var notifGranted by remember { mutableStateOf(PermissionManager.hasNotificationPermission(context)) }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    val readiness = SystemReadinessChecker.evaluate(
        notificationReady = notifGranted,
        overlayReady = PermissionManager.hasOverlayPermission(context),
        accessibilityReady = SystemReadinessChecker.isAccessibilityServiceEnabled(context),
        profileReady = hasProfile
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            val statusLine = if (readiness.isFullyReady) {
                "✅ System Ready (4/4)"
            } else {
                "⚠️ Setup ${readiness.completedCount}/${readiness.totalCount} • Missing: ${readiness.missingItems().joinToString(", ")}"
            }
            Text(
                text = statusLine,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.labelLarge
            )
        }
        Text(
            text = "State: $agentState | Session: ${proposal.sessionApprovedCount} | Today: ${proposal.dailyApprovedCount}/${proposal.dailyGoal}",
            style = MaterialTheme.typography.bodySmall
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    AgentForegroundService.startService(context)
                }
            }) { Text("Start Service") }

            Button(
                onClick = {
                    FloatingOverlayService.hide(context)
                    AgentForegroundService.emergencyStop(context)
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) { Text("EMERGENCY STOP") }
        }

        HorizontalDivider()

        Text("Live Approval Pipeline", style = MaterialTheme.typography.titleMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (proposal.isAttentionCheck) {
                    Text(
                        text = "⚠️ ATTENTION CHECK DETECTED — Review carefully!",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Text(
                    text = "Status: ${proposal.status} • ${proposal.questionType} • ${proposal.confidence} (${proposal.source.ifBlank { "-" }})",
                    style = MaterialTheme.typography.labelLarge
                )
                if (proposal.pacingWarning.isNotEmpty()) {
                    Text(
                        text = proposal.pacingWarning,
                        color = MaterialTheme.colorScheme.tertiary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (proposal.qualityNote.isNotEmpty()) {
                    Text(
                        text = proposal.qualityNote,
                        color = MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (proposal.breakReminder.isNotEmpty()) {
                    Text(
                        text = proposal.breakReminder,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                if (proposal.privacyBadge.isNotEmpty()) {
                    Text(
                        text = proposal.privacyBadge,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                if (proposal.errorNote.isNotEmpty()) {
                    Text(
                        text = "⚠️ ${proposal.errorNote}",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text("Q: ${proposal.question}", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = editableAnswer,
                    onValueChange = { editableAnswer = it },
                    label = { Text("Proposed Answer (Editable)") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                ) {
                    TextButton(onClick = { orchestrator.resetSession() }) {
                        Text("Reset")
                    }
                    OutlinedButton(onClick = {
                        scope.launch { orchestrator.regenerateCurrentProposal() }
                    }) { Text("Regenerate") }
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("Survey Answer", editableAnswer))
                        }
                    ) { Text("Copy") }
                    OutlinedButton(
                        onClick = { orchestrator.updateProposedAnswer(editableAnswer) }
                    ) { Text("Update") }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (PermissionManager.hasOverlayPermission(context)) {
                    FloatingOverlayService.show(context)
                } else {
                    context.startActivity(PermissionManager.createOverlaySettingsIntent(context))
                }
            }) { Text("Show Overlay") }

            OutlinedButton(onClick = {
                scope.launch {
                    orchestrator.processScreen(
                        ScreenSnapshot(
                            packageName = "com.demo.survey",
                            extractedText = "Survey | Next | What is your current occupation?"
                        )
                    )
                }
            }) { Text("Simulate Survey") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                scope.launch {
                    orchestrator.processScreen(
                        ScreenSnapshot(
                            packageName = "com.demo.survey",
                            extractedText = "Attention Check | To show you are paying attention, please select Strongly Agree."
                        )
                    )
                }
            }) { Text("Simulate Trap") }

            OutlinedButton(onClick = {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }) { Text("Accessibility") }
        }
    }
}
