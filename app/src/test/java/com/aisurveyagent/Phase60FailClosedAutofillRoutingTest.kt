package com.aisurveyagent

import com.aisurveyagent.core.accessibility.AutoFillTargetPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase60FailClosedAutofillRoutingTest {

    @Test
    fun optionFallbackIsAllowedOnlyWhenNoEditableTargetExists() {
        assertTrue(AutoFillTargetPolicy.shouldSearchOptionFallback(0))
        assertFalse(AutoFillTargetPolicy.shouldSearchOptionFallback(1))
        assertFalse(AutoFillTargetPolicy.shouldSearchOptionFallback(2))
        assertFalse(AutoFillTargetPolicy.shouldSearchOptionFallback(3))
    }

    @Test
    fun ambiguousEditableTargetsAreRejectedWithoutChangingRoute() {
        assertFalse(AutoFillTargetPolicy.shouldUseEditableTarget(0))
        assertTrue(AutoFillTargetPolicy.shouldUseEditableTarget(1))
        assertFalse(AutoFillTargetPolicy.shouldUseEditableTarget(2))
        assertFalse(AutoFillTargetPolicy.shouldSearchOptionFallback(2))
    }

    @Test
    fun failedTextActionMustNotBeTreatedAsPermissionToSelectAnOption() {
        // The service returns after attempting the sole editable target,
        // regardless of ACTION_SET_TEXT success; this policy verifies that
        // any present editable target disables the option-search route.
        assertFalse(AutoFillTargetPolicy.shouldSearchOptionFallback(1))
    }

    @Test
    fun optionClickStillRequiresCheckableAndClickableSemantics() {
        assertTrue(AutoFillTargetPolicy.shouldClickOption(isCheckable = true, isClickable = true))
        assertFalse(AutoFillTargetPolicy.shouldClickOption(isCheckable = false, isClickable = true))
        assertFalse(AutoFillTargetPolicy.shouldClickOption(isCheckable = true, isClickable = false))
    }
}
