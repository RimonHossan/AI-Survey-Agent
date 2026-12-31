package com.aisurveyagent

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aisurveyagent.core.permissions.PermissionManager
import com.aisurveyagent.core.service.AgentForegroundService
import com.aisurveyagent.core.service.AgentStateManager
import com.aisurveyagent.domain.model.UserProfile
import com.aisurveyagent.domain.repository.UserProfileRepository
import com.aisurveyagent.ui.theme.AiSurveyAgentTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var agentStateManager: AgentStateManager
    @Inject lateinit var profileRepository: UserProfileRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AiSurveyAgentTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Phase03DashboardScreen(
                        agentStateManager = agentStateManager,
                        profileRepository = profileRepository
                    )
                }
            }
        }
    }
}

@Composable
fun Phase03DashboardScreen(
    agentStateManager: AgentStateManager,
    profileRepository: UserProfileRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val agentState by agentStateManager.state.collectAsState()
    val savedProfile by profileRepository.observeProfile().collectAsState(initial = null)

    var fullName by remember(savedProfile) { mutableStateOf(savedProfile?.fullName ?: "") }
    var age by remember(savedProfile) { mutableStateOf(savedProfile?.age ?: "") }
    var occupation by remember(savedProfile) { mutableStateOf(savedProfile?.occupation ?: "") }
    var country by remember(savedProfile) { mutableStateOf(savedProfile?.country ?: "") }
    var saveMessage by remember { mutableStateOf("") }

    var notifGranted by remember { mutableStateOf(PermissionManager.hasNotificationPermission(context)) }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> notifGranted = granted }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("AI Survey Agent — Phase 03", style = MaterialTheme.typography.headlineSmall)
        Text("Encrypted SQLCipher Profile + Core", style = MaterialTheme.typography.bodyMedium)
        Text("Agent State: $agentState", style = MaterialTheme.typography.titleMedium)

        HorizontalDivider()

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = {
                if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    AgentForegroundService.startService(context)
                }
            }) {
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

        Text("Encrypted User Profile", style = MaterialTheme.typography.titleMedium)

        OutlinedTextField(
            value = fullName,
            onValueChange = { fullName = it },
            label = { Text("Full Name") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = age,
            onValueChange = { age = it },
            label = { Text("Age") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = occupation,
            onValueChange = { occupation = it },
            label = { Text("Occupation") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = country,
            onValueChange = { country = it },
            label = { Text("Country") },
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                scope.launch {
                    profileRepository.saveProfile(
                        UserProfile(
                            fullName = fullName.trim(),
                            age = age.trim(),
                            occupation = occupation.trim(),
                            country = country.trim()
                        )
                    )
                    saveMessage = "Saved to SQLCipher Encrypted DB!"
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Encrypted Profile")
        }

        if (saveMessage.isNotEmpty()) {
            Text(saveMessage, color = MaterialTheme.colorScheme.primary)
        }
    }
}
