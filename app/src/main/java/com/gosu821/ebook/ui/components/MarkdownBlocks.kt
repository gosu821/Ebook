package com.gosu821.ebook.ui.components

sealed interface MdBlock {
    data class Paragraph(val text: String) : MdBlock
    data class Bullet(val level: Int, val text: String) : MdBlock
    data class Numbered(val number: Int, val text: String) : MdBlock
    data class Table(val rows: List<List<String>>) : MdBlock
    data class Code(val text: String) : MdBlock
}

/** Minimal Markdown subset used by lesson content: paragraphs, bullets, numbered lists, pipe tables, fences, **bold**. */
object MarkdownBlocks {
    data class Span(val text: String, val bold: Boolean)

    private val bullet = Regex("""^( *)[-*] (.*)$""")
    private val numbered = Regex("""^ *(\d+)\. (.*)$""")
    private val separator = Regex("""^\|?[\s:|-]+\|?$""")

    fun parse(md: String): List<MdBlock> {
        val out = mutableListOf<MdBlock>()
        val para = StringBuilder()
        fun flush() {
            if (para.isNotBlank()) out += MdBlock.Paragraph(para.toString().trim())
            para.clear()
        }
        val lines = md.replace("\r", "").lines()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            when {
                trimmed.startsWith("```") -> {
                    flush()
                    val code = mutableListOf<String>()
                    i++
                    while (i < lines.size && !lines[i].trim().startsWith("```")) code += lines[i++]
                    out += MdBlock.Code(code.joinToString("\n"))
                }
                trimmed.startsWith("|") -> {
                    flush()
                    val rows = mutableListOf<List<String>>()
                    while (i < lines.size && lines[i].trim().startsWith("|")) {
                        val row = lines[i].trim()
                        if (!separator.matches(row)) rows += row.trim('|').split("|").map { it.trim() }
                        i++
                    }
                    out += MdBlock.Table(rows)
                    continue
                }
                trimmed.isEmpty() -> flush()
                bullet.matches(line) -> {
                    flush()
                    val m = bullet.find(line)!!
                    out += MdBlock.Bullet((m.groupValues[1].length + 2) / 4, m.groupValues[2].trim())
                }
                numbered.matches(line) -> {
                    flush()
                    val m = numbered.find(line)!!
                    out += MdBlock.Numbered(m.groupValues[1].toInt(), m.groupValues[2].trim())
                }
                else -> {
                    if (para.isNotEmpty()) para.append(' ')
                    para.append(trimmed)
                }
            }
            i++
        }
        flush()
        return out
    }

    fun spans(text: String): List<Span> {
        val out = mutableListOf<Span>()
        val parts = text.split("**")
        parts.forEachIndexed { idx, part -> if (part.isNotEmpty()) out += Span(part, bold = idx % 2 == 1) }
        return out
    }
}
