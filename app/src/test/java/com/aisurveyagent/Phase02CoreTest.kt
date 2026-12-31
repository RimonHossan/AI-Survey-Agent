package com.aisurveyagent

import com.aisurveyagent.core.service.AgentRunState
import com.aisurveyagent.core.service.AgentStateManager
import org.junit.Assert.assertEquals
import org.junit.Test

class Phase02CoreTest {
    @Test
    fun agentStateManager_emergencyStopTransitionsCorrectly() {
        val manager = AgentStateManager()
        assertEquals(AgentRunState.IDLE, manager.state.value)

        manager.start()
        assertEquals(AgentRunState.RUNNING, manager.state.value)

        manager.emergencyStop()
        assertEquals(AgentRunState.EMERGENCY_STOPPED, manager.state.value)
    }
}
