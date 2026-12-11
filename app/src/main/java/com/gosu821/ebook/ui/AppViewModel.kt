package com.gosu821.ebook.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gosu821.ebook.content.ContentGateway
import com.gosu821.ebook.content.ContentSet
import com.gosu821.ebook.content.UpdateResult
import com.gosu821.ebook.progress.Progress
import com.gosu821.ebook.progress.ProgressRules
import com.gosu821.ebook.progress.ProgressStore
import com.gosu821.ebook.sync.ProgressSyncer
import com.gosu821.ebook.sync.SyncResult
import com.gosu821.ebook.update.ReleaseChecker
import com.gosu821.ebook.update.ReleaseInfo
import com.gosu821.ebook.update.ReleaseSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class UiState(
    val content: ContentSet,
    val progress: Progress = Progress(),
    val currentLessonId: String? = null,
    val newLessonsBanner: Int = 0,
    val update: ReleaseInfo? = null,
    val contentError: String? = null,
    val syncStatus: String? = null,
    val syncing: Boolean = false,
    /** Minutes between automatic syncs while the app is open; 0 = off. */
    val autoSyncMinutes: Int = 0,
    val updateStatus: String? = null,
    val checkingUpdate: Boolean = false,
    /** Update download: null = not downloading, -1 = size unknown, else 0..100. */
    val downloadPercent: Int? = null,
)

class AppViewModel(
    private val content: ContentGateway,
    private val store: ProgressStore,
    private val syncer: ProgressSyncer,
    private val token: () -> String?,
    private val releases: ReleaseSource,
    private val versionName: String,
    private val syncDelayMs: Long = 10_000,
) : ViewModel() {

    private val _state = MutableStateFlow<UiState?>(null)
    val state: StateFlow<UiState?> = _state
    private var pendingSync: Job? = null
    private var autoSyncJob: Job? = null

    init {
        _state.value = UiState(content = content.load())
        viewModelScope.launch {
            store.progress.collect { p ->
                _state.update { s -> s?.copy(progress = p, currentLessonId = ProgressRules.currentLessonId(s.content.roadmap, p)) }
            }
        }
        viewModelScope.launch {
            refreshContent()
            syncNow()
            checkAppUpdate()
        }
    }

    suspend fun refreshContent() {
        when (val r = content.update()) {
            is UpdateResult.Updated -> _state.update { s ->
                val set = content.load()
                s?.copy(
                    content = set, newLessonsBanner = r.newLessons, contentError = null,
                    currentLessonId = ProgressRules.currentLessonId(set.roadmap, s.progress),
                )
            }
            is UpdateResult.Failed -> _state.update { it?.copy(contentError = "Chưa cập nhật được bài mới: ${r.reason}") }
            UpdateResult.UpToDate -> _state.update { it?.copy(contentError = null) }
        }
    }

    fun refreshContentAsync() = viewModelScope.launch { refreshContent() }

    suspend fun syncNow() {
        _state.update { it?.copy(syncing = true) }
        val status = when (val r = syncer.sync(store.log.first(), token())) {
            is SyncResult.Synced -> {
                store.mergeRemote(r.log)
                "Đã đồng bộ (${LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))})"
            }
            SyncResult.NoToken -> "Chưa có GitHub token – tiến độ chỉ lưu trên máy"
            SyncResult.Offline -> "Mất mạng – sẽ đồng bộ lại sau"
            is SyncResult.AuthError -> r.message
            is SyncResult.Failed -> r.message
        }
        _state.update { it?.copy(syncStatus = status, syncing = false) }
    }

    fun syncNowAsync() = viewModelScope.launch { syncNow() }

    suspend fun checkAppUpdate() {
        _state.update { it?.copy(checkingUpdate = true) }
        val latest = releases.latest()
        val status = when {
            latest == null -> "Chưa có bản phát hành nào trên GitHub, hoặc không có mạng."
            ReleaseChecker.isNewer(versionName, latest.tag) -> "Có bản mới ${latest.tag}."
            else -> "Bạn đang dùng bản mới nhất ($versionName)."
        }
        _state.update {
            it?.copy(
                update = latest?.takeIf { l -> ReleaseChecker.isNewer(versionName, l.tag) },
                updateStatus = status, checkingUpdate = false,
            )
        }
    }

    /** Syncs every [minutes] while the app is open (0 turns it off). */
    fun setAutoSync(minutes: Int) {
        _state.update { it?.copy(autoSyncMinutes = minutes) }
        autoSyncJob?.cancel()
        if (minutes <= 0) return
        autoSyncJob = viewModelScope.launch {
            while (true) {
                delay(minutes * 60_000L)
                syncNow()
            }
        }
    }

    fun checkAppUpdateAsync() = viewModelScope.launch { checkAppUpdate() }

    fun setDownloadPercent(p: Int?) = _state.update { it?.copy(downloadPercent = p) }

    fun dismissBanner() = _state.update { it?.copy(newLessonsBanner = 0) }

    private fun change(transform: (Progress) -> Progress) {
        viewModelScope.launch { store.update(transform) }
        pendingSync?.cancel()
        pendingSync = viewModelScope.launch {
            delay(syncDelayMs)
            syncNow()
        }
    }

    private fun key(lessonId: String, itemId: String) = Progress.key(lessonId, itemId)

    fun toggleTask(lessonId: String, taskId: String) = change { p ->
        val k = key(lessonId, taskId)
        p.copy(doneTasks = if (k in p.doneTasks) p.doneTasks - k else p.doneTasks + k)
    }

    fun answerQuiz(lessonId: String, quizId: String, answer: String) = change { p ->
        val k = key(lessonId, quizId)
        p.copy(quizAnswers = if (answer.isBlank()) p.quizAnswers - k else p.quizAnswers + (k to answer.trim()))
    }

    fun revealQuiz(lessonId: String, quizId: String) = change { p -> p.copy(revealedQuiz = p.revealedQuiz + key(lessonId, quizId)) }

    fun setLessonDone(lessonId: String, done: Boolean) = change { p ->
        p.copy(
            doneLessons = if (done) p.doneLessons + lessonId else p.doneLessons - lessonId,
            pinnedLessonId = if (done && p.pinnedLessonId == lessonId) null else p.pinnedLessonId,
        )
    }

    fun pinLesson(lessonId: String?) = change { p -> p.copy(pinnedLessonId = lessonId) }

    fun toggleMilestone(id: String) = change { p ->
        p.copy(doneMilestones = if (id in p.doneMilestones) p.doneMilestones - id else p.doneMilestones + id)
    }

    /** Saves highlights for one paragraph; [address] is "<block>.<para>". */
    fun setMarks(lessonId: String, address: String, marks: List<com.gosu821.ebook.progress.Mark>) = change { p ->
        val k = key(lessonId, address)
        val enc = com.gosu821.ebook.progress.Marks.encode(marks)
        p.copy(marks = if (enc.isEmpty()) p.marks - k else p.marks + (k to enc))
    }
}
