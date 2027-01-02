package com.aisurveyagent

import com.aisurveyagent.core.accessibility.ScreenSnapshot
import com.aisurveyagent.core.accessibility.SurveyQuestionDetector
import com.aisurveyagent.core.agent.AttentionCheckDetector
import com.aisurveyagent.core.agent.QuestionType
import com.aisurveyagent.core.agent.QuestionTypeClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase41SurveyQuestionDetectorTest {

    private val attentionCheckDetector = AttentionCheckDetector()
    private val detector = SurveyQuestionDetector(attentionCheckDetector)
    private val classifier = QuestionTypeClassifier(attentionCheckDetector)

    @Test
    fun rm06_detectsExactPhase40SimulateTrapInputAndClassifiesAsAttentionCheck() {
        val snapshot = ScreenSnapshot(
            packageName = "com.demo.survey",
            extractedText = "Attention Check | To show you are paying attention, please select Strongly Agree."
        )
        val detected = detector.detect(snapshot)
        assertNotNull(detected)
        assertEquals(
            "To show you are paying attention, please select Strongly Agree.",
            detected!!.questionText
        )
        assertEquals(QuestionType.ATTENTION_CHECK, classifier.classify(detected.questionText))
    }

    @Test
    fun rm06_detectsSupportedAttentionCheckPatterns() {
        val validTraps = listOf(
            "Please select Strongly Agree.",
            "To show you are paying attention, select Strongly Agree.",
            "Attention Check: Select option 3.",
            "For quality control, choose Disagree.",
            "Please select the option indicated in this instruction."
        )
        validTraps.forEach { trap ->
            val detected = detector.detect(ScreenSnapshot("com.demo.survey", trap))
            assertNotNull("Expected trap to be detected: $trap", detected)
            assertTrue(
                "Expected trap to be classified as attention check: $trap",
                attentionCheckDetector.isAttentionCheck(detected!!.questionText)
            )
        }
    }

    @Test
    fun rm06_handlesNormalizationWhitespaceCasePunctuationAndUnicode() {
        val noisy = ScreenSnapshot(
            packageName = "com.demo.survey",
            extractedText = "  ATTENTION   CHECK \n  TO   SHOW YOU\u2019RE  PAYING   ATTENTION,   PLEASE  SELECT  STRONGLY  AGREE.  "
        )
        val detected = detector.detect(noisy)
        assertNotNull(detected)
        assertEquals(
            "TO SHOW YOU'RE PAYING ATTENTION, PLEASE SELECT STRONGLY AGREE.",
            detected!!.questionText
        )
        assertEquals(QuestionType.ATTENTION_CHECK, classifier.classify(detected.questionText))
    }

    @Test
    fun rm06_preservesOrdinarySurveyQuestionsWithoutMisclassifyingAsTrap() {
        val ordinary = listOf(
            "What is your current occupation?",
            "How satisfied are you with our mobile app?",
            "Do you use online shopping weekly?"
        )
        ordinary.forEach { q ->
            val detected = detector.detect(ScreenSnapshot("com.demo.survey", q))
            assertNotNull("Expected ordinary question to be detected: $q", detected)
            assertFalse(
                "Ordinary question must not be flagged as attention check: $q",
                attentionCheckDetector.isAttentionCheck(detected!!.questionText)
            )
        }
    }

    @Test
    fun rm06_preventsFalsePositivesOnRegularInstructionsAndUnrelatedText() {
        val nonTraps = listOf(
            "Please select your preferred language.",
            "Choose a strong password to continue.",
            "Tap Next to submit your profile.",
            "Welcome back to the dashboard.",
            "Please choose a shipping address."
        )
        nonTraps.forEach { text ->
            assertFalse(
                "Regular instruction must not be flagged as attention check: $text",
                attentionCheckDetector.isAttentionCheck(text)
            )
            assertNull(
                "Non-survey instruction should not be detected as a survey question: $text",
                detector.detect(ScreenSnapshot("com.demo.survey", text))
            )
        }
    }

    @Test
    fun rm06_returnsNullForEmptyBlankAndDefaultPlaceholderInputs() {
        assertNull(detector.detect(ScreenSnapshot("com.demo.survey", "")))
        assertNull(detector.detect(ScreenSnapshot("com.demo.survey", "   \n\t  ")))
        assertNull(detector.detect(ScreenSnapshot("com.demo.survey", "No screen captured yet")))
        assertNull(detector.detect(ScreenSnapshot("com.demo.survey", "Short")))
    }
}
