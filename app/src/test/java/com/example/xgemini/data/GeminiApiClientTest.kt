package com.example.xgemini.data

import com.example.xgemini.model.Post
import kotlinx.coroutines.test.runTest
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiApiClientTest {

    private val samplePost = Post(
        id = "test_1",
        authorName = "Deniz Aksoy",
        authorHandle = "@deniz_dev",
        avatarInitials = "DA",
        avatarColorHex = 0xFF1D9BF0,
        isVerified = true,
        timeAgo = "5d",
        content = "Kotlin 2.0 ve Compose ile Android geliştirme çok hızlandı. #Android",
        replyCount = 5,
        repostCount = 2,
        likeCount = 20,
        viewCount = 400,
        isFollowing = true,
        topicTag = "Android"
    )

    @Test
    fun buildRequestJson_withoutPreviousId_containsExpectedFieldsAndNoSamplingParams() {
        val raw = GeminiApiClient.buildRequestJson(
            input = "Merhaba Gemini",
            systemInstruction = "Türkçe yanıt ver.",
            previousInteractionId = null
        )

        val json = JSONObject(raw)
        assertEquals("gemini-helium", json.getString("model"))
        assertEquals("Türkçe yanıt ver.", json.getString("system_instruction"))
        assertEquals("Merhaba Gemini", json.getString("input"))
        assertFalse(json.has("previous_interaction_id"))
        assertFalse(json.has("temperature"))
        assertFalse(json.has("top_p"))
        assertFalse(json.has("top_k"))
    }

    @Test
    fun buildRequestJson_withPreviousId_includesPreviousInteractionId() {
        val raw = GeminiApiClient.buildRequestJson(
            input = "Devam et",
            systemInstruction = "Türkçe yanıt ver.",
            previousInteractionId = "int_abc_123"
        )

        val json = JSONObject(raw)
        assertEquals("int_abc_123", json.getString("previous_interaction_id"))
        assertFalse(json.has("temperature"))
        assertFalse(json.has("top_p"))
        assertFalse(json.has("top_k"))
    }

    @Test
    fun parseInteractionResponse_singleModelOutput_returnsIdAndText() {
        val body = """
            {
              "id": "int_1",
              "status": "completed",
              "steps": [
                {
                  "type": "user_input",
                  "content": [{"type": "text", "text": "Merhaba"}]
                },
                {
                  "type": "model_output",
                  "content": [{"type": "text", "text": "Merhaba! Nasıl yardımcı olabilirim?"}]
                }
              ]
            }
        """.trimIndent()

        val parsed = GeminiApiClient.parseInteractionResponse(body)
        assertEquals("int_1", parsed.id)
        assertEquals("Merhaba! Nasıl yardımcı olabilirim?", parsed.outputText)
    }

    @Test
    fun parseInteractionResponse_multiStepWithThoughtAndMultipleTrailingOutputs_joinsOnlyLastRun() {
        val body = """
            {
              "id": "int_2",
              "steps": [
                {
                  "type": "user_input",
                  "content": [{"type": "text", "text": "Eski soru"}]
                },
                {
                  "type": "model_output",
                  "content": [{"type": "text", "text": "Eski yanıt"}]
                },
                {
                  "type": "user_input",
                  "content": [{"type": "text", "text": "Yeni soru"}]
                },
                {
                  "type": "thought",
                  "summary": [{"type": "text", "text": "Düşünüyorum..."}]
                },
                {
                  "type": "model_output",
                  "content": [
                    {"type": "text", "text": "Birinci parça "},
                    {"type": "image", "data": "ignored"},
                    {"type": "text", "text": "ikinci parça. "}
                  ]
                },
                {
                  "type": "model_output",
                  "content": [{"type": "text", "text": "Son cümle."}]
                }
              ]
            }
        """.trimIndent()

        val parsed = GeminiApiClient.parseInteractionResponse(body)
        assertEquals("int_2", parsed.id)
        assertEquals("Birinci parça ikinci parça. Son cümle.", parsed.outputText)
    }

    @Test
    fun parseInteractionResponse_emptyOrMissingSteps_returnsEmptyText() {
        assertNull(GeminiApiClient.parseInteractionResponse("").id)
        assertEquals("", GeminiApiClient.parseInteractionResponse("").outputText)

        val noSteps = GeminiApiClient.parseInteractionResponse("""{"id":"int_empty"}""")
        assertEquals("int_empty", noSteps.id)
        assertEquals("", noSteps.outputText)
    }

    @Test
    fun buildPromptWithPostContext_formatsPostAndQuestion() {
        val withPost = GeminiApiClient.buildPromptWithPostContext("Bunu özetle", samplePost)
        assertTrue(withPost.contains("Deniz Aksoy"))
        assertTrue(withPost.contains("@deniz_dev"))
        assertTrue(withPost.contains(samplePost.content))
        assertTrue(withPost.contains("Bunu özetle"))

        val withoutPost = GeminiApiClient.buildPromptWithPostContext("Selam", null)
        assertEquals("Selam", withoutPost)
    }

    @Test
    fun buildDemoReply_handlesAllQuickPromptIntents() {
        val explain = GeminiApiClient.buildDemoReply("Bu gönderiyi açıkla", samplePost)
        assertTrue(explain.contains("Açıklama (Demo)"))
        assertTrue(explain.contains("gemini-helium"))

        val summary = GeminiApiClient.buildDemoReply("Kısaca özetle", samplePost)
        assertTrue(summary.contains("Özet (Demo)"))

        val factCheck = GeminiApiClient.buildDemoReply("İddiayı kontrol et", samplePost)
        assertTrue(factCheck.contains("İddia Kontrolü (Demo)"))

        val reply = GeminiApiClient.buildDemoReply("Yanıt öner", samplePost)
        assertTrue(reply.contains("Yanıt Önerisi (Demo)"))

        val general = GeminiApiClient.buildDemoReply("Yapay zeka nedir?", null)
        assertTrue(general.contains("Gemini'ye sor"))
        assertTrue(general.contains("Demo Modu"))
    }

    @Test
    fun buildVerificationRequestJson_usesHeliumAndStoreFalseWithoutSamplingParams() {
        val raw = GeminiApiClient.buildVerificationRequestJson()
        val json = JSONObject(raw)
        assertEquals("gemini-helium", json.getString("model"))
        assertFalse(json.getBoolean("store"))
        assertFalse(json.has("temperature"))
        assertFalse(json.has("top_p"))
        assertFalse(json.has("top_k"))
    }

    @Test
    fun verifyApiKey_blankKey_returnsError() = runTest {
        val client = GeminiApiClient(object : ApiKeyProvider {
            override fun getApiKey(): String = ""
            override fun saveApiKey(key: String) {}
        })
        val result = client.verifyApiKey("   ")
        assertTrue(result is GeminiVerificationResult.Error)
    }
}
