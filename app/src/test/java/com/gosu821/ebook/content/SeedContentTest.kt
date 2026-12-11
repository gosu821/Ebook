package com.gosu821.ebook.content

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The real repo-root content/ must load in the app and pass the app's own sha256 check. */
class SeedContentTest {
    @get:Rule val tmp = TemporaryFolder()
    private val seed = DirContentSource(File("../content"))

    @Test
    fun seed_loadsEveryRoadmapLessonAndNote() {
        val set = ContentRepository(seed, tmp.newFolder("c"), FakeSource()).load()
        val roadmapIds = set.roadmap.phases.flatMap { it.lessonIds }
        assertTrue(roadmapIds.all { it in set.lessons })
        assertTrue(set.lessons.values.count { it.kind == LessonKind.NOTE } >= 7)
        assertTrue(set.glossary.isNotEmpty())
        assertTrue(set.mentorPrompt.contains("tín hiệu mua/bán"))
        val notes = set.lessons.values.filter { it.kind == LessonKind.NOTE }
        assertTrue(notes.all { it.source?.url?.startsWith("https://www.babypips.com/") == true })
        assertTrue(notes.all { it.source!!.level in BABYPIPS_LEVELS })
        assertTrue(set.guides.size >= 10)
        set.guides.values.forEach { g ->
            val tasks = set.lessons.getValue(g.lessonId).tasks.map { it.id }
            assertTrue(g.steps.all { it.taskId == null || it.taskId in tasks })
        }
    }

    @Test
    fun seed_passesAppShaCheckWhenDownloaded() = runTest {
        val repo = ContentRepository(contentSource(0, listOf("x")), tmp.newFolder("c"), seed)
        val result = repo.update()
        assertTrue("update failed: $result", result is UpdateResult.Updated)
        assertEquals(ContentParser.manifest(seed.read("manifest.json")!!).contentVersion, repo.load().manifest.contentVersion)
    }
}
