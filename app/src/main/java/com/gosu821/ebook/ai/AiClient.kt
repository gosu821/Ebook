package com.gosu821.ebook.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

class AiClient(client: OkHttpClient) {
    private val http = client.newBuilder().readTimeout(180, TimeUnit.SECONDS).build()

    suspend fun send(
        cfg: ProviderConfig,
        model: String,
        effort: Effort,
        system: String,
        messages: List<ChatMessage>,
        /** Gets the quota left after the call, or null if the provider does not report one. */
        onUsage: (RateUsage?) -> Unit = {},
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            var resp = post(ChatRequests.build(cfg, model, effort, system, messages))
            if (cfg.type == ProviderType.ANTHROPIC && effort != Effort.OFF && ChatRequests.needsLegacyThinking(resp.code, resp.text)) {
                resp = post(ChatRequests.build(cfg, model, effort, system, messages, legacyThinking = true))
            }
            val (code, text) = resp
            UsageParser.parse(resp.headers)?.let(onUsage)
            if (code in 200..299) {
                runCatching { ChatRequests.parseReply(cfg.type, text) }
                    .recoverCatching { throw IOException("Không đọc được câu trả lời từ provider.") }
            } else {
                Result.failure(IOException(ChatRequests.parseError(cfg.type, code, text)))
            }
        } catch (e: IOException) {
            Result.failure(IOException("Không kết nối được tới provider. Kiểm tra mạng."))
        }
    }

    /**
     * Asks for a 1-token reply just to read the quota headers (costs a few tokens).
     * Null when the call fails or the provider reports no limit.
     */
    suspend fun probeUsage(cfg: ProviderConfig, model: String): RateUsage? = withContext(Dispatchers.IO) {
        runCatching {
            val spec = ChatRequests.build(cfg, model, Effort.OFF, ".", listOf(ChatMessage("user", "hi")), maxTokens = 1)
            UsageParser.parse(post(spec).headers)
        }.getOrNull()
    }

    /** Lists the chat models this key can use. */
    suspend fun listModels(cfg: ProviderConfig): Result<List<ModelInfo>> = withContext(Dispatchers.IO) {
        val spec = ChatRequests.modelsRequest(cfg)
        val request = Request.Builder().url(spec.url).apply { spec.headers.forEach { (k, v) -> header(k, v) } }.get().build()
        try {
            http.newCall(request).execute().use { r ->
                val text = r.body?.string().orEmpty()
                if (!r.isSuccessful) return@withContext Result.failure(IOException(ChatRequests.parseError(cfg.type, r.code, text)))
                val list = runCatching { ChatRequests.parseModels(text) }.getOrDefault(emptyList())
                if (list.isEmpty()) Result.failure(IOException("Provider không trả về model nào. Gõ tên model bằng tay."))
                else Result.success(list)
            }
        } catch (e: IOException) {
            Result.failure(IOException("Không kết nối được tới provider. Kiểm tra mạng."))
        }
    }

    private data class Resp(val code: Int, val text: String, val headers: Map<String, String>)

    private fun post(spec: HttpSpec): Resp {
        val request = Request.Builder().url(spec.url).apply {
            spec.headers.forEach { (k, v) -> header(k, v) }
        }.post(spec.body.toRequestBody("application/json".toMediaType())).build()
        return http.newCall(request).execute().use { r ->
            Resp(r.code, r.body?.string().orEmpty(), r.headers.toMultimap().mapValues { it.value.firstOrNull().orEmpty() })
        }
    }
}
