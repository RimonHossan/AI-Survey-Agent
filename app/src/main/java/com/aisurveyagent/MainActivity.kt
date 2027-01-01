package com.aisurveyagent

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aisurveyagent.core.accessibility.ScreenContextHolder
import com.aisurveyagent.core.accessibility.ScreenSnapshot
import com.aisurveyagent.core.agent.SurveyAgentOrchestrator
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.overlay.FloatingOverlayService
import com.aisurveyagent.core.overlay.OverlayActionBus
import com.aisurveyagent.core.permissions.PermissionManager
import com.aisurveyagent.core.service.AgentForegroundService
import com.aisurveyagent.core.service.AgentStateManager
import com.aisurveyagent.domain.model.UserProfile
import com.aisurveyagent.domain.repository.AuditLogRepository
import com.aisurveyagent.domain.repository.UserProfileRepository
import com.aisurveyagent.ui.theme.AiSurveyAgentTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var agentStateManager: AgentStateManager
    @Inject lateinit var profileRepository: UserProfileRepository
    @Inject lateinit var auditLogRepository: AuditLogRepository
    @Inject lateinit var hybridAiRouter: HybridAiRouter
    @Inject lateinit var budgetGuardrail: BudgetGuardrail
    @Inject lateinit var overlayActionBus: OverlayActionBus
    @Inject lateinit var screenContextHolder: ScreenContextHolder
    @Inject lateinit var orchestrator: SurveyAgentOrchestrator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AiSurveyAgentTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainV1Dashboard(
                        agentStateManager = agentStateManager,
                        profileRepository = profileRepository,
                        auditLogRepository = auditLogRepository,
                        hybridAiRouter = hybridAiRouter,
                        budgetGuardrail = budgetGuardrail,
                        overlayActionBus = overlayActionBus,
                        screenContextHolder = screenContextHolder,
                        orchestrator = orchestrator
                    )
                }
            }
        }
    }
}

@Composable
fun MainV1Dashboard(
    agentStateManager: AgentStateManager,
    profileRepository: UserProfileRepository,
    auditLogRepository: AuditLogRepository,
    hybridAiRouter: HybridAiRouter,
    budgetGuardrail: BudgetGuardrail,
    overlayActionBus: OverlayActionBus,
    screenContextHolder: ScreenContextHolder,
    orchestrator: SurveyAgentOrchestrator
) {
    val tabs = listOf("Agent", "Profile", "History")
    var selectedTab by remember { mutableIntStateOf(0) }
    val screenSnapshot by screenContextHolder.snapshot.collectAsState()

    LaunchedEffect(screenSnapshot) {
        orchestrator.processScreen(screenSnapshot)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Text(
            text = "AI Survey Agent v1.2",
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
        )

        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = { Text(title) }
                )
            }
        }

        when (selectedTab) {
            0 -> AgentTab(
                agentStateManager = agentStateManager,
                hybridAiRouter = hybridAiRouter,
                budgetGuardrail = budgetGuardrail,
                overlayActionBus = overlayActionBus,
                orchestrator = orchestrator
            )
            1 -> ProfileTab(profileRepository = profileRepository)
            2 -> HistoryTab(auditLogRepository = auditLogRepository)
        }
    }
}

@Composable
private fun AgentTab(
    agentStateManager: AgentStateManager,
    hybridAiRouter: HybridAiRouter,
    budgetGuardrail: BudgetGuardrail,
    overlayActionBus: OverlayActionBus,
    orchestrator: SurveyAgentOrchestrator
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val agentState by agentStateManager.state.collectAsState()
    val lastOverlayAction by overlayActionBus.lastAction.collectAsState()
    val proposal by orchestrator.proposal.collectAsState()

    var editableAnswer by remember(proposal.proposedAnswer) { mutableStateOf(proposal.proposedAnswer) }
    var apiKeyInput by remember { mutableStateOf("") }
    var apiKeySaved by remember { mutableStateOf(hybridAiRouter.hasApiKey()) }
    var spendText by remember { mutableStateOf("$${"%.4f".format(budgetGuardrail.getCurrentSpendUsd())} / $${"%.2f".format(budgetGuardrail.getDailyLimitUsd())}") }

    var notifGranted by remember { mutableStateOf(PermissionManager.hasNotificationPermission(context)) }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("State: $agentState | Last Action: $lastOverlayAction", style = MaterialTheme.typography.bodySmall)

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
                Text("Status: ${proposal.status} (${proposal.source.ifBlank { "-" }})", style = MaterialTheme.typography.labelLarge)
                Text("Q: ${proposal.question}", style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = editableAnswer,
                    onValueChange = { editableAnswer = it },
                    label = { Text("Proposed Answer (Editable)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { orchestrator.updateProposedAnswer(editableAnswer) },
                    modifier = Modifier.align(Alignment.End)
                ) { Text("Update Proposal") }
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
                    spendText = "$${"%.4f".format(budgetGuardrail.getCurrentSpendUsd())} / $${"%.2f".format(budgetGuardrail.getDailyLimitUsd())}"
                }
            }) { Text("Simulate Survey") }
        }

        OutlinedButton(onClick = {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }) { Text("Open Accessibility Settings") }

        HorizontalDivider()

        Text("Hybrid AI & Budget: $spendText", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = apiKeyInput,
            onValueChange = { apiKeyInput = it },
            label = { Text(if (apiKeySaved) "Gemini API Key (Saved)" else "Gemini API Key (Optional)") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (apiKeyInput.isNotBlank()) {
                    hybridAiRouter.saveApiKey(apiKeyInput)
                    apiKeySaved = true
                    apiKeyInput = ""
                }
            }) { Text("Save API Key") }

            OutlinedButton(onClick = {
                budgetGuardrail.resetDailySpend()
                spendText = "$${"%.4f".format(budgetGuardrail.getCurrentSpendUsd())} / $${"%.2f".format(budgetGuardrail.getDailyLimitUsd())}"
            }) { Text("Reset Budget") }
        }
    }
}

@Composable
private fun ProfileTab(profileRepository: UserProfileRepository) {
    val scope = rememberCoroutineScope()
    val savedProfile by profileRepository.observeProfile().collectAsState(initial = null)

    var fullName by remember(savedProfile) { mutableStateOf(savedProfile?.fullName ?: "") }
    var age by remember(savedProfile) { mutableStateOf(savedProfile?.age ?: "") }
    var occupation by remember(savedProfile) { mutableStateOf(savedProfile?.occupation ?: "") }
    var country by remember(savedProfile) { mutableStateOf(savedProfile?.country ?: "") }
    var saveMessage by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Encrypted User Profile (SQLCipher)", style = MaterialTheme.typography.titleMedium)

        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = age, onValueChange = { age = it }, label = { Text("Age") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = occupation, onValueChange = { occupation = it }, label = { Text("Occupation") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, modifier = Modifier.fillMaxWidth())

        Button(
            onClick = {
                scope.launch {
                    profileRepository.saveProfile(
                        UserProfile(
                            fullName = fullName.trim(),
                            age = age.trim(),
                            occupation = occupation.trim(),
                            country = country.trim()
                        )
                    )
                    saveMessage = "Saved to Encrypted DB!"
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save Encrypted Profile") }

        if (saveMessage.isNotEmpty()) {
            Text(saveMessage, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun HistoryTab(auditLogRepository: AuditLogRepository) {
    val scope = rememberCoroutineScope()
    val logs by auditLogRepository.observeLogs().collectAsState(initial = emptyList())
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Encrypted Audit Log (${logs.size})", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { scope.launch { auditLogRepository.clearLogs() } }) {
                Text("Clear")
            }
        }

        if (logs.isEmpty()) {
            Text("No actions logged yet. Approve or Reject a proposal from the Overlay to see logs here.")
        } else {
            logs.forEach { entry ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${timeFormat.format(Date(entry.timestampMillis))} • ${entry.action} (${entry.source})", style = MaterialTheme.typography.labelMedium)
                        Text("Q: ${entry.question}", style = MaterialTheme.typography.bodySmall)
                        Text("A: ${entry.proposedAnswer}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
