package com.gosu821.ebook.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressLogTest {
    private val p0 = Progress()

    @Test
    fun record_addsEntriesForNewItems() {
        val new = p0.copy(
            doneTasks = setOf("a/t1"), quizAnswers = mapOf("a/q1" to "2 ounce"),
            doneLessons = setOf("a"), pinnedLessonId = "b",
        )
        val log = ProgressLog.record(ProgressLog(), p0, new, now = 100)
        assertEquals(Entry("1", 100), log.entries["task:a/t1"])
        assertEquals(Entry("2 ounce", 100), log.entries["quiz:a/q1"])
        assertEquals(Entry("1", 100), log.entries["lesson:a"])
        assertEquals(Entry("b", 100), log.entries["pin"])
    }

    @Test
    fun record_tombstonesRemovedItems() {
        val done = p0.copy(doneTasks = setOf("a/t1"))
        val log1 = ProgressLog.record(ProgressLog(), p0, done, now = 100)
        val log2 = ProgressLog.record(log1, done, p0, now = 200)
        assertEquals(Entry("1", 200, d = true), log2.entries["task:a/t1"])
        assertFalse("a/t1" in log2.toProgress().doneTasks)
    }

    @Test
    fun record_unchangedItemsKeepTimestamp() {
        val done = p0.copy(doneTasks = setOf("a/t1"))
        val log1 = ProgressLog.record(ProgressLog(), p0, done, now = 100)
        val log2 = ProgressLog.record(log1, done, done.copy(doneLessons = setOf("a")), now = 300)
        assertEquals(100L, log2.entries["task:a/t1"]!!.t)
    }

    @Test
    fun merge_newerTimestampWins() {
        val local = ProgressLog(entries = mapOf("quiz:a/q1" to Entry("cũ", 100)))
        val remote = ProgressLog(entries = mapOf("quiz:a/q1" to Entry("mới", 200)))
        assertEquals("mới", local.merge(remote).entries["quiz:a/q1"]!!.v)
        assertEquals("mới", remote.merge(local).entries["quiz:a/q1"]!!.v)
    }

    @Test
    fun merge_tieKeepsRemote() {
        val local = ProgressLog(entries = mapOf("pin" to Entry("x", 5)))
        val remote = ProgressLog(entries = mapOf("pin" to Entry("y", 5)))
        assertEquals("y", local.merge(remote).entries["pin"]!!.v)
    }

    @Test
    fun merge_keepsEntriesOnlyOnOneSide() {
        val local = ProgressLog(entries = mapOf("lesson:a" to Entry("1", 1)))
        val remote = ProgressLog(entries = mapOf("lesson:b" to Entry("1", 2)))
        assertEquals(setOf("lesson:a", "lesson:b"), local.merge(remote).entries.keys)
    }

    @Test
    fun toProgress_roundTrip() {
        val p = p0.copy(
            doneTasks = setOf("a/t1"), quizAnswers = mapOf("a/q1" to "x"), revealedQuiz = setOf("a/q1"),
            doneLessons = setOf("a"), doneMilestones = setOf("m1"), pinnedLessonId = "b",
        )
        assertEquals(p, ProgressLog.record(ProgressLog(), p0, p, now = 1).toProgress())
    }

    @Test
    fun json_roundTripAndBadJson() {
        val log = ProgressLog(entries = mapOf("lesson:a" to Entry("1", 7, d = true)))
        assertEquals(log, ProgressLog.fromJson(log.toJson()))
        assertTrue(ProgressLog.fromJson("{oops").entries.isEmpty())
    }
}
