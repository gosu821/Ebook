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
        thinking: Boolean,
        system: String,
        messages: List<ChatMessage>,
    ): Result<String> = withContext(Dispatchers.IO) {
        val spec = ChatRequests.build(cfg, model, thinking, system, messages)
        val request = Request.Builder().url(spec.url).apply {
            spec.headers.forEach { (k, v) -> header(k, v) }
        }.post(spec.body.toRequestBody("application/json".toMediaType())).build()
        try {
            http.newCall(request).execute().use { r ->
                val text = r.body?.string().orEmpty()
                if (r.isSuccessful) {
                    runCatching { ChatRequests.parseReply(cfg.type, text) }
                        .recoverCatching { throw IOException("Không đọc được câu trả lời từ provider.") }
                } else {
                    Result.failure(IOException(ChatRequests.parseError(cfg.type, r.code, text)))
                }
            }
        } catch (e: IOException) {
            Result.failure(IOException("Không kết nối được tới provider. Kiểm tra mạng."))
        }
    }
}
