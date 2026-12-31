package com.aisurveyagent.core.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class AgentRunState {
    IDLE,
    RUNNING,
    EMERGENCY_STOPPED
}

@Singleton
class AgentStateManager @Inject constructor() {
    private val _state = MutableStateFlow(AgentRunState.IDLE)
    val state: StateFlow<AgentRunState> = _state.asStateFlow()

    fun start() {
        _state.value = AgentRunState.RUNNING
    }

    fun emergencyStop() {
        _state.value = AgentRunState.EMERGENCY_STOPPED
    }

    fun reset() {
        _state.value = AgentRunState.IDLE
    }
}
