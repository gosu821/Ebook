package com.gosu821.ebook.guide

import com.gosu821.ebook.assist.ScreenContext
import com.gosu821.ebook.assist.Suggestions
import com.gosu821.ebook.content.ContentParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuideEngineTest {
    private val guide = Guide(
        "g", "w2-l2.1", "Đặt lệnh",
        listOf(GuideStep("Bấm Buy", listOf("Buy", "Mua"), "t1"), GuideStep("Đoán lời lỗ"), GuideStep("Bấm Sell", listOf("Sell"))),
        listOf("Câu 1"),
    )

    @Test
    fun nextStep_skipsDone_nullWhenFinished() {
        assertEquals(0, GuideEngine.nextStep(guide, emptySet()))
        assertEquals(2, GuideEngine.nextStep(guide, setOf(0, 1)))
        assertNull(GuideEngine.nextStep(guide, setOf(0, 1, 2)))
    }

    @Test
    fun findTarget_prefersExactClickableSmallest() {
        val nodes = listOf(
            ScreenNode("Buy 4,215.30", 0, 0, 500, 200, clickable = false),
            ScreenNode("Buy", 10, 10, 110, 60, clickable = true),
            ScreenNode("Buy", 0, 0, 400, 300, clickable = true),
            ScreenNode("Buyers", 0, 0, 10, 10, clickable = true),
        )
        assertEquals(ScreenNode("Buy", 10, 10, 110, 60, true), GuideEngine.findTarget(guide.steps[0], nodes))
    }

    @Test
    fun findTarget_wordMatchAndMisses() {
        assertEquals("Buy 4,215.30", GuideEngine.findTarget(guide.steps[0], listOf(ScreenNode("Buy 4,215.30", 0, 0, 50, 20)))?.text)
        assertNull(GuideEngine.findTarget(guide.steps[0], listOf(ScreenNode("Buyers", 0, 0, 5, 5))))
        assertNull(GuideEngine.findTarget(guide.steps[1], listOf(ScreenNode("Buy", 0, 0, 5, 5))))
        assertNull(GuideEngine.findTarget(guide.steps[0], listOf(ScreenNode("Buy", 0, 0, 0, 0))))
    }

    @Test
    fun parseGuideJson() {
        val g = ContentParser.guide("""{"id":"g","lessonId":"a","title":"T","steps":[{"text":"x"},{"text":"y","target":["Buy"],"taskId":"t1"}],"extra":1}""")
        assertEquals(listOf("Buy"), g.steps[1].target)
        assertEquals(emptyList<String>(), g.questions)
    }

    @Test
    fun screenContext_symbolAndTimeframe() {
        assertEquals("XAUUSD", ScreenContext.symbolOf(listOf("OANDA:XAUUSD", "x")))
        assertEquals("XAUUSD", ScreenContext.symbolOf(listOf("Gold Spot / U.S. Dollar", "XAU/USD")))
        assertNull(ScreenContext.symbolOf(listOf("EURUSD")))
        assertEquals("15m", ScreenContext.timeframeOf(listOf("4215.30", "15m")))
        assertEquals("1h", ScreenContext.timeframeOf(listOf("Buy", "1h")))
        assertEquals("1h", ScreenContext.timeframeOf(listOf("60")))
        assertEquals("1D", ScreenContext.timeframeOf(listOf("1D")))
        assertNull(ScreenContext.timeframeOf(listOf("4215", "7")))
    }

    @Test
    fun suggestions_mixLessonAndScreen() {
        val ctx = ScreenContext(inTradingView = true, symbol = "XAUUSD", timeframe = "15m")
        val q = Suggestions.questions(null, guide, ctx)
        assertEquals("Câu 1", q.first())
        assertTrue(q.any { "XAUUSD khung 15m" in it })
        assertTrue(q.size <= 5)
        assertTrue(Suggestions.questions(null, null, ScreenContext()).isEmpty())
    }

    @Test
    fun guideFor_currentOrNextWithGuide() {
        val gs = mapOf("b" to guide.copy(lessonId = "b"), "d" to guide.copy(lessonId = "d"))
        val order = listOf("a", "b", "c", "d")
        assertEquals("b", GuideEngine.guideFor(order, "b", emptySet(), gs)?.lessonId)
        assertEquals("b", GuideEngine.guideFor(order, "a", emptySet(), gs)?.lessonId)
        assertEquals("d", GuideEngine.guideFor(order, "c", setOf("a", "b"), gs)?.lessonId)
        assertNull(GuideEngine.guideFor(order, "c", setOf("d"), gs))
    }
}
