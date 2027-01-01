package com.aisurveyagent

import com.aisurveyagent.core.accessibility.ScreenEventDebouncer
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase20DebouncerTest {

    @Test
    fun debouncer_suppressesDuplicatesAndRespectsCooldown() {
        val debouncer = ScreenEventDebouncer()

        // First valid event passes
        assertTrue(debouncer.shouldProcess("com.android.chrome", "What is your age?", nowMillis = 1000L))

        // Exact duplicate is suppressed even after cooldown
        assertFalse(debouncer.shouldProcess("com.android.chrome", "What is your age?", nowMillis = 5000L))

        // Different text within 800ms cooldown is suppressed
        assertFalse(debouncer.shouldProcess("com.android.chrome", "What is your country?", nowMillis = 1500L))

        // Different text after cooldown passes
        assertTrue(debouncer.shouldProcess("com.android.chrome", "What is your country?", nowMillis = 2000L))
    }
}
