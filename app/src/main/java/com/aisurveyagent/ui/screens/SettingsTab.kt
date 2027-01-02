package com.aisurveyagent.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.agent.AgentConfigBackupManager
import com.aisurveyagent.core.agent.DailyGoalTracker
import com.aisurveyagent.core.agent.DiagnosticsSnapshot
import com.aisurveyagent.core.agent.QuickReplyRuleEngine
import com.aisurveyagent.core.agent.SurveyAnswerCache
import com.aisurveyagent.core.agent.SurveyPacingGuardrail
import com.aisurveyagent.core.agent.SystemDiagnosticsGenerator
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.overlay.OverlayPreferences
import com.aisurveyagent.core.security.SecureStorage
import java.util.Locale

@Composable
fun SettingsTab(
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
    var apiKeyInput by rememberSaveable { mutableStateOf("") }
    var apiKeySaved by remember { mutableStateOf(hybridAiRouter.hasApiKey()) }
    var selectedModel by remember { mutableStateOf(hybridAiRouter.getSelectedModel()) }
    var limitInput by rememberSaveable { mutableStateOf("%.2f".format(Locale.US, budgetGuardrail.getDailyLimitUsd())) }
    var spendText by remember { mutableStateOf("$${"%.4f".format(Locale.US, budgetGuardrail.getCurrentSpendUsd())} / $${"%.2f".format(Locale.US, budgetGuardrail.getDailyLimitUsd())}") }

    var newPackageInput by rememberSaveable { mutableStateOf("") }
    var customList by remember { mutableStateOf(appAllowlist.getCustomPackages().toList()) }
    var cacheCount by remember { mutableIntStateOf(answerCache.size()) }
    var selectedTone by remember { mutableStateOf(hybridAiRouter.getAnswerTone()) }
    var ruleKeyword by rememberSaveable { mutableStateOf("") }
    var ruleAnswer by rememberSaveable { mutableStateOf("") }
    var rulesMap by remember { mutableStateOf(quickReplyRuleEngine.getRules()) }
    var pacingSecInput by rememberSaveable { mutableStateOf(pacingGuardrail.getMinSecondsPerQuestion().toString()) }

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
        var backupInput by rememberSaveable { mutableStateOf("") }
        var backupStatus by rememberSaveable { mutableStateOf("") }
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

        var dailyGoalInput by rememberSaveable { mutableStateOf(dailyGoalTracker.getDailyGoal().toString()) }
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

        var diagStatus by rememberSaveable { mutableStateOf("") }
        val appVersionName = AppVersionFormatter.fullVersionName()
        Text("System Diagnostics (v$appVersionName)", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = {
            val report = SystemDiagnosticsGenerator.generate(
                DiagnosticsSnapshot(
                    appVersion = appVersionName,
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

        var customInstructionInput by rememberSaveable { mutableStateOf(hybridAiRouter.getCustomInstruction()) }
        var customInstructionSaved by rememberSaveable { mutableStateOf("") }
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
