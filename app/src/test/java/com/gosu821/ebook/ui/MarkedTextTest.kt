package com.gosu821.ebook.ui

import androidx.compose.ui.text.font.FontStyle
import com.gosu821.ebook.progress.Mark
import com.gosu821.ebook.progress.MarkStyle
import com.gosu821.ebook.ui.components.markdownPlainText
import com.gosu821.ebook.ui.components.markedText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkedTextTest {
    @Test
    fun plainTextDropsBoldMarkers() {
        assertEquals("Spread là chi phí", markdownPlainText("**Spread** là chi phí", 0))
        assertEquals("hai", markdownPlainText("một\n\n- hai", 1))
        assertNull(markdownPlainText("| a |\n|---|\n| b |", 0))
    }

    @Test
    fun marksApplyOnPlainOffsets() {
        val t = markedText("**Spread** là chi phí", listOf(Mark(0, 6, MarkStyle.ITALIC), Mark(14, 99, MarkStyle.RED)))
        assertEquals("Spread là chi phí", t.text)
        assertTrue(t.spanStyles.any { it.item.fontStyle == FontStyle.Italic && it.start == 0 && it.end == 6 })
        assertTrue(t.spanStyles.any { it.start == 14 && it.end == t.text.length })
    }
}
