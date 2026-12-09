package com.gosu821.ebook.ai

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Stores provider configs (including API keys) encrypted on device. */
class ProviderStore(context: Context) {
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "providers",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(ProviderConfig.serializer())

    fun load(): List<ProviderConfig> =
        prefs.getString("list", null)?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() } ?: emptyList()

    fun save(list: List<ProviderConfig>) {
        prefs.edit().putString("list", json.encodeToString(serializer, list)).apply()
    }
}
