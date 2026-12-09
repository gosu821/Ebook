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
    fun anthropic_effortUsesAdaptiveThinkingAndOutputConfig() {
        val spec = ChatRequests.build(preset("Claude"), "claude-sonnet-5-5", Effort.HIGH, system = "S", messages = msgs)
        assertTrue(spec.url.endsWith("/v1/messages"))
        assertEquals("k", spec.headers["x-api-key"])
        assertEquals("2023-06-01", spec.headers["anthropic-version"])
        val b = body(spec)
        assertEquals("adaptive", b["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals("high", b["output_config"]!!.jsonObject["effort"]!!.jsonPrimitive.content)
        assertEquals("S", b["system"]!!.jsonPrimitive.content)
    }

    @Test
    fun anthropic_legacyUsesBudgetPerEffort() {
        val b = body(ChatRequests.build(preset("Claude"), "old", Effort.LOW, "S", msgs, legacyThinking = true))
        assertEquals("enabled", b["thinking"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertEquals(2048, b["thinking"]!!.jsonObject["budget_tokens"]!!.jsonPrimitive.int)
        assertEquals(2048 + 4096, b["max_tokens"]!!.jsonPrimitive.int)
        assertFalse("output_config" in b)
    }

    @Test
    fun anthropic_noThinkingFieldWhenOff() {
        val b = body(ChatRequests.build(preset("Claude"), "m", Effort.OFF, system = "S", messages = msgs))
        assertFalse("thinking" in b)
        assertFalse("output_config" in b)
        assertEquals(4096, b["max_tokens"]!!.jsonPrimitive.int)
    }

    @Test
    fun legacyFallbackDetectsUnsupportedEffort() {
        assertTrue(ChatRequests.needsLegacyThinking(400, """{"error":{"message":"thinking.type: adaptive is not supported"}}"""))
        assertFalse(ChatRequests.needsLegacyThinking(401, "adaptive"))
        assertFalse(ChatRequests.needsLegacyThinking(400, "max_tokens too large"))
    }

    @Test
    fun openai_usesThinkingModelWhenSet() {
        val spec = ChatRequests.build(preset("DeepSeek"), "deepseek-chat", Effort.MEDIUM, system = "S", messages = msgs)
        val b = body(spec)
        assertEquals("deepseek-reasoner", b["model"]!!.jsonPrimitive.content)
        assertFalse("reasoning_effort" in b)
        assertEquals("Bearer k", spec.headers["Authorization"])
        assertTrue(spec.url.endsWith("/chat/completions"))
    }

    @Test
    fun openai_sendsChosenReasoningEffort() {
        val b = body(ChatRequests.build(preset("Gemini"), "gemini-x", Effort.LOW, system = "S", messages = msgs))
        assertEquals("low", b["reasoning_effort"]!!.jsonPrimitive.content)
        assertEquals("gemini-x", b["model"]!!.jsonPrimitive.content)
    }

    @Test
    fun openrouter_usesReasoningObject() {
        val b = body(ChatRequests.build(preset("OpenRouter"), "x/y", Effort.HIGH, system = "S", messages = msgs))
        assertEquals("high", b["reasoning"]!!.jsonObject["effort"]!!.jsonPrimitive.content)
        assertFalse("reasoning_effort" in b)
    }

    @Test
    fun effortIgnoredWhenProviderHasNoThinking() {
        val b = body(ChatRequests.build(preset("Gemini").copy(thinkingSupported = false), "g", Effort.HIGH, "S", msgs))
        assertFalse("reasoning_effort" in b)
    }

    @Test
    fun parseModels_anthropicAndOpenAiShapes() {
        val anth = ChatRequests.parseModels("""{"data":[{"id":"claude-sonnet-5-5","display_name":"Claude Sonnet 5.5","type":"model"}],"has_more":false}""")
        assertEquals(listOf(ModelInfo("claude-sonnet-5-5", "Claude Sonnet 5.5")), anth)
        val gem = ChatRequests.parseModels("""{"object":"list","data":[{"id":"models/gemini-2.5-flash","object":"model"},{"id":"models/text-embedding-004"},{"id":"models/imagen-3"}]}""")
        assertEquals(listOf(ModelInfo("gemini-2.5-flash", "gemini-2.5-flash")), gem)
        assertTrue(ChatRequests.parseModels("""{"error":"x"}""").isEmpty())
    }

    @Test
    fun modelsRequest_headersPerType() {
        val a = ChatRequests.modelsRequest(preset("Claude"))
        assertTrue(a.url.endsWith("/v1/models?limit=100"))
        assertEquals("k", a.headers["x-api-key"])
        val o = ChatRequests.modelsRequest(preset("DeepSeek"))
        assertEquals("https://api.deepseek.com/models", o.url)
        assertEquals("Bearer k", o.headers["Authorization"])
    }

    @Test
    fun openai_systemIsFirstMessage() {
        val b = body(ChatRequests.build(preset("Gemini"), "g", Effort.OFF, system = "S", messages = msgs))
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
            val r = AiClient(OkHttpClient()).send(cfg, "g", Effort.OFF, "S", msgs)
            assertEquals("OK", r.getOrThrow())
            assertEquals("/v1/chat/completions", server.takeRequest().path)
        }
    }

    @Test
    fun send_returnsFailureWithVietnameseMessageOn429() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(429).setBody("{}"))
            val cfg = preset("Claude").copy(baseUrl = server.url("").toString().trimEnd('/'))
            val r = AiClient(OkHttpClient()).send(cfg, "m", Effort.OFF, "S", msgs)
            assertTrue(r.exceptionOrNull()!!.message!!.startsWith("Đã hết lượt dùng"))
        }
    }

    @Test
    fun send_fallsBackToLegacyThinkingOn400() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":{"message":"adaptive thinking is not supported on this model"}}"""))
            server.enqueue(MockResponse().setBody("""{"content":[{"type":"text","text":"OK"}]}"""))
            val cfg = preset("Claude").copy(baseUrl = server.url("").toString().trimEnd('/'))
            val r = AiClient(OkHttpClient()).send(cfg, "old", Effort.MEDIUM, "S", msgs)
            assertEquals("OK", r.getOrThrow())
            server.takeRequest()
            val retry = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
            assertEquals(8000, retry["thinking"]!!.jsonObject["budget_tokens"]!!.jsonPrimitive.int)
        }
    }

    @Test
    fun listModels_readsList() = runTest {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("""{"data":[{"id":"deepseek-chat"},{"id":"deepseek-reasoner"}]}"""))
            val cfg = preset("DeepSeek").copy(baseUrl = server.url("").toString().trimEnd('/'))
            val r = AiClient(OkHttpClient()).listModels(cfg).getOrThrow()
            assertEquals(listOf("deepseek-chat", "deepseek-reasoner"), r.map { it.id })
            assertEquals("/models", server.takeRequest().path)
        }
    }
}
