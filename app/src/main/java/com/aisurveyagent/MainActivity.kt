package com.aisurveyagent

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aisurveyagent.core.accessibility.ScreenContextHolder
import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.agent.AgentConfigBackupManager
import com.aisurveyagent.core.agent.AuditLogExporter
import com.aisurveyagent.core.agent.DailyGoalTracker
import com.aisurveyagent.core.agent.QuickReplyRuleEngine
import com.aisurveyagent.core.agent.SurveyAgentOrchestrator
import com.aisurveyagent.core.agent.SurveyAnswerCache
import com.aisurveyagent.core.agent.SurveyPacingGuardrail
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.overlay.OverlayActionBus
import com.aisurveyagent.core.overlay.OverlayPreferences
import com.aisurveyagent.core.security.SecureStorage
import com.aisurveyagent.core.service.AgentStateManager
import com.aisurveyagent.domain.repository.AuditLogRepository
import com.aisurveyagent.domain.repository.UserProfileRepository
import com.aisurveyagent.ui.screens.AgentTab
import com.aisurveyagent.ui.screens.AppVersionFormatter
import com.aisurveyagent.ui.screens.HistoryTab
import com.aisurveyagent.ui.screens.ProfileTab
import com.aisurveyagent.ui.screens.SettingsTab
import com.aisurveyagent.ui.theme.AiSurveyAgentTheme
import dagger.hilt.android.AndroidEntryPoint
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
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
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
            text = AppVersionFormatter.dashboardTitle(),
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
