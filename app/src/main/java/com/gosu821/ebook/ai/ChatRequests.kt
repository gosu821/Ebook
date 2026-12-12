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
    /** Token budgets for older Claude models that only take `thinking.budget_tokens`. */
    fun legacyBudget(effort: Effort): Int = when (effort) {
        Effort.OFF -> 0
        Effort.LOW -> 2048
        Effort.MEDIUM -> 8000
        Effort.HIGH -> 16000
    }

    /**
     * Builds a chat request. For Claude, [legacyThinking] = false uses adaptive thinking with
     * `output_config.effort` (current models); true uses `budget_tokens` (older models).
     */
    fun build(
        cfg: ProviderConfig, model: String, effort: Effort, system: String, messages: List<ChatMessage>,
        legacyThinking: Boolean = false,
        /** Cap on reply length; used by the tiny quota probe. */
        maxTokens: Int? = null,
    ): HttpSpec {
        val base = cfg.baseUrl.trimEnd('/')
        val e = if (cfg.thinkingSupported) effort else Effort.OFF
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
                    put("max_tokens", maxTokens ?: if (e == Effort.OFF) 4096 else if (legacyThinking) legacyBudget(e) + 4096 else 16000)
                    put("system", system)
                    put("messages", messagesJson(messages))
                    if (e != Effort.OFF) {
                        if (legacyThinking) putJsonObject("thinking") {
                            put("type", "enabled")
                            put("budget_tokens", legacyBudget(e))
                        } else {
                            putJsonObject("thinking") { put("type", "adaptive") }
                            putJsonObject("output_config") { put("effort", e.api!!) }
                        }
                    }
                }.toString(),
            )
            ProviderType.OPENAI_COMPATIBLE -> HttpSpec(
                url = "$base/chat/completions",
                headers = mapOf("Authorization" to "Bearer ${cfg.apiKey}", "content-type" to "application/json"),
                body = buildJsonObject {
                    val thinkModel = cfg.thinkingModel
                    put("model", if (e != Effort.OFF && thinkModel != null) thinkModel else model)
                    put("messages", messagesJson(listOf(ChatMessage("system", system)) + messages))
                    maxTokens?.let { put("max_tokens", it) }
                    if (e != Effort.OFF && thinkModel == null) {
                        if ("openrouter.ai" in base) putJsonObject("reasoning") { put("effort", e.api!!) }
                        else put("reasoning_effort", e.api!!)
                    }
                }.toString(),
            )
        }
    }

    /** True when a Claude 400 error says the model does not take adaptive thinking / effort. */
    fun needsLegacyThinking(httpCode: Int, body: String): Boolean =
        httpCode == 400 && listOf("adaptive", "output_config", "effort").any { body.contains(it, ignoreCase = true) }

    fun modelsRequest(cfg: ProviderConfig): HttpSpec {
        val base = cfg.baseUrl.trimEnd('/')
        return when (cfg.type) {
            ProviderType.ANTHROPIC -> HttpSpec(
                "$base/v1/models?limit=100",
                mapOf("x-api-key" to cfg.apiKey, "anthropic-version" to "2023-06-01"), "",
            )
            ProviderType.OPENAI_COMPATIBLE -> HttpSpec("$base/models", mapOf("Authorization" to "Bearer ${cfg.apiKey}"), "")
        }
    }

    private val notChat = Regex("embed|tts|whisper|dall-e|moderation|image|audio|transcribe|aqa|imagen|veo|realtime|search|rerank", RegexOption.IGNORE_CASE)

    /** Parses a model list (Anthropic or OpenAI-style `data[]`), keeping chat models only. */
    fun parseModels(json: String): List<ModelInfo> {
        val data = Json.parseToJsonElement(json).jsonObject["data"]?.jsonArray ?: return emptyList()
        return data.mapNotNull { el ->
            val o = el.jsonObject
            val id = o["id"]?.jsonPrimitive?.content?.removePrefix("models/") ?: return@mapNotNull null
            if (notChat.containsMatchIn(id)) return@mapNotNull null
            val name = (o["display_name"] ?: o["name"])?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: id
            ModelInfo(id, name)
        }.distinctBy { it.id }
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
