package com.aisurveyagent

import com.aisurveyagent.core.accessibility.ScreenSnapshot
import com.aisurveyagent.core.accessibility.SurveyQuestionDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Phase06PipelineTest {

    @Test
    fun detector_extractsSurveyQuestionFromScreenNoise() {
        val detector = SurveyQuestionDetector()
        val snapshot = ScreenSnapshot(
            packageName = "com.example.survey",
            extractedText = "Back | Menu | What is your current occupation? | Submit"
        )
        val detected = detector.detect(snapshot)
        assertEquals("What is your current occupation?", detected?.questionText)
    }

    @Test
    fun detector_ignoresNonSurveyScreen() {
        val detector = SurveyQuestionDetector()
        val snapshot = ScreenSnapshot(
            packageName = "com.example.settings",
            extractedText = "Wi-Fi | Bluetooth | Display | Battery"
        )
        assertNull(detector.detect(snapshot))
    }
}
