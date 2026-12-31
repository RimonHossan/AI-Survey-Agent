package com.aisurveyagent

import com.aisurveyagent.domain.model.UserProfile
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase03DomainTest {
    @Test
    fun userProfile_isCompleteChecksRequiredFields() {
        val incomplete = UserProfile(fullName = "Rimon", age = "", occupation = "Developer")
        assertFalse(incomplete.isComplete())

        val complete = UserProfile(fullName = "Rimon", age = "24", occupation = "Developer")
        assertTrue(complete.isComplete())
    }
}
