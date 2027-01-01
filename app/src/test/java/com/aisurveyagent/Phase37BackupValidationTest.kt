package com.aisurveyagent

import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.agent.AgentConfigBackupManager
import com.aisurveyagent.core.agent.DailyGoalTracker
import com.aisurveyagent.core.agent.QuickReplyRuleEngine
import com.aisurveyagent.core.agent.SurveyPacingGuardrail
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.ai.PiiRedactor
import com.aisurveyagent.core.overlay.OverlayPreferences
import com.aisurveyagent.core.security.SecureStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase37BackupValidationTest {

    private class FakeSecureStorage : SecureStorage {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    private data class TestFixture(
        val storage: FakeSecureStorage,
        val router: HybridAiRouter,
        val budget: BudgetGuardrail,
        val pacing: SurveyPacingGuardrail,
        val allowlist: SurveyAppAllowlist,
        val rules: QuickReplyRuleEngine,
        val goal: DailyGoalTracker,
        val overlay: OverlayPreferences,
        val manager: AgentConfigBackupManager
    )

    private fun createFixture(): TestFixture {
        val storage = FakeSecureStorage()
        val budget = BudgetGuardrail(storage).apply { setDailyLimitUsd(2.00) }
        val router = HybridAiRouter(PiiRedactor(), budget, storage).apply {
            setSelectedModel(HybridAiRouter.MODEL_FLASH)
            setAnswerTone(HybridAiRouter.TONE_CONCISE)
            setAnswerLanguage(HybridAiRouter.LANG_ENGLISH)
        }
        val pacing = SurveyPacingGuardrail(storage).apply { setMinSecondsPerQuestion(4) }
        val allowlist = SurveyAppAllowlist()
        val rules = QuickReplyRuleEngine(storage)
        val goal = DailyGoalTracker(storage).apply { setDailyGoal(25) }
        val overlay = OverlayPreferences(storage).apply { setOpacityPercent(80) }
        val manager = AgentConfigBackupManager(router, budget, pacing, allowlist, rules, storage, goal, overlay)
        return TestFixture(storage, router, budget, pacing, allowlist, rules, goal, overlay, manager)
    }

    private fun assertOriginalStatePreserved(f: TestFixture) {
        assertEquals(HybridAiRouter.MODEL_FLASH, f.router.getSelectedModel())
        assertEquals(HybridAiRouter.TONE_CONCISE, f.router.getAnswerTone())
        assertEquals(HybridAiRouter.LANG_ENGLISH, f.router.getAnswerLanguage())
        assertEquals(2.00, f.budget.getDailyLimitUsd(), 0.001)
        assertEquals(4, f.pacing.getMinSecondsPerQuestion())
        assertEquals(25, f.goal.getDailyGoal())
        assertEquals(80, f.overlay.getOpacityPercent())
    }

    @Test
    fun aud013_emptyAndCommentsOnlyBackup_rejectedSafely() {
        val f = createFixture()
        assertFalse(f.manager.restoreBackupAtomic("").success)
        assertFalse(f.manager.restoreBackupAtomic("   \n  \n ").success)
        assertFalse(f.manager.restoreBackupAtomic("# AI_SURVEY_AGENT_BACKUP_V2_9\n# comment only").success)
        assertOriginalStatePreserved(f)
    }

    @Test
    fun aud013_malformedAndTruncatedSyntax_rejectedAtomically() {
        val f = createFixture()
        val truncated = """
            model=gemini-2.5-pro
            budget_limit=5.00
            truncated_line_without_equals
        """.trimIndent()

        val result = f.manager.restoreBackupAtomic(truncated)
        assertFalse(result.success)
        assertEquals(0, result.appliedCount)
        assertOriginalStatePreserved(f)
    }

    @Test
    fun aud013_unsupportedBackupVersionHeader_rejected() {
        val f = createFixture()
        val futureVersion = """
            # AI_SURVEY_AGENT_BACKUP_V99_0
            model=gemini-2.5-pro
        """.trimIndent()

        val result = f.manager.restoreBackupAtomic(futureVersion)
        assertFalse(result.success)
        assertTrue(result.errorMessage.contains("version", ignoreCase = true))
        assertOriginalStatePreserved(f)
    }

    @Test
    fun aud013_invalidNumericTypesAndOutOfRangeValues_rejected() {
        val f = createFixture()
        val invalidPayloads = listOf(
            "budget_limit=NaN",
            "budget_limit=Infinity",
            "budget_limit=-5.0",
            "budget_limit=99999.0",
            "pacing_sec=-1",
            "pacing_sec=not_an_int",
            "daily_goal=0",
            "daily_goal=-10",
            "overlay_opacity=-5",
            "overlay_opacity=150"
        )

        invalidPayloads.forEach { payload ->
            val res = f.manager.restoreBackupAtomic("model=gemini-2.5-pro\n$payload")
            assertFalse("Expected failure for: $payload", res.success)
            assertEquals(0, res.appliedCount)
            assertOriginalStatePreserved(f)
        }
    }

    @Test
    fun aud013_duplicateKeysAndDuplicateRules_rejected() {
        val f = createFixture()
        val dupKey = """
            model=gemini-2.5-pro
            model=gemini-2.5-flash
        """.trimIndent()
        assertFalse(f.manager.restoreBackupAtomic(dupKey).success)

        val dupRule = """
            rule=salary=>Prefer not to say
            rule=SALARY=>Confidential
        """.trimIndent()
        assertFalse(f.manager.restoreBackupAtomic(dupRule).success)
        assertOriginalStatePreserved(f)
    }

    @Test
    fun aud013_invalidAllowlistIdentifiers_rejected_andEmptyAllowlistAccepted() {
        val f = createFixture()
        val badAllowlist = "allowlist=com.valid.app, invalid package name!!"
        assertFalse(f.manager.restoreBackupAtomic(badAllowlist).success)
        assertOriginalStatePreserved(f)

        val emptyAllowlist = "allowlist="
        val okResult = f.manager.restoreBackupAtomic(emptyAllowlist)
        assertTrue(okResult.success)
        assertEquals(1, okResult.appliedCount)
    }

    @Test
    fun aud013_malformedAndEmptyRules_rejected() {
        val f = createFixture()
        assertFalse(f.manager.restoreBackupAtomic("rule=missing_separator").success)
        assertFalse(f.manager.restoreBackupAtomic("rule==>empty_key").success)
        assertFalse(f.manager.restoreBackupAtomic("rule=empty_val=>   ").success)
        assertOriginalStatePreserved(f)
    }

    @Test
    fun aud013_unknownKey_rejectedWithoutLeakingSensitiveInput() {
        val f = createFixture()
        val secret = "SECRET_TOKEN_987654"
        val res1 = f.manager.restoreBackupAtomic("unknown_$secret=value")
        assertFalse(res1.success)
        assertFalse(res1.errorMessage.contains(secret))

        val res2 = f.manager.restoreBackupAtomic("model=$secret")
        assertFalse(res2.success)
        assertFalse(res2.errorMessage.contains(secret))
        assertOriginalStatePreserved(f)
    }

    @Test
    fun aud013_extremelyLargeInput_rejectedBeforeParsing() {
        val f = createFixture()
        val hugeBackup = "model=gemini-2.5-pro\n" + "a".repeat(AgentConfigBackupManager.MAX_BACKUP_CHARS + 100)
        val resSize = f.manager.restoreBackupAtomic(hugeBackup)
        assertFalse(resSize.success)

        val tooManyLines = (1..(AgentConfigBackupManager.MAX_BACKUP_LINES + 10))
            .joinToString("\n") { "# comment $it" }
        val resLines = f.manager.restoreBackupAtomic(tooManyLines)
        assertFalse(resLines.success)
        assertOriginalStatePreserved(f)
    }

    @Test
    fun aud013_invalidControlCharactersAndNullBytes_rejected() {
        val f = createFixture()
        val withNullByte = "model=gemini-2.5-pro\u0000\ntone=CONCISE"
        val res = f.manager.restoreBackupAtomic(withNullByte)
        assertFalse(res.success)
        assertOriginalStatePreserved(f)
    }
}
