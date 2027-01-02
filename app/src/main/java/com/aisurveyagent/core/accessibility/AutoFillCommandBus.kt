package com.aisurveyagent.core.accessibility

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

data class AutoFillCommand(val answerText: String, val targetPackageName: String, val issuedAtMillis: Long) {
    fun isValidFor(packageName: String, nowMillis: Long): Boolean {
        val age = nowMillis - issuedAtMillis
        return answerText.isNotBlank() && targetPackageName.isNotBlank() &&
            targetPackageName == packageName && age in 0..MAX_AGE_MILLIS
    }
    companion object { const val MAX_AGE_MILLIS = 15_000L }
}

@Singleton
class AutoFillCommandBus @Inject constructor() {
    private val _commands = MutableSharedFlow<AutoFillCommand>(extraBufferCapacity = 4)
    val commands: SharedFlow<AutoFillCommand> = _commands.asSharedFlow()

    fun dispatch(answerText: String, targetPackageName: String, issuedAtMillis: Long = System.currentTimeMillis()): Boolean {
        if (answerText.isBlank() || targetPackageName.isBlank()) return false
        return _commands.tryEmit(AutoFillCommand(answerText, targetPackageName, issuedAtMillis))
    }
}
