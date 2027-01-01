package com.aisurveyagent.core.ai

import com.aisurveyagent.core.agent.QuestionType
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
        const val LANGUAGE_PREF = "gemini_answer_language"
        const val LANG_AUTO = "AUTO"
        const val LANG_ENGLISH = "ENGLISH"
        const val LANG_BENGALI = "BENGALI"
        const val CUSTOM_INSTRUCTION_PREF = "gemini_custom_instruction"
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

    fun getAnswerLanguage(): String {
        return secureStorage.getString(LANGUAGE_PREF)?.takeIf { it.isNotBlank() } ?: LANG_AUTO
    }

    fun setAnswerLanguage(lang: String) {
        if (lang in listOf(LANG_AUTO, LANG_ENGLISH, LANG_BENGALI)) {
            secureStorage.putString(LANGUAGE_PREF, lang)
        }
    }

    fun getCustomInstruction(): String {
        return secureStorage.getString(CUSTOM_INSTRUCTION_PREF)?.trim().orEmpty()
    }

    fun setCustomInstruction(instruction: String) {
        secureStorage.putString(CUSTOM_INSTRUCTION_PREF, instruction.trim().take(200))
    }

    fun buildFinalPrompt(
        profileContext: String,
        langInstruction: String,
        typeInstruction: String,
        customInstruction: String,
        safeQuestion: String
    ): String {
        val customPart = if (customInstruction.isNotBlank()) " Custom rule: $customInstruction." else ""
        return "$profileContext $langInstruction$customPart $typeInstruction: $safeQuestion"
    }

    fun buildLanguageInstruction(lang: String): String {
        return when (lang) {
            LANG_BENGALI -> "Write the answer in Bengali."
            LANG_ENGLISH -> "Write the answer in English."
            else -> "Match the language of the survey question."
        }
    }

    fun buildToneInstruction(tone: String): String {
        return when (tone) {
            TONE_DETAILED -> "Answer this survey question clearly in 2-3 helpful sentences"
            TONE_PROFESSIONAL -> "Answer this survey question in a formal, professional tone in 1-2 sentences"
            else -> "Answer this survey question concisely in 1 sentence"
        }
    }

    fun buildTypeInstruction(type: QuestionType, tone: String): String {
        return when (type) {
            QuestionType.YES_NO -> "Reply strictly with 'Yes' or 'No'"
            QuestionType.RATING_SCALE -> "Reply with a single concise rating label (e.g. Satisfied, Agree, or 4/5)"
            QuestionType.DEMOGRAPHIC -> "Reply with only the short factual demographic value"
            QuestionType.ATTENTION_CHECK -> "Follow the exact instruction in this attention check question"
            QuestionType.OPEN_ENDED -> buildToneInstruction(tone)
        }
    }

    private fun estimatedCallCost(modelName: String): Double {
        return if (modelName == MODEL_PRO) 0.0025 else 0.0005
    }

    suspend fun answerQuestion(
        question: String,
        profile: UserProfile?,
        questionType: QuestionType = QuestionType.OPEN_ENDED
    ): AiRouteResult {
        val safeQuestion = piiRedactor.redact(question)
        val apiKey = secureStorage.getString(API_KEY_PREF)
        val model = getSelectedModel()
        val callCost = estimatedCallCost(model)

        if (!apiKey.isNullOrBlank() && budgetGuardrail.canSpend(callCost)) {
            val cloudAnswer = callGeminiCloud(apiKey, model, safeQuestion, profile, questionType)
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
        profile: UserProfile?,
        questionType: QuestionType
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

            val instruction = buildTypeInstruction(questionType, getAnswerTone())
            val langInstruction = buildLanguageInstruction(getAnswerLanguage())
            val promptText = buildFinalPrompt(
                profileContext = profileContext,
                langInstruction = langInstruction,
                typeInstruction = instruction,
                customInstruction = getCustomInstruction(),
                safeQuestion = safeQuestion
            )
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
