package com.aisurveyagent

import com.aisurveyagent.core.accessibility.AutoFillCommandBus
import com.aisurveyagent.core.accessibility.ScreenSnapshot
import com.aisurveyagent.core.accessibility.SurveyQuestionDetector
import com.aisurveyagent.core.agent.AttentionCheckDetector
import com.aisurveyagent.core.agent.DailyGoalTracker
import com.aisurveyagent.core.agent.ProposalStatus
import com.aisurveyagent.core.agent.QuestionTypeClassifier
import com.aisurveyagent.core.agent.QuickReplyRuleEngine
import com.aisurveyagent.core.agent.SurveyAgentOrchestrator
import com.aisurveyagent.core.agent.SurveyAnswerCache
import com.aisurveyagent.core.agent.SurveyBreakReminder
import com.aisurveyagent.core.agent.SurveyPacingGuardrail
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.ai.PiiRedactor
import com.aisurveyagent.core.database.DatabaseMigrations
import com.aisurveyagent.core.overlay.OverlayAction
import com.aisurveyagent.core.overlay.OverlayActionBus
import com.aisurveyagent.core.security.SecureStorage
import com.aisurveyagent.core.service.AgentRunState
import com.aisurveyagent.core.service.AgentStateManager
import com.aisurveyagent.domain.model.AuditLogEntry
import com.aisurveyagent.domain.model.UserProfile
import com.aisurveyagent.domain.repository.AuditLogRepository
import com.aisurveyagent.domain.repository.UserProfileRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase34CriticalRemediationTest {

    private class FakeSecureStorage : SecureStorage {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    private class FakeProfileRepo(initial: UserProfile?) : UserProfileRepository {
        val flow = MutableStateFlow(initial)
        override fun observeProfile(): Flow<UserProfile?> = flow
        override suspend fun saveProfile(profile: UserProfile) { flow.value = profile }
        override suspend fun clearProfile() { flow.value = null }
    }

    private class FakeAuditRepo : AuditLogRepository {
        val logs = mutableListOf<AuditLogEntry>()
        override fun observeLogs(): Flow<List<AuditLogEntry>> = MutableStateFlow(logs)
        override suspend fun recordLog(entry: AuditLogEntry) { logs.add(entry) }
        override suspend fun clearLogs() { logs.clear() }
    }

    private fun buildOrchestrator(
        profileRepo: FakeProfileRepo,
        stateManager: AgentStateManager = AgentStateManager(),
        cache: SurveyAnswerCache = SurveyAnswerCache()
    ): SurveyAgentOrchestrator {
        val storage = FakeSecureStorage()
        val router = HybridAiRouter(PiiRedactor(), BudgetGuardrail(storage), storage)
        val attentionCheckDetector = AttentionCheckDetector()
        return SurveyAgentOrchestrator(
            detector = SurveyQuestionDetector(),
            hybridAiRouter = router,
            profileRepository = profileRepo,
            auditLogRepository = FakeAuditRepo(),
            agentStateManager = stateManager,
            overlayActionBus = OverlayActionBus(),
            autoFillCommandBus = AutoFillCommandBus(),
            answerCache = cache,
            quickReplyRuleEngine = QuickReplyRuleEngine(storage),
            attentionCheckDetector = attentionCheckDetector,
            pacingGuardrail = SurveyPacingGuardrail(storage),
            questionTypeClassifier = QuestionTypeClassifier(attentionCheckDetector),
            dailyGoalTracker = DailyGoalTracker(storage),
            breakReminder = SurveyBreakReminder()
        )
    }

    @Test
    fun aud001_orchestrator_isolatesCachedAnswersAcrossProfiles() = runTest {
        val profileA = UserProfile(id = 1, fullName = "Alice", age = "30", occupation = "Engineer", country = "BD")
        val profileB = UserProfile(id = 2, fullName = "Bob", age = "24", occupation = "Designer", country = "US")
        val profileRepo = FakeProfileRepo(profileA)
        val cache = SurveyAnswerCache()
        val orchestrator = buildOrchestrator(profileRepo, cache = cache)

        val snapshot = ScreenSnapshot(
            packageName = "com.attapoll.app",
            extractedText = "What is your occupation?"
        )

        // Profile A answers and approves -> cached under profile_1
        orchestrator.processScreen(snapshot)
        assertEquals("Engineer", orchestrator.proposal.value.proposedAnswer)
        assertEquals("profile_1", orchestrator.proposal.value.profileId)
        orchestrator.applyOverlayAction(OverlayAction.APPROVED)

        // Switch to Profile B -> must NOT leak Profile A's cached answer ("Engineer")
        profileRepo.flow.value = profileB
        orchestrator.processScreen(snapshot)
        assertEquals("Designer", orchestrator.proposal.value.proposedAnswer)
        assertEquals("profile_2", orchestrator.proposal.value.profileId)
        assertNotEquals("CACHE_HIT", orchestrator.proposal.value.source)
    }

    @Test
    fun aud003_emergencyStop_cancelsActiveJobsAndBlocksNewProposals() = runTest {
        val profileRepo = FakeProfileRepo(UserProfile(id = 1, occupation = "Manager"))
        val stateManager = AgentStateManager()
        val orchestrator = buildOrchestrator(profileRepo, stateManager = stateManager)

        // Deterministic gate simulating an in-flight request
        val gate = CompletableDeferred<Unit>()
        val job = launch {
            gate.await()
        }
        stateManager.registerEmergencyStopListener { job.cancel() }

        stateManager.emergencyStop()
        assertEquals(AgentRunState.EMERGENCY_STOPPED, stateManager.state.value)
        assertTrue(job.isCancelled)

        // New screen event while stopped must be ignored
        val snapshot = ScreenSnapshot("com.attapoll.app", "What is your age?")
        orchestrator.processScreen(snapshot)
        assertEquals(ProposalStatus.IDLE, orchestrator.proposal.value.status)

        // Safe restart restores normal operation
        stateManager.reset()
        stateManager.start()
        orchestrator.processScreen(snapshot)
        assertEquals(ProposalStatus.WAITING_APPROVAL, orchestrator.proposal.value.status)
    }

    @Test
    fun aud009_migrations_coverVersions1To2And2To3() {
        assertEquals(1, DatabaseMigrations.MIGRATION_1_2.startVersion)
        assertEquals(2, DatabaseMigrations.MIGRATION_1_2.endVersion)
        assertEquals(2, DatabaseMigrations.MIGRATION_2_3.startVersion)
        assertEquals(3, DatabaseMigrations.MIGRATION_2_3.endVersion)
    }
}
