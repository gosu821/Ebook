package com.gosu821.ebook.progress

import com.gosu821.ebook.content.ContentSet
import com.gosu821.ebook.content.Phase
import com.gosu821.ebook.content.Roadmap

object ProgressRules {
    fun currentLessonId(roadmap: Roadmap, progress: Progress): String? {
        val order = roadmap.phases.flatMap { it.lessonIds }
        progress.pinnedLessonId?.let { if (it in order) return it }
        return order.firstOrNull { it !in progress.doneLessons }
    }

    fun phaseCompletion(phase: Phase, progress: Progress): Pair<Int, Int> =
        phase.lessonIds.count { it in progress.doneLessons } to phase.lessonIds.size

    fun exportText(content: ContentSet, progress: Progress): String = buildString {
        appendLine("TIẾN ĐỘ HỌC (nội dung v${content.manifest.contentVersion})")
        content.roadmap.phases.forEach { phase ->
            val (done, total) = phaseCompletion(phase, progress)
            appendLine("\n## ${phase.title} – $done/$total bài")
            phase.lessonIds.mapNotNull { content.lessons[it] }.forEach { lesson ->
                val mark = if (lesson.id in progress.doneLessons) "[x]" else "[ ]"
                appendLine("$mark ${lesson.title}")
                lesson.quiz.forEach { q ->
                    progress.quizAnswers[Progress.key(lesson.id, q.id)]?.let { answer ->
                        appendLine("   Quiz: ${q.question}")
                        appendLine("   Mình trả lời: $answer")
                    }
                }
            }
        }
    }
}
