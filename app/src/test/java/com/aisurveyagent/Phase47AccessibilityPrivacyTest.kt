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
        holder.update("com.attapoll.app", "survey question with private context")
        holder.clear()
        assertEquals("", holder.snapshot.value.packageName)
        assertEquals("No screen captured yet", holder.snapshot.value.extractedText)
    }

    @Test fun blankScreenContextCannotBeStored() {
        val holder = ScreenContextHolder()
        holder.update("com.attapoll.app", "valid question")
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
        val command = AutoFillCommand("Approved answer", "com.attapoll.app", 10_000L)
        assertFalse(command.isValidFor("com.android.chrome", 10_001L))
        assertTrue(command.isValidFor("com.attapoll.app", 10_001L))
    }

    @Test fun autoFillCommandRejectsExpiredOrFutureCommands() {
        val command = AutoFillCommand("Approved answer", "com.attapoll.app", 10_000L)
        assertFalse(command.isValidFor("com.attapoll.app", 25_001L))
        assertFalse(command.isValidFor("com.attapoll.app", 9_999L))
    }

    @Test fun autoFillCommandRejectsBlankPayloadOrTarget() {
        assertFalse(AutoFillCommand(" ", "com.attapoll.app", 10L).isValidFor("com.attapoll.app", 11L))
        assertFalse(AutoFillCommand("answer", "", 10L).isValidFor("", 11L))
    }

    @Test fun commandBusRejectsMissingTargetAndBlankAnswer() {
        val bus = AutoFillCommandBus()
        assertFalse(bus.dispatch("answer", ""))
        assertFalse(bus.dispatch(" ", "com.attapoll.app"))
    }
}
