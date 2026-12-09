package com.gosu821.ebook.progress

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MarksTest {
    @Test
    fun encodeDecodeRoundTrip() {
        val m = listOf(Mark(0, 5, MarkStyle.BOLD), Mark(7, 9, MarkStyle.RED))
        assertEquals("0-5-b;7-9-r", Marks.encode(m))
        assertEquals(m, Marks.decode("0-5-b;7-9-r"))
    }

    @Test
    fun decodeIgnoresGarbage() {
        assertEquals(listOf(Mark(1, 2, MarkStyle.ITALIC)), Marks.decode("x;1-2-i;5-3-b;1-2-z;"))
        assertTrue(Marks.decode("").isEmpty())
    }

    @Test
    fun toggleAddsThenRemoves() {
        val added = Marks.toggle(emptyList(), 10, 2, 6, MarkStyle.UNDERLINE)
        assertEquals(listOf(Mark(2, 6, MarkStyle.UNDERLINE)), added)
        assertEquals(emptyList<Mark>(), Marks.toggle(added, 10, 2, 6, MarkStyle.UNDERLINE))
    }

    @Test
    fun toggleRemovingMiddleSplits() {
        val m = Marks.toggle(listOf(Mark(0, 10, MarkStyle.BOLD)), 10, 3, 5, MarkStyle.BOLD)
        assertEquals(listOf(Mark(0, 3, MarkStyle.BOLD), Mark(5, 10, MarkStyle.BOLD)), m)
    }

    @Test
    fun partialCoverageAddsAndMerges() {
        val m = Marks.toggle(listOf(Mark(0, 4, MarkStyle.ITALIC)), 10, 2, 8, MarkStyle.ITALIC)
        assertEquals(listOf(Mark(0, 8, MarkStyle.ITALIC)), m)
    }

    @Test
    fun redAndGreenAreExclusive() {
        val m = Marks.toggle(listOf(Mark(0, 6, MarkStyle.RED)), 10, 2, 4, MarkStyle.GREEN)
        assertEquals(listOf(Mark(0, 2, MarkStyle.RED), Mark(2, 4, MarkStyle.GREEN), Mark(4, 6, MarkStyle.RED)), m.sortedBy { it.start })
    }

    @Test
    fun clearRemovesAllStylesInRange() {
        val m = Marks.clear(listOf(Mark(0, 6, MarkStyle.RED), Mark(0, 6, MarkStyle.BOLD)), 10, 0, 6)
        assertTrue(m.isEmpty())
    }

    @Test
    fun outOfRangeIsClampedAndEmptyRangeIsNoop() {
        assertEquals(listOf(Mark(8, 10, MarkStyle.BOLD)), Marks.toggle(emptyList(), 10, 8, 99, MarkStyle.BOLD))
        assertTrue(Marks.toggle(emptyList(), 10, 4, 4, MarkStyle.BOLD).isEmpty())
    }

    @Test
    fun marksSyncThroughProgressLog() {
        val p = Progress(marks = mapOf("w1-l1.1/0.1" to "0-3-g"))
        val log = ProgressLog.record(ProgressLog(), Progress(), p, 5)
        assertEquals("0-3-g", log.entries["mark:w1-l1.1/0.1"]?.v)
        assertEquals(p.marks, log.toProgress().marks)
        val cleared = ProgressLog.record(log, p, Progress(), 6)
        assertTrue(cleared.toProgress().marks.isEmpty())
    }
}
