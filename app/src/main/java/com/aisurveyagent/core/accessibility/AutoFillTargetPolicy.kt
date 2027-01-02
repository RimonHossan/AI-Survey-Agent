package com.aisurveyagent.core.accessibility

/**
 * Conservative target-selection rules for assisted autofill.
 * Ambiguous text fields and non-selection controls are intentionally rejected.
 */
object AutoFillTargetPolicy {
    fun shouldUseEditableTarget(editableTargetCount: Int): Boolean =
        editableTargetCount == 1

    /**
     * Option matching is a separate route, not a fallback for a failed or
     * ambiguous text-field operation. It is considered only when no editable
     * target exists in the active accessibility tree.
     */
    fun shouldSearchOptionFallback(editableTargetCount: Int): Boolean =
        editableTargetCount == 0

    fun shouldClickOption(isCheckable: Boolean, isClickable: Boolean): Boolean =
        isCheckable && isClickable
}
