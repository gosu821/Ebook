package com.gosu821.ebook.ui

import com.gosu821.ebook.content.ContentGateway
import com.gosu821.ebook.content.ContentSet
import com.gosu821.ebook.content.Lesson
import com.gosu821.ebook.content.LessonKind
import com.gosu821.ebook.content.Manifest
import com.gosu821.ebook.content.Phase
import com.gosu821.ebook.content.Roadmap
import com.gosu821.ebook.content.UpdateResult
import com.gosu821.ebook.progress.Entry
import com.gosu821.ebook.progress.Progress
import com.gosu821.ebook.progress.ProgressLog
import com.gosu821.ebook.progress.ProgressStore
import com.gosu821.ebook.sync.ProgressSyncer
import com.gosu821.ebook.sync.SyncResult
import com.gosu821.ebook.update.ReleaseInfo
import com.gosu821.ebook.update.ReleaseSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private fun set(version: Int, vararg ids: String) = ContentSet(
    Manifest(version, "x", emptyList()),
    Roadmap(listOf(Phase("p1", "P", "1", ids.toList()))),
    ids.associateWith { Lesson(it, "Bài $it", LessonKind.ROADMAP, emptyList()) },
    emptyList(), "prompt",
)

class FakeGateway(var current: ContentSet, var next: ContentSet? = null, var result: UpdateResult = UpdateResult.UpToDate) : ContentGateway {
    override fun load() = current
    override suspend fun update(): UpdateResult {
        if (result is UpdateResult.Updated) next?.let { current = it }
        return result
    }
}

class FakeStore(initial: ProgressLog = ProgressLog()) : ProgressStore {
    val logState = MutableStateFlow(initial)
    private var clock = 1000L
    override val log: Flow<ProgressLog> = logState
    override val progress: Flow<Progress> = logState.map { it.toProgress() }
    override suspend fun update(transform: (Progress) -> Progress) {
        val cur = logState.value
        logState.value = ProgressLog.record(cur, cur.toProgress(), transform(cur.toProgress()), clock++)
    }
    override suspend fun replaceLog(log: ProgressLog) { logState.value = log }
    override suspend fun mergeRemote(remote: ProgressLog) { logState.value = logState.value.merge(remote) }
}

class FakeSyncer(var result: (ProgressLog, String?) -> SyncResult) : ProgressSyncer {
    var calls = 0
    override suspend fun sync(local: ProgressLog, token: String?): SyncResult { calls++; return result(local, token) }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.vm(
        gateway: FakeGateway = FakeGateway(set(1, "a", "b")),
        store: FakeStore = FakeStore(),
        syncer: FakeSyncer = FakeSyncer { l, _ -> SyncResult.Synced(l, false) },
        token: String? = "tok",
        release: ReleaseInfo? = null,
    ) = AppViewModel(gateway, store, syncer, { token }, ReleaseSource { release }, "0.1.0", syncDelayMs = 10_000)

    @Test
    fun init_loadsContentAndCurrentLesson() = runTest(dispatcher) {
        val store = FakeStore(ProgressLog(entries = mapOf("lesson:a" to Entry("1", 1))))
        val vm = vm(store = store)
        advanceUntilIdle()
        assertEquals("b", vm.state.value!!.currentLessonId)
        assertEquals(setOf("a", "b"), vm.state.value!!.content.lessons.keys)
    }

    @Test
    fun refreshContent_setsBannerOnUpdated() = runTest(dispatcher) {
        val gw = FakeGateway(set(1, "a"), next = set(2, "a", "b", "c"), result = UpdateResult.Updated(2))
        val vm = vm(gateway = gw)
        advanceUntilIdle()
        assertEquals(2, vm.state.value!!.newLessonsBanner)
        assertEquals(2, vm.state.value!!.content.manifest.contentVersion)
    }

    @Test
    fun refreshContent_setsErrorOnFailed_keepsContent() = runTest(dispatcher) {
        val vm = vm(gateway = FakeGateway(set(1, "a"), result = UpdateResult.Failed("mất mạng")))
        advanceUntilIdle()
        assertTrue(vm.state.value!!.contentError!!.contains("mất mạng"))
        assertEquals(setOf("a"), vm.state.value!!.content.lessons.keys)
    }

    @Test
    fun toggleTask_persists() = runTest(dispatcher) {
        val store = FakeStore()
        val vm = vm(store = store)
        advanceUntilIdle()
        vm.toggleTask("a", "t1")
        advanceUntilIdle()
        assertTrue("a/t1" in store.logState.value.toProgress().doneTasks)
        vm.toggleTask("a", "t1")
        advanceUntilIdle()
        assertFalse("a/t1" in store.logState.value.toProgress().doneTasks)
    }

    @Test
    fun answerQuiz_andMarkDone_updateState() = runTest(dispatcher) {
        val vm = vm()
        advanceUntilIdle()
        vm.answerQuiz("a", "q1", "2 ounce")
        vm.setLessonDone("a", true)
        advanceUntilIdle()
        assertEquals("2 ounce", vm.state.value!!.progress.quizAnswers["a/q1"])
        assertEquals("b", vm.state.value!!.currentLessonId)
    }

    @Test
    fun syncNow_mergesRemoteIntoStore() = runTest(dispatcher) {
        val remote = ProgressLog(entries = mapOf("lesson:b" to Entry("1", 5)))
        val vm = vm(syncer = FakeSyncer { l, _ -> SyncResult.Synced(l.merge(remote), true) })
        advanceUntilIdle()
        assertTrue("b" in vm.state.value!!.progress.doneLessons)
        assertTrue(vm.state.value!!.syncStatus!!.startsWith("Đã đồng bộ"))
    }

    @Test
    fun syncNow_noToken_setsStatus() = runTest(dispatcher) {
        val vm = vm(token = null, syncer = FakeSyncer { _, t -> if (t == null) SyncResult.NoToken else error("x") })
        advanceUntilIdle()
        assertTrue(vm.state.value!!.syncStatus!!.contains("token"))
    }

    @Test
    fun changes_triggerDebouncedSync() = runTest(dispatcher) {
        val syncer = FakeSyncer { l, _ -> SyncResult.Synced(l, true) }
        val vm = vm(syncer = syncer)
        advanceUntilIdle()
        val before = syncer.calls
        vm.toggleTask("a", "t1")
        vm.toggleTask("a", "t2")
        advanceTimeBy(5_000)
        assertEquals(before, syncer.calls)
        advanceTimeBy(6_000)
        advanceUntilIdle()
        assertEquals(before + 1, syncer.calls)
    }

    @Test
    fun checkAppUpdate_setsUpdateWhenNewer() = runTest(dispatcher) {
        val vm = vm(release = ReleaseInfo("v0.2.0", "https://x/a.apk", ""))
        advanceUntilIdle()
        assertEquals("v0.2.0", vm.state.value!!.update!!.tag)
    }

    @Test
    fun checkAppUpdate_ignoresSameVersion() = runTest(dispatcher) {
        val vm = vm(release = ReleaseInfo("v0.1.0", "https://x/a.apk", ""))
        advanceUntilIdle()
        assertNull(vm.state.value!!.update)
    }

    @Test
    fun checkAppUpdate_reportsLatestOrNone() = runTest(dispatcher) {
        val same = vm(release = ReleaseInfo("v0.1.0", "https://x/a.apk", ""))
        advanceUntilIdle()
        assertTrue(same.state.value!!.updateStatus!!.contains("mới nhất"))
        val none = vm(release = null)
        advanceUntilIdle()
        assertTrue(none.state.value!!.updateStatus!!.contains("Chưa có bản phát hành"))
    }

    @Test
    fun autoSync_runsEveryInterval_andStopsWhenOff() = runTest(dispatcher) {
        val syncer = FakeSyncer { l, _ -> SyncResult.Synced(l, false) }
        val vm = vm(syncer = syncer)
        advanceUntilIdle()
        val start = syncer.calls
        vm.setAutoSync(5)
        advanceTimeBy(5 * 60_000L + 1)
        assertEquals(start + 1, syncer.calls)
        advanceTimeBy(5 * 60_000L)
        assertEquals(start + 2, syncer.calls)
        vm.setAutoSync(0)
        advanceTimeBy(30 * 60_000L)
        assertEquals(start + 2, syncer.calls)
        assertEquals(0, vm.state.value!!.autoSyncMinutes)
    }
}
