package com.gosu821.ebook.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class ReleaseInfo(val tag: String, val apkUrl: String, val notes: String)

fun interface ReleaseSource {
    suspend fun latest(): ReleaseInfo?
}

const val RELEASES_LATEST_URL = "https://api.github.com/repos/gosu821/ebook/releases/latest"

object ReleaseChecker {
    fun parse(json: String): ReleaseInfo? = runCatching {
        val root = Json.parseToJsonElement(json).jsonObject
        val apk = root["assets"]!!.jsonArray.map { it.jsonObject }
            .firstOrNull { it["name"]?.jsonPrimitive?.content?.endsWith(".apk") == true } ?: return null
        ReleaseInfo(
            tag = root["tag_name"]!!.jsonPrimitive.content,
            apkUrl = apk["browser_download_url"]!!.jsonPrimitive.content,
            notes = root["body"]?.jsonPrimitive?.content.orEmpty(),
        )
    }.getOrNull()

    fun isNewer(currentVersionName: String, tag: String): Boolean {
        val cur = parts(currentVersionName) ?: return false
        val new = parts(tag) ?: return false
        for (i in 0 until maxOf(cur.size, new.size)) {
            val a = cur.getOrElse(i) { 0 }
            val b = new.getOrElse(i) { 0 }
            if (a != b) return b > a
        }
        return false
    }

    private fun parts(v: String): List<Int>? =
        v.removePrefix("v").split('.').map { it.toIntOrNull() ?: return null }
}
