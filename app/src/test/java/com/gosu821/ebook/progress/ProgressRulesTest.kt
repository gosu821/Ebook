package com.gosu821.ebook.progress

import com.gosu821.ebook.content.ContentSet
import com.gosu821.ebook.content.Lesson
import com.gosu821.ebook.content.LessonKind
import com.gosu821.ebook.content.Manifest
import com.gosu821.ebook.content.Phase
import com.gosu821.ebook.content.Quiz
import com.gosu821.ebook.content.Roadmap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressRulesTest {
    private val roadmap = Roadmap(listOf(Phase("p1", "Làm quen", "1", listOf("a", "b", "c"))))
    private val empty = Progress()

    @Test
    fun currentLesson_isFirstUnfinished() {
        assertEquals("b", ProgressRules.currentLessonId(roadmap, empty.copy(doneLessons = setOf("a"))))
    }

    @Test
    fun currentLesson_prefersPinned() {
        assertEquals("c", ProgressRules.currentLessonId(roadmap, empty.copy(pinnedLessonId = "c")))
    }

    @Test
    fun currentLesson_skipsUnknownIds() {
        val p = empty.copy(doneLessons = setOf("old-id", "a"), pinnedLessonId = "gone")
        assertEquals("b", ProgressRules.currentLessonId(roadmap, p))
    }

    @Test
    fun currentLesson_nullWhenAllDone() {
        assertNull(ProgressRules.currentLessonId(roadmap, empty.copy(doneLessons = setOf("a", "b", "c"))))
    }

    @Test
    fun phaseCompletion_countsLessons() {
        assertEquals(2 to 3, ProgressRules.phaseCompletion(roadmap.phases[0], empty.copy(doneLessons = setOf("a", "c", "zzz"))))
    }

    @Test
    fun exportText_listsDoneLessonsAndQuizAnswers() {
        val lesson = Lesson("a", "Mua và bán", LessonKind.ROADMAP, emptyList(), quiz = listOf(Quiz("q1", "Câu?", "Đáp")))
        val content = ContentSet(Manifest(1, "x", emptyList()), roadmap, mapOf("a" to lesson), emptyList(), "")
        val p = empty.copy(doneLessons = setOf("a"), quizAnswers = mapOf("a/q1" to "mình bán đồng yên"))
        val text = ProgressRules.exportText(content, p)
        assertTrue(text.contains("Mua và bán"))
        assertTrue(text.contains("mình bán đồng yên"))
    }

    @Test
    fun progress_roundTripsJson() {
        val p = empty.copy(doneTasks = setOf("a/t1"), quizAnswers = mapOf("a/q1" to "x"), pinnedLessonId = "b")
        assertEquals(p, Progress.fromJson(p.toJson()))
    }

    @Test
    fun progress_fromBadJson_isEmpty() {
        assertEquals(Progress(), Progress.fromJson("{oops"))
    }
}
