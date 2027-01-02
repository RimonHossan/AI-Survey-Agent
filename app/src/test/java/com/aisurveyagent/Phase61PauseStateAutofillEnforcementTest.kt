package com.aisurveyagent

import com.aisurveyagent.core.accessibility.AutoFillCommand
import com.aisurveyagent.core.accessibility.AutoFillCommandBus
import com.aisurveyagent.core.accessibility.AutoFillExecutionPolicy
import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.overlay.OverlayAction
import com.aisurveyagent.core.overlay.OverlayActionBus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase61PauseStateAutofillEnforcementTest {
    @Test
    fun commandDispatchIsRejectedWhilePaused() {
        val overlay = OverlayActionBus()
        val bus = AutoFillCommandBus(overlay)
        overlay.emit(OverlayAction.PAUSED)
        assertFalse(bus.dispatch("Answer", "com.demo.survey", targetWindowId = 1))
    }

    @Test
    fun commandDispatchResumesAfterExplicitResume() {
        val overlay = OverlayActionBus()
        val bus = AutoFillCommandBus(overlay)
        overlay.emit(OverlayAction.PAUSED)
        assertFalse(bus.dispatch("Answer", "com.demo.survey", targetWindowId = 1))
        overlay.emit(OverlayAction.RESUMED)
        assertTrue(bus.dispatch("Answer", "com.demo.survey", targetWindowId = 1))
    }

    @Test
    fun queuedCommandIsRejectedByExecutionPolicyAfterPause() {
        val overlay = OverlayActionBus()
        val policy = AutoFillExecutionPolicy(SurveyAppAllowlist(), overlay)
        val command = AutoFillCommand("Answer", "com.demo.survey", 7, 1_000L)
        overlay.emit(OverlayAction.PAUSED)
        assertFalse(policy.canExecute(command, "com.demo.survey", 7, 1_000L, false))
    }

    @Test
    fun validCommandCanExecuteWhenNotPaused() {
        val overlay = OverlayActionBus()
        val policy = AutoFillExecutionPolicy(SurveyAppAllowlist(), overlay)
        val command = AutoFillCommand("Answer", "com.demo.survey", 7, 1_000L)
        assertTrue(policy.canExecute(command, "com.demo.survey", 7, 1_000L, false))
    }
}
