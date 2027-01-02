package com.aisurveyagent

import com.aisurveyagent.core.accessibility.AccessibilityObservationPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase62PauseScreenObservationTest {
    @Test
    fun screenObservationIsDisabledWhilePaused() {
        assertFalse(
            AccessibilityObservationPolicy.shouldObserve(
                isPaused = true,
                emergencyStopped = false
            )
        )
    }

    @Test
    fun screenObservationIsDisabledDuringEmergencyStop() {
        assertFalse(
            AccessibilityObservationPolicy.shouldObserve(
                isPaused = false,
                emergencyStopped = true
            )
        )
    }

    @Test
    fun screenObservationIsAllowedOnlyWhenNotPausedOrStopped() {
        assertTrue(
            AccessibilityObservationPolicy.shouldObserve(
                isPaused = false,
                emergencyStopped = false
            )
        )
    }

    @Test
    fun pauseAndEmergencyStopBothKeepObservationDisabled() {
        assertFalse(
            AccessibilityObservationPolicy.shouldObserve(
                isPaused = true,
                emergencyStopped = true
            )
        )
    }
}
