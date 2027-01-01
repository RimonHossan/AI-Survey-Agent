package com.aisurveyagent

import com.aisurveyagent.core.accessibility.AutoFillCommandBus
import com.aisurveyagent.core.accessibility.ScreenSnapshot
import com.aisurveyagent.core.accessibility.SurveyQuestionDetector
import com.aisurveyagent.core.agent.AttentionCheckDetector
import com.aisurveyagent.core.agent.DailyGoalTracker
import com.aisurveyagent.core.agent.ProposalStatus
import com.aisurveyagent.core.agent.QuestionType
import com.aisurveyagent.core.agent.QuestionTypeClassifier
import com.aisurveyagent.core.agent.QuickReplyRuleEngine
import com.aisurveyagent.core.agent.SurveyAgentOrchestrator
import com.aisurveyagent.core.agent.SurveyAnswerCache
import com.aisurveyagent.core.agent.SurveyBreakReminder
import com.aisurveyagent.core.agent.SurveyPacingGuardrail
import com.aisurveyagent.core.ai.AiRouteResult
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.ai.PiiRedactor
import com.aisurveyagent.core.overlay.OverlayAction
import com.aisurveyagent.core.overlay.OverlayActionBus
import com.aisurveyagent.core.security.SecureStorage
import com.aisurveyagent.core.service.AgentStateManager
import com.aisurveyagent.domain.model.AuditLogEntry
import com.aisurveyagent.domain.model.UserProfile
import com.aisurveyagent.domain.repository.AuditLogRepository
import com.aisurveyagent.domain.repository.UserProfileRepository
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class Phase35GapClosureTest {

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

    private class GatedAiRouter(
        storage: SecureStorage,
        private val onCall: suspend (String, UserProfile?) -> String
    ) : HybridAiRouter(PiiRedactor(), BudgetGuardrail(storage), storage) {
        override suspend fun answerQuestion(
            question: String,
            profile: UserProfile?,
            questionType: QuestionType
        ): AiRouteResult {
            val answer = onCall(question, profile)
            return AiRouteResult(answer = answer, source = "GATED_TEST", redactedPrompt = question)
        }
    }

    private fun buildOrchestrator(
        profileRepo: FakeProfileRepo,
        stateManager: AgentStateManager,
        router: HybridAiRouter,
        cache: SurveyAnswerCache = SurveyAnswerCache()
    ): SurveyAgentOrchestrator {
        val storage = FakeSecureStorage()
        val attention = AttentionCheckDetector()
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
            attentionCheckDetector = attention,
            pacingGuardrail = SurveyPacingGuardrail(storage),
            questionTypeClassifier = QuestionTypeClassifier(attention),
            dailyGoalTracker = DailyGoalTracker(storage),
            breakReminder = SurveyBreakReminder()
        )
    }

    @Test
    fun aud001_profileDeletion_clearsOnlyDeletedProfileCache() = runTest {
        val cache = SurveyAnswerCache()
        cache.putApprovedAnswer("What is your city?", "Dhaka", "profile_1")
        cache.putApprovedAnswer("What is your city?", "London", "profile_2")

        cache.clearProfileCache("profile_1")
        assertNull(cache.getCachedAnswer("What is your city?", "profile_1"))
        assertEquals("London", cache.getCachedAnswer("What is your city?", "profile_2"))
    }

    @Test
    fun aud003_stopDuringActualProcessScreen_cancelsInFlightAndPreventsProposal() = runTest {
        val storage = FakeSecureStorage()
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<String>()
        val router = GatedAiRouter(storage) { _, _ ->
            started.complete(Unit)
            release.await()
        }
        val stateManager = AgentStateManager().apply { start() }
        val orchestrator = buildOrchestrator(FakeProfileRepo(UserProfile(id = 1)), stateManager, router)

        val job = launch {
            orchestrator.processScreen(ScreenSnapshot("com.attapoll.app", "What is your favorite brand?"))
        }
        started.await()

        // Trigger Emergency Stop mid-flight
        stateManager.emergencyStop()
        release.complete("Late Stale Answer")
        advanceUntilIdle()

        assertTrue(job.isCancelled)
        assertEquals(0, orchestrator.activeRequestCount())
        assertEquals(ProposalStatus.IDLE, orchestrator.proposal.value.status)
    }

    @Test
    fun aud003_multipleConcurrentRequests_allCancelledOnEmergencyStop() = runTest {
        val storage = FakeSecureStorage()
        val started1 = CompletableDeferred<Unit>()
        val started2 = CompletableDeferred<Unit>()
        val release = CompletableDeferred<String>()
        val router = GatedAiRouter(storage) { q, _ ->
            if (q.contains("First")) started1.complete(Unit) else started2.complete(Unit)
            release.await()
        }
        val stateManager = AgentStateManager().apply { start() }
        val orchestrator = buildOrchestrator(FakeProfileRepo(UserProfile(id = 1)), stateManager, router)

        val job1 = launch { orchestrator.processScreen(ScreenSnapshot("com.attapoll.app", "First question?")) }
        val job2 = launch { orchestrator.processScreen(ScreenSnapshot("com.attapoll.app", "Second question?")) }
        started1.await()
        started2.await()

        stateManager.emergencyStop()
        release.complete("Stale")
        advanceUntilIdle()

        assertTrue(job1.isCancelled)
        assertTrue(job2.isCancelled)
        assertEquals(0, orchestrator.activeRequestCount())
        assertEquals(ProposalStatus.IDLE, orchestrator.proposal.value.status)
    }

    @Test
    fun aud003_regenerationDuringStop_isCancelledAndDoesNotOverwriteProposal() = runTest {
        val storage = FakeSecureStorage()
        var firstCall = true
        val regenStarted = CompletableDeferred<Unit>()
        val regenRelease = CompletableDeferred<String>()
        val router = GatedAiRouter(storage) { _, _ ->
            if (firstCall) {
                firstCall = false
                "Initial Answer"
            } else {
                regenStarted.complete(Unit)
                regenRelease.await()
            }
        }
        val stateManager = AgentStateManager().apply { start() }
        val orchestrator = buildOrchestrator(FakeProfileRepo(UserProfile(id = 1)), stateManager, router)

        orchestrator.processScreen(ScreenSnapshot("com.attapoll.app", "What is your feedback?"))
        assertEquals("Initial Answer", orchestrator.proposal.value.proposedAnswer)

        val regenJob = launch { orchestrator.regenerateCurrentProposal() }
        regenStarted.await()

        stateManager.emergencyStop()
        regenRelease.complete("Stale Regenerated Answer")
        advanceUntilIdle()

        assertTrue(regenJob.isCancelled)
        assertEquals("Initial Answer", orchestrator.proposal.value.proposedAnswer)
    }
}
