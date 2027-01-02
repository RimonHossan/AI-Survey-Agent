package com.aisurveyagent

import com.aisurveyagent.core.accessibility.AutoFillCommand
import com.aisurveyagent.core.accessibility.AutoFillCommandBus
import com.aisurveyagent.core.accessibility.ScreenContextHolder
import com.aisurveyagent.core.accessibility.SensitiveAppShield
import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase47AccessibilityPrivacyTest {
    @Test fun screenContextClearRemovesPreviouslyCapturedText() {
        val holder = ScreenContextHolder()
        holder.update("com.attapoll.app", "survey question with private context", 1)
        holder.clear()
        assertEquals("", holder.snapshot.value.packageName)
        assertEquals("No screen captured yet", holder.snapshot.value.extractedText)
    }

    @Test fun blankScreenContextCannotBeStored() {
        val holder = ScreenContextHolder()
        holder.update("com.attapoll.app", "valid question", 1)
        holder.update("com.attapoll.app", " ")
        assertEquals("", holder.snapshot.value.packageName)
    }

    @Test fun disallowedAndSensitivePackagesCannotBeAllowed() {
        val allowlist = SurveyAppAllowlist()
        assertFalse(allowlist.addAllowedPackage("com.example.bank.fake"))
        assertFalse(allowlist.isAllowed("com.example.bank.fake"))
        assertFalse(allowlist.isAllowed(" "))
    }

    @Test fun knownSurveyPackageRemainsAllowed() {
        val allowlist = SurveyAppAllowlist()
        assertTrue(allowlist.addPopularSurveyPresets() > 0)
        assertTrue(allowlist.isAllowed("com.attapoll.app"))
    }

    @Test fun sensitivePackagesRemainBlocked() {
        listOf("com.bkash.app", "com.nagad.wallet", "com.google.android.apps.authenticator2", "com.whatsapp")
            .forEach { assertTrue("Expected blocked package: $it", SensitiveAppShield.isSensitivePackage(it)) }
    }

    @Test fun autoFillCommandRejectsMismatchedPackage() {
        val command = AutoFillCommand("Approved answer", "com.attapoll.app", 7, 10_000L)
        assertFalse(command.isValidFor("com.android.chrome", 7, 10_001L))
        assertTrue(command.isValidFor("com.attapoll.app", 7, 10_001L))
    }

    @Test fun autoFillCommandRejectsExpiredOrFutureCommands() {
        val command = AutoFillCommand("Approved answer", "com.attapoll.app", 7, 10_000L)
        assertFalse(command.isValidFor("com.attapoll.app", 7, 25_001L))
        assertFalse(command.isValidFor("com.attapoll.app", 7, 9_999L))
    }

    @Test fun autoFillCommandRejectsBlankPayloadOrTarget() {
        assertFalse(AutoFillCommand(" ", "com.attapoll.app", 7, 10L).isValidFor("com.attapoll.app", 7, 11L))
        assertFalse(AutoFillCommand("answer", "", 7, 10L).isValidFor("", 7, 11L))
    }

    @Test fun commandBusRejectsMissingTargetAndBlankAnswer() {
        val bus = AutoFillCommandBus()
        assertFalse(bus.dispatch("answer", ""))
        assertFalse(bus.dispatch(" ", "com.attapoll.app"))
    }
}
