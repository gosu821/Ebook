package com.gosu821.ebook.mentor

import com.gosu821.ebook.content.Block
import com.gosu821.ebook.content.BlockType
import com.gosu821.ebook.content.ContentSet
import com.gosu821.ebook.content.Lesson
import com.gosu821.ebook.content.LessonKind
import com.gosu821.ebook.content.LessonSource
import com.gosu821.ebook.content.Manifest
import com.gosu821.ebook.content.Phase
import com.gosu821.ebook.content.Roadmap
import com.gosu821.ebook.progress.Progress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MentorMemoryTest {
    private fun lesson(id: String, title: String, kind: LessonKind = LessonKind.ROADMAP, source: LessonSource? = null) =
        Lesson(id, title, kind, listOf(Block(BlockType.EXPLAIN, "x")), source = source)

    private val content = ContentSet(
        Manifest(1, "x", emptyList()),
        Roadmap(listOf(Phase("p1", "Tuần 1", "1", listOf("a", "b")))),
        mapOf(
            "a" to lesson("a", "Bài A"), "b" to lesson("b", "Bài B"),
            "n1" to lesson("n1", "Pip là gì", LessonKind.NOTE, LessonSource("Preschool", "u")),
        ),
        emptyList(), "prompt",
    )

    @Test fun roadmapMarksDoneAndCurrent() {
        val text = MentorMemory.roadmap(content, Progress(doneLessons = setOf("a")), "b")
        assertTrue(text.contains("Tuần 1 (1/2)"))
        assertTrue(text.contains("✓ Bài A"))
        assertTrue(text.contains("▶ Bài B"))
    }

    @Test fun notesGroupedByLevel() = assertTrue(MentorMemory.notes(content).contains("Preschool: Pip là gì"))

    @Test fun emptyNotesGiveNoSection() = assertEquals("", MentorMemory.notesSection("  \n"))

    @Test fun notesAreCapped() =
        assertTrue(MentorMemory.notesSection("x".repeat(10_000)).length < MentorMemory.MAX_NOTES + 100)

    @Test fun logListsRecentMessagesPerThread() {
        val log = MentorMemory.renderLog(
            mapOf("a" to listOf(StoredMessage("user", "Pip là gì?"), StoredMessage("assistant", "Là đơn vị nhỏ nhất.")), "g" to emptyList()),
        ) { if (it == "a") "Bài A" else it }
        assertTrue(log.contains("## Bài A"))
        assertTrue(log.contains("**Mình:** Pip là gì?"))
        assertTrue(log.contains("**Mentor:** Là đơn vị nhỏ nhất."))
        assertTrue(!log.contains("## g"))
    }
}
