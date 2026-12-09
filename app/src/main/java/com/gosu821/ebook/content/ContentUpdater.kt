package com.gosu821.ebook.content

import java.security.MessageDigest

object ContentUpdater {
    fun isNewer(local: Manifest?, remote: Manifest): Boolean =
        local == null || remote.contentVersion > local.contentVersion

    fun filesToFetch(local: Manifest?, remote: Manifest): List<String> {
        val known = local?.files?.associate { it.path to it.sha256 } ?: emptyMap()
        return remote.files.filter { known[it.path] != it.sha256 }.map { it.path }
    }

    fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
