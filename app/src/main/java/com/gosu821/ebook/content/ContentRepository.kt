package com.gosu821.ebook.content

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

sealed interface UpdateResult {
    data class Updated(val newLessons: Int) : UpdateResult
    data object UpToDate : UpdateResult
    data class Failed(val reason: String) : UpdateResult
}

interface ContentGateway {
    fun load(): ContentSet
    suspend fun update(): UpdateResult
}

/**
 * Serves the active content set: the downloaded copy in [localDir]/current when complete and valid,
 * otherwise the [bundled] copy from the APK. [update] downloads into a staging folder and swaps it in
 * only when every file matches its sha256 and parses.
 */
class ContentRepository(
    private val bundled: ContentSource,
    private val localDir: File,
    private val remote: ContentSource,
) : ContentGateway {
    private val current get() = File(localDir, "current")
    private val staging get() = File(localDir, "staging")

    override fun load(): ContentSet =
        runCatching { readSet(DirContentSource(current)) }.getOrNull() ?: readSet(bundled)

    override suspend fun update(): UpdateResult = withContext(Dispatchers.IO) {
        val remoteManifestText = remote.read("manifest.json") ?: return@withContext UpdateResult.Failed("Không tải được nội dung (mất mạng?)")
        val remoteManifest = try {
            ContentParser.manifest(remoteManifestText)
        } catch (e: ContentFormatException) {
            return@withContext UpdateResult.Failed("manifest lỗi: ${e.message}")
        }
        val active = load()
        if (!ContentUpdater.isNewer(active.manifest, remoteManifest)) return@withContext UpdateResult.UpToDate

        staging.deleteRecursively()
        try {
            val activeSource = activeSource()
            val toFetch = ContentUpdater.filesToFetch(active.manifest, remoteManifest).toSet()
            for (file in remoteManifest.files) {
                val text = (if (file.path in toFetch) remote.read(file.path) else activeSource.read(file.path))
                    ?: throw ContentFormatException("thiếu file ${file.path}")
                if (ContentUpdater.sha256(text) != file.sha256) throw ContentFormatException("sai sha256: ${file.path}")
                write(File(staging, file.path), text)
            }
            write(File(staging, "manifest.json"), remoteManifestText)
            val newSet = readSet(DirContentSource(staging))
            val backup = File(localDir, "previous")
            backup.deleteRecursively()
            if (current.exists() && !current.renameTo(backup)) throw ContentFormatException("không đổi được thư mục")
            if (!staging.renameTo(current)) {
                backup.renameTo(current)
                throw ContentFormatException("không đổi được thư mục")
            }
            backup.deleteRecursively()
            val before = active.roadmap.phases.flatMap { it.lessonIds }.toSet()
            val newLessons = newSet.roadmap.phases.flatMap { it.lessonIds }.count { it !in before }
            UpdateResult.Updated(newLessons)
        } catch (e: Exception) {
            staging.deleteRecursively()
            UpdateResult.Failed(e.message ?: "lỗi cập nhật")
        }
    }

    private fun activeSource(): ContentSource =
        if (runCatching { readSet(DirContentSource(current)) }.isSuccess) DirContentSource(current) else bundled

    private fun write(f: File, text: String) {
        f.parentFile?.mkdirs()
        f.writeText(text)
    }

    private fun readSet(src: ContentSource): ContentSet {
        fun need(path: String) = src.read(path) ?: throw ContentFormatException("thiếu file $path")
        val manifest = ContentParser.manifest(need("manifest.json"))
        val roadmap = ContentParser.roadmap(need("roadmap.json"))
        val lessons = manifest.files.map { it.path }
            .filter { it.startsWith("lessons/") || it.startsWith("notes/") }
            .map { ContentParser.lesson(need(it)) }
            .associateBy { it.id }
        roadmap.phases.flatMap { it.lessonIds }.forEach {
            if (it !in lessons) throw ContentFormatException("roadmap trỏ tới bài không có: $it")
        }
        return ContentSet(
            manifest = manifest,
            roadmap = roadmap,
            lessons = lessons,
            glossary = ContentParser.glossary(need("glossary.json")),
            mentorPrompt = need("mentor/system_prompt.md"),
            guides = manifest.files.map { it.path }.filter { it.startsWith("guides/") }
                .mapNotNull { p -> runCatching { ContentParser.guide(need(p)) }.getOrNull() }
                .filter { it.lessonId in lessons }
                .associateBy { it.lessonId },
        )
    }
}
