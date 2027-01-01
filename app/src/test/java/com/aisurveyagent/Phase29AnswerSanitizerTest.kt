package com.aisurveyagent

import com.aisurveyagent.core.agent.AnswerSanitizer
import com.aisurveyagent.core.agent.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase29AnswerSanitizerTest {

    @Test
    fun sanitizer_removesBoilerplateAndOuterQuotes() {
        val raw = "Sure, Here is the answer: \"I shop online twice a week.\""
        assertEquals("I shop online twice a week.", AnswerSanitizer.sanitize(raw))
    }

    @Test
    fun qualityNote_flagsShortOpenEndedAndLongAnswers() {
        val shortNote = AnswerSanitizer.evaluateQualityNote("Good", QuestionType.OPEN_ENDED)
        assertTrue(shortNote.contains("Short"))

        val yesNoNote = AnswerSanitizer.evaluateQualityNote("Yes", QuestionType.YES_NO)
        assertEquals("", yesNoNote)

        val longNote = AnswerSanitizer.evaluateQualityNote("a".repeat(320), QuestionType.OPEN_ENDED)
        assertTrue(longNote.contains("Long"))
    }
}
