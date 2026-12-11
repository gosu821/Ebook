package com.gosu821.ebook.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Manifest(
    val contentVersion: Int,
    val updatedAt: String,
    val files: List<ManifestFile>,
)

@Serializable
data class ManifestFile(val path: String, val sha256: String)

@Serializable
data class Roadmap(val phases: List<Phase>)

@Serializable
data class Phase(
    val id: String,
    val title: String,
    val weeks: String,
    val lessonIds: List<String>,
    val milestones: List<Milestone> = emptyList(),
)

@Serializable
data class Milestone(val id: String, val text: String)

@Serializable
enum class LessonKind {
    @SerialName("roadmap") ROADMAP,
    @SerialName("note") NOTE,
}

@Serializable
enum class BlockType {
    @SerialName("explain") EXPLAIN,
    @SerialName("why") WHY,
    @SerialName("example") EXAMPLE,
    @SerialName("apply_gold") APPLY_GOLD,
    @SerialName("tasks") TASKS,
    @SerialName("table") TABLE,
    @SerialName("formula") FORMULA,
    @SerialName("text") TEXT,
}

@Serializable
data class Block(val type: BlockType, val markdown: String)

@Serializable
data class Task(val id: String, val text: String)

@Serializable
data class Quiz(val id: String, val question: String, val answer: String)

@Serializable
data class Lesson(
    val id: String,
    val title: String,
    val kind: LessonKind,
    val blocks: List<Block>,
    val tasks: List<Task> = emptyList(),
    val quiz: List<Quiz> = emptyList(),
    /** Original lesson on the web (Babypips notes): course level and link. */
    val source: LessonSource? = null,
)

@Serializable
data class LessonSource(val level: String, val url: String)

/** Babypips School of Pipsology courses in order, for the Notes tab. */
val BABYPIPS_LEVELS = listOf(
    "Preschool", "Kindergarten", "Elementary", "Middle School", "Summer School", "High School",
    "Undergraduate - Freshman", "Undergraduate - Sophomore", "Undergraduate - Junior", "Undergraduate - Senior", "Graduation",
)
const val BABYPIPS_SCHOOL_URL = "https://www.babypips.com/learn/forex"

@Serializable
data class GlossaryEntry(val term: String, val meaning: String, val source: String = "")

data class ContentSet(
    val manifest: Manifest,
    val roadmap: Roadmap,
    val lessons: Map<String, Lesson>,
    val glossary: List<GlossaryEntry>,
    val mentorPrompt: String,
    /** Step-by-step TradingView guides, by lesson id. */
    val guides: Map<String, com.gosu821.ebook.guide.Guide> = emptyMap(),
)
