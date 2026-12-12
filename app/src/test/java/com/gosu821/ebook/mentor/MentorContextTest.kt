package com.gosu821.ebook.mentor

import com.gosu821.ebook.content.Block
import com.gosu821.ebook.content.BlockType
import com.gosu821.ebook.content.ContentSet
import com.gosu821.ebook.content.GlossaryEntry
import com.gosu821.ebook.content.Lesson
import com.gosu821.ebook.content.LessonKind
import com.gosu821.ebook.content.Manifest
import com.gosu821.ebook.content.Quiz
import com.gosu821.ebook.content.Roadmap
import com.gosu821.ebook.progress.Progress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MentorContextTest {
    private val lesson = Lesson(
        "bp-03", "Mua và bán cặp tiền", LessonKind.NOTE,
        listOf(Block(BlockType.EXPLAIN, "Đồng cơ sở đứng trước. Spread là phí ẩn.")),
        quiz = listOf(
            Quiz("q1", "Yên mạnh lên thì mua hay bán USD/JPY?", "Bán cặp USD/JPY"),
            Quiz("q2", "Câu thứ hai?", "Đáp hai"),
        ),
    )
    private val content = ContentSet(
        Manifest(1, "x", emptyList()), Roadmap(emptyList()), mapOf(lesson.id to lesson),
        listOf(GlossaryEntry("Spread", "Ask − Bid"), GlossaryEntry("FOMC", "họp lãi suất Mỹ")),
        "MENTOR PROMPT",
    )
    private val progress = Progress(quizAnswers = mapOf("bp-03/q1" to "mình bán đồng yên"))

    @Test
    fun system_includesPromptLessonAndUserAnswer() {
        val s = MentorContext.system(content, lesson, progress)
        assertTrue(s.contains("MENTOR PROMPT"))
        assertTrue(s.contains("Mua và bán cặp tiền"))
        assertTrue(s.contains("mình bán đồng yên"))
        assertTrue(s.contains("Bán cặp USD/JPY"))
    }

    @Test
    fun system_marksUnansweredQuiz() {
        assertTrue(MentorContext.system(content, lesson, progress).contains("(chưa trả lời)"))
    }

    @Test
    fun system_includesOnlyRelevantGlossary() {
        val s = MentorContext.system(content, lesson, progress)
        assertTrue(s.contains("Ask − Bid"))
        assertFalse(s.contains("họp lãi suất Mỹ"))
    }

    @Test
    fun system_isCapped_keepsQuizSection() {
        val huge = lesson.copy(blocks = listOf(Block(BlockType.TEXT, "x".repeat(50_000))))
        val s = MentorContext.system(content, huge, progress)
        assertTrue(s.length <= 12_000)
        assertTrue(s.contains("## Quiz của học viên"))
        assertTrue(s.contains("MENTOR PROMPT"))
    }

    @Test
    fun system_includesRoadmapAndChatNotes() {
        val s = MentorContext.system(content, lesson, progress, notes = "Hay nhầm Sell/Buy", currentId = lesson.id)
        assertTrue(s.contains("## Lộ trình của học viên"))
        assertTrue(s.contains("Hay nhầm Sell/Buy"))
        assertTrue(s.length <= 12_000)
    }

    @Test
    fun system_withoutLesson_isJustPrompt() {
        assertTrue(MentorContext.system(content, null, progress).startsWith("MENTOR PROMPT"))
    }

    @Test
    fun shareText_endsWithQuestion() {
        val t = MentorContext.shareText(content, lesson, progress, "Giải thích lại giúp mình?")
        assertTrue(t.contains("Mua và bán cặp tiền"))
        assertTrue(t.trimEnd().endsWith("Câu hỏi: Giải thích lại giúp mình?"))
    }
}
