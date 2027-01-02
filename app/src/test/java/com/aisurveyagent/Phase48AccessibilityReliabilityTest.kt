package com.aisurveyagent

import com.aisurveyagent.core.accessibility.AutoFillCommand
import com.aisurveyagent.core.accessibility.AutoFillExecutionPolicy
import com.aisurveyagent.core.accessibility.ScreenContextHolder
import com.aisurveyagent.core.accessibility.ScreenEventDebouncer
import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import com.aisurveyagent.core.overlay.OverlayActionBus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase48AccessibilityReliabilityTest {

    @Test
    fun commandMustMatchExactPackageAndWindow() {
        val command = AutoFillCommand("Approved answer", "com.attapoll.app", 42, 10_000L)
        assertTrue(command.isValidFor("com.attapoll.app", 42, 10_001L))
        assertFalse(command.isValidFor("com.attapoll.app", 43, 10_001L))
        assertFalse(command.isValidFor("com.android.chrome", 42, 10_001L))
    }

    @Test
    fun commandRejectsMissingWindowAndExpiredOrFutureTimestamp() {
        val missingWindow = AutoFillCommand("answer", "com.attapoll.app", -1, 10_000L)
        val validWindow = AutoFillCommand("answer", "com.attapoll.app", 42, 10_000L)
        assertFalse(missingWindow.isValidFor("com.attapoll.app", -1, 10_001L))
        assertFalse(validWindow.isValidFor("com.attapoll.app", 42, 25_001L))
        assertFalse(validWindow.isValidFor("com.attapoll.app", 42, 9_999L))
    }

    @Test
    fun executionPolicyBlocksEmergencyStopSensitiveAndDisallowedApps() {
        val policy = AutoFillExecutionPolicy(SurveyAppAllowlist(), OverlayActionBus())
        val command = AutoFillCommand("Approved answer", "com.android.chrome", 7, 10_000L)
        assertFalse(policy.canExecute(command, "com.android.chrome", 7, 10_001L, true))
        assertFalse(policy.canExecute(
            AutoFillCommand("Approved answer", "com.bkash.app", 7, 10_000L),
            "com.bkash.app", 7, 10_001L, false
        ))
        assertFalse(policy.canExecute(
            AutoFillCommand("Approved answer", "com.example.unknown", 7, 10_000L),
            "com.example.unknown", 7, 10_001L, false
        ))
    }

    @Test
    fun executionPolicyAllowsOnlyApprovedSurveyTarget() {
        val allowlist = SurveyAppAllowlist()
        val policy = AutoFillExecutionPolicy(allowlist, OverlayActionBus())
        val command = AutoFillCommand("Approved answer", "com.android.chrome", 7, 10_000L)
        assertTrue(policy.canExecute(command, "com.android.chrome", 7, 10_001L, false))
    }

    @Test
    fun packageTransitionBypassesPreviousPackageCooldown() {
        val debouncer = ScreenEventDebouncer()
        assertTrue(debouncer.shouldProcess("com.attapoll.app", "Question A", nowMillis = 1_000L))
        assertTrue(debouncer.shouldProcess("com.android.chrome", "Question B", nowMillis = 1_050L))
    }

    @Test
    fun windowTransitionBypassesPreviousWindowCooldown() {
        val debouncer = ScreenEventDebouncer()
        assertTrue(debouncer.shouldProcess("com.attapoll.app", "Question A", windowId = 1, nowMillis = 1_000L))
        assertTrue(debouncer.shouldProcess("com.attapoll.app", "Question A", windowId = 2, nowMillis = 1_050L))
    }

    @Test
    fun commandBusRequiresAnExplicitWindowIdentity() {
        val bus = com.aisurveyagent.core.accessibility.AutoFillCommandBus()
        assertFalse(bus.dispatch("answer", "com.android.chrome"))
        assertTrue(bus.dispatch("answer", "com.android.chrome", targetWindowId = 7))
    }

    @Test
    fun blankEventResetsDebouncerAndNextValidEventPasses() {
        val debouncer = ScreenEventDebouncer()
        assertTrue(debouncer.shouldProcess("com.attapoll.app", "Question A", nowMillis = 1_000L))
        assertFalse(debouncer.shouldProcess("com.attapoll.app", " ", nowMillis = 1_050L))
        assertTrue(debouncer.shouldProcess("com.attapoll.app", "Question B", nowMillis = 1_060L))
    }

    @Test
    fun screenContextRequiresWindowIdentity() {
        val holder = ScreenContextHolder()
        holder.update("com.attapoll.app", "Question A", 42)
        assertEquals(42, holder.snapshot.value.windowId)
        holder.update("com.attapoll.app", "Question B")
        assertEquals(-1, holder.snapshot.value.windowId)
        assertEquals("", holder.snapshot.value.packageName)
    }
}
