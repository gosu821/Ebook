package com.gosu821.ebook.ui

import com.gosu821.ebook.ui.components.MarkdownBlocks
import com.gosu821.ebook.ui.components.MdBlock
import com.gosu821.ebook.ui.theme.isAsciiLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownBlocksTest {
    @Test
    fun parse_paragraphsSplitOnBlankLine() {
        val b = MarkdownBlocks.parse("Dòng một\nnối tiếp\n\nĐoạn hai")
        assertEquals(listOf(MdBlock.Paragraph("Dòng một nối tiếp"), MdBlock.Paragraph("Đoạn hai")), b)
    }

    @Test
    fun parse_bulletsAndNested() {
        val b = MarkdownBlocks.parse("- Lãi suất\n    - cao thì mạnh\n- Lạm phát")
        assertEquals(
            listOf(MdBlock.Bullet(0, "Lãi suất"), MdBlock.Bullet(1, "cao thì mạnh"), MdBlock.Bullet(0, "Lạm phát")),
            b,
        )
    }

    @Test
    fun parse_numbered() {
        val b = MarkdownBlocks.parse("1. Học\n2. Tập")
        assertEquals(listOf(MdBlock.Numbered(1, "Học"), MdBlock.Numbered(2, "Tập")), b)
    }

    @Test
    fun parse_pipeTable() {
        val md = "| Mã | Nước | Biệt danh |\n| --- | --- | --- |\n| USD | Mỹ | Buck |\n| JPY | Nhật | Yen |"
        val t = MarkdownBlocks.parse(md).single() as MdBlock.Table
        assertEquals(3, t.rows.size)
        assertEquals(listOf("USD", "Mỹ", "Buck"), t.rows[1])
        assertTrue(t.rows.all { it.size == 3 })
    }

    @Test
    fun parse_fencedCode() {
        val b = MarkdownBlocks.parse("Trước\n\n```\n1. Giờ: …\n2. SL: …\n```\n\nSau")
        assertEquals(MdBlock.Code("1. Giờ: …\n2. SL: …"), b[1])
        assertEquals(MdBlock.Paragraph("Sau"), b[2])
    }

    @Test
    fun spans_boldAndPlain() {
        assertEquals(
            listOf(MarkdownBlocks.Span("Quy tắc: ", false), MarkdownBlocks.Span("không có SL", true), MarkdownBlocks.Span(" thì thôi", false)),
            MarkdownBlocks.spans("Quy tắc: **không có SL** thì thôi"),
        )
    }

    @Test
    fun asciiLabel() {
        assertTrue(isAsciiLabel("XAU/USD"))
        assertTrue(isAsciiLabel("TRADING 10"))
        assertFalse(isAsciiLabel("HÔM NAY"))
    }
}
