package com.aisurveyagent

import com.aisurveyagent.core.accessibility.AutoFillTargetPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase57SafeAutofillTargetSelectionTest {

    @Test
    fun exactlyOneEditableTargetIsAccepted() {
        assertTrue(AutoFillTargetPolicy.shouldUseEditableTarget(1))
    }

    @Test
    fun zeroOrMultipleEditableTargetsAreRejected() {
        assertFalse(AutoFillTargetPolicy.shouldUseEditableTarget(0))
        assertFalse(AutoFillTargetPolicy.shouldUseEditableTarget(2))
        assertFalse(AutoFillTargetPolicy.shouldUseEditableTarget(3))
    }

    @Test
    fun onlyCheckableClickableOptionsCanBeClicked() {
        assertTrue(AutoFillTargetPolicy.shouldClickOption(isCheckable = true, isClickable = true))
        assertFalse(AutoFillTargetPolicy.shouldClickOption(isCheckable = false, isClickable = true))
        assertFalse(AutoFillTargetPolicy.shouldClickOption(isCheckable = true, isClickable = false))
        assertFalse(AutoFillTargetPolicy.shouldClickOption(isCheckable = false, isClickable = false))
    }
}
