package com.aisurveyagent

import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.ai.PiiRedactor
import com.aisurveyagent.core.ai.AiErrorCategory
import com.aisurveyagent.core.security.SecureStorage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase56GeminiResponseValidationTest {
    private class FakeSecureStorage : SecureStorage {
        private val values = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { values[key] = value }
        override fun getString(key: String): String? = values[key]
        override fun remove(key: String) { values.remove(key) }
    }

    private fun router(): HybridAiRouter {
        val storage = FakeSecureStorage()
        return HybridAiRouter(PiiRedactor(), BudgetGuardrail(storage), storage)
    }

    @Test
    fun rejectsEmptyPayload() {
        val result = router().parseGeminiResponse("")
        assertNull(result.text)
        assertEquals(AiErrorCategory.INVALID_RESPONSE, result.errorCategory)
    }

    @Test
    fun rejectsMalformedJsonWithoutText() {
        val result = router().parseGeminiResponse("""{"candidates":[]}""")
        assertNull(result.text)
        assertEquals(AiErrorCategory.INVALID_RESPONSE, result.errorCategory)
    }

    @Test
    fun rejectsWhitespaceOnlyCandidateText() {
        val payload = """{"candidates":[{"content":{"parts":[{"text":"   "}]}}]}"""
        val result = router().parseGeminiResponse(payload)
        assertNull(result.text)
        assertEquals(AiErrorCategory.INVALID_RESPONSE, result.errorCategory)
    }

    @Test
    fun acceptsNonBlankCandidateText() {
        val payload = """{"candidates":[{"content":{"parts":[{"text":"A clear answer."}]}}]}"""
        val result = router().parseGeminiResponse(payload)
        assertEquals("A clear answer.", result.text)
        assertEquals(AiErrorCategory.NONE, result.errorCategory)
        assertEquals(200, result.httpStatus)
    }

    @Test
    fun acceptsEscapedNewlinesAndTrimsResponse() {
        val payload = """{"candidates":[{"content":{"parts":[{"text":"  First line\\nSecond line  "}]}}]}"""
        val result = router().parseGeminiResponse(payload)
        assertNotNull(result.text)
        assertTrue(result.text!!.contains("First line"))
        assertTrue(result.text!!.contains("Second line"))
        assertFalse(result.text!!.startsWith(" "))
    }
}
