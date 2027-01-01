package com.aisurveyagent

import com.aisurveyagent.core.permissions.SystemReadinessChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase21ReadinessTest {

    @Test
    fun readinessChecker_reportsMissingItemsAndFullReadiness() {
        val partial = SystemReadinessChecker.evaluate(
            notificationReady = true,
            overlayReady = false,
            accessibilityReady = false,
            profileReady = true
        )
        assertFalse(partial.isFullyReady)
        assertEquals(2, partial.completedCount)
        assertEquals(listOf("Overlay", "Accessibility"), partial.missingItems())

        val full = SystemReadinessChecker.evaluate(
            notificationReady = true,
            overlayReady = true,
            accessibilityReady = true,
            profileReady = true
        )
        assertTrue(full.isFullyReady)
        assertEquals(4, full.completedCount)
        assertTrue(full.missingItems().isEmpty())
    }
}
