package com.aisurveyagent

import android.Manifest
import android.os.Build
import android.os.Bundle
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
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.permissions.PermissionManager
import com.aisurveyagent.core.service.AgentForegroundService
import com.aisurveyagent.core.service.AgentStateManager
import com.aisurveyagent.domain.model.UserProfile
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AiSurveyAgentTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Phase04DashboardScreen(
                        agentStateManager = agentStateManager,
                        profileRepository = profileRepository,
                        hybridAiRouter = hybridAiRouter,
                        budgetGuardrail = budgetGuardrail
                    )
                }
            }
        }
    }
}

@Composable
fun Phase04DashboardScreen(
    agentStateManager: AgentStateManager,
    profileRepository: UserProfileRepository,
    hybridAiRouter: HybridAiRouter,
    budgetGuardrail: BudgetGuardrail
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val agentState by agentStateManager.state.collectAsState()
    val savedProfile by profileRepository.observeProfile().collectAsState(initial = null)

    var apiKeyInput by remember { mutableStateOf("") }
    var apiKeySaved by remember { mutableStateOf(hybridAiRouter.hasApiKey()) }
    var sampleQuestion by remember { mutableStateOf("What is your occupation? Contact me at test@example.com or 01712345678") }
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
        Text("AI Survey Agent — Phase 04", style = MaterialTheme.typography.headlineSmall)
        Text("Hybrid AI Router + PII Redactor + Budget Guardrail", style = MaterialTheme.typography.bodySmall)
        Text("Agent State: $agentState | Profile: ${savedProfile?.occupation?.ifBlank { "Unset" } ?: "Unset"}")

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = {
                if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    AgentForegroundService.startService(context)
                }
            }) { Text("Start Service") }
            Button(
                onClick = { AgentForegroundService.emergencyStop(context) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) { Text("EMERGENCY STOP") }
        }

        HorizontalDivider()

        Text("Daily AI Budget: $spendText", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = apiKeyInput,
            onValueChange = { apiKeyInput = it },
            label = { Text(if (apiKeySaved) "Gemini API Key (Saved - Enter to update)" else "Gemini API Key (Optional)") },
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

        HorizontalDivider()

        Text("Test PII Redactor & Hybrid AI", style = MaterialTheme.typography.titleMedium)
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
        ) {
            Text("Run Hybrid AI Router")
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = aiOutput,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}
