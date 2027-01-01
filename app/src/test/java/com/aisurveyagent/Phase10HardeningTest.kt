package com.aisurveyagent

import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase10HardeningTest {
    @Test
    fun appAllowlist_supportsDynamicAddition() {
        val allowlist = SurveyAppAllowlist()
        val customPkg = "com.custom.surveyapp"
        assertFalse(allowlist.isAllowed(customPkg))

        allowlist.addAllowedPackage(customPkg)
        assertTrue(allowlist.isAllowed(customPkg))
    }
}
