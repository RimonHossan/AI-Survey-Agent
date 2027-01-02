package com.aisurveyagent.core.accessibility

/**
 * Keeps accessibility screen observation disabled while the user has paused
 * the agent or activated Emergency Stop.
 */
object AccessibilityObservationPolicy {
    fun shouldObserve(
        isPaused: Boolean,
        emergencyStopped: Boolean
    ): Boolean = !isPaused && !emergencyStopped
}
