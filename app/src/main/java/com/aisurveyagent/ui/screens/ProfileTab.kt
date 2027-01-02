package com.aisurveyagent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.aisurveyagent.core.agent.ProfileCompletenessEvaluator
import com.aisurveyagent.domain.model.UserProfile
import com.aisurveyagent.domain.repository.UserProfileRepository
import kotlinx.coroutines.launch

@Composable
fun ProfileTab(profileRepository: UserProfileRepository) {
    val scope = rememberCoroutineScope()
    val savedProfile by profileRepository.observeProfile().collectAsState(initial = null)

    var fullName by rememberSaveable(savedProfile) { mutableStateOf(savedProfile?.fullName ?: "") }
    var age by rememberSaveable(savedProfile) { mutableStateOf(savedProfile?.age ?: "") }
    var occupation by rememberSaveable(savedProfile) { mutableStateOf(savedProfile?.occupation ?: "") }
    var country by rememberSaveable(savedProfile) { mutableStateOf(savedProfile?.country ?: "") }
    var saveMessage by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Encrypted User Profile (SQLCipher)", style = MaterialTheme.typography.titleMedium)

        val completeness = ProfileCompletenessEvaluator.evaluate(
            UserProfile(fullName = fullName, age = age, occupation = occupation, country = country)
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            val summary = if (completeness.missingFields.isEmpty()) {
                "✅ Profile Complete (100%)"
            } else {
                "Profile ${completeness.percent}% • Missing: ${completeness.missingFields.joinToString(", ")}"
            }
            Text(
                text = summary,
                modifier = Modifier.padding(12.dp),
                style = MaterialTheme.typography.labelLarge
            )
        }

        OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = age, onValueChange = { age = it }, label = { Text("Age") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = occupation, onValueChange = { occupation = it }, label = { Text("Occupation") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, modifier = Modifier.fillMaxWidth())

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
                    saveMessage = "Saved to Encrypted DB!"
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Save Encrypted Profile") }

        if (saveMessage.isNotEmpty()) {
            Text(saveMessage, color = MaterialTheme.colorScheme.primary)
        }
    }
}
