package com.aisurveyagent.core.overlay

import com.aisurveyagent.core.security.SecureStorage
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OverlayPreferences @Inject constructor(
    private val secureStorage: SecureStorage
) {
    private val opacityKey = "overlay_opacity_percent"

    fun getOpacityPercent(): Int {
        return secureStorage.getString(opacityKey)?.toIntOrNull()?.coerceIn(40, 100) ?: 90
    }

    fun setOpacityPercent(percent: Int) {
        secureStorage.putString(opacityKey, percent.coerceIn(40, 100).toString())
    }

    fun toAlphaFloat(percent: Int = getOpacityPercent()): Float {
        return percent.coerceIn(40, 100) / 100f
    }
}
