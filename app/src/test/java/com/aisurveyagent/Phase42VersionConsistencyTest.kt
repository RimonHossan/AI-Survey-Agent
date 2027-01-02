package com.aisurveyagent

import com.aisurveyagent.ui.screens.AppVersionFormatter
import org.junit.Assert.assertEquals
import org.junit.Test

class Phase42VersionConsistencyTest {

    @Test
    fun rm07_versionFormatterUsesBuildConfigAsSingleSourceOfTruth() {
        assertEquals(BuildConfig.VERSION_NAME, AppVersionFormatter.fullVersionName())
        assertEquals("3.3.0", AppVersionFormatter.fullVersionName())
        assertEquals("AI Survey Agent v3.3", AppVersionFormatter.dashboardTitle())
    }

    @Test
    fun rm07_versionFormatterHandlesPatchAndFallbackVersions() {
        assertEquals("AI Survey Agent v3.4.2", AppVersionFormatter.dashboardTitle("3.4.2"))
        assertEquals("0.0.0", AppVersionFormatter.fullVersionName("   "))
    }
}
