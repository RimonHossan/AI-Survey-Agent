package com.aisurveyagent.core.accessibility

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScreenEventDebouncer @Inject constructor() {
    private var lastPackage: String = ""
    private var lastTextHash: Int = 0
    private var lastAcceptedAtMillis: Long = 0L

    fun shouldProcess(
        packageName: String,
        extractedText: String,
        nowMillis: Long = System.currentTimeMillis(),
        cooldownMillis: Long = 800L
    ): Boolean {
        val cleanedPackage = packageName.trim()
        val cleaned = extractedText.trim()
        if (cleanedPackage.isBlank() || cleaned.isBlank()) {
            reset()
            return false
        }

        val textHash = cleaned.hashCode()
        // A package/window transition must not be delayed by the previous app's cooldown.
        if (cleanedPackage != lastPackage || nowMillis < lastAcceptedAtMillis) {
            accept(cleanedPackage, textHash, nowMillis)
            return true
        }
        if (textHash == lastTextHash) return false
        if (nowMillis - lastAcceptedAtMillis < cooldownMillis) return false

        accept(cleanedPackage, textHash, nowMillis)
        return true
    }

    private fun accept(packageName: String, textHash: Int, nowMillis: Long) {
        lastPackage = packageName
        lastTextHash = textHash
        lastAcceptedAtMillis = nowMillis
    }

    fun reset() {
        lastPackage = ""
        lastTextHash = 0
        lastAcceptedAtMillis = 0L
    }
}
