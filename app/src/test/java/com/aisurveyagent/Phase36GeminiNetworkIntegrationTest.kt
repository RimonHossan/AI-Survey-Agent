package com.aisurveyagent

import com.aisurveyagent.core.agent.QuestionType
import com.aisurveyagent.core.ai.AiErrorCategory
import com.aisurveyagent.core.ai.BudgetGuardrail
import com.aisurveyagent.core.ai.HybridAiRouter
import com.aisurveyagent.core.ai.PiiRedactor
import com.aisurveyagent.core.security.SecureStorage
import com.aisurveyagent.domain.model.UserProfile
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class Phase36GeminiNetworkIntegrationTest {

    private lateinit var server: MockWebServer
    private lateinit var storage: FakeSecureStorage
    private val fakeApiKey = "fake-test-gemini-key-0000"
    private val sampleProfile = UserProfile(
        id = 1,
        fullName = "Test User",
        age = "29",
        occupation = "Software Engineer",
        interests = "Technology",
        country = "Bangladesh"
    )

    private class FakeSecureStorage : SecureStorage {
        private val map = mutableMapOf<String, String>()
        override fun putString(key: String, value: String) { map[key] = value }
        override fun getString(key: String): String? = map[key]
        override fun remove(key: String) { map.remove(key) }
    }

    private inner class TestableHybridAiRouter(
        storage: SecureStorage,
        private val baseUrl: String,
        override val readTimeoutMs: Int = 2000,
        override val connectTimeoutMs: Int = 2000
    ) : HybridAiRouter(PiiRedactor(), BudgetGuardrail(storage), storage) {
        override fun buildEndpointUrl(model: String): String {
            return "${baseUrl}v1beta/models/$model:generateContent"
        }
    }

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        storage = FakeSecureStorage()
    }

    @After
    fun tearDown() {
        runCatching { server.shutdown() }
    }

    private fun createRouter(readTimeoutMs: Int = 2000): HybridAiRouter {
        val router = TestableHybridAiRouter(
            storage = storage,
            baseUrl = server.url("/").toString(),
            readTimeoutMs = readTimeoutMs
        )
        router.saveApiKey(fakeApiKey)
        return router
    }

    @Test
    fun aud012_http200_validGeminiResponse_parsesTextTokensAndSendsHeaderAuthOnly() = runTest {
        val validJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "text": "I prefer reliable software tools." }
                    ]
                  }
                }
              ],
              "usageMetadata": {
                "promptTokenCount": 120,
                "candidatesTokenCount": 40
              }
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setBody(validJson))

        val router = createRouter()
        val result = router.answerQuestion("What software tools do you prefer?", sampleProfile, QuestionType.OPEN_ENDED)

        val recorded = server.takeRequest()
        assertEquals("POST", recorded.method)
        assertEquals(fakeApiKey, recorded.getHeader("x-goog-api-key"))
        assertFalse("API key must never appear in request URL", recorded.path.orEmpty().contains(fakeApiKey))

        assertEquals("I prefer reliable software tools.", result.answer)
        assertEquals("CLOUD_GEMINI-2.5-FLASH", result.source)
        assertEquals(AiErrorCategory.NONE, result.errorCategory)
        assertEquals(120, result.inputTokens)
        assertEquals(40, result.outputTokens)
        assertFalse(result.isEstimatedCost)
        assertTrue(result.costUsd > 0.0)
    }

    @Test
    fun aud012_http400BadRequest_fallsBackSafelyWithInvalidResponse() = runTest {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":{"message":"Bad request"}}"""))

        val result = createRouter().answerQuestion("What is your occupation?", sampleProfile)

        assertEquals("LOCAL_FALLBACK", result.source)
        assertEquals("Software Engineer", result.answer)
        assertEquals(AiErrorCategory.INVALID_RESPONSE, result.errorCategory)
        assertFalse(result.errorCategory.userMessage.contains(fakeApiKey))
    }

    @Test
    fun aud012_http401Unauthorized_mapsToAuthErrorWithoutLeakingKey() = runTest {
        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"message":"Invalid key $fakeApiKey"}}"""))

        val result = createRouter().answerQuestion("What is your age?", sampleProfile)

        assertEquals("LOCAL_FALLBACK", result.source)
        assertEquals("29", result.answer)
        assertEquals(AiErrorCategory.AUTH_ERROR, result.errorCategory)
        assertFalse(result.answer.contains(fakeApiKey))
        assertFalse(result.errorCategory.userMessage.contains(fakeApiKey))
    }

    @Test
    fun aud012_http403Forbidden_mapsToAuthError() = runTest {
        server.enqueue(MockResponse().setResponseCode(403).setBody("""{"error":{"message":"Forbidden"}}"""))

        val result = createRouter().answerQuestion("What is your country?", sampleProfile)

        assertEquals("LOCAL_FALLBACK", result.source)
        assertEquals("Bangladesh", result.answer)
        assertEquals(AiErrorCategory.AUTH_ERROR, result.errorCategory)
    }

    @Test
    fun aud012_http429RateLimit_mapsToRateLimit() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).setBody("""{"error":{"message":"Quota exceeded"}}"""))

        val result = createRouter().answerQuestion("What is your occupation?", sampleProfile)

        assertEquals("LOCAL_FALLBACK", result.source)
        assertEquals(AiErrorCategory.RATE_LIMIT, result.errorCategory)
        assertTrue(result.errorCategory.retryable)
    }

    @Test
    fun aud012_http500ServerError_mapsToServerError() = runTest {
        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"error":{"message":"Internal error"}}"""))

        val result = createRouter().answerQuestion("What is your occupation?", sampleProfile)

        assertEquals("LOCAL_FALLBACK", result.source)
        assertEquals(AiErrorCategory.SERVER_ERROR, result.errorCategory)
        assertTrue(result.errorCategory.retryable)
    }

    @Test
    fun aud012_malformedJsonResponse_fallsBackSafely() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("{not-valid-json:::"))

        val result = createRouter().answerQuestion("What is your age?", sampleProfile)

        assertEquals("LOCAL_FALLBACK", result.source)
        assertEquals(AiErrorCategory.INVALID_RESPONSE, result.errorCategory)
    }

    @Test
    fun aud012_emptyResponseBody_fallsBackSafely() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))

        val result = createRouter().answerQuestion("What is your age?", sampleProfile)

        assertEquals("LOCAL_FALLBACK", result.source)
        assertEquals(AiErrorCategory.INVALID_RESPONSE, result.errorCategory)
    }

    @Test
    fun aud012_unexpectedResponseStructure_fallsBackSafely() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"unexpected":"schema","items":[1,2,3]}"""))

        val result = createRouter().answerQuestion("What is your age?", sampleProfile)

        assertEquals("LOCAL_FALLBACK", result.source)
        assertEquals(AiErrorCategory.INVALID_RESPONSE, result.errorCategory)
    }

    @Test
    fun aud012_connectionTimeout_mapsToTimeoutCategory() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))

        val result = createRouter(readTimeoutMs = 250).answerQuestion("What is your age?", sampleProfile)

        assertEquals("LOCAL_FALLBACK", result.source)
        assertEquals(AiErrorCategory.TIMEOUT, result.errorCategory)
        assertTrue(result.errorCategory.retryable)
    }

    @Test
    fun aud012_networkDisconnection_mapsToNetworkError() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))

        val result = createRouter().answerQuestion("What is your age?", sampleProfile)

        assertEquals("LOCAL_FALLBACK", result.source)
        assertEquals(AiErrorCategory.NETWORK_ERROR, result.errorCategory)
        assertTrue(result.errorCategory.retryable)
    }
}
