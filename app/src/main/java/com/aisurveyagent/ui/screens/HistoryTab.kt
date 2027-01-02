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
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aisurveyagent.core.agent.AuditLogExporter
import com.aisurveyagent.core.agent.AuditLogFilter
import com.aisurveyagent.core.agent.AuditStatsCalculator
import com.aisurveyagent.core.agent.SessionSummaryFormatter
import com.aisurveyagent.domain.repository.AuditLogRepository
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryTab(
    auditLogRepository: AuditLogRepository,
    auditLogExporter: AuditLogExporter
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val logs by auditLogRepository.observeLogs().collectAsState(initial = emptyList())
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    var exportStatus by rememberSaveable { mutableStateOf("") }
    val stats = remember(logs) { AuditStatsCalculator.calculate(logs) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(AuditLogFilter.FILTER_ALL) }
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
