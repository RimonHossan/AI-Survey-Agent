package com.aisurveyagent

import com.aisurveyagent.core.accessibility.SurveyAppAllowlist
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase09SafetyAndSelectionTest {
    @Test
    fun appAllowlist_allowsBrowsersAndBlocksBankingApps() {
        val allowlist = SurveyAppAllowlist()
        assertTrue(allowlist.isAllowed("com.android.chrome"))
        assertTrue(allowlist.isAllowed("com.demo.survey"))
        assertFalse(allowlist.isAllowed("com.bkash.customerapp"))
        assertFalse(allowlist.isAllowed("com.whatsapp"))
    }
}
