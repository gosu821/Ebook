package com.gosu821.ebook.mentor

import com.gosu821.ebook.content.ContentSet
import com.gosu821.ebook.progress.Progress

/** What the mentor knows beyond the open lesson: the Lộ trình and Ghi chú tabs, and notes left by the Claude chat. */
object MentorMemory {
    const val NOTES_PATH = "mentor/notes.md"
    const val LOG_PATH = "mentor/log.md"
    const val MAX_NOTES = 3000
    private const val MAX_LOG_TEXT = 600
    private const val MAX_LOG = 20_000

    /** Compact view of the roadmap tab: phases and lessons with ✓ done / ▶ current. */
    fun roadmap(content: ContentSet, progress: Progress, currentId: String?): String = buildString {
        appendLine("## Lộ trình của học viên")
        content.roadmap.phases.forEach { phase ->
            val done = phase.lessonIds.count { it in progress.doneLessons }
            appendLine("${phase.title} ($done/${phase.lessonIds.size})")
            phase.lessonIds.forEach { id ->
                val title = content.lessons[id]?.title ?: id
                val mark = when {
                    id in progress.doneLessons -> "✓"
                    id == currentId -> "▶"
                    else -> "·"
                }
                appendLine("  $mark $title")
            }
        }
    }

    /** Compact view of the notes tab (Babypips): titles, grouped by course level. */
    fun notes(content: ContentSet): String {
        val notes = content.lessons.values.filter { it.kind == com.gosu821.ebook.content.LessonKind.NOTE }
        if (notes.isEmpty()) return ""
        return buildString {
            appendLine("## Ghi chú Babypips của học viên")
            notes.groupBy { it.source?.level ?: "Khác" }.forEach { (level, list) ->
                appendLine("$level: " + list.joinToString("; ") { it.title })
            }
        }
    }

    /** Notes the Claude chat left for the mentor (mentor/notes.md), capped. */
    fun notesSection(notes: String): String {
        val t = notes.trim()
        if (t.isEmpty()) return ""
        return "## Ghi chú từ buổi chat với Claude\n" + t.take(MAX_NOTES)
    }

    /** Markdown log of the in-app mentor chats, for the Claude chat to read (mentor/log.md). */
    fun renderLog(threads: Map<String, List<StoredMessage>>, titleOf: (String) -> String): String {
        val sb = StringBuilder("# Nhật ký hỏi mentor trong app\n\n")
        threads.filterValues { it.isNotEmpty() }.forEach { (id, msgs) ->
            sb.append("## ").append(titleOf(id)).append('\n')
            msgs.takeLast(10).forEach { m ->
                val who = if (m.role == "user") "Mình" else "Mentor"
                sb.append("- **").append(who).append(":** ").append(m.text.replace('\n', ' ').take(MAX_LOG_TEXT)).append('\n')
            }
            sb.append('\n')
        }
        return sb.toString().take(MAX_LOG)
    }
}
