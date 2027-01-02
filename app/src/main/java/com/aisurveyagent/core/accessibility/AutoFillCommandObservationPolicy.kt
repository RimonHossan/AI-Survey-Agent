package com.aisurveyagent.core.accessibility

/**
 * Prevents queued autofill commands from accessing the active accessibility
 * window while the user has paused the agent or activated Emergency Stop.
 */
object AutoFillCommandObservationPolicy {
    fun shouldReadActiveWindow(
        isPaused: Boolean,
        emergencyStopped: Boolean
    ): Boolean = !isPaused && !emergencyStopped
}
