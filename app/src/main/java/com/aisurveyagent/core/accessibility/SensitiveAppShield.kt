package com.aisurveyagent.core.accessibility

object SensitiveAppShield {
    private val blockedKeywords = listOf(
        "bkash",
        "nagad",
        "rocket",
        "upay",
        "bank",
        "wallet",
        "paypal",
        "stripe",
        "authenticator",
        "1password",
        "bitwarden",
        "keepass",
        "lastpass",
        "whatsapp",
        "messenger",
        "telegram"
    )

    fun isSensitivePackage(packageName: String): Boolean {
        val lower = packageName.trim().lowercase()
        if (lower.isBlank()) return true
        return blockedKeywords.any { lower.contains(it) }
    }
}
