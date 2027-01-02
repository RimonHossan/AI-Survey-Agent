package com.aisurveyagent.core.accessibility

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AutoFillExecutionPolicy @Inject constructor(
    private val appAllowlist: SurveyAppAllowlist
) {
    fun canExecute(
        command: AutoFillCommand,
        activePackageName: String,
        activeWindowId: Int,
        nowMillis: Long,
        emergencyStopped: Boolean
    ): Boolean {
        if (emergencyStopped || activePackageName.isBlank() || activeWindowId < 0) return false
        if (SensitiveAppShield.isSensitivePackage(activePackageName)) return false
        if (!appAllowlist.isAllowed(activePackageName)) return false
        return command.isValidFor(activePackageName, activeWindowId, nowMillis)
    }
}
