package com.aisurveyagent

import com.aisurveyagent.core.accessibility.AutoFillCommandObservationPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase63PausedCommandWindowAccessTest {
    @Test
    fun queuedCommandCannotReadWindowWhilePaused() {
        assertFalse(
            AutoFillCommandObservationPolicy.shouldReadActiveWindow(
                isPaused = true,
                emergencyStopped = false
            )
        )
    }

    @Test
    fun queuedCommandCannotReadWindowDuringEmergencyStop() {
        assertFalse(
            AutoFillCommandObservationPolicy.shouldReadActiveWindow(
                isPaused = false,
                emergencyStopped = true
            )
        )
    }

    @Test
    fun queuedCommandCannotReadWindowWhenBothControlsAreActive() {
        assertFalse(
            AutoFillCommandObservationPolicy.shouldReadActiveWindow(
                isPaused = true,
                emergencyStopped = true
            )
        )
    }

    @Test
    fun windowReadIsAllowedOnlyInNormalRunningState() {
        assertTrue(
            AutoFillCommandObservationPolicy.shouldReadActiveWindow(
                isPaused = false,
                emergencyStopped = false
            )
        )
    }
}
