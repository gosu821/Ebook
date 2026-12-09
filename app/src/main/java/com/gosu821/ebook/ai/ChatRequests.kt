package com.gosu821.ebook.ai

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

object ChatRequests {
    private const val THINKING_BUDGET = 8000

    fun build(cfg: ProviderConfig, model: String, thinking: Boolean, system: String, messages: List<ChatMessage>): HttpSpec {
        val base = cfg.baseUrl.trimEnd('/')
        val useThinking = thinking && cfg.thinkingSupported
        return when (cfg.type) {
            ProviderType.ANTHROPIC -> HttpSpec(
                url = "$base/v1/messages",
                headers = mapOf(
                    "x-api-key" to cfg.apiKey,
                    "anthropic-version" to "2023-06-01",
                    "content-type" to "application/json",
                ),
                body = buildJsonObject {
                    put("model", model)
                    put("max_tokens", if (useThinking) 16000 else 4096)
                    put("system", system)
                    put("messages", messagesJson(messages))
                    if (useThinking) putJsonObject("thinking") {
                        put("type", "enabled")
                        put("budget_tokens", THINKING_BUDGET)
                    }
                }.toString(),
            )
            ProviderType.OPENAI_COMPATIBLE -> HttpSpec(
                url = "$base/chat/completions",
                headers = mapOf("Authorization" to "Bearer ${cfg.apiKey}", "content-type" to "application/json"),
                body = buildJsonObject {
                    put("model", if (useThinking && cfg.thinkingModel != null) cfg.thinkingModel else model)
                    put("messages", messagesJson(listOf(ChatMessage("system", system)) + messages))
                    if (useThinking && cfg.thinkingModel == null) put("reasoning_effort", "medium")
                }.toString(),
            )
        }
    }

    private fun messagesJson(messages: List<ChatMessage>) = buildJsonArray {
        messages.forEach { m -> add(buildJsonObject { put("role", m.role); put("content", m.text) }) }
    }

    fun parseReply(type: ProviderType, json: String): String {
        val root = Json.parseToJsonElement(json).jsonObject
        return when (type) {
            ProviderType.ANTHROPIC -> root["content"]!!.jsonArray
                .map { it.jsonObject }
                .filter { it["type"]?.jsonPrimitive?.content == "text" }
                .joinToString("") { it["text"]!!.jsonPrimitive.content }
            ProviderType.OPENAI_COMPATIBLE -> root["choices"]!!.jsonArray[0].jsonObject["message"]!!
                .jsonObject["content"]!!.jsonPrimitive.content
        }
    }

    fun parseError(type: ProviderType, httpCode: Int, body: String): String = when (httpCode) {
        401, 403 -> "Key AI không đúng hoặc đã bị thu hồi. Kiểm tra lại trong Cài đặt."
        429 -> "Đã hết lượt dùng của provider này. Thử lại sau hoặc dùng nút Hỏi qua app Claude/Gemini."
        else -> {
            val detail = runCatching {
                val err = Json.parseToJsonElement(body).jsonObject["error"]
                when (err) {
                    is JsonObject -> err["message"]?.jsonPrimitive?.content
                    else -> err?.jsonPrimitive?.content
                }
            }.getOrNull()
            "Lỗi từ provider (mã $httpCode)." + (detail?.let { " $it" } ?: "")
        }
    }
}
