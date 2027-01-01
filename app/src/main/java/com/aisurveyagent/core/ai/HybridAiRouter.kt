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
        const val MODEL_PREF = "gemini_model_name"
        const val TONE_PREF = "gemini_answer_tone"
        const val MODEL_FLASH = "gemini-2.5-flash"
        const val MODEL_PRO = "gemini-2.5-pro"
        const val TONE_CONCISE = "CONCISE"
        const val TONE_DETAILED = "DETAILED"
        const val TONE_PROFESSIONAL = "PROFESSIONAL"
    }

    fun saveApiKey(apiKey: String) {
        secureStorage.putString(API_KEY_PREF, apiKey.trim())
    }

    fun hasApiKey(): Boolean = !secureStorage.getString(API_KEY_PREF).isNullOrBlank()

    fun getSelectedModel(): String {
        return secureStorage.getString(MODEL_PREF)?.takeIf { it.isNotBlank() } ?: MODEL_FLASH
    }

    fun setSelectedModel(modelName: String) {
        if (modelName == MODEL_FLASH || modelName == MODEL_PRO) {
            secureStorage.putString(MODEL_PREF, modelName)
        }
    }

    fun getAnswerTone(): String {
        return secureStorage.getString(TONE_PREF)?.takeIf { it.isNotBlank() } ?: TONE_CONCISE
    }

    fun setAnswerTone(tone: String) {
        if (tone in listOf(TONE_CONCISE, TONE_DETAILED, TONE_PROFESSIONAL)) {
            secureStorage.putString(TONE_PREF, tone)
        }
    }

    fun buildToneInstruction(tone: String): String {
        return when (tone) {
            TONE_DETAILED -> "Answer this survey question clearly in 2-3 helpful sentences"
            TONE_PROFESSIONAL -> "Answer this survey question in a formal, professional tone in 1-2 sentences"
            else -> "Answer this survey question concisely in 1 sentence"
        }
    }

    private fun estimatedCallCost(modelName: String): Double {
        return if (modelName == MODEL_PRO) 0.0025 else 0.0005
    }

    suspend fun answerQuestion(question: String, profile: UserProfile?): AiRouteResult {
        val safeQuestion = piiRedactor.redact(question)
        val apiKey = secureStorage.getString(API_KEY_PREF)
        val model = getSelectedModel()
        val callCost = estimatedCallCost(model)

        if (!apiKey.isNullOrBlank() && budgetGuardrail.canSpend(callCost)) {
            val cloudAnswer = callGeminiCloud(apiKey, model, safeQuestion, profile)
            if (cloudAnswer != null) {
                budgetGuardrail.recordSpend(callCost)
                return AiRouteResult(
                    answer = cloudAnswer,
                    source = "CLOUD_${model.uppercase()}",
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
        model: String,
        safeQuestion: String,
        profile: UserProfile?
    ): String? = withContext(Dispatchers.IO) {
        try {
            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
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

            val toneInstruction = buildToneInstruction(getAnswerTone())
            val promptText = "$profileContext $toneInstruction: $safeQuestion"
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
