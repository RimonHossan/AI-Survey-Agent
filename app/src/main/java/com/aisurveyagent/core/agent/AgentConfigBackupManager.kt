package com.aisurveyagent.core.agent

import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.overlay.OverlayPreferences
import com.aisurveyagent.core.security.SecureStorage
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

data class BackupRestoreResult(
    val success: Boolean,
    val appliedCount: Int = 0,
    val errorMessage: String = ""
)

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
    private sealed class ValidatedEntry {
        data class Model(val value: String) : ValidatedEntry()
        data class Tone(val value: String) : ValidatedEntry()
        data class Language(val value: String) : ValidatedEntry()
        data class BudgetLimit(val value: Double) : ValidatedEntry()
        data class PacingSec(val value: Int) : ValidatedEntry()
        data class DailyGoal(val value: Int) : ValidatedEntry()
        data class OverlayOpacity(val value: Int) : ValidatedEntry()
        data class Allowlist(val value: String) : ValidatedEntry()
        data class Rule(val key: String, val value: String) : ValidatedEntry()
    }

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

    fun restoreBackupAtomic(backupText: String): BackupRestoreResult {
        val nonCommentLines = backupText.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") }

        if (nonCommentLines.isEmpty()) {
            return BackupRestoreResult(false, 0, "Backup is empty.")
        }

        val validated = mutableListOf<ValidatedEntry>()

        for ((index, line) in nonCommentLines.withIndex()) {
            val idx = line.indexOf('=')
            if (idx <= 0) {
                return BackupRestoreResult(false, 0, "Malformed entry at line ${index + 1}: missing '='")
            }
            val key = line.substring(0, idx).trim()
            val value = line.substring(idx + 1).trim()
            when (key) {
                "model" -> {
                    if (value != HybridAiRouter.MODEL_FLASH && value != HybridAiRouter.MODEL_PRO) {
                        return BackupRestoreResult(false, 0, "Unsupported model: $value")
                    }
                    validated.add(ValidatedEntry.Model(value))
                }
                "tone" -> {
                    if (value !in listOf(HybridAiRouter.TONE_CONCISE, HybridAiRouter.TONE_DETAILED, HybridAiRouter.TONE_PROFESSIONAL)) {
                        return BackupRestoreResult(false, 0, "Unsupported tone: $value")
                    }
                    validated.add(ValidatedEntry.Tone(value))
                }
                "language" -> {
                    if (value !in listOf(HybridAiRouter.LANG_AUTO, HybridAiRouter.LANG_ENGLISH, HybridAiRouter.LANG_BENGALI)) {
                        return BackupRestoreResult(false, 0, "Unsupported language: $value")
                    }
                    validated.add(ValidatedEntry.Language(value))
                }
                "budget_limit" -> {
                    val parsed = value.toDoubleOrNull()
                        ?: return BackupRestoreResult(false, 0, "Invalid budget_limit: $value")
                    validated.add(ValidatedEntry.BudgetLimit(parsed))
                }
                "pacing_sec" -> {
                    val parsed = value.toIntOrNull()
                        ?: return BackupRestoreResult(false, 0, "Invalid pacing_sec: $value")
                    validated.add(ValidatedEntry.PacingSec(parsed))
                }
                "daily_goal" -> {
                    val parsed = value.toIntOrNull()
                        ?: return BackupRestoreResult(false, 0, "Invalid daily_goal: $value")
                    validated.add(ValidatedEntry.DailyGoal(parsed))
                }
                "overlay_opacity" -> {
                    val parsed = value.toIntOrNull()
                        ?: return BackupRestoreResult(false, 0, "Invalid overlay_opacity: $value")
                    validated.add(ValidatedEntry.OverlayOpacity(parsed))
                }
                "allowlist" -> validated.add(ValidatedEntry.Allowlist(value))
                "rule" -> {
                    val sep = value.indexOf("=>")
                    if (sep <= 0) {
                        return BackupRestoreResult(false, 0, "Malformed rule at line ${index + 1}")
                    }
                    val rk = value.substring(0, sep).trim()
                    val rv = value.substring(sep + 2).trim()
                    if (rk.isBlank() || rv.isBlank()) {
                        return BackupRestoreResult(false, 0, "Empty rule key/value at line ${index + 1}")
                    }
                    validated.add(ValidatedEntry.Rule(rk, rv))
                }
                else -> return BackupRestoreResult(false, 0, "Unknown backup key: $key")
            }
        }

        validated.forEach { entry ->
            when (entry) {
                is ValidatedEntry.Model -> hybridAiRouter.setSelectedModel(entry.value)
                is ValidatedEntry.Tone -> hybridAiRouter.setAnswerTone(entry.value)
                is ValidatedEntry.Language -> hybridAiRouter.setAnswerLanguage(entry.value)
                is ValidatedEntry.BudgetLimit -> budgetGuardrail.setDailyLimitUsd(entry.value)
                is ValidatedEntry.PacingSec -> pacingGuardrail.setMinSecondsPerQuestion(entry.value)
                is ValidatedEntry.DailyGoal -> dailyGoalTracker.setDailyGoal(entry.value)
                is ValidatedEntry.OverlayOpacity -> overlayPreferences.setOpacityPercent(entry.value)
                is ValidatedEntry.Allowlist -> {
                    appAllowlist.loadCustomPackagesFromCsv(entry.value)
                    secureStorage.putString("custom_allowlist_csv", appAllowlist.exportCustomPackagesCsv())
                }
                is ValidatedEntry.Rule -> quickReplyRuleEngine.addRule(entry.key, entry.value)
            }
        }
        return BackupRestoreResult(true, validated.size, "")
    }

    fun restoreBackup(backupText: String): Int {
        val result = restoreBackupAtomic(backupText)
        return if (result.success) result.appliedCount else 0
    }
}
