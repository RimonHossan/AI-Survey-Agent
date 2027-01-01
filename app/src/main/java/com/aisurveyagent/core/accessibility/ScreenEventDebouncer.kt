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
        val cleaned = extractedText.trim()
        if (cleaned.isBlank()) return false

        val textHash = cleaned.hashCode()
        if (packageName == lastPackage && textHash == lastTextHash) {
            return false
        }
        if (lastAcceptedAtMillis > 0L && (nowMillis - lastAcceptedAtMillis) < cooldownMillis) {
            return false
        }

        lastPackage = packageName
        lastTextHash = textHash
        lastAcceptedAtMillis = nowMillis
        return true
    }

    fun reset() {
        lastPackage = ""
        lastTextHash = 0
        lastAcceptedAtMillis = 0L
    }
}
