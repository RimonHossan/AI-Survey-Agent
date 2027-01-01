package com.aisurveyagent

import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.agent.AttentionCheckDetector
import com.aisurveyagent.core.agent.QuestionType
import com.aisurveyagent.core.agent.QuestionTypeClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase19ClassifierAndPresetsTest {

    @Test
    fun classifier_identifiesQuestionCategoriesAccurately() {
        val classifier = QuestionTypeClassifier(AttentionCheckDetector())

        assertEquals(
            QuestionType.ATTENTION_CHECK,
            classifier.classify("To show you are paying attention, select Agree.")
        )
        assertEquals(
            QuestionType.DEMOGRAPHIC,
            classifier.classify("What is your current occupation?")
        )
        assertEquals(
            QuestionType.RATING_SCALE,
            classifier.classify("How satisfied are you with our mobile app?")
        )
        assertEquals(
            QuestionType.YES_NO,
            classifier.classify("Do you shop online weekly?")
        )
        assertEquals(
            QuestionType.OPEN_ENDED,
            classifier.classify("What feature would improve your experience?")
        )
    }

    @Test
    fun allowlist_addsPopularSurveyPresets() {
        val allowlist = SurveyAppAllowlist()
        val added = allowlist.addPopularSurveyPresets()
        assertTrue(added >= 5)
        assertTrue(allowlist.isAllowed("com.attapoll.app"))
        assertTrue(allowlist.isAllowed("com.surveyjunkie.app"))
    }
}
