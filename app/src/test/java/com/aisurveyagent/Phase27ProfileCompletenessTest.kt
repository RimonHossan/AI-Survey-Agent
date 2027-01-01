package com.aisurveyagent

import com.aisurveyagent.core.agent.ProfileCompletenessEvaluator
import com.aisurveyagent.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase27ProfileCompletenessTest {

    @Test
    fun evaluator_calculatesPercentageAndMissingFields() {
        val partial = ProfileCompletenessEvaluator.evaluate(
            UserProfile(fullName = "Rimon", age = "", occupation = "Senior Manager", country = "")
        )
        assertEquals(2, partial.filledFields)
        assertEquals(50, partial.percent)
        assertEquals(listOf("Age", "Country"), partial.missingFields)

        val full = ProfileCompletenessEvaluator.evaluate(
            UserProfile(fullName = "Rimon", age = "32", occupation = "Senior Manager", country = "Bangladesh")
        )
        assertEquals(100, full.percent)
        assertTrue(full.missingFields.isEmpty())
    }
}
