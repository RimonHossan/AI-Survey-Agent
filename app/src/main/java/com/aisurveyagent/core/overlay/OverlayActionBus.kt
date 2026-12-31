package com.aisurveyagent.core.overlay

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class OverlayAction {
    NONE,
    APPROVED,
    REJECTED,
    EDIT_REQUESTED,
    PAUSED,
    RESUMED,
    EMERGENCY_STOPPED
}

@Singleton
class OverlayActionBus @Inject constructor() {
    private val _lastAction = MutableStateFlow(OverlayAction.NONE)
    val lastAction: StateFlow<OverlayAction> = _lastAction.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    fun emit(action: OverlayAction) {
        _lastAction.value = action
        when (action) {
            OverlayAction.PAUSED -> _isPaused.value = true
            OverlayAction.RESUMED -> _isPaused.value = false
            else -> Unit
        }
    }
}
