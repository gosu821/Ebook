package com.gosu821.ebook.content

import android.content.res.AssetManager
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

/** Reads content files by path relative to the content root. Returns null when missing or unreachable. */
fun interface ContentSource {
    fun read(path: String): String?
}

class AssetContentSource(private val assets: AssetManager) : ContentSource {
    override fun read(path: String): String? =
        try {
            assets.open("content/$path").bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            null
        }
}

class DirContentSource(private val dir: File) : ContentSource {
    override fun read(path: String): String? {
        val f = File(dir, path)
        return if (f.isFile) f.readText() else null
    }
}

class HttpContentSource(private val client: OkHttpClient, private val baseUrl: String) : ContentSource {
    override fun read(path: String): String? =
        try {
            client.newCall(Request.Builder().url(baseUrl.trimEnd('/') + "/" + path).build()).execute().use { r ->
                if (r.isSuccessful) r.body?.string() else null
            }
        } catch (e: IOException) {
            null
        }
}

const val CONTENT_BASE_URL = "https://raw.githubusercontent.com/gosu821/ebook/main/content/"
