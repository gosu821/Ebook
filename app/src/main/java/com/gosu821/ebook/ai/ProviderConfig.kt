package com.gosu821.ebook.ai

import kotlinx.serialization.Serializable

@Serializable
enum class ProviderType { OPENAI_COMPATIBLE, ANTHROPIC }

@Serializable
data class ProviderConfig(
    val id: String,
    val name: String,
    val type: ProviderType,
    val baseUrl: String,
    val apiKey: String,
    val models: List<String>,
    val thinkingModel: String? = null,
    val thinkingSupported: Boolean = true,
    /** Display names from the provider's model list, by model id. */
    val modelNames: Map<String, String> = emptyMap(),
    /** Last model and effort picked on the Mentor screen. */
    val selectedModel: String? = null,
    val effort: Effort = Effort.OFF,
) {
    fun displayName(model: String): String = modelNames[model] ?: model
}

/** How hard the model thinks before answering, like the effort menu in the Claude app. */
@Serializable
enum class Effort(val label: String, val api: String?) {
    OFF("Tắt", null), LOW("Low", "low"), MEDIUM("Medium", "medium"), HIGH("High", "high");
}

data class ModelInfo(val id: String, val name: String)

data class ChatMessage(val role: String, val text: String)

data class HttpSpec(val url: String, val headers: Map<String, String>, val body: String)

/** Templates the user can add from Settings; the key is always entered by the user. */
val PROVIDER_PRESETS: List<ProviderConfig> = listOf(
    ProviderConfig("claude", "Claude", ProviderType.ANTHROPIC, "https://api.anthropic.com", "", emptyList()),
    ProviderConfig(
        "gemini", "Gemini", ProviderType.OPENAI_COMPATIBLE,
        "https://generativelanguage.googleapis.com/v1beta/openai", "", emptyList(),
    ),
    ProviderConfig(
        "deepseek", "DeepSeek", ProviderType.OPENAI_COMPATIBLE, "https://api.deepseek.com", "",
        listOf("deepseek-chat"), thinkingModel = "deepseek-reasoner",
    ),
    ProviderConfig("openrouter", "OpenRouter", ProviderType.OPENAI_COMPATIBLE, "https://openrouter.ai/api/v1", "", emptyList()),
)
