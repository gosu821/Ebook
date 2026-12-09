package com.gosu821.ebook.progress

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface ProgressStore {
    val progress: Flow<Progress>
    val log: Flow<ProgressLog>
    suspend fun update(transform: (Progress) -> Progress)
    suspend fun replaceLog(log: ProgressLog)
    suspend fun mergeRemote(remote: ProgressLog)
}

private val Context.progressDataStore by preferencesDataStore(name = "progress")
private val LOG_KEY = stringPreferencesKey("progress_log_json")

/** Persists the sync log; every change is recorded with the current time so it can merge with the chat side. */
class DataStoreProgressStore(private val context: Context) : ProgressStore {
    override val log: Flow<ProgressLog> =
        context.progressDataStore.data.map { prefs -> prefs[LOG_KEY]?.let(ProgressLog::fromJson) ?: ProgressLog() }

    override val progress: Flow<Progress> = log.map { it.toProgress() }

    override suspend fun update(transform: (Progress) -> Progress) {
        context.progressDataStore.edit { prefs ->
            val current = prefs[LOG_KEY]?.let(ProgressLog::fromJson) ?: ProgressLog()
            val old = current.toProgress()
            prefs[LOG_KEY] = ProgressLog.record(current, old, transform(old), System.currentTimeMillis()).toJson()
        }
    }

    override suspend fun replaceLog(log: ProgressLog) {
        context.progressDataStore.edit { it[LOG_KEY] = log.toJson() }
    }

    override suspend fun mergeRemote(remote: ProgressLog) {
        context.progressDataStore.edit { prefs ->
            val current = prefs[LOG_KEY]?.let(ProgressLog::fromJson) ?: ProgressLog()
            prefs[LOG_KEY] = current.merge(remote).toJson()
        }
    }
}
