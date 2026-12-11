package com.gosu821.ebook.assist

import com.gosu821.ebook.content.Lesson
import com.gosu821.ebook.guide.Guide

/** Questions the bubble offers, from the current lesson and what is on screen. */
object Suggestions {
    fun questions(lesson: Lesson?, guide: Guide?, ctx: ScreenContext): List<String> {
        val where = listOfNotNull(ctx.symbol, ctx.timeframe?.let { "khung $it" }).joinToString(" ")
        val fromScreen = buildList {
            if (ctx.inTradingView && where.isNotEmpty()) add("Mình đang xem $where. Theo bài đang học, mình nên quan sát gì?")
            if (ctx.timeframe != null && ctx.timeframe.endsWith("m")) add("Khung ${ctx.timeframe} có hợp để vào lệnh buổi tối không, hay nên xem H1 trước?")
        }
        val fromLesson = guide?.questions.orEmpty()
        val fromQuiz = lesson?.quiz.orEmpty().map { it.question }.take(1)
        return (fromLesson + fromScreen + fromQuiz).distinct().take(5)
    }
}
