package com.aisurveyagent.core.accessibility

/**
 * Conservative target-selection rules for assisted autofill.
 * Ambiguous text fields and non-selection controls are intentionally rejected.
 */
object AutoFillTargetPolicy {
    fun shouldUseEditableTarget(editableTargetCount: Int): Boolean =
        editableTargetCount == 1

    fun shouldClickOption(isCheckable: Boolean, isClickable: Boolean): Boolean =
        isCheckable && isClickable
}
