package com.gosu821.ebook.sync

import com.gosu821.ebook.progress.ProgressLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Base64

sealed interface SyncResult {
    data class Synced(val log: ProgressLog, val pushed: Boolean) : SyncResult
    data object NoToken : SyncResult
    data object Offline : SyncResult
    data class AuthError(val message: String) : SyncResult
    data class Failed(val message: String) : SyncResult
}

fun interface ProgressSyncer {
    suspend fun sync(local: ProgressLog, token: String?): SyncResult
}

/** Two-way sync of [ProgressLog] with a JSON file in a private GitHub repo via the Contents API. */
class GitHubProgressSync(
    private val client: OkHttpClient,
    private val apiBase: String = "https://api.github.com",
    private val repo: String = "gosu821/ebook-progress",
    private val path: String = "progress.json",
) : ProgressSyncer {
    private val url get() = "${apiBase.trimEnd('/')}/repos/$repo/contents/$path"

    private class Remote(val log: ProgressLog, val sha: String?)
    private class HttpError(val code: Int) : Exception()

    override suspend fun sync(local: ProgressLog, token: String?): SyncResult = withContext(Dispatchers.IO) {
        if (token.isNullOrBlank()) return@withContext SyncResult.NoToken
        try {
            repeat(2) { attempt ->
                val remote = fetch(token)
                val merged = local.merge(remote.log)
                if (merged == remote.log && remote.sha != null) return@withContext SyncResult.Synced(merged, pushed = false)
                val code = push(token, merged, remote.sha)
                if (code in 200..299) return@withContext SyncResult.Synced(merged, pushed = true)
                if ((code == 409 || code == 422) && attempt == 0) return@repeat
                throw HttpError(code)
            }
            SyncResult.Failed("Không ghi được tiến độ lên GitHub.")
        } catch (e: HttpError) {
            when (e.code) {
                401, 403 -> SyncResult.AuthError("GitHub token không đúng hoặc không có quyền ghi repo ebook-progress.")
                404 -> SyncResult.AuthError("Không thấy repo ebook-progress với token này.")
                else -> SyncResult.Failed("GitHub báo lỗi (mã ${e.code}).")
            }
        } catch (e: IOException) {
            SyncResult.Offline
        } catch (e: Exception) {
            SyncResult.Failed("Lỗi đồng bộ: ${e.javaClass.simpleName} ${e.message.orEmpty()}".trim())
        }
    }

    private fun request(token: String) = Request.Builder().url(url)
        .header("Authorization", "Bearer $token")
        .header("Accept", "application/vnd.github+json")
        .header("X-GitHub-Api-Version", "2022-11-28")
        .header("User-Agent", "xau-ebook")

    private fun fetch(token: String): Remote =
        client.newCall(request(token).get().build()).execute().use { r ->
            when {
                r.code == 404 -> Remote(ProgressLog(), null)
                !r.isSuccessful -> throw HttpError(r.code)
                else -> {
                    val obj = Json.parseToJsonElement(r.body!!.string()).jsonObject
                    val b64 = obj["content"]!!.jsonPrimitive.content
                    Remote(ProgressLog.parse(String(Base64.getMimeDecoder().decode(b64), Charsets.UTF_8)), obj["sha"]!!.jsonPrimitive.content)
                }
            }
        }

    private fun push(token: String, log: ProgressLog, sha: String?): Int {
        val body = buildJsonObject {
            put("message", "progress: sync from app")
            put("content", Base64.getEncoder().encodeToString(log.toJson().toByteArray()))
            if (sha != null) put("sha", sha)
        }.toString()
        return client.newCall(request(token).put(body.toRequestBody("application/json".toMediaType())).build())
            .execute().use { it.code }
    }
}
