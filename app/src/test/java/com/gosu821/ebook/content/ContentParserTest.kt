package com.gosu821.ebook.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ContentParserTest {

    private val lessonJson = """
        {
          "id": "w2-l2.5",
          "title": "Quy tắc 1%",
          "kind": "roadmap",
          "blocks": [
            {"type": "explain", "markdown": "Trước mỗi lệnh..."},
            {"type": "apply_gold", "markdown": "Tài khoản 1.000 USD"}
          ],
          "tasks": [{"id": "t1", "text": "Làm 5 bài tính"}],
          "quiz": [{"id": "q1", "question": "SL cách 4 USD?", "answer": "2 ounce"}]
        }
    """.trimIndent()

    @Test
    fun lesson_parsesBlocksTasksQuiz() {
        val lesson = ContentParser.lesson(lessonJson)
        assertEquals("w2-l2.5", lesson.id)
        assertEquals(LessonKind.ROADMAP, lesson.kind)
        assertEquals(BlockType.APPLY_GOLD, lesson.blocks[1].type)
        assertEquals("t1", lesson.tasks.single().id)
        assertEquals("q1", lesson.quiz.single().id)
    }

    @Test
    fun lesson_ignoresUnknownKeys() {
        val json = """{"id":"n1","title":"x","kind":"note","blocks":[],"future":1}"""
        assertEquals("n1", ContentParser.lesson(json).id)
    }

    @Test
    fun lesson_missingId_throws() {
        assertThrows(ContentFormatException::class.java) {
            ContentParser.lesson("""{"title":"x","kind":"note","blocks":[]}""")
        }
    }

    @Test
    fun lesson_badJson_throws() {
        assertThrows(ContentFormatException::class.java) { ContentParser.lesson("{not json") }
    }

    @Test
    fun manifest_parsesVersionAndFiles() {
        val m = ContentParser.manifest(
            """{"contentVersion":3,"updatedAt":"2026-12-09","files":[{"path":"roadmap.json","sha256":"ab"}]}"""
        )
        assertEquals(3, m.contentVersion)
        assertEquals("roadmap.json", m.files.first().path)
    }

    @Test
    fun roadmapAndGlossary_parse() {
        val r = ContentParser.roadmap(
            """{"phases":[{"id":"p1","title":"Làm quen","weeks":"1","lessonIds":["a"],"milestones":[{"id":"m1","text":"demo chạy"}]}]}"""
        )
        assertEquals("a", r.phases.single().lessonIds.single())
        val g = ContentParser.glossary("""[{"term":"Pip","meaning":"bước giá","source":"Babypips"}]""")
        assertEquals("Pip", g.single().term)
    }
}
