package com.aisurveyagent.core.accessibility

import com.aisurveyagent.core.overlay.OverlayActionBus
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AutoFillExecutionPolicy @Inject constructor(
    private val appAllowlist: SurveyAppAllowlist,
    private val overlayActionBus: OverlayActionBus
) {
    fun canExecute(
        command: AutoFillCommand,
        activePackageName: String,
        activeWindowId: Int,
        nowMillis: Long,
        emergencyStopped: Boolean
    ): Boolean {
        if (emergencyStopped || overlayActionBus.isPaused.value ||
            activePackageName.isBlank() || activeWindowId < 0
        ) return false
        if (SensitiveAppShield.isSensitivePackage(activePackageName)) return false
        if (!appAllowlist.isAllowed(activePackageName)) return false
        return command.isValidFor(activePackageName, activeWindowId, nowMillis)
    }
}
