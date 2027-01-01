package com.aisurveyagent.core.accessibility

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SurveyAppAllowlist @Inject constructor() {
    private val defaultPackages = setOf(
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.microsoft.emmx",
        "com.brave.browser",
        "com.google.android.apps.paidtasks",
        "com.demo.survey"
    )

    private val customPackages = mutableSetOf<String>()

    fun isAllowed(packageName: String): Boolean {
        val cleaned = packageName.trim().lowercase()
        return defaultPackages.contains(cleaned) || customPackages.contains(cleaned)
    }

    fun addAllowedPackage(packageName: String) {
        val cleaned = packageName.trim().lowercase()
        if (cleaned.isNotBlank() && !defaultPackages.contains(cleaned)) {
            customPackages.add(cleaned)
        }
    }

    fun removeCustomPackage(packageName: String) {
        customPackages.remove(packageName.trim().lowercase())
    }

    fun loadCustomPackagesFromCsv(csv: String?) {
        if (csv.isNullOrBlank()) return
        csv.split(",")
            .map { it.trim().lowercase() }
            .filter { it.isNotBlank() }
            .forEach { addAllowedPackage(it) }
    }

    fun exportCustomPackagesCsv(): String = customPackages.joinToString(",")

    fun getCustomPackages(): Set<String> = customPackages.toSet()

    fun getAllAllowed(): Set<String> = defaultPackages + customPackages
}
