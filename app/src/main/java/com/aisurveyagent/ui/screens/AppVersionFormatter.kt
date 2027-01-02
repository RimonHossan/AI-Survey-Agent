package com.aisurveyagent.ui.screens

import com.aisurveyagent.BuildConfig

object AppVersionFormatter {

    fun fullVersionName(versionName: String = BuildConfig.VERSION_NAME): String {
        return versionName.trim().ifEmpty { "0.0.0" }
    }

    fun dashboardTitle(versionName: String = BuildConfig.VERSION_NAME): String {
        val cleaned = fullVersionName(versionName)
        val shortVersion = if (cleaned.endsWith(".0") && cleaned.count { it == '.' } >= 2) {
            cleaned.removeSuffix(".0")
        } else {
            cleaned
        }
        return "AI Survey Agent v$shortVersion"
    }
}
