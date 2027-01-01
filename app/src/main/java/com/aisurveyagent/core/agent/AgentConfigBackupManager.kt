package com.aisurveyagent.core.agent

import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.overlay.OverlayPreferences
import com.aisurveyagent.core.security.SecureStorage
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AgentConfigBackupManager @Inject constructor(
    private val hybridAiRouter: HybridAiRouter,
    private val budgetGuardrail: BudgetGuardrail,
    private val pacingGuardrail: SurveyPacingGuardrail,
    private val appAllowlist: SurveyAppAllowlist,
    private val quickReplyRuleEngine: QuickReplyRuleEngine,
    private val secureStorage: SecureStorage,
    private val dailyGoalTracker: DailyGoalTracker,
    private val overlayPreferences: OverlayPreferences
) {
    fun exportBackup(): String {
        val sb = StringBuilder()
        sb.appendLine("# AI_SURVEY_AGENT_BACKUP_V2_9")
        sb.appendLine("model=${hybridAiRouter.getSelectedModel()}")
        sb.appendLine("tone=${hybridAiRouter.getAnswerTone()}")
        sb.appendLine("language=${hybridAiRouter.getAnswerLanguage()}")
        sb.appendLine("budget_limit=${"%.2f".format(Locale.US, budgetGuardrail.getDailyLimitUsd())}")
        sb.appendLine("pacing_sec=${pacingGuardrail.getMinSecondsPerQuestion()}")
        sb.appendLine("daily_goal=${dailyGoalTracker.getDailyGoal()}")
        sb.appendLine("overlay_opacity=${overlayPreferences.getOpacityPercent()}")
        sb.appendLine("allowlist=${appAllowlist.exportCustomPackagesCsv()}")
        quickReplyRuleEngine.getRules().forEach { (k, v) ->
            sb.appendLine("rule=$k=>$v")
        }
        return sb.toString().trim()
    }

    fun restoreBackup(backupText: String): Int {
        var appliedCount = 0
        backupText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .forEach { line ->
                val idx = line.indexOf('=')
                if (idx <= 0) return@forEach
                val key = line.substring(0, idx).trim()
                val value = line.substring(idx + 1).trim()
                when (key) {
                    "model" -> {
                        hybridAiRouter.setSelectedModel(value)
                        appliedCount++
                    }
                    "tone" -> {
                        hybridAiRouter.setAnswerTone(value)
                        appliedCount++
                    }
                    "language" -> {
                        hybridAiRouter.setAnswerLanguage(value)
                        appliedCount++
                    }
                    "budget_limit" -> {
                        value.toDoubleOrNull()?.let {
                            budgetGuardrail.setDailyLimitUsd(it)
                            appliedCount++
                        }
                    }
                    "pacing_sec" -> {
                        value.toIntOrNull()?.let {
                            pacingGuardrail.setMinSecondsPerQuestion(it)
                            appliedCount++
                        }
                    }
                    "daily_goal" -> {
                        value.toIntOrNull()?.let {
                            dailyGoalTracker.setDailyGoal(it)
                            appliedCount++
                        }
                    }
                    "overlay_opacity" -> {
                        value.toIntOrNull()?.let {
                            overlayPreferences.setOpacityPercent(it)
                            appliedCount++
                        }
                    }
                    "allowlist" -> {
                        appAllowlist.loadCustomPackagesFromCsv(value)
                        secureStorage.putString("custom_allowlist_csv", appAllowlist.exportCustomPackagesCsv())
                        appliedCount++
                    }
                    "rule" -> {
                        val sep = value.indexOf("=>")
                        if (sep > 0) {
                            val rk = value.substring(0, sep).trim()
                            val rv = value.substring(sep + 2).trim()
                            if (rk.isNotBlank() && rv.isNotBlank()) {
                                quickReplyRuleEngine.addRule(rk, rv)
                                appliedCount++
                            }
                        }
                    }
                }
            }
        return appliedCount
    }
}
