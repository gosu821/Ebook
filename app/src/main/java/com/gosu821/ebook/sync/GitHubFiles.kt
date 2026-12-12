package com.gosu821.ebook.sync

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64

class GitHubFile(val text: String, val sha: String)

/** Reads and writes single text files in the private progress repo (GitHub Contents API). */
class GitHubFiles(
    private val client: OkHttpClient,
    private val apiBase: String = "https://api.github.com",
    private val repo: String = "gosu821/ebook-progress",
) {
    private fun request(token: String, path: String) = Request.Builder()
        .url("${apiBase.trimEnd('/')}/repos/$repo/contents/$path")
        .header("Authorization", "Bearer $token")
        .header("Accept", "application/vnd.github+json")
        .header("X-GitHub-Api-Version", "2022-11-28")
        .header("User-Agent", "xau-ebook")

    /** The file, or null when it does not exist (404). Throws on other errors or no network. */
    fun read(token: String, path: String): GitHubFile? =
        client.newCall(request(token, path).get().build()).execute().use { r ->
            if (r.code == 404) return null
            check(r.isSuccessful) { "GitHub báo lỗi ${r.code} khi đọc $path" }
            val obj = Json.parseToJsonElement(r.body!!.string()).jsonObject
            GitHubFile(
                String(Base64.getMimeDecoder().decode(obj["content"]!!.jsonPrimitive.content), Charsets.UTF_8),
                obj["sha"]!!.jsonPrimitive.content,
            )
        }

    /** Creates or replaces [path]. [sha] is the current sha when it exists. Returns the HTTP code. */
    fun write(token: String, path: String, text: String, sha: String?, message: String): Int {
        val body = buildJsonObject {
            put("message", message)
            put("content", Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8)))
            if (sha != null) put("sha", sha)
        }.toString()
        return client.newCall(request(token, path).put(body.toRequestBody("application/json".toMediaType())).build())
            .execute().use { it.code }
    }
}
