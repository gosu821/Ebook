package com.gosu821.ebook.progress

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface ProgressStore {
    val progress: Flow<Progress>
    suspend fun update(transform: (Progress) -> Progress)
}

private val Context.progressDataStore by preferencesDataStore(name = "progress")
private val PROGRESS_KEY = stringPreferencesKey("progress_json")

class DataStoreProgressStore(private val context: Context) : ProgressStore {
    override val progress: Flow<Progress> =
        context.progressDataStore.data.map { prefs -> prefs[PROGRESS_KEY]?.let(Progress::fromJson) ?: Progress() }

    override suspend fun update(transform: (Progress) -> Progress) {
        context.progressDataStore.edit { prefs ->
            val current = prefs[PROGRESS_KEY]?.let(Progress::fromJson) ?: Progress()
            prefs[PROGRESS_KEY] = transform(current).toJson()
        }
    }
}
