package com.aisurveyagent.core.permissions

import android.content.Context
import android.provider.Settings

data class ReadinessReport(
    val notificationReady: Boolean,
    val overlayReady: Boolean,
    val accessibilityReady: Boolean,
    val profileReady: Boolean
) {
    val completedCount: Int
        get() = listOf(notificationReady, overlayReady, accessibilityReady, profileReady).count { it }

    val totalCount: Int = 4

    val isFullyReady: Boolean
        get() = completedCount == totalCount

    fun missingItems(): List<String> = buildList {
        if (!notificationReady) add("Notifications")
        if (!overlayReady) add("Overlay")
        if (!accessibilityReady) add("Accessibility")
        if (!profileReady) add("Profile")
    }
}

object SystemReadinessChecker {

    fun evaluate(
        notificationReady: Boolean,
        overlayReady: Boolean,
        accessibilityReady: Boolean,
        profileReady: Boolean
    ): ReadinessReport {
        return ReadinessReport(
            notificationReady = notificationReady,
            overlayReady = overlayReady,
            accessibilityReady = accessibilityReady,
            profileReady = profileReady
        )
    }

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabledServices.contains(context.packageName, ignoreCase = true)
    }
}
