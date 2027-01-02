package com.aisurveyagent.core.accessibility

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ScreenEventDebouncer @Inject constructor() {
    private var lastPackage: String = ""
    private var lastWindowId: Int = -1
    private var lastTextHash: Int = 0
    private var lastAcceptedAtMillis: Long = 0L

    fun shouldProcess(
        packageName: String,
        extractedText: String,
        windowId: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
        cooldownMillis: Long = 800L
    ): Boolean {
        val cleanedPackage = packageName.trim()
        val cleaned = extractedText.trim()
        if (cleanedPackage.isBlank() || cleaned.isBlank() || windowId < 0) {
            reset()
            return false
        }

        val textHash = cleaned.hashCode()
        // A package/window transition must not be delayed by the previous app's cooldown.
        if (cleanedPackage != lastPackage || windowId != lastWindowId || nowMillis < lastAcceptedAtMillis) {
            accept(cleanedPackage, windowId, textHash, nowMillis)
            return true
        }
        if (textHash == lastTextHash) return false
        if (nowMillis - lastAcceptedAtMillis < cooldownMillis) return false

        accept(cleanedPackage, windowId, textHash, nowMillis)
        return true
    }

    private fun accept(packageName: String, windowId: Int, textHash: Int, nowMillis: Long) {
        lastPackage = packageName
        lastWindowId = windowId
        lastTextHash = textHash
        lastAcceptedAtMillis = nowMillis
    }

    fun reset() {
        lastPackage = ""
        lastWindowId = -1
        lastTextHash = 0
        lastAcceptedAtMillis = 0L
    }
}
