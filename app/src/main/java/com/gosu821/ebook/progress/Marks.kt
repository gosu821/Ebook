package com.gosu821.ebook.progress

/** A text highlight the reader added. Offsets index the paragraph's plain text (Markdown `**` removed). */
enum class MarkStyle(val code: Char) {
    BOLD('b'), ITALIC('i'), UNDERLINE('u'), RED('r'), GREEN('g');

    companion object {
        fun of(c: Char) = entries.firstOrNull { it.code == c }
    }
}

data class Mark(val start: Int, val end: Int, val style: MarkStyle)

/** Encoding "start-end-code;..." (stored in progress.json as `mark:<lesson>/<block>.<para>`) and range edits. */
object Marks {
    private val colors = setOf(MarkStyle.RED, MarkStyle.GREEN)

    fun encode(marks: List<Mark>): String = marks.joinToString(";") { "${it.start}-${it.end}-${it.style.code}" }

    fun decode(text: String): List<Mark> = text.split(';').mapNotNull { part ->
        val p = part.split('-')
        if (p.size != 3 || p[2].length != 1) return@mapNotNull null
        val s = p[0].toIntOrNull() ?: return@mapNotNull null
        val e = p[1].toIntOrNull() ?: return@mapNotNull null
        val st = MarkStyle.of(p[2][0]) ?: return@mapNotNull null
        if (s < 0 || e <= s) null else Mark(s, e, st)
    }

    /** Adds [style] on [start, end), or removes it if the whole range already has it. Red and green replace each other. */
    fun toggle(marks: List<Mark>, length: Int, start: Int, end: Int, style: MarkStyle): List<Mark> {
        val (s, e) = clamp(length, start, end) ?: return marks
        val grid = toGrid(marks, maxOf(length, marks.maxOfOrNull { it.end } ?: 0))
        val remove = (s until e).all { style in grid[it] }
        for (i in s until e) {
            if (remove) grid[i].remove(style)
            else {
                if (style in colors) grid[i].removeAll(colors)
                grid[i].add(style)
            }
        }
        return fromGrid(grid)
    }

    fun clear(marks: List<Mark>, length: Int, start: Int, end: Int): List<Mark> {
        val (s, e) = clamp(length, start, end) ?: return marks
        val grid = toGrid(marks, maxOf(length, marks.maxOfOrNull { it.end } ?: 0))
        for (i in s until e) grid[i].clear()
        return fromGrid(grid)
    }

    private fun clamp(length: Int, start: Int, end: Int): Pair<Int, Int>? {
        val s = minOf(start, end).coerceIn(0, length)
        val e = maxOf(start, end).coerceIn(0, length)
        return if (e > s) s to e else null
    }

    private fun toGrid(marks: List<Mark>, n: Int): Array<MutableSet<MarkStyle>> {
        val g = Array(n) { mutableSetOf<MarkStyle>() }
        marks.forEach { m -> for (i in m.start until minOf(m.end, n)) g[i].add(m.style) }
        return g
    }

    private fun fromGrid(g: Array<MutableSet<MarkStyle>>): List<Mark> {
        val out = mutableListOf<Mark>()
        MarkStyle.entries.forEach { st ->
            var i = 0
            while (i < g.size) {
                if (st in g[i]) {
                    val s = i
                    while (i < g.size && st in g[i]) i++
                    out += Mark(s, i, st)
                } else i++
            }
        }
        return out.sortedWith(compareBy({ it.start }, { it.style.ordinal }))
    }
}
