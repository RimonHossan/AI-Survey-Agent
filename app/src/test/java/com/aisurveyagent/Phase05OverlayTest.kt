package com.aisurveyagent

import com.aisurveyagent.core.overlay.OverlayAction
import com.aisurveyagent.core.overlay.OverlayActionBus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase05OverlayTest {
    @Test
    fun overlayActionBus_tracksPauseAndResume() {
        val bus = OverlayActionBus()
        assertFalse(bus.isPaused.value)

        bus.emit(OverlayAction.PAUSED)
        assertTrue(bus.isPaused.value)
        assertEquals(OverlayAction.PAUSED, bus.lastAction.value)

        bus.emit(OverlayAction.RESUMED)
        assertFalse(bus.isPaused.value)
    }
}
