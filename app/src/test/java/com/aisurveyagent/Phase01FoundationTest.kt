package com.aisurveyagent

import org.junit.Assert.assertEquals
import org.junit.Test

class Phase01FoundationTest {
    @Test
    fun appVersionName_isAlpha() {
        assertEquals("0.1.0-alpha", BuildConfig.VERSION_NAME)
    }
}
