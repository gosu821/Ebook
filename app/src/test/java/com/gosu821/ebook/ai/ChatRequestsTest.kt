package com.gosu821.ebook.ai

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private fun preset(name: String) = PROVIDER_PRESETS.first { it.name == name }.copy(apiKey = "k")
private val msgs = listOf(ChatMessage("user", "Spread là gì?"))
private fun body(spec: HttpSpec) = Json.parseToJsonElement(spec.body).jsonObject

class ChatRequestsTest {

    @Test
    fun anthropic_buildsHeadersAndThinking() {
        val spec = ChatRequests.build(preset("Claude"), "claude-haiku-5-5", thinking = true, system = "S", messages = msgs)
        assertTrue(spec.url.endsWith("/v1/messages"))
        assertEquals("k", spec.headers["x-api-key"])
        assertEquals("2023-06-01", spec.headers["anthropic-version"])
        val b = body(spec)
        assertEquals(8000, b["thinking"]!!.jsonObject["budget_tokens"]!!.jsonPrimitive.int)
        assertEquals(16000, b["max_tokens"]!!.jsonPrimitive.int)
        assertEquals("S", b["system"]!!.jsonPrimitive.content)
    }

    @Test
    fun anthropic_noThinkingFieldWhenOff() {
        val b = body(ChatRequests.build(preset("Claude"), "m", thinking = false, system = "S", messages = msgs))
        assertFalse("thinking" in b)
        assertEquals(4096, b["max_tokens"]!!.jsonPrimitive.int)
    }

    @Test
    fun openai_usesThinkingModelWhenSet() {
        val spec = ChatRequests.build(preset("DeepSeek"), "deepseek-chat", thinking = true, system = "S", messages = msgs)
        val b = body(spec)
        assertEquals("deepseek-reasoner", b["model"]!!.jsonPrimitive.content)
        assertFalse("reasoning_effort" in b)
        assertEquals("Bearer k", spec.headers["Authorization"])
        assertTrue(spec.url.endsWith("/chat/completions"))
    }

    @Test
    fun openai_addsReasoningEffortWhenNoThinkingModel() {
        val b = body(ChatRequests.build(preset("Gemini"), "gemini-x", thinking = true, system = "S", messages = msgs))
        assertEquals("medium", b["reasoning_effort"]!!.jsonPrimitive.content)
        assertEquals("gemini-x", b["model"]!!.jsonPrimitive.content)
    }

    @Test
    fun openai_systemIsFirstMessage() {
        val b = body(ChatRequests.build(preset("Gemini"), "g", thinking = false, system = "S", messages = msgs))
        val first = b["messages"]!!.jsonArray[0].jsonObject
        assertEquals("system", first["role"]!!.jsonPrimitive.content)
        assertEquals("S", first["content"]!!.jsonPrimitive.content)
        assertFalse("reasoning_effort" in b)
    }

    @Test
    fun anthropic_parseReply_skipsThinkingBlocks() {
        val json = """{"content":[{"type":"thinking","thinking":"..."},{"type":"text","text":"Chào"}]}"""
        assertEquals("Chào", ChatRequests.parseReply(ProviderType.ANTHROPIC, json))
    }

    @Test
    fun openai_parseReply() {
        val json = """{"choices":[{"message":{"role":"assistant","content":"Spread là..."}}]}"""
        assertEquals("Spread là...", ChatRequests.parseReply(ProviderType.OPENAI_COMPATIBLE, json))
    }

    @Test
    fun parseError_maps401And429ToVietnamese() {
        assertTrue(ChatRequests.parseError(ProviderType.ANTHROPIC, 401, "{}").startsWith("Key AI không đúng"))
        assertTrue(ChatRequests.parseError(ProviderType.OPENAI_COMPATIBLE, 429, "").startsWith("Đã hết lượt dùng"))
        val other = ChatRequests.parseError(ProviderType.OPENAI_COMPATIBLE, 500, """{"error":{"message":"boom"}}""")
        assertTrue(other.contains("500") && other.contains("boom"))
    }
}

class AiClientTest {
    @Test
    fun send_returnsReply() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":"OK"}}]}"""))
            val cfg = preset("Gemini").copy(baseUrl = server.url("/v1").toString().trimEnd('/'))
            val r = AiClient(OkHttpClient()).send(cfg, "g", false, "S", msgs)
            assertEquals("OK", r.getOrThrow())
            assertEquals("/v1/chat/completions", server.takeRequest().path)
        }
    }

    @Test
    fun send_returnsFailureWithVietnameseMessageOn429() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(429).setBody("{}"))
            val cfg = preset("Claude").copy(baseUrl = server.url("").toString().trimEnd('/'))
            val r = AiClient(OkHttpClient()).send(cfg, "m", false, "S", msgs)
            assertTrue(r.exceptionOrNull()!!.message!!.startsWith("Đã hết lượt dùng"))
        }
    }
}
