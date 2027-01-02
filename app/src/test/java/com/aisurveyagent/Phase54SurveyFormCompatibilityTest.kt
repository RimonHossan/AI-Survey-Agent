package com.aisurveyagent

import com.aisurveyagent.core.accessibility.AccessibleSurveyElement
import com.aisurveyagent.core.accessibility.ControlDetectionConfidence
import com.aisurveyagent.core.accessibility.SurveyControlKind
import com.aisurveyagent.core.accessibility.SurveyFormCompatibilityAnalyzer
import com.aisurveyagent.core.accessibility.ScreenSnapshot
import com.aisurveyagent.core.accessibility.SurveyQuestionDetector
import com.aisurveyagent.core.agent.AttentionCheckDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase54SurveyFormCompatibilityTest {
    private val analyzer = SurveyFormCompatibilityAnalyzer()

    @Test
    fun detectsCommonNativeSurveyControlsFromAccessibilitySemantics() {
        val result = analyzer.analyze(listOf(
            AccessibleSurveyElement(text = "Your feedback", className = "android.widget.EditText", isEditable = true),
            AccessibleSurveyElement(text = "Option A", className = "android.widget.RadioButton", isCheckable = true),
            AccessibleSurveyElement(text = "Option B", className = "android.widget.CheckBox", isCheckable = true),
            AccessibleSurveyElement(text = "Frequency", className = "android.widget.Spinner"),
            AccessibleSurveyElement(text = "Satisfaction", viewIdResourceName = "survey_rating", className = "android.widget.SeekBar")
        ))
        assertEquals(setOf(
            SurveyControlKind.TEXT_INPUT, SurveyControlKind.SINGLE_CHOICE,
            SurveyControlKind.MULTIPLE_CHOICE, SurveyControlKind.DROPDOWN,
            SurveyControlKind.RATING_OR_SLIDER
        ), result.detectedKinds)
        assertFalse(result.hasUnsupportedControls)
    }

    @Test
    fun recognizesWebFormControlsUsingAccessibleHintsAndResourceIds() {
        val result = analyzer.analyze(listOf(
            AccessibleSurveyElement(hintText = "Enter your answer", className = "android.view.View", isEditable = true),
            AccessibleSurveyElement(text = "Choose a response", viewIdResourceName = "question_dropdown", isClickable = true),
            AccessibleSurveyElement(text = "Rate this service", viewIdResourceName = "likert_rating_1", isClickable = true),
            AccessibleSurveyElement(text = "Next", className = "android.widget.Button", isClickable = true)
        ))
        assertEquals(setOf(
            SurveyControlKind.TEXT_INPUT, SurveyControlKind.DROPDOWN,
            SurveyControlKind.RATING_OR_SLIDER, SurveyControlKind.NAVIGATION
        ), result.detectedKinds)
    }

    @Test
    fun unknownClickableControlsAreReportedInsteadOfGuessed() {
        val result = analyzer.analyze(listOf(
            AccessibleSurveyElement(text = "Continue with external provider", isClickable = true)
        ))
        assertTrue(result.hasUnsupportedControls)
        assertEquals(SurveyControlKind.UNKNOWN, result.controls.single().kind)
        assertEquals(ControlDetectionConfidence.LOW, result.controls.single().confidence)
    }

    @Test
    fun ignoresNonInteractiveContainersAndCapsControlOutput() {
        val result = analyzer.analyze(
            listOf(AccessibleSurveyElement(text = "Survey section", className = "android.view.View")) +
                List(100) { AccessibleSurveyElement(text = "Answer $it", className = "android.widget.EditText", isEditable = true) }
        )
        assertEquals(80, result.controls.size)
        assertEquals(setOf(SurveyControlKind.TEXT_INPUT), result.detectedKinds)
    }

    @Test
    fun doesNotInferControlFromUnlabelledScrollableContainer() {
        val result = analyzer.analyze(listOf(
            AccessibleSurveyElement(className = "android.webkit.WebView", isScrollable = true)
        ))
        assertTrue(result.controls.isEmpty())
        assertFalse(result.hasUnsupportedControls)
    }
    @Test
    fun detectedQuestionCarriesAccessibleFormAnalysis() {
        val detector = SurveyQuestionDetector(AttentionCheckDetector())
        val detected = detector.detect(ScreenSnapshot(
            packageName = "com.demo.survey",
            extractedText = "How satisfied are you with the service?",
            windowId = 7,
            accessibleElements = listOf(
                AccessibleSurveyElement(
                    text = "Very satisfied",
                    className = "android.widget.RadioButton",
                    isCheckable = true
                )
            )
        ))

        assertEquals(SurveyControlKind.SINGLE_CHOICE, detected?.formAnalysis?.controls?.single()?.kind)
    }

}
