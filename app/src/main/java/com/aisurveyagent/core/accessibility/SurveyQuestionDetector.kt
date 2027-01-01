package com.aisurveyagent.core.accessibility

import javax.inject.Inject
import javax.inject.Singleton

data class DetectedSurveyQuestion(
    val packageName: String,
    val questionText: String
)

@Singleton
class SurveyQuestionDetector @Inject constructor() {

    private val surveyKeywords = listOf(
        "what is your", "how old", "occupation", "country",
        "how satisfied", "rate your", "select one", "which of the following",
        "do you", "would you", "please describe"
    )

    fun detect(snapshot: ScreenSnapshot): DetectedSurveyQuestion? {
        if (snapshot.extractedText.isBlank() || snapshot.extractedText == "No screen captured yet") {
            return null
        }

        val segments = snapshot.extractedText
            .split("|", "\n")
            .map { it.trim() }
            .filter { it.length >= 8 }

        val match = segments.firstOrNull { seg ->
            val lower = seg.lowercase()
            seg.endsWith("?") || surveyKeywords.any { lower.contains(it) }
        } ?: return null

        return DetectedSurveyQuestion(
            packageName = snapshot.packageName,
            questionText = match
        )
    }
}
