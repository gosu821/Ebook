package com.gosu821.ebook.mentor

import com.gosu821.ebook.content.ContentSet
import com.gosu821.ebook.content.Lesson
import com.gosu821.ebook.progress.Progress

object MentorContext {
    const val MAX_CHARS = 12_000
    private const val QUIZ_HEADER = "## Quiz của học viên"

    fun system(content: ContentSet, lesson: Lesson?, progress: Progress, notes: String = "", currentId: String? = null): String {
        val overview = "\n\n" + MentorMemory.roadmap(content, progress, currentId) + "\n" + MentorMemory.notes(content) +
            MentorMemory.notesSection(notes).let { if (it.isEmpty()) "" else "\n$it" }
        if (lesson == null) return (content.mentorPrompt + overview).take(MAX_CHARS)
        val head = content.mentorPrompt + overview + "\n\n## Bài đang học\n" + lesson.title + "\n"
        val tail = "\n\n" + quizSection(lesson, progress) + glossarySection(content, lesson)
        val room = (MAX_CHARS - head.length - tail.length).coerceAtLeast(0)
        return (head + lessonBody(lesson).take(room) + tail).take(MAX_CHARS)
    }

    fun shareText(content: ContentSet, lesson: Lesson?, progress: Progress, question: String): String = buildString {
        appendLine("Bạn là mentor trading vàng của mình. Mình đang tự học theo lộ trình 10 tuần trên app XAU EBOOK.")
        appendLine("Hãy giải thích ngắn gọn, dễ hiểu bằng tiếng Việt, không đưa tín hiệu mua/bán.")
        if (lesson != null) {
            appendLine()
            appendLine("## Bài đang học: ${lesson.title}")
            appendLine(lessonBody(lesson).take(4000))
            appendLine()
            append(quizSection(lesson, progress))
        }
        appendLine()
        append("Câu hỏi: ").append(question)
    }

    private fun lessonBody(lesson: Lesson): String =
        lesson.blocks.joinToString("\n\n") { it.markdown }

    private fun quizSection(lesson: Lesson, progress: Progress): String = buildString {
        appendLine(QUIZ_HEADER)
        lesson.quiz.forEach { q ->
            val answer = progress.quizAnswers[Progress.key(lesson.id, q.id)] ?: "(chưa trả lời)"
            appendLine("- Câu hỏi: ${q.question}")
            appendLine("  Học viên trả lời: $answer")
            appendLine("  Đáp án đúng: ${q.answer}")
        }
    }

    private fun glossarySection(content: ContentSet, lesson: Lesson): String {
        val text = (lesson.title + " " + lessonBody(lesson)).lowercase()
        val hits = content.glossary.filter { text.contains(it.term.lowercase()) }
        if (hits.isEmpty()) return ""
        return "\n## Thuật ngữ liên quan\n" + hits.joinToString("\n") { "- ${it.term}: ${it.meaning}" }
    }
}
