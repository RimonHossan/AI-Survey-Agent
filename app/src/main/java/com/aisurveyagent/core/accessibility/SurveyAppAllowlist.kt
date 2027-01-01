package com.aisurveyagent.core.accessibility

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SurveyAppAllowlist @Inject constructor() {
    private val allowedPackages = mutableSetOf(
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.microsoft.emmx",
        "com.brave.browser",
        "com.google.android.apps.paidtasks",
        "com.demo.survey"
    )

    fun isAllowed(packageName: String): Boolean {
        return allowedPackages.contains(packageName.trim().lowercase())
    }

    fun addAllowedPackage(packageName: String) {
        val cleaned = packageName.trim().lowercase()
        if (cleaned.isNotBlank()) {
            allowedPackages.add(cleaned)
        }
    }

    fun getAllAllowed(): Set<String> = allowedPackages.toSet()
}
