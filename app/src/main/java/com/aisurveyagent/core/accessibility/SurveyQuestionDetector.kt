package com.aisurveyagent.core.accessibility

import com.aisurveyagent.core.agent.AttentionCheckDetector
import javax.inject.Inject
import javax.inject.Singleton

data class DetectedSurveyQuestion(
    val packageName: String,
    val questionText: String
)

@Singleton
class SurveyQuestionDetector @Inject constructor(
    private val attentionCheckDetector: AttentionCheckDetector
) {
    constructor() : this(AttentionCheckDetector())

    private val surveyKeywords = listOf(
        "what is your", "how old", "occupation", "country",
        "how satisfied", "rate your", "select one", "which of the following",
        "do you", "would you", "please describe"
    )

    private val trapHeaderOnly = setOf("attention check", "quality check", "quality control")

    fun detect(snapshot: ScreenSnapshot): DetectedSurveyQuestion? {
        val normalizedFull = attentionCheckDetector.normalize(snapshot.extractedText)
        if (normalizedFull.isBlank() || normalizedFull.equals("No screen captured yet", ignoreCase = true)) {
            return null
        }

        val segments = snapshot.extractedText
            .split("|", "\n")
            .map { attentionCheckDetector.normalize(it) }
            .filter { it.length >= 8 }

        if (segments.isEmpty()) return null

        // Prefer a substantive attention-check instruction over a bare "Attention Check" header
        val detailedTrap = segments.firstOrNull { seg ->
            val lower = seg.lowercase()
            attentionCheckDetector.isAttentionCheck(seg) && lower !in trapHeaderOnly
        }
        if (detailedTrap != null) {
            return DetectedSurveyQuestion(
                packageName = snapshot.packageName,
                questionText = detailedTrap
            )
        }

        val match = segments.firstOrNull { seg ->
            val lower = seg.lowercase()
            seg.endsWith("?") ||
                surveyKeywords.any { lower.contains(it) } ||
                attentionCheckDetector.isAttentionCheck(seg)
        } ?: return null

        return DetectedSurveyQuestion(
            packageName = snapshot.packageName,
            questionText = match
        )
    }
}
