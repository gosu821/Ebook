package com.gosu821.ebook.content

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.security.MessageDigest

/** In-memory content source used as bundled or remote content in tests. */
class FakeSource(val files: MutableMap<String, String> = mutableMapOf()) : ContentSource {
    override fun read(path: String): String? = files[path]
}

fun sha(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

/** Builds a complete, valid content source with the given lesson ids and version. */
fun contentSource(version: Int, lessonIds: List<String>, overrides: Map<String, String> = emptyMap()): FakeSource {
    val files = mutableMapOf<String, String>()
    files["roadmap.json"] =
        """{"phases":[{"id":"p1","title":"P","weeks":"1","lessonIds":[${lessonIds.joinToString(",") { "\"$it\"" }}]}]}"""
    lessonIds.forEach { id ->
        files["lessons/$id.json"] = """{"id":"$id","title":"Bài $id","kind":"roadmap","blocks":[]}"""
    }
    files["glossary.json"] = """[{"term":"Pip","meaning":"bước giá"}]"""
    files["mentor/system_prompt.md"] = "Bạn là mentor."
    files.putAll(overrides)
    val manifestFiles = files.entries.joinToString(",") { (p, t) -> """{"path":"$p","sha256":"${sha(t)}"}""" }
    files["manifest.json"] = """{"contentVersion":$version,"updatedAt":"x","files":[$manifestFiles]}"""
    return FakeSource(files)
}

private fun manifest(version: Int, vararg files: Pair<String, String>) =
    Manifest(version, "x", files.map { ManifestFile(it.first, it.second) })

class ContentUpdaterTest {

    @Test
    fun isNewer_trueOnlyWhenRemoteVersionGreater() {
        assertTrue(ContentUpdater.isNewer(null, manifest(1)))
        assertFalse(ContentUpdater.isNewer(manifest(2), manifest(2)))
        assertFalse(ContentUpdater.isNewer(manifest(3), manifest(2)))
        assertTrue(ContentUpdater.isNewer(manifest(2), manifest(3)))
    }

    @Test
    fun filesToFetch_returnsChangedAndNewOnly() {
        val local = manifest(1, "a" to "h1", "b" to "h2")
        val remote = manifest(2, "a" to "h1", "b" to "h9", "c" to "h3")
        assertEquals(listOf("b", "c"), ContentUpdater.filesToFetch(local, remote))
    }

    @Test
    fun filesToFetch_allWhenNoLocal() {
        val remote = manifest(1, "a" to "h1", "b" to "h2")
        assertEquals(listOf("a", "b"), ContentUpdater.filesToFetch(null, remote))
    }
}

class ContentRepositoryTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun load_fallsBackToBundled_whenNoLocalCopy() {
        val repo = ContentRepository(contentSource(1, listOf("w1-l1.1")), tmp.newFolder("c"), FakeSource())
        assertEquals(setOf("w1-l1.1"), repo.load().lessons.keys)
    }

    @Test
    fun update_appliesNewContent() = runTest {
        val dir = tmp.newFolder("c")
        val remote = contentSource(2, listOf("w1-l1.1", "w1-l1.2"))
        val repo = ContentRepository(contentSource(1, listOf("w1-l1.1")), dir, remote)
        assertEquals(UpdateResult.Updated(newLessons = 1), repo.update())
        val reloaded = ContentRepository(contentSource(1, listOf("w1-l1.1")), dir, FakeSource())
        assertEquals(2, reloaded.load().manifest.contentVersion)
        assertTrue("w1-l1.2" in reloaded.load().lessons)
    }

    @Test
    fun update_upToDate_whenSameVersion() = runTest {
        val repo = ContentRepository(contentSource(1, listOf("a")), tmp.newFolder("c"), contentSource(1, listOf("a")))
        assertEquals(UpdateResult.UpToDate, repo.update())
    }

    @Test
    fun apply_keepsOldContent_whenAFileFailsToParse() = runTest {
        val dir = tmp.newFolder("c")
        val remote = contentSource(2, listOf("a", "b"), overrides = mapOf("lessons/b.json" to "{not json"))
        val repo = ContentRepository(contentSource(1, listOf("a")), dir, remote)
        assertTrue(repo.update() is UpdateResult.Failed)
        assertEquals(1, repo.load().manifest.contentVersion)
    }

    @Test
    fun update_failsOnShaMismatch() = runTest {
        val dir = tmp.newFolder("c")
        val remote = contentSource(2, listOf("a", "b"))
        remote.files["lessons/b.json"] = """{"id":"b","title":"tampered","kind":"roadmap","blocks":[]}"""
        val repo = ContentRepository(contentSource(1, listOf("a")), dir, remote)
        assertTrue(repo.update() is UpdateResult.Failed)
        assertEquals(1, repo.load().manifest.contentVersion)
    }

    @Test
    fun update_failsWhenOffline_keepsContent() = runTest {
        val repo = ContentRepository(contentSource(1, listOf("a")), tmp.newFolder("c"), FakeSource())
        assertTrue(repo.update() is UpdateResult.Failed)
        assertEquals(setOf("a"), repo.load().lessons.keys)
    }
}
