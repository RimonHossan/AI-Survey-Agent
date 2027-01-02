package com.aisurveyagent

import com.aisurveyagent.core.accessibility.AutoFillCommandBus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase08AutoFillTest {
    @Test
    fun autoFillCommandBus_rejectsBlankAndAcceptsValidAnswer() {
        val bus = AutoFillCommandBus()
        assertFalse(bus.dispatch("   ", "com.attapoll.app"))
        assertTrue(bus.dispatch("Senior Manager (Software Developer)", "com.attapoll.app", targetWindowId = 0))
    }
}
