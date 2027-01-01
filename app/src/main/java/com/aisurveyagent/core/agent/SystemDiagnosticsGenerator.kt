package com.aisurveyagent.core.agent

import java.util.Locale

data class DiagnosticsSnapshot(
    val appVersion: String,
    val apiKeyConfigured: Boolean,
    val selectedModel: String,
    val answerTone: String,
    val answerLanguage: String,
    val dailySpendUsd: Double,
    val dailyLimitUsd: Double,
    val minPacingSeconds: Int,
    val todayApproved: Int,
    val dailyGoal: Int,
    val cacheSize: Int,
    val quickRulesCount: Int,
    val customAllowlistCount: Int,
    val overlayOpacityPercent: Int
)

object SystemDiagnosticsGenerator {
    fun generate(snapshot: DiagnosticsSnapshot): String {
        return buildString {
            appendLine("=== AI Survey Agent Diagnostics ===")
            appendLine("App Version      : ${snapshot.appVersion}")
            appendLine("API Key Saved    : ${if (snapshot.apiKeyConfigured) "Yes" else "No"}")
            appendLine("Active Model     : ${snapshot.selectedModel}")
            appendLine("Tone / Language  : ${snapshot.answerTone} / ${snapshot.answerLanguage}")
            appendLine("Daily Budget     : $${"%.4f".format(Locale.US, snapshot.dailySpendUsd)} / $${"%.2f".format(Locale.US, snapshot.dailyLimitUsd)}")
            appendLine("Speed-Trap Guard : ${snapshot.minPacingSeconds}s / question")
            appendLine("Daily Goal       : ${snapshot.todayApproved} / ${snapshot.dailyGoal}")
            appendLine("Encrypted Cache  : ${snapshot.cacheSize} answers")
            appendLine("Quick Rules      : ${snapshot.quickRulesCount}")
            appendLine("Custom Allowlist : ${snapshot.customAllowlistCount} apps")
            append("Overlay Opacity  : ${snapshot.overlayOpacityPercent}%")
        }
    }
}
