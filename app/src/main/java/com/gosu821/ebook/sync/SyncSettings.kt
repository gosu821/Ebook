package com.gosu821.ebook.sync

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

/** Holds the GitHub token for gosu821/ebook-progress, encrypted on device. */
class SyncSettings(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "sync",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    var token: String?
        get() = prefs.getString("github_token", null)
        set(value) = prefs.edit().putString("github_token", value?.trim()).apply()

    var lastSyncAt: Long
        get() = prefs.getLong("last_sync_at", 0L)
        set(value) = prefs.edit().putLong("last_sync_at", value).apply()
}
