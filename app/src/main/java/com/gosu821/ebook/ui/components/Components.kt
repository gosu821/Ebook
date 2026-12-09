package com.gosu821.ebook.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import com.gosu821.ebook.progress.Mark
import com.gosu821.ebook.progress.MarkStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.gosu821.ebook.ui.theme.Doto
import com.gosu821.ebook.ui.theme.N
import com.gosu821.ebook.ui.theme.SpaceMono
import com.gosu821.ebook.ui.theme.isAsciiLabel
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Big title: dot-matrix font when ASCII (like "SYSTEM"), otherwise spaced mono uppercase. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, size: Int = 34) {
    val up = text.uppercase()
    if (isAsciiLabel(up)) {
        Text(up, modifier = modifier, fontFamily = Doto, fontWeight = FontWeight.Bold, fontSize = size.sp, color = N.White, letterSpacing = 2.sp)
    } else {
        Text(up, modifier = modifier, fontFamily = SpaceMono, fontWeight = FontWeight.Bold, fontSize = (size * 0.62).sp, color = N.White, letterSpacing = 3.sp)
    }
}

/** Small spaced uppercase label, like "NOTHING ICONPACK". */
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = N.Grey) {
    Text(text.uppercase(), modifier = modifier, style = MaterialTheme.typography.labelSmall, color = color)
}

/** Grid of dots used as a divider (the dotted band under the sample header). */
@Composable
fun DotDivider(modifier: Modifier = Modifier, rows: Int = 2) {
    Canvas(modifier.fillMaxWidth().height((rows * 6).dp)) {
        val step = 6.dp.toPx()
        val r = 1.2.dp.toPx()
        var y = step / 2
        repeat(rows) { row ->
            var x = step / 2 + if (row % 2 == 1) step / 2 else 0f
            while (x < size.width) {
                drawCircle(N.Grey, r, Offset(x, y))
                x += step
            }
            y += step
        }
    }
}

/** Row of dots: filled = done, red = current, hollow = to do. */
@Composable
fun DotProgress(done: Int, total: Int, modifier: Modifier = Modifier, currentIndex: Int? = null, dot: Dp = 8.dp) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(total) { i ->
            Canvas(Modifier.size(dot)) {
                val c = Offset(size.width / 2, size.height / 2)
                when {
                    i == currentIndex -> drawCircle(N.Red, size.minDimension / 2, c)
                    i < done -> drawCircle(N.White, size.minDimension / 2, c)
                    else -> drawCircle(N.Grey, size.minDimension / 2 - 1f, c, style = Stroke(1.5f))
                }
            }
        }
    }
}

/** Status dot for a lesson. */
@Composable
fun StatusDot(done: Boolean, current: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.size(10.dp)) {
        val c = Offset(size.width / 2, size.height / 2)
        when {
            current -> drawCircle(N.Red, size.minDimension / 2, c)
            done -> drawCircle(N.White, size.minDimension / 2, c)
            else -> drawCircle(N.Grey, size.minDimension / 2 - 1f, c, style = Stroke(1.5f))
        }
    }
}

enum class DotIconKind { HOME, ROADMAP, NOTES, MENTOR, SETTINGS, CHECK, SYNC }

/** Simple dot-drawn icons in the style of the Nothing icon pack: a dotted ring plus a glyph. */
@Composable
fun DotIcon(kind: DotIconKind, modifier: Modifier = Modifier, color: Color = N.White) {
    Canvas(modifier.size(24.dp)) {
        val r = 1.1.dp.toPx()
        val cx = size.width / 2
        val cy = size.height / 2
        val ring = size.minDimension / 2 - r
        fun dot(x: Float, y: Float) = drawCircle(color, r, Offset(x, y))
        fun dottedRing(radius: Float, n: Int) = repeat(n) { i ->
            val a = 2 * PI * i / n
            dot(cx + radius * cos(a).toFloat(), cy + radius * sin(a).toFloat())
        }
        fun dottedLine(x1: Float, y1: Float, x2: Float, y2: Float, n: Int) = repeat(n) { i ->
            val t = if (n == 1) 0f else i / (n - 1f)
            dot(x1 + (x2 - x1) * t, y1 + (y2 - y1) * t)
        }
        drawGlyph(kind, cx, cy, ring, ::dot, ::dottedRing, ::dottedLine)
    }
}

private fun DrawScope.drawGlyph(
    kind: DotIconKind, cx: Float, cy: Float, ring: Float,
    dot: (Float, Float) -> Unit,
    dottedRing: (Float, Int) -> Unit,
    dottedLine: (Float, Float, Float, Float, Int) -> Unit,
) {
    val s = ring * 0.5f
    when (kind) {
        DotIconKind.HOME -> {
            dottedRing(ring, 20)
            dottedLine(cx - s, cy, cx, cy - s, 3); dottedLine(cx, cy - s, cx + s, cy, 3)
            dottedLine(cx - s * 0.7f, cy, cx - s * 0.7f, cy + s, 3); dottedLine(cx + s * 0.7f, cy, cx + s * 0.7f, cy + s, 3)
        }
        DotIconKind.ROADMAP -> {
            dottedLine(cx - ring, cy - s, cx + ring, cy - s, 7)
            dottedLine(cx - ring, cy, cx + ring * 0.4f, cy, 5)
            dottedLine(cx - ring, cy + s, cx + ring * 0.7f, cy + s, 6)
        }
        DotIconKind.NOTES -> {
            dottedLine(cx - s, cy - ring, cx - s, cy + ring, 6); dottedLine(cx + s, cy - ring, cx + s, cy + ring, 6)
            dottedLine(cx - s, cy - ring, cx + s, cy - ring, 3); dottedLine(cx - s, cy + ring, cx + s, cy + ring, 3)
            dottedLine(cx - s * 0.4f, cy - s * 0.4f, cx + s * 0.4f, cy - s * 0.4f, 2)
        }
        DotIconKind.MENTOR -> {
            dottedRing(ring, 20)
            dot(cx - s * 0.6f, cy); dot(cx, cy); dot(cx + s * 0.6f, cy)
        }
        DotIconKind.SETTINGS -> {
            dottedRing(ring, 14); dottedRing(ring * 0.45f, 8)
        }
        DotIconKind.CHECK -> {
            dottedRing(ring, 20)
            dottedLine(cx - s, cy, cx - s * 0.2f, cy + s * 0.7f, 3); dottedLine(cx - s * 0.2f, cy + s * 0.7f, cx + s, cy - s * 0.6f, 4)
        }
        DotIconKind.SYNC -> {
            dottedRing(ring, 16)
            dottedLine(cx, cy - s, cx, cy + s, 4)
        }
    }
}

/** Thin outlined card, no shadow. */
@Composable
fun NCard(modifier: Modifier = Modifier, accent: Boolean = false, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier
            .fillMaxWidth()
            .border(BorderStroke(1.dp, if (accent) N.Red else N.Line), shape)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(14.dp),
    ) { content() }
}

/** Outlined pill button in the Nothing style. */
@Composable
fun NButton(text: String, modifier: Modifier = Modifier, accent: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        modifier
            .border(BorderStroke(1.dp, if (!enabled) N.Line else if (accent) N.Red else N.White), RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = if (enabled) N.White else N.Grey, textAlign = TextAlign.Center)
    }
}

/** Dotted checkbox row. */
@Composable
fun DotCheck(text: String, checked: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Canvas(Modifier.padding(top = 4.dp).size(14.dp)) {
            if (checked) drawCircle(N.White, size.minDimension / 2)
            else drawCircle(N.Grey, size.minDimension / 2 - 1f, style = Stroke(1.5f))
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = if (checked) N.Grey else N.White)
    }
}

/**
 * Renders lesson Markdown. [marks] returns the reader's highlights for paragraph number `i`;
 * when [onParagraphClick] is set, tapping a paragraph, bullet or numbered line calls it with that number.
 */
@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    marks: (Int) -> List<Mark> = { emptyList() },
    onParagraphClick: ((Int) -> Unit)? = null,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MarkdownBlocks.parse(markdown).forEachIndexed { i, block ->
            val tap = if (onParagraphClick != null) Modifier.clickable { onParagraphClick(i) } else Modifier
            when (block) {
                is MdBlock.Paragraph -> RichText(block.text, marks(i), tap)
                is MdBlock.Bullet -> Row(Modifier.padding(start = (block.level * 16).dp)) {
                    Text("•  ", style = MaterialTheme.typography.bodyMedium, color = N.Grey)
                    RichText(block.text, marks(i), tap)
                }
                is MdBlock.Numbered -> Row {
                    Text("${block.number}.  ", style = MaterialTheme.typography.bodyMedium, color = N.Grey)
                    RichText(block.text, marks(i), tap)
                }
                is MdBlock.Code -> Box(
                    Modifier.fillMaxWidth().border(BorderStroke(1.dp, N.Line), RoundedCornerShape(6.dp))
                        .horizontalScroll(rememberScrollState()).padding(10.dp),
                ) { Text(block.text, fontFamily = SpaceMono, fontSize = 12.sp, color = N.White) }
                is MdBlock.Table -> MdTable(block.rows)
            }
        }
    }
}

/** Text of a Markdown block line with `**` removed; mark offsets index this string. */
fun markdownPlainText(markdown: String, index: Int): String? = when (val b = MarkdownBlocks.parse(markdown).getOrNull(index)) {
    is MdBlock.Paragraph -> MarkdownBlocks.spans(b.text).joinToString("") { it.text }
    is MdBlock.Bullet -> MarkdownBlocks.spans(b.text).joinToString("") { it.text }
    is MdBlock.Numbered -> MarkdownBlocks.spans(b.text).joinToString("") { it.text }
    else -> null
}

/** Builds styled text: Markdown bold plus the reader's highlights. */
fun markedText(text: String, marks: List<Mark>): AnnotatedString = buildAnnotatedString {
    var pos = 0
    MarkdownBlocks.spans(text).forEach { span ->
        if (span.bold) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(span.text) } else append(span.text)
        pos += span.text.length
    }
    marks.forEach { m ->
        val s = m.start.coerceIn(0, length)
        val e = m.end.coerceIn(0, length)
        if (e > s) addStyle(markStyle(m.style), s, e)
    }
}

fun markStyle(style: MarkStyle): SpanStyle = when (style) {
    MarkStyle.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
    MarkStyle.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
    MarkStyle.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
    MarkStyle.RED -> SpanStyle(color = N.Red, fontWeight = FontWeight.SemiBold)
    MarkStyle.GREEN -> SpanStyle(color = N.Green, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun RichText(text: String, marks: List<Mark>, modifier: Modifier = Modifier) {
    Text(markedText(text, marks), modifier, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun MdTable(rows: List<List<String>>) {
    Column(Modifier.horizontalScroll(rememberScrollState()).border(BorderStroke(1.dp, N.Line), RoundedCornerShape(6.dp))) {
        rows.forEachIndexed { r, cells ->
            Row {
                cells.forEach { cell ->
                    Text(
                        cell,
                        modifier = Modifier.widthIn(min = 90.dp, max = 220.dp).padding(8.dp),
                        style = if (r == 0) MaterialTheme.typography.labelMedium else MaterialTheme.typography.bodySmall.copy(color = N.White),
                    )
                }
            }
            if (r < rows.lastIndex) DotDivider(rows = 1)
        }
    }
}
