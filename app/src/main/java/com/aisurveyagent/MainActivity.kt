package com.aisurveyagent

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aisurveyagent.core.permissions.PermissionManager
import com.aisurveyagent.core.security.SecureStorage
import com.aisurveyagent.core.service.AgentForegroundService
import com.aisurveyagent.core.service.AgentStateManager
import com.aisurveyagent.ui.theme.AiSurveyAgentTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var secureStorage: SecureStorage
    @Inject lateinit var agentStateManager: AgentStateManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AiSurveyAgentTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Phase02CoreScreen(
                        secureStorage = secureStorage,
                        agentStateManager = agentStateManager
                    )
                }
            }
        }
    }
}

@Composable
fun Phase02CoreScreen(
    secureStorage: SecureStorage,
    agentStateManager: AgentStateManager
) {
    val context = LocalContext.current
    val agentState by agentStateManager.state.collectAsState()
    var notifGranted by remember { mutableStateOf(PermissionManager.hasNotificationPermission(context)) }
    var overlayGranted by remember { mutableStateOf(PermissionManager.hasOverlayPermission(context)) }
    var storageStatus by remember { mutableStateOf("Not tested yet") }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("AI Survey Agent — Phase 02", style = MaterialTheme.typography.headlineSmall)
        Text("Agent State: $agentState", style = MaterialTheme.typography.titleMedium)

        HorizontalDivider()

        Text("Notification Permission: ${if (notifGranted) "GRANTED" else "DENIED"}")
        if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Button(onClick = { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                Text("Grant Notification Permission")
            }
        }

        Text("Overlay Permission: ${if (overlayGranted) "GRANTED" else "DENIED"}")
        Button(onClick = {
            context.startActivity(PermissionManager.createOverlaySettingsIntent(context))
            overlayGranted = PermissionManager.hasOverlayPermission(context)
        }) {
            Text("Open Overlay Settings")
        }

        HorizontalDivider()

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { AgentForegroundService.startService(context) }) {
                Text("Start Service")
            }
            Button(
                onClick = { AgentForegroundService.emergencyStop(context) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("EMERGENCY STOP")
            }
        }

        HorizontalDivider()

        Button(onClick = {
            secureStorage.putString("test_key", "AES256-OK")
            val result = secureStorage.getString("test_key")
            storageStatus = if (result == "AES256-OK") "Verified: $result" else "Failed"
        }) {
            Text("Test Keystore SecureStorage")
        }
        Text("SecureStorage: $storageStatus")
    }
}
