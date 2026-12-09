package com.gosu821.ebook.progress

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One synced progress item: value, last-modified time (ms) and tombstone flag. */
@Serializable
data class Entry(val v: String, val t: Long, val d: Boolean = false)

/**
 * Per-item last-write-wins log, shared by the app and the chat via gosu821/ebook-progress/progress.json.
 * Keys: task:<lesson>/<task>, quiz:<lesson>/<quiz>, reveal:<lesson>/<quiz>, lesson:<id>, milestone:<id>, pin.
 */
@Serializable
data class ProgressLog(val schema: Int = 1, val entries: Map<String, Entry> = emptyMap()) {

    fun toProgress(): Progress {
        val live = entries.filterValues { !it.d }
        fun ids(prefix: String) = live.keys.filter { it.startsWith(prefix) }.map { it.removePrefix(prefix) }.toSet()
        return Progress(
            doneTasks = ids(TASK),
            quizAnswers = live.filterKeys { it.startsWith(QUIZ) }.mapKeys { it.key.removePrefix(QUIZ) }.mapValues { it.value.v },
            revealedQuiz = ids(REVEAL),
            doneLessons = ids(LESSON),
            doneMilestones = ids(MILESTONE),
            pinnedLessonId = live[PIN]?.v,
            marks = live.filterKeys { it.startsWith(MARK) }.mapKeys { it.key.removePrefix(MARK) }.mapValues { it.value.v },
        )
    }

    /** Merges with [remote]: newer `t` wins per key; ties keep the remote entry. */
    fun merge(remote: ProgressLog): ProgressLog {
        val keys = entries.keys + remote.entries.keys
        return ProgressLog(schema, keys.associateWith { k ->
            val a = entries[k]
            val b = remote.entries[k]
            when {
                a == null -> b!!
                b == null -> a
                a.t > b.t -> a
                else -> b
            }
        })
    }

    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        private const val TASK = "task:"
        private const val QUIZ = "quiz:"
        private const val REVEAL = "reveal:"
        private const val LESSON = "lesson:"
        private const val MILESTONE = "milestone:"
        private const val PIN = "pin"
        private const val MARK = "mark:"
        private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

        /** Strict parse: throws on bad JSON, so sync never overwrites a remote file it could not read. */
        fun parse(text: String): ProgressLog = json.decodeFromString(serializer(), text)

        fun fromJson(text: String): ProgressLog =
            runCatching { json.decodeFromString(serializer(), text) }.getOrDefault(ProgressLog())

        private fun flatten(p: Progress): Map<String, String> = buildMap {
            p.doneTasks.forEach { put(TASK + it, "1") }
            p.quizAnswers.forEach { (k, v) -> put(QUIZ + k, v) }
            p.revealedQuiz.forEach { put(REVEAL + it, "1") }
            p.doneLessons.forEach { put(LESSON + it, "1") }
            p.doneMilestones.forEach { put(MILESTONE + it, "1") }
            p.pinnedLessonId?.let { put(PIN, it) }
            p.marks.forEach { (k, v) -> if (v.isNotEmpty()) put(MARK + k, v) }
        }

        /** Records the difference between [old] and [new] into [log] at time [now]. */
        fun record(log: ProgressLog, old: Progress, new: Progress, now: Long): ProgressLog {
            val before = flatten(old)
            val after = flatten(new)
            val changed = log.entries.toMutableMap()
            after.forEach { (k, v) -> if (before[k] != v) changed[k] = Entry(v, now) }
            before.forEach { (k, v) -> if (k !in after) changed[k] = Entry(v, now, d = true) }
            return log.copy(entries = changed)
        }
    }
}
