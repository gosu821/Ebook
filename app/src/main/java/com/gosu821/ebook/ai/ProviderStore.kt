package com.gosu821.ebook.ai

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.serialization.builtins.ListSerializer
import com.gosu821.ebook.mentor.ProviderRepo
import kotlinx.serialization.json.Json

/** Stores provider configs (including API keys) encrypted on device. */
class ProviderStore(context: Context) : ProviderRepo {
    private val prefs = EncryptedSharedPreferences.create(
        context,
        "providers",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(ProviderConfig.serializer())

    override fun load(): List<ProviderConfig> =
        prefs.getString("list", null)?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() } ?: emptyList()

    override fun save(list: List<ProviderConfig>) {
        prefs.edit().putString("list", json.encodeToString(serializer, list)).apply()
    }
}
