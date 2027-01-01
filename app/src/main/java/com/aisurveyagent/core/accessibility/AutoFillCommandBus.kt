package com.aisurveyagent.core.accessibility

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

data class AutoFillCommand(
    val answerText: String
)

@Singleton
class AutoFillCommandBus @Inject constructor() {
    private val _commands = MutableSharedFlow<AutoFillCommand>(extraBufferCapacity = 4)
    val commands: SharedFlow<AutoFillCommand> = _commands.asSharedFlow()

    fun dispatch(answerText: String): Boolean {
        if (answerText.isBlank()) return false
        return _commands.tryEmit(AutoFillCommand(answerText))
    }
}
