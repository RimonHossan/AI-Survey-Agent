package com.aisurveyagent

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.agent.AuditLogExporter
import com.aisurveyagent.core.agent.AuditStatsCalculator
import com.aisurveyagent.core.agent.QuickReplyRuleEngine
import com.aisurveyagent.core.agent.SurveyAgentOrchestrator
import com.aisurveyagent.core.agent.SurveyAnswerCache
import com.aisurveyagent.core.agent.SurveyPacingGuardrail
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.overlay.FloatingOverlayService
import com.aisurveyagent.core.overlay.OverlayActionBus
import com.aisurveyagent.core.permissions.PermissionManager
import com.aisurveyagent.core.security.SecureStorage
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
    @Inject lateinit var appAllowlist: SurveyAppAllowlist
    @Inject lateinit var secureStorage: SecureStorage
    @Inject lateinit var auditLogExporter: AuditLogExporter
    @Inject lateinit var answerCache: SurveyAnswerCache
    @Inject lateinit var quickReplyRuleEngine: QuickReplyRuleEngine
    @Inject lateinit var pacingGuardrail: SurveyPacingGuardrail

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appAllowlist.loadCustomPackagesFromCsv(secureStorage.getString("custom_allowlist_csv"))

        setContent {
            AiSurveyAgentTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainV19Dashboard(
                        agentStateManager = agentStateManager,
                        profileRepository = profileRepository,
                        auditLogRepository = auditLogRepository,
                        hybridAiRouter = hybridAiRouter,
                        budgetGuardrail = budgetGuardrail,
                        overlayActionBus = overlayActionBus,
                        screenContextHolder = screenContextHolder,
                        orchestrator = orchestrator,
                        appAllowlist = appAllowlist,
                        secureStorage = secureStorage,
                        auditLogExporter = auditLogExporter,
                        answerCache = answerCache,
                        quickReplyRuleEngine = quickReplyRuleEngine,
                        pacingGuardrail = pacingGuardrail
                    )
                }
            }
        }
    }
}

@Composable
fun MainV19Dashboard(
    agentStateManager: AgentStateManager,
    profileRepository: UserProfileRepository,
    auditLogRepository: AuditLogRepository,
    hybridAiRouter: HybridAiRouter,
    budgetGuardrail: BudgetGuardrail,
    overlayActionBus: OverlayActionBus,
    screenContextHolder: ScreenContextHolder,
    orchestrator: SurveyAgentOrchestrator,
    appAllowlist: SurveyAppAllowlist,
    secureStorage: SecureStorage,
    auditLogExporter: AuditLogExporter,
    answerCache: SurveyAnswerCache,
    quickReplyRuleEngine: QuickReplyRuleEngine,
    pacingGuardrail: SurveyPacingGuardrail
) {
    val tabs = listOf("Agent", "Profile", "History", "Settings")
    var selectedTab by remember { mutableIntStateOf(0) }
    val screenSnapshot by screenContextHolder.snapshot.collectAsState()

    LaunchedEffect(Unit) {
        answerCache.warmUp()
    }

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
            text = "AI Survey Agent v1.9",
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
                overlayActionBus = overlayActionBus,
                orchestrator = orchestrator
            )
            1 -> ProfileTab(profileRepository = profileRepository)
            2 -> HistoryTab(
                auditLogRepository = auditLogRepository,
                auditLogExporter = auditLogExporter
            )
            3 -> SettingsTab(
                hybridAiRouter = hybridAiRouter,
                budgetGuardrail = budgetGuardrail,
                appAllowlist = appAllowlist,
                secureStorage = secureStorage,
                answerCache = answerCache,
                quickReplyRuleEngine = quickReplyRuleEngine,
                pacingGuardrail = pacingGuardrail
            )
        }
    }
}

@Composable
private fun AgentTab(
    agentStateManager: AgentStateManager,
    overlayActionBus: OverlayActionBus,
    orchestrator: SurveyAgentOrchestrator
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val agentState by agentStateManager.state.collectAsState()
    val lastOverlayAction by overlayActionBus.lastAction.collectAsState()
    val proposal by orchestrator.proposal.collectAsState()

    var editableAnswer by remember(proposal.proposedAnswer) { mutableStateOf(proposal.proposedAnswer) }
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
        Text(
            text = "State: $agentState | Approved: ${proposal.sessionApprovedCount} | Action: $lastOverlayAction",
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
                    text = "Status: ${proposal.status} • ${proposal.confidence} (${proposal.source.ifBlank { "-" }})",
                    style = MaterialTheme.typography.labelLarge
                )
                if (proposal.pacingWarning.isNotEmpty()) {
                    Text(
                        text = proposal.pacingWarning,
                        color = MaterialTheme.colorScheme.tertiary,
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
                }
            }) { Text("Simulate Survey") }
        }

        OutlinedButton(onClick = {
            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }) { Text("Open Accessibility Settings") }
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
private fun HistoryTab(
    auditLogRepository: AuditLogRepository,
    auditLogExporter: AuditLogExporter
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val logs by auditLogRepository.observeLogs().collectAsState(initial = emptyList())
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    var exportStatus by remember { mutableStateOf("") }
    val stats = remember(logs) { AuditStatsCalculator.calculate(logs) }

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
            Text("Audit Log (${logs.size})", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = {
                    val json = auditLogExporter.toJson(logs)
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Audit Logs JSON", json))
                    exportStatus = "Copied JSON to clipboard!"
                }) { Text("Export") }

                OutlinedButton(onClick = {
                    scope.launch { auditLogRepository.clearLogs() }
                    exportStatus = ""
                }) { Text("Clear") }
            }
        }

        if (exportStatus.isNotEmpty()) {
            Text(exportStatus, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Approved: ${stats.approved}  •  Rejected: ${stats.rejected}  •  Cache Hits: ${stats.cacheHits}",
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.labelLarge
            )
        }

        if (logs.isEmpty()) {
            Text("No actions logged yet.")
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

@Composable
private fun SettingsTab(
    hybridAiRouter: HybridAiRouter,
    budgetGuardrail: BudgetGuardrail,
    appAllowlist: SurveyAppAllowlist,
    secureStorage: SecureStorage,
    answerCache: SurveyAnswerCache,
    quickReplyRuleEngine: QuickReplyRuleEngine,
    pacingGuardrail: SurveyPacingGuardrail
) {
    var apiKeyInput by remember { mutableStateOf("") }
    var apiKeySaved by remember { mutableStateOf(hybridAiRouter.hasApiKey()) }
    var selectedModel by remember { mutableStateOf(hybridAiRouter.getSelectedModel()) }
    var limitInput by remember { mutableStateOf("%.2f".format(Locale.US, budgetGuardrail.getDailyLimitUsd())) }
    var spendText by remember { mutableStateOf("$${"%.4f".format(Locale.US, budgetGuardrail.getCurrentSpendUsd())} / $${"%.2f".format(Locale.US, budgetGuardrail.getDailyLimitUsd())}") }

    var newPackageInput by remember { mutableStateOf("") }
    var customList by remember { mutableStateOf(appAllowlist.getCustomPackages().toList()) }
    var cacheCount by remember { mutableIntStateOf(answerCache.size()) }
    var selectedTone by remember { mutableStateOf(hybridAiRouter.getAnswerTone()) }
    var ruleKeyword by remember { mutableStateOf("") }
    var ruleAnswer by remember { mutableStateOf("") }
    var rulesMap by remember { mutableStateOf(quickReplyRuleEngine.getRules()) }
    var pacingSecInput by remember { mutableStateOf(pacingGuardrail.getMinSecondsPerQuestion().toString()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Hybrid AI & Budget: $spendText", style = MaterialTheme.typography.titleMedium)

        Text("Active Model: $selectedModel", style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = selectedModel == HybridAiRouter.MODEL_FLASH,
                onClick = {
                    hybridAiRouter.setSelectedModel(HybridAiRouter.MODEL_FLASH)
                    selectedModel = HybridAiRouter.MODEL_FLASH
                },
                label = { Text("2.5 Flash (Fast)") }
            )
            FilterChip(
                selected = selectedModel == HybridAiRouter.MODEL_PRO,
                onClick = {
                    hybridAiRouter.setSelectedModel(HybridAiRouter.MODEL_PRO)
                    selectedModel = HybridAiRouter.MODEL_PRO
                },
                label = { Text("2.5 Pro (Smart)") }
            )
        }

        OutlinedTextField(
            value = limitInput,
            onValueChange = { limitInput = it },
            label = { Text("Daily Budget Limit (USD)") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                limitInput.toDoubleOrNull()?.let {
                    budgetGuardrail.setDailyLimitUsd(it)
                    spendText = "$${"%.4f".format(Locale.US, budgetGuardrail.getCurrentSpendUsd())} / $${"%.2f".format(Locale.US, budgetGuardrail.getDailyLimitUsd())}"
                }
            }) { Text("Save Limit") }

            OutlinedButton(onClick = {
                budgetGuardrail.resetDailySpend()
                spendText = "$${"%.4f".format(Locale.US, budgetGuardrail.getCurrentSpendUsd())} / $${"%.2f".format(Locale.US, budgetGuardrail.getDailyLimitUsd())}"
            }) { Text("Reset Spend") }
        }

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

        HorizontalDivider()

        Text("AI Answer Tone: $selectedTone", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                HybridAiRouter.TONE_CONCISE to "Concise",
                HybridAiRouter.TONE_DETAILED to "Detailed",
                HybridAiRouter.TONE_PROFESSIONAL to "Formal"
            ).forEach { (toneKey, label) ->
                FilterChip(
                    selected = selectedTone == toneKey,
                    onClick = {
                        hybridAiRouter.setAnswerTone(toneKey)
                        selectedTone = toneKey
                    },
                    label = { Text(label) }
                )
            }
        }

        HorizontalDivider()

        Text("Speed-Trap Guard (Min Seconds / Question)", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = pacingSecInput,
                onValueChange = { pacingSecInput = it },
                label = { Text("Seconds (0-60)") },
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                pacingSecInput.toIntOrNull()?.let { pacingGuardrail.setMinSecondsPerQuestion(it) }
            }) { Text("Save") }
        }

        HorizontalDivider()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Encrypted Answer Cache: $cacheCount", style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = {
                answerCache.clear()
                cacheCount = 0
            }) { Text("Clear Cache") }
        }

        HorizontalDivider()

        Text("Local Quick-Reply Rules (${rulesMap.size})", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = ruleKeyword,
            onValueChange = { ruleKeyword = it },
            label = { Text("Keyword (e.g. salary)") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = ruleAnswer,
            onValueChange = { ruleAnswer = it },
            label = { Text("Exact Answer (e.g. Prefer not to say)") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            if (ruleKeyword.isNotBlank() && ruleAnswer.isNotBlank()) {
                quickReplyRuleEngine.addRule(ruleKeyword, ruleAnswer)
                rulesMap = quickReplyRuleEngine.getRules()
                ruleKeyword = ""
                ruleAnswer = ""
            }
        }) { Text("Add Quick Rule") }

        rulesMap.forEach { (k, v) ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("\"$k\" -> $v", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    quickReplyRuleEngine.removeRule(k)
                    rulesMap = quickReplyRuleEngine.getRules()
                }) { Text("Remove") }
            }
        }

        HorizontalDivider()

        Text("Custom Survey App Allowlist", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = newPackageInput,
            onValueChange = { newPackageInput = it },
            label = { Text("Package Name (e.g. com.attapoll.app)") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = {
            if (newPackageInput.isNotBlank()) {
                appAllowlist.addAllowedPackage(newPackageInput)
                secureStorage.putString("custom_allowlist_csv", appAllowlist.exportCustomPackagesCsv())
                customList = appAllowlist.getCustomPackages().toList()
                newPackageInput = ""
            }
        }) { Text("Add to Allowlist") }

        customList.forEach { pkg ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(pkg, style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = {
                    appAllowlist.removeCustomPackage(pkg)
                    secureStorage.putString("custom_allowlist_csv", appAllowlist.exportCustomPackagesCsv())
                    customList = appAllowlist.getCustomPackages().toList()
                }) { Text("Remove") }
            }
        }
    }
}
