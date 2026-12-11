package com.gosu821.ebook.assist

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gosu821.ebook.guide.Guide
import com.gosu821.ebook.guide.GuideEngine
import com.gosu821.ebook.trade.PositionPlanner
import com.gosu821.ebook.trade.PositionPlanner.fmt
import com.gosu821.ebook.trade.Side
import com.gosu821.ebook.trade.TradePlan
import com.gosu821.ebook.ui.components.DotCheck
import com.gosu821.ebook.ui.components.Label
import com.gosu821.ebook.ui.components.NButton
import com.gosu821.ebook.ui.components.NCard
import com.gosu821.ebook.ui.theme.N

private fun BubbleState.plan(): TradePlan? {
    val e = entry.replace(',', '.').toDoubleOrNull() ?: return null
    val s = stop.replace(',', '.').toDoubleOrNull() ?: return null
    val t = target.replace(',', '.').toDoubleOrNull()
    val b = balance.replace(',', '.').toDoubleOrNull() ?: return null
    val r = riskPct.replace(',', '.').toDoubleOrNull() ?: 1.0
    return PositionPlanner.plan(side, e, s, t, b, r)
}

/** The floating dot: red ring when a guide step is waiting, drag to move, tap to open. */
@Composable
fun BubbleDot(state: BubbleState, onTap: () -> Unit, onDrag: (Float, Float) -> Unit, onDragEnd: () -> Unit) {
    val g = state.guide
    val waiting = g != null && GuideEngine.nextStep(g, state.doneSteps(g)) != null && state.screen.inTradingView
    Box(
        Modifier.padding(4.dp).size(52.dp)
            .background(N.Black, CircleShape)
            .border(2.dp, if (waiting) N.Red else N.White, CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(onDragEnd = onDragEnd) { change, drag -> change.consume(); onDrag(drag.x, drag.y) }
            }
            .clickable { onTap() },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(24.dp)) {
            val d = size.width / 4
            for (r in 0 until 4) for (c in 0 until 4) {
                val red = r == 2 && c == 2
                drawCircle(if (red) N.Red else N.White, radius = d * 0.32f, center = Offset(d * c + d / 2, d * r + d / 2))
            }
        }
    }
}

@Composable
fun BubblePanel(
    state: BubbleState,
    close: () -> Unit,
    markStep: (Guide, Int, Boolean) -> Unit,
    ask: (String) -> Unit,
    toggleLines: (Boolean) -> Unit,
    savePlanPrefs: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(8.dp)
            .background(N.Black, RoundedCornerShape(16.dp))
            .border(1.dp, N.Line, RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Bước", "Hỏi", "Lệnh").forEachIndexed { i, t -> NButton(t, accent = state.tab == i) { state.tab = i } }
            Box(Modifier.weight(1f))
            Text("✕", color = N.Grey, modifier = Modifier.clickable { close() }.padding(8.dp))
        }
        val ctx = state.screen
        Label(
            if (ctx.inTradingView) listOfNotNull("TradingView", ctx.symbol, ctx.timeframe).joinToString(" · ")
            else if (AssistHub.accessibilityOn.value) "Chưa thấy TradingView đang mở" else "Trợ năng đang tắt – chỉ có hướng dẫn chữ",
        )
        Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (state.tab) {
                0 -> StepsTab(state, markStep)
                1 -> AskTab(state, ask)
                else -> PlanTab(state, toggleLines, savePlanPrefs)
            }
        }
    }
}

@Composable
private fun LessonPicker(state: BubbleState, current: Guide?) {
    var open by remember { mutableStateOf(false) }
    val c = state.content ?: return
    val auto = state.chosen == null
    val name = current?.let { c.lessons[it.lessonId]?.title } ?: "chưa có"
    NCard(accent = open) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                (if (auto) "Bài: tự động – " else "Bài: ") + name + if (open) "  ▴" else "  ▾",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().clickable { open = !open },
            )
            if (open) {
                Text(
                    "Tự động (theo bài mở trong app)" + if (auto) "  ●" else "",
                    color = if (auto) N.Red else N.White,
                    modifier = Modifier.fillMaxWidth().clickable { state.chosen = null; state.persist(); open = false }.padding(vertical = 6.dp),
                )
                c.roadmap.phases.flatMap { it.lessonIds }.filter { it in c.guides }.forEach { id ->
                    val done = id in state.progress.doneLessons
                    val picked = state.chosen == id
                    Text(
                        (if (done) "✓ " else "") + (c.lessons[id]?.title ?: id) + if (picked) "  ●" else "",
                        color = if (picked) N.Red else N.White,
                        modifier = Modifier.fillMaxWidth().clickable { state.chosen = id; state.persist(); open = false }.padding(vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StepsTab(state: BubbleState, markStep: (Guide, Int, Boolean) -> Unit) {
    val g = state.guide
    LessonPicker(state, g)
    if (g != null) {
        val restarted = g.lessonId in state.restarted
        if (g.lessonId in state.progress.doneLessons || restarted) {
            NButton(if (restarted) "Dùng lại tiến độ trong bài" else "Học lại từ bước 1") {
                state.restarted = if (restarted) state.restarted - g.lessonId else state.restarted + g.lessonId
                if (!restarted) state.guideSteps = state.guideSteps - g.id
                state.persist()
            }
        }
    }
    if (g == null) {
        Text("Bài hiện tại chưa có hướng dẫn thao tác. Mở bài trong app để học tiếp.", style = MaterialTheme.typography.bodySmall)
        return
    }
    val done = state.doneSteps(g)
    val next = GuideEngine.nextStep(g, done)
    Text(g.title, style = MaterialTheme.typography.titleMedium)
    Label("Bài ${state.content?.lessons?.get(g.lessonId)?.title ?: g.lessonId} · ${done.size}/${g.steps.size}")
    g.steps.forEachIndexed { i, st ->
        val found = state.screen.inTradingView && i == next && GuideEngine.findTarget(st, state.screen.nodes) != null
        NCard(accent = i == next) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                DotCheck("${i + 1}. ${st.text}", i in done) { markStep(g, i, i !in done) }
                if (i == next && st.target.isNotEmpty()) {
                    Label(if (found) "Nút cần bấm đang có viền đỏ trên màn hình" else "Tìm nút: ${st.target.first()}", color = if (found) N.Red else N.Grey)
                }
            }
        }
    }
    if (next == null) Text("Xong hướng dẫn bài này. Đánh dấu hoàn thành bài trong app nhé.", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun AskTab(state: BubbleState, ask: (String) -> Unit) {
    val g = state.guide
    val lesson = g?.lessonId?.let { state.content?.lessons?.get(it) }
    val qs = Suggestions.questions(lesson, g, state.screen)
    Label("Chạm để hỏi mentor (mở app, câu hỏi điền sẵn)")
    if (qs.isEmpty()) Text("Chưa có gợi ý cho bài này.", style = MaterialTheme.typography.bodySmall)
    qs.forEach { q -> NCard(onClick = { ask(q) }) { Text(q, style = MaterialTheme.typography.bodyMedium) } }
    state.plan()?.takeIf { it.ok }?.let { p ->
        val plan = "Chấm giúp mình kế hoạch: ${if (state.side == Side.BUY) "Mua" else "Bán"} ${state.symbolOrGold()} " +
            "vào ${state.entry}, SL ${state.stop}${state.target.takeIf { it.isNotBlank() }?.let { ", TP $it" } ?: ""}, " +
            "${fmt(p.ounces)} ounce, rủi ro ${fmt(p.riskUsd)} USD${p.rr?.let { ", R:R 1:${fmt(it)}" } ?: ""}."
        NCard(accent = true, onClick = { ask(plan) }) { Text("Gửi kế hoạch lệnh ở thẻ Lệnh cho mentor chấm", style = MaterialTheme.typography.bodyMedium) }
    }
}

private fun BubbleState.symbolOrGold() = screen.symbol ?: "XAUUSD"

@Composable
private fun PlanTab(state: BubbleState, toggleLines: (Boolean) -> Unit, savePlanPrefs: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NButton("Mua", accent = state.side == Side.BUY) { state.side = Side.BUY }
        NButton("Bán", accent = state.side == Side.SELL) { state.side = Side.SELL }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumField("Giá vào", state.entry, Modifier.weight(1f)) { state.entry = it }
        NumField("Cắt lỗ SL", state.stop, Modifier.weight(1f)) { state.stop = it }
        NumField("Chốt lời TP", state.target, Modifier.weight(1f)) { state.target = it }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumField("Số dư demo (USD)", state.balance, Modifier.weight(1f)) { state.balance = it; savePlanPrefs() }
        NumField("Rủi ro %", state.riskPct, Modifier.weight(1f)) { state.riskPct = it; savePlanPrefs() }
    }
    val p = state.plan()
    when {
        p == null -> Label("Nhập giá vào và SL để tính.")
        !p.ok -> p.problems.forEach { Label("✗ $it", color = N.Red) }
        else -> {
            NCard(accent = true) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Khối lượng: ${fmt(p.ounces)} ounce (MT5: ${fmt(p.lots)} lot)", style = MaterialTheme.typography.titleMedium)
                    Text("Nếu chạm SL: −${fmt(p.riskUsd)} USD", color = N.Red, style = MaterialTheme.typography.bodyMedium)
                    p.rewardUsd?.let { Text("Nếu chạm TP: +${fmt(it)} USD", color = N.Green, style = MaterialTheme.typography.bodyMedium) }
                    p.rr?.let { Label("R:R 1:${fmt(it)} · SL cách ${fmt(p.stopDistance)} USD") }
                }
            }
            p.warnings.forEach { Label("! $it", color = N.Red) }
            Label("Checklist trước khi bấm")
            val checks = listOf(
                "Có cắt lỗ" to true,
                "Rủi ro ≤ ${state.riskPct}% vốn" to p.warnings.none { "quá xa" in it },
                "R:R từ 1:1,5" to ((p.rr ?: 0.0) >= PositionPlanner.MIN_RR),
                "Giờ 20h00–22h15, không có tin mạnh (tự kiểm)" to null,
            )
            checks.forEach { (t, ok) -> Text("${if (ok == null) "○" else if (ok) "●" else "✗"}  $t", color = if (ok == false) N.Red else N.White, style = MaterialTheme.typography.bodySmall) }
        }
    }
    DotCheck("Vẽ vạch Entry / SL / TP lên biểu đồ", state.showLines) { toggleLines(!state.showLines) }
    state.axisStatus?.let { Label(it, color = N.Red) }
    if (state.showLines && state.mapper != null) Label("Đã đọc trục giá. Thu nhỏ bảng (✕) để xem vạch. Cuộn/zoom thì đợi 1–2 giây để vạch theo kịp.")
}

@Composable
private fun NumField(label: String, value: String, modifier: Modifier, onChange: (String) -> Unit) {
    OutlinedTextField(
        value, { v -> onChange(v.filter { it.isDigit() || it == '.' || it == ',' }) }, modifier,
        label = { Text(label, style = MaterialTheme.typography.labelSmall) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

/** Full-screen pass-through layer: red outline on the next button, and the trade plan lines. */
@Composable
fun GuideLayer(state: BubbleState) {
    val ctx = state.screen
    val g = state.guide
    val target = if (ctx.inTradingView && g != null) {
        GuideEngine.nextStep(g, state.doneSteps(g))?.let { i -> GuideEngine.findTarget(g.steps[i], ctx.nodes)?.let { i to it } }
    } else null
    val plan = state.plan()?.takeIf { it.ok }
    val mapper = state.mapper.takeIf { state.showLines && ctx.inTradingView }
    if (target == null && (plan == null || mapper == null)) return
    Canvas(Modifier.fillMaxSize()) {
        val red = N.Red
        target?.let { (i, n) ->
            val pad = 10f
            drawRoundRect(
                red, topLeft = Offset(n.left - pad, n.top - pad), size = Size(n.width + 2 * pad, n.height + 2 * pad),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(18f), style = Stroke(width = 6f),
            )
            drawContext.canvas.nativeCanvas.drawText(
                "Bước ${i + 1}", n.left.toFloat(), (n.top - pad - 12).coerceAtLeast(40f),
                android.graphics.Paint().apply { color = red.toArgb(); textSize = 38f; isFakeBoldText = true; isAntiAlias = true },
            )
        }
        if (plan != null && mapper != null) {
            val e = state.entry.replace(',', '.').toDouble()
            val s = state.stop.replace(',', '.').toDouble()
            val t = state.target.replace(',', '.').toDoubleOrNull()
            val right = size.width * 0.8f
            val green = Color(0xFF3DBE6E)
            fun band(a: Double, b: Double, c: Color) {
                val y1 = mapper.y(a); val y2 = mapper.y(b)
                drawRect(c.copy(alpha = 0.22f), Offset(0f, minOf(y1, y2)), Size(right, kotlin.math.abs(y2 - y1)))
            }
            band(e, s, red)
            t?.let { band(e, it, green) }
            val paint = android.graphics.Paint().apply { textSize = 34f; isAntiAlias = true; isFakeBoldText = true }
            fun line(price: Double, c: Color, text: String) {
                val y = mapper.y(price)
                drawLine(c, Offset(0f, y), Offset(right, y), strokeWidth = 4f)
                paint.color = c.toArgb()
                drawContext.canvas.nativeCanvas.drawText(text, 24f, y - 10f, paint)
            }
            line(s, red, "SL  −${fmt(plan.riskUsd)} USD")
            t?.let { line(it, green, "TP  +${fmt(plan.rewardUsd ?: 0.0)} USD") }
            line(e, Color.White, "VÀO  ${fmt(plan.ounces)} oz${plan.rr?.let { " · R:R 1:${fmt(it)}" } ?: ""}")
        }
    }
}
