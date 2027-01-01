package com.aisurveyagent

import com.aisurveyagent.core.overlay.OverlayPreferences
import com.aisurveyagent.core.security.SecureStorage
import org.junit.Assert.assertEquals
import org.junit.Test

class Phase24PrivacyAndOverlayTest {

    private class FakeSecureStorage : SecureStorage {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    @Test
    fun overlayPreferences_clampsOpacityAndConvertsToAlpha() {
        val prefs = OverlayPreferences(FakeSecureStorage())
        assertEquals(90, prefs.getOpacityPercent())

        prefs.setOpacityPercent(65)
        assertEquals(65, prefs.getOpacityPercent())
        assertEquals(0.65f, prefs.toAlphaFloat(), 0.001f)

        // Out-of-range values clamp safely between 40% and 100%
        prefs.setOpacityPercent(10)
        assertEquals(40, prefs.getOpacityPercent())
        prefs.setOpacityPercent(150)
        assertEquals(100, prefs.getOpacityPercent())
    }
}
