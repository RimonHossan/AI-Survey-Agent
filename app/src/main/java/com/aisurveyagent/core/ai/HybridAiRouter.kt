package com.aisurveyagent.core.ai

import com.aisurveyagent.core.security.SecureStorage
import com.aisurveyagent.domain.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

data class AiRouteResult(
    val answer: String,
    val source: String,
    val redactedPrompt: String
)

@Singleton
class HybridAiRouter @Inject constructor(
    private val piiRedactor: PiiRedactor,
    private val budgetGuardrail: BudgetGuardrail,
    private val secureStorage: SecureStorage
) {
    companion object {
        const val API_KEY_PREF = "gemini_api_key"
        private const val ESTIMATED_CALL_COST_USD = 0.0005
    }

    fun saveApiKey(apiKey: String) {
        secureStorage.putString(API_KEY_PREF, apiKey.trim())
    }

    fun hasApiKey(): Boolean = !secureStorage.getString(API_KEY_PREF).isNullOrBlank()

    suspend fun answerQuestion(question: String, profile: UserProfile?): AiRouteResult {
        val safeQuestion = piiRedactor.redact(question)
        val apiKey = secureStorage.getString(API_KEY_PREF)

        if (!apiKey.isNullOrBlank() && budgetGuardrail.canSpend(ESTIMATED_CALL_COST_USD)) {
            val cloudAnswer = callGeminiCloud(apiKey, safeQuestion, profile)
            if (cloudAnswer != null) {
                budgetGuardrail.recordSpend(ESTIMATED_CALL_COST_USD)
                return AiRouteResult(
                    answer = cloudAnswer,
                    source = "CLOUD_GEMINI",
                    redactedPrompt = safeQuestion
                )
            }
        }

        val localAnswer = generateLocalFallback(safeQuestion, profile)
        return AiRouteResult(
            answer = localAnswer,
            source = "LOCAL_FALLBACK",
            redactedPrompt = safeQuestion
        )
    }

    private suspend fun callGeminiCloud(
        apiKey: String,
        safeQuestion: String,
        profile: UserProfile?
    ): String? = withContext(Dispatchers.IO) {
        try {
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                connectTimeout = 10000
                readTimeout = 15000
                doOutput = true
            }

            val profileContext = if (profile != null) {
                "User Profile: Age=${profile.age}, Occupation=${profile.occupation}, Country=${profile.country}."
            } else {
                "User Profile: Not provided."
            }

            val promptText = "$profileContext Answer this survey question concisely in 1 sentence: $safeQuestion"
            val body = JSONObject().put(
                "contents",
                JSONArray().put(
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", promptText))
                    )
                )
            )

            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            if (conn.responseCode in 200..299) {
                val responseText = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(responseText)
                json.getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
                    .trim()
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }

    fun generateLocalFallback(safeQuestion: String, profile: UserProfile?): String {
        val q = safeQuestion.lowercase()
        return when {
            q.contains("occupation") || q.contains("job") || q.contains("work") ->
                profile?.occupation?.takeIf { it.isNotBlank() } ?: "Not specified"
            q.contains("age") || q.contains("old") ->
                profile?.age?.takeIf { it.isNotBlank() } ?: "Not specified"
            q.contains("country") || q.contains("live") ->
                profile?.country?.takeIf { it.isNotBlank() } ?: "Not specified"
            q.contains("name") ->
                profile?.fullName?.takeIf { it.isNotBlank() } ?: "Not specified"
            else -> "Local fallback ready (Configure Gemini API Key for open-ended answers)."
        }
    }
}
