package com.aisurveyagent.core.accessibility

import com.aisurveyagent.core.overlay.OverlayActionBus
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

data class AutoFillCommand(
    val answerText: String,
    val targetPackageName: String,
    val targetWindowId: Int,
    val issuedAtMillis: Long
) {
    fun isValidFor(packageName: String, windowId: Int, nowMillis: Long): Boolean {
        val age = nowMillis - issuedAtMillis
        return answerText.isNotBlank() &&
            targetPackageName.isNotBlank() &&
            targetWindowId >= 0 &&
            targetPackageName == packageName &&
            targetWindowId == windowId &&
            age in 0..MAX_AGE_MILLIS
    }

    companion object {
        const val MAX_AGE_MILLIS = 15_000L
    }
}

@Singleton
class AutoFillCommandBus @Inject constructor(
    private val overlayActionBus: OverlayActionBus
) {
    // Keep a plain secondary constructor for isolated unit tests; Hilt injects only the primary.
    constructor() : this(OverlayActionBus())

    private val _commands = MutableSharedFlow<AutoFillCommand>(extraBufferCapacity = 4)
    val commands: SharedFlow<AutoFillCommand> = _commands.asSharedFlow()

    fun dispatch(
        answerText: String,
        targetPackageName: String,
        issuedAtMillis: Long = System.currentTimeMillis(),
        targetWindowId: Int = -1
    ): Boolean {
        if (overlayActionBus.isPaused.value ||
            answerText.isBlank() || targetPackageName.isBlank() || targetWindowId < 0
        ) return false
        return _commands.tryEmit(
            AutoFillCommand(answerText, targetPackageName, targetWindowId, issuedAtMillis)
        )
    }
}
