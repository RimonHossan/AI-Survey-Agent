package com.aisurveyagent

import org.junit.Assert.assertTrue
import org.junit.Test

class Phase01FoundationTest {

    @Test
    fun appVersionName_isValidSemanticVersion() {
        val version = BuildConfig.VERSION_NAME
        assertTrue(
            "Expected semantic version like 3.3.0, got: $version",
            Regex("^\\d+\\.\\d+\\.\\d+.*").matches(version)
        )
    }
}
