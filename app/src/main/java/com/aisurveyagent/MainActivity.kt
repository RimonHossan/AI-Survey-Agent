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
import com.aisurveyagent.core.agent.AgentConfigBackupManager
import com.aisurveyagent.core.agent.AuditLogExporter
import com.aisurveyagent.core.agent.AuditLogFilter
import com.aisurveyagent.core.agent.AuditStatsCalculator
import com.aisurveyagent.core.agent.DailyGoalTracker
import com.aisurveyagent.core.agent.ProfileCompletenessEvaluator
import com.aisurveyagent.core.agent.SessionSummaryFormatter
import com.aisurveyagent.core.agent.QuickReplyRuleEngine
import com.aisurveyagent.core.agent.SurveyAgentOrchestrator
import com.aisurveyagent.core.agent.SurveyAnswerCache
import com.aisurveyagent.core.agent.DiagnosticsSnapshot
import com.aisurveyagent.core.agent.SurveyPacingGuardrail
import com.aisurveyagent.core.agent.SystemDiagnosticsGenerator
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.overlay.FloatingOverlayService
import com.aisurveyagent.core.overlay.OverlayActionBus
import com.aisurveyagent.core.overlay.OverlayPreferences
import com.aisurveyagent.core.permissions.PermissionManager
import com.aisurveyagent.core.permissions.SystemReadinessChecker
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
    @Inject lateinit var configBackupManager: AgentConfigBackupManager
    @Inject lateinit var overlayPreferences: OverlayPreferences
    @Inject lateinit var dailyGoalTracker: DailyGoalTracker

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
                        pacingGuardrail = pacingGuardrail,
                        configBackupManager = configBackupManager,
                        overlayPreferences = overlayPreferences,
                        dailyGoalTracker = dailyGoalTracker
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
    pacingGuardrail: SurveyPacingGuardrail,
    configBackupManager: AgentConfigBackupManager,
    overlayPreferences: OverlayPreferences,
    dailyGoalTracker: DailyGoalTracker
) {
    val tabs = listOf("Agent", "Profile", "History", "Settings")
    var selectedTab by remember { mutableIntStateOf(0) }
    val screenSnapshot by screenContextHolder.snapshot.collectAsState()
    val savedProfile by profileRepository.observeProfile().collectAsState(initial = null)
    val hasProfile = !savedProfile?.occupation.isNullOrBlank() || !savedProfile?.fullName.isNullOrBlank()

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
            text = "AI Survey Agent v3.3",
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
                orchestrator = orchestrator,
                hasProfile = hasProfile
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
                pacingGuardrail = pacingGuardrail,
                configBackupManager = configBackupManager,
                overlayPreferences = overlayPreferences,
                dailyGoalTracker = dailyGoalTracker
            )
        }
    }
}

@Composable
private fun AgentTab(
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

    var editableAnswer by remember(proposal.proposedAnswer) { mutableStateOf(proposal.proposedAnswer) }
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

        val completeness = ProfileCompletenessEvaluator.evaluate(
            UserProfile(fullName = fullName, age = age, occupation = occupation, country = country)
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            val summary = if (completeness.missingFields.isEmpty()) {
                "✅ Profile Complete (100%)"
            } else {
                "Profile ${completeness.percent}% • Missing: ${completeness.missingFields.joinToString(", ")}"
            }
            Text(
                text = summary,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.labelLarge
            )
        }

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
    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(AuditLogFilter.FILTER_ALL) }
    val filteredLogs = remember(logs, selectedFilter, searchQuery) {
        AuditLogFilter.filter(logs, selectedFilter, searchQuery)
    }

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
                    val summary = SessionSummaryFormatter.format(stats)
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Session Summary", summary))
                    exportStatus = "Copied Summary to clipboard!"
                }) { Text("Summary") }

                OutlinedButton(onClick = {
                    val json = auditLogExporter.toJson(logs)
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Audit Logs JSON", json))
                    exportStatus = "Copied JSON to clipboard!"
                }) { Text("JSON") }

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

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Search question, answer, or source") },
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                AuditLogFilter.FILTER_ALL to "All",
                AuditLogFilter.FILTER_APPROVED to "Approved",
                AuditLogFilter.FILTER_REJECTED to "Rejected"
            ).forEach { (key, label) ->
                FilterChip(
                    selected = selectedFilter == key,
                    onClick = { selectedFilter = key },
                    label = { Text(label) }
                )
            }
        }

        if (filteredLogs.isEmpty()) {
            Text(if (logs.isEmpty()) "No actions logged yet." else "No matching logs found.")
        } else {
            filteredLogs.forEach { entry ->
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
    pacingGuardrail: SurveyPacingGuardrail,
    configBackupManager: AgentConfigBackupManager,
    overlayPreferences: OverlayPreferences,
    dailyGoalTracker: DailyGoalTracker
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (newPackageInput.isNotBlank()) {
                    appAllowlist.addAllowedPackage(newPackageInput)
                    secureStorage.putString("custom_allowlist_csv", appAllowlist.exportCustomPackagesCsv())
                    customList = appAllowlist.getCustomPackages().toList()
                    newPackageInput = ""
                }
            }) { Text("Add Package") }

            OutlinedButton(onClick = {
                appAllowlist.addPopularSurveyPresets()
                secureStorage.putString("custom_allowlist_csv", appAllowlist.exportCustomPackagesCsv())
                customList = appAllowlist.getCustomPackages().toList()
            }) { Text("Add Popular Presets") }
        }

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

        HorizontalDivider()

        val settingsContext = LocalContext.current
        var backupInput by remember { mutableStateOf("") }
        var backupStatus by remember { mutableStateOf("") }

        Text("Config Backup & Restore (No API Key)", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val exported = configBackupManager.exportBackup()
                val clipboard = settingsContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("AI Survey Agent Config", exported))
                backupStatus = "Backup copied to clipboard!"
            }) { Text("Copy Backup") }

            Button(onClick = {
                val count = configBackupManager.restoreBackup(backupInput)
                selectedModel = hybridAiRouter.getSelectedModel()
                selectedTone = hybridAiRouter.getAnswerTone()
                limitInput = "%.2f".format(Locale.US, budgetGuardrail.getDailyLimitUsd())
                pacingSecInput = pacingGuardrail.getMinSecondsPerQuestion().toString()
                customList = appAllowlist.getCustomPackages().toList()
                rulesMap = quickReplyRuleEngine.getRules()
                backupStatus = "Restored $count settings!"
            }) { Text("Restore") }
        }
        OutlinedTextField(
            value = backupInput,
            onValueChange = { backupInput = it },
            label = { Text("Paste Backup Text to Restore") },
            modifier = Modifier.fillMaxWidth()
        )
        if (backupStatus.isNotEmpty()) {
            Text(backupStatus, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }

        HorizontalDivider()

        var opacityPercent by remember { mutableIntStateOf(overlayPreferences.getOpacityPercent()) }
        Text("Overlay Opacity: $opacityPercent%", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(100, 85, 65).forEach { pct ->
                FilterChip(
                    selected = opacityPercent == pct,
                    onClick = {
                        overlayPreferences.setOpacityPercent(pct)
                        opacityPercent = pct
                    },
                    label = { Text("$pct%") }
                )
            }
        }

        HorizontalDivider()

        var selectedLang by remember { mutableStateOf(hybridAiRouter.getAnswerLanguage()) }
        Text("AI Answer Language: $selectedLang", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                HybridAiRouter.LANG_AUTO to "Auto",
                HybridAiRouter.LANG_ENGLISH to "English",
                HybridAiRouter.LANG_BENGALI to "Bengali"
            ).forEach { (langKey, label) ->
                FilterChip(
                    selected = selectedLang == langKey,
                    onClick = {
                        hybridAiRouter.setAnswerLanguage(langKey)
                        selectedLang = langKey
                    },
                    label = { Text(label) }
                )
            }
        }

        HorizontalDivider()

        var dailyGoalInput by remember { mutableStateOf(dailyGoalTracker.getDailyGoal().toString()) }
        Text("Daily Approval Goal (Today: ${dailyGoalTracker.getTodayCount()}/${dailyGoalTracker.getDailyGoal()})", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = dailyGoalInput,
                onValueChange = { dailyGoalInput = it },
                label = { Text("Daily Target (1-500)") },
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                dailyGoalInput.toIntOrNull()?.let { dailyGoalTracker.setDailyGoal(it) }
            }) { Text("Save") }
        }

        HorizontalDivider()

        var diagStatus by remember { mutableStateOf("") }
        Text("System Diagnostics (v3.0)", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = {
            val report = SystemDiagnosticsGenerator.generate(
                DiagnosticsSnapshot(
                    appVersion = "3.0.0",
                    apiKeyConfigured = hybridAiRouter.hasApiKey(),
                    selectedModel = hybridAiRouter.getSelectedModel(),
                    answerTone = hybridAiRouter.getAnswerTone(),
                    answerLanguage = hybridAiRouter.getAnswerLanguage(),
                    dailySpendUsd = budgetGuardrail.getCurrentSpendUsd(),
                    dailyLimitUsd = budgetGuardrail.getDailyLimitUsd(),
                    minPacingSeconds = pacingGuardrail.getMinSecondsPerQuestion(),
                    todayApproved = dailyGoalTracker.getTodayCount(),
                    dailyGoal = dailyGoalTracker.getDailyGoal(),
                    cacheSize = answerCache.size(),
                    quickRulesCount = quickReplyRuleEngine.getRules().size,
                    customAllowlistCount = appAllowlist.getCustomPackages().size,
                    overlayOpacityPercent = overlayPreferences.getOpacityPercent()
                )
            )
            val clipboard = settingsContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("AI Survey Agent Diagnostics", report))
            diagStatus = "Diagnostics copied to clipboard!"
        }) { Text("Copy Diagnostics Report") }
        if (diagStatus.isNotEmpty()) {
            Text(diagStatus, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }

        HorizontalDivider()

        var customInstructionInput by remember { mutableStateOf(hybridAiRouter.getCustomInstruction()) }
        var customInstructionSaved by remember { mutableStateOf("") }
        Text("Custom AI Instruction (Optional)", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = customInstructionInput,
            onValueChange = { customInstructionInput = it },
            label = { Text("e.g. Answer from a tech manager perspective") },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                hybridAiRouter.setCustomInstruction(customInstructionInput)
                customInstructionSaved = "Custom instruction saved!"
            }) { Text("Save Rule") }

            OutlinedButton(onClick = {
                customInstructionInput = ""
                hybridAiRouter.setCustomInstruction("")
                customInstructionSaved = "Cleared."
            }) { Text("Clear") }
        }
        if (customInstructionSaved.isNotEmpty()) {
            Text(customInstructionSaved, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
        }
    }
}