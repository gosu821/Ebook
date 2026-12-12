package com.gosu821.ebook.ai

import kotlinx.serialization.Serializable

/** Quota left on the API key, read from the provider's rate-limit response headers. */
@Serializable
data class RateUsage(val remaining: Long, val limit: Long, val unit: String, val reset: String? = null) {
    /** Percent left, 0..100. */
    val percentLeft: Int get() = if (limit <= 0) 0 else ((remaining * 100) / limit).toInt().coerceIn(0, 100)
}

object UsageParser {
    // (prefix, unit): Anthropic first, then the OpenAI-style headers most compatible providers copy.
    private val families = listOf(
        Triple("anthropic-ratelimit-tokens", "token", ""),
        Triple("anthropic-ratelimit-input-tokens", "token", ""),
        Triple("anthropic-ratelimit-requests", "lượt", ""),
        Triple("x-ratelimit", "token", "tokens"),
        Triple("x-ratelimit", "lượt", "requests"),
    )

    /** [headers] names in any case. Null when the provider reports no limit. */
    fun parse(headers: Map<String, String>): RateUsage? {
        val h = headers.mapKeys { it.key.lowercase() }
        for ((prefix, unit, suffix) in families) {
            val (rem, lim, reset) = if (suffix.isEmpty())
                Triple("$prefix-remaining", "$prefix-limit", "$prefix-reset")
            else Triple("$prefix-remaining-$suffix", "$prefix-limit-$suffix", "$prefix-reset-$suffix")
            val remaining = h[rem]?.trim()?.toLongOrNull() ?: continue
            val limit = h[lim]?.trim()?.toLongOrNull() ?: continue
            if (limit <= 0) continue
            return RateUsage(remaining.coerceIn(0, limit), limit, unit, h[reset]?.trim()?.takeIf { it.isNotEmpty() })
        }
        return null
    }
}
