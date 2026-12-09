package com.gosu821.ebook.progress

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** User progress. Task and quiz keys are namespaced "<lessonId>/<itemId>". */
@Serializable
data class Progress(
    val doneTasks: Set<String> = emptySet(),
    val quizAnswers: Map<String, String> = emptyMap(),
    val revealedQuiz: Set<String> = emptySet(),
    val doneLessons: Set<String> = emptySet(),
    val doneMilestones: Set<String> = emptySet(),
    val pinnedLessonId: String? = null,
    /** Reader highlights: "<lessonId>/<block>.<para>" → [Marks.encode] string. */
    val marks: Map<String, String> = emptyMap(),
) {
    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun fromJson(text: String): Progress =
            runCatching { json.decodeFromString(serializer(), text) }.getOrDefault(Progress())

        fun key(lessonId: String, itemId: String) = "$lessonId/$itemId"
    }
}
