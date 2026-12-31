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
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.overlay.FloatingOverlayService
import com.aisurveyagent.core.overlay.OverlayActionBus
import com.aisurveyagent.core.permissions.PermissionManager
import com.aisurveyagent.core.service.AgentForegroundService
import com.aisurveyagent.core.service.AgentStateManager
import com.aisurveyagent.domain.repository.UserProfileRepository
import com.aisurveyagent.ui.theme.AiSurveyAgentTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var agentStateManager: AgentStateManager
    @Inject lateinit var profileRepository: UserProfileRepository
    @Inject lateinit var hybridAiRouter: HybridAiRouter
    @Inject lateinit var budgetGuardrail: BudgetGuardrail
    @Inject lateinit var overlayActionBus: OverlayActionBus
    @Inject lateinit var screenContextHolder: ScreenContextHolder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AiSurveyAgentTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Phase05DashboardScreen(
                        agentStateManager = agentStateManager,
                        profileRepository = profileRepository,
                        hybridAiRouter = hybridAiRouter,
                        budgetGuardrail = budgetGuardrail,
                        overlayActionBus = overlayActionBus,
                        screenContextHolder = screenContextHolder
                    )
                }
            }
        }
    }
}

@Composable
fun Phase05DashboardScreen(
    agentStateManager: AgentStateManager,
    profileRepository: UserProfileRepository,
    hybridAiRouter: HybridAiRouter,
    budgetGuardrail: BudgetGuardrail,
    overlayActionBus: OverlayActionBus,
    screenContextHolder: ScreenContextHolder
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val agentState by agentStateManager.state.collectAsState()
    val savedProfile by profileRepository.observeProfile().collectAsState(initial = null)
    val lastOverlayAction by overlayActionBus.lastAction.collectAsState()
    val screenSnapshot by screenContextHolder.snapshot.collectAsState()

    var apiKeyInput by remember { mutableStateOf("") }
    var apiKeySaved by remember { mutableStateOf(hybridAiRouter.hasApiKey()) }
    var sampleQuestion by remember { mutableStateOf("What is your occupation? Contact test@example.com or 01712345678") }
    var aiOutput by remember { mutableStateOf("Not tested yet") }
    var spendText by remember { mutableStateOf("$${"%.4f".format(budgetGuardrail.getCurrentSpendUsd())} / $${"%.2f".format(budgetGuardrail.getDailyLimitUsd())}") }

    var notifGranted by remember { mutableStateOf(PermissionManager.hasNotificationPermission(context)) }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("AI Survey Agent — Phase 05", style = MaterialTheme.typography.headlineSmall)
        Text("State: $agentState | Overlay Action: $lastOverlayAction", style = MaterialTheme.typography.bodySmall)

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

        Text("Overlay & Accessibility Controls", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (PermissionManager.hasOverlayPermission(context)) {
                    FloatingOverlayService.show(context)
                } else {
                    context.startActivity(PermissionManager.createOverlaySettingsIntent(context))
                }
            }) { Text("Show Overlay") }

            OutlinedButton(onClick = { FloatingOverlayService.hide(context) }) {
                Text("Hide Overlay")
            }
        }

        OutlinedButton(onClick = {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }) { Text("Open Accessibility Settings") }

        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Captured App: ${screenSnapshot.packageName.ifBlank { "None" }}\nText: ${screenSnapshot.extractedText}",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodySmall
            )
        }

        HorizontalDivider()

        Text("Hybrid AI & Budget: $spendText", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = apiKeyInput,
            onValueChange = { apiKeyInput = it },
            label = { Text(if (apiKeySaved) "Gemini API Key (Saved)" else "Gemini API Key (Optional)") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            if (apiKeyInput.isNotBlank()) {
                hybridAiRouter.saveApiKey(apiKeyInput)
                apiKeySaved = true
                apiKeyInput = ""
            }
        }) { Text("Save API Key") }

        OutlinedTextField(
            value = sampleQuestion,
            onValueChange = { sampleQuestion = it },
            label = { Text("Sample Survey Question") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                scope.launch {
                    aiOutput = "Routing..."
                    val result = hybridAiRouter.answerQuestion(sampleQuestion, savedProfile)
                    spendText = "$${"%.4f".format(budgetGuardrail.getCurrentSpendUsd())} / $${"%.2f".format(budgetGuardrail.getDailyLimitUsd())}"
                    aiOutput = "Source: ${result.source}\nRedacted: ${result.redactedPrompt}\nAnswer: ${result.answer}"
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Run Hybrid AI Router") }

        Card(modifier = Modifier.fillMaxWidth()) {
            Text(text = aiOutput, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
        }
    }
}
