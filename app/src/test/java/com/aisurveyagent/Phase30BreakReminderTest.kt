package com.aisurveyagent

import com.aisurveyagent.core.agent.SurveyBreakReminder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase30BreakReminderTest {

    @Test
    fun breakReminder_triggersAtIntervalAndResetsCleanly() {
        val reminder = SurveyBreakReminder()
        assertEquals("", reminder.recordApprovalAndCheck(interval = 3))
        assertEquals("", reminder.recordApprovalAndCheck(interval = 3))

        val third = reminder.recordApprovalAndCheck(interval = 3)
        assertTrue(third.contains("Break Reminder"))
        assertTrue(third.contains("3 answers"))
        assertEquals(3, reminder.getStreakCount())

        reminder.reset()
        assertEquals(0, reminder.getStreakCount())
        assertEquals("", reminder.recordApprovalAndCheck(interval = 3))
    }
}
