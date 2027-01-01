package com.aisurveyagent

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.aisurveyagent.core.accessibility.OptionMatcher
import com.aisurveyagent.core.ai.PiiRedactor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Phase33InstrumentationTest {

    @Test
    fun appContext_andCriticalHelpersWorkOnAndroidRuntime() {
        val appContext = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("com.aisurveyagent", appContext.packageName)

        assertTrue(OptionMatcher.isSafeMatch("No", "no"))
        assertFalse(OptionMatcher.isSafeMatch("None", "No"))

        val redacted = PiiRedactor().redact("Email: test@example.com, NID: 1234567890")
        assertTrue(redacted.contains("[REDACTED_EMAIL]"))
        assertTrue(redacted.contains("[REDACTED_GOV_ID]"))
    }
}
