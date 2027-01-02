package com.aisurveyagent.core.accessibility

/** In-memory accessibility metadata for a visible survey control. */
data class AccessibleSurveyElement(
    val text: String = "",
    val contentDescription: String = "",
    val hintText: String = "",
    val className: String = "",
    val viewIdResourceName: String = "",
    val isEditable: Boolean = false,
    val isCheckable: Boolean = false,
    val isClickable: Boolean = false,
    val isScrollable: Boolean = false
) {
    val accessibleLabel: String
        get() = sequenceOf(text, contentDescription, hintText)
            .map { it.trim() }.firstOrNull { it.isNotEmpty() }.orEmpty()
}

enum class SurveyControlKind {
    TEXT_INPUT, SINGLE_CHOICE, MULTIPLE_CHOICE, DROPDOWN,
    RATING_OR_SLIDER, NAVIGATION, UNKNOWN
}

data class SurveyFormControl(
    val kind: SurveyControlKind,
    val label: String,
    val resourceId: String,
    val confidence: ControlDetectionConfidence
)

enum class ControlDetectionConfidence { HIGH, MEDIUM, LOW }

data class SurveyFormAnalysis(
    val controls: List<SurveyFormControl>,
    val detectedKinds: Set<SurveyControlKind>,
    val hasUnsupportedControls: Boolean
)

/** Read-only provider-neutral analyzer. It never fills, selects, clicks, or submits. */
class SurveyFormCompatibilityAnalyzer {

    fun analyze(elements: List<AccessibleSurveyElement>): SurveyFormAnalysis {
        val controls = elements.asSequence()
            .mapNotNull(::classify)
            .distinctBy { listOf(it.kind.name, it.label.lowercase(), it.resourceId) }
            .take(MAX_CONTROLS)
            .toList()
        return SurveyFormAnalysis(
            controls = controls,
            detectedKinds = controls.mapTo(linkedSetOf()) { it.kind },
            hasUnsupportedControls = controls.any { it.kind == SurveyControlKind.UNKNOWN }
        )
    }

    private fun classify(element: AccessibleSurveyElement): SurveyFormControl? {
        val className = element.className.lowercase()
        val label = element.accessibleLabel
        val resourceId = element.viewIdResourceName
        val idAndLabel = "$resourceId $label".lowercase()
        val kind = when {
            element.isEditable || className.contains("edittext") ||
                className.contains("textfield") || className.contains("autocomplete") ->
                SurveyControlKind.TEXT_INPUT
            className.contains("spinner") || className.contains("dropdown") ||
                idAndLabel.contains("dropdown") || idAndLabel.contains("select-menu") ->
                SurveyControlKind.DROPDOWN
            className.contains("ratingbar") || className.contains("seekbar") ||
                className.contains("slider") || idAndLabel.contains("rating") ||
                idAndLabel.contains("likert") -> SurveyControlKind.RATING_OR_SLIDER
            className.contains("checkbox") -> SurveyControlKind.MULTIPLE_CHOICE
            className.contains("radiobutton") -> SurveyControlKind.SINGLE_CHOICE
            element.isCheckable -> SurveyControlKind.SINGLE_CHOICE
            element.isClickable && isNavigationLabel(label) -> SurveyControlKind.NAVIGATION
            element.isScrollable && label.isBlank() -> return null
            element.isClickable && label.isNotBlank() -> SurveyControlKind.UNKNOWN
            else -> return null
        }
        val confidence = when {
            kind == SurveyControlKind.UNKNOWN -> ControlDetectionConfidence.LOW
            kind == SurveyControlKind.TEXT_INPUT || kind == SurveyControlKind.DROPDOWN ||
                kind == SurveyControlKind.MULTIPLE_CHOICE || kind == SurveyControlKind.SINGLE_CHOICE ->
                ControlDetectionConfidence.HIGH
            resourceId.isNotBlank() -> ControlDetectionConfidence.HIGH
            else -> ControlDetectionConfidence.MEDIUM
        }
        return SurveyFormControl(kind, label.take(MAX_LABEL_LENGTH), resourceId, confidence)
    }

    private fun isNavigationLabel(label: String): Boolean =
        label.trim().lowercase().removeSuffix(">") in NAVIGATION_LABELS

    private companion object {
        const val MAX_CONTROLS = 80
        const val MAX_LABEL_LENGTH = 160
        val NAVIGATION_LABELS = setOf(
            "next", "continue", "back", "previous", "submit", "finish", "save", "done",
            "পরবর্তী", "চালিয়ে যান", "পিছনে", "জমা দিন"
        )
    }
}
