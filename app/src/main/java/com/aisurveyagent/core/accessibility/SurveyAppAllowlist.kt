package com.aisurveyagent.core.accessibility

import java.util.concurrent.CopyOnWriteArraySet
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

    private val popularSurveyPresets = setOf(
        "com.attapoll.app",
        "com.prodege.swagbucksanswer",
        "net.bitburst.pollpay",
        "com.yandex.toloka.androidapp",
        "com.surveyjunkie.app"
    )

    private val customPackages = CopyOnWriteArraySet<String>()

    fun isAllowed(packageName: String): Boolean {
        val cleaned = packageName.trim().lowercase()
        if (SensitiveAppShield.isSensitivePackage(cleaned)) return false
        return defaultPackages.contains(cleaned) || customPackages.contains(cleaned)
    }

    fun addAllowedPackage(packageName: String): Boolean {
        val cleaned = packageName.trim().lowercase()
        if (cleaned.isBlank() || SensitiveAppShield.isSensitivePackage(cleaned)) return false
        if (defaultPackages.contains(cleaned)) return false
        return customPackages.add(cleaned)
    }

    fun addPopularSurveyPresets(): Int {
        var added = 0
        popularSurveyPresets.forEach { pkg ->
            if (addAllowedPackage(pkg)) added++
        }
        return added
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
