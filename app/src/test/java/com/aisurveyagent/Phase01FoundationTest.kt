package com.aisurveyagent

import org.junit.Assert.assertTrue
import org.junit.Test

class Phase01FoundationTest {
    @Test
    fun appVersionName_isAlpha() {
        assertTrue(BuildConfig.VERSION_NAME.endsWith("-alpha"))
    }
}
