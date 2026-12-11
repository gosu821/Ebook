package com.gosu821.ebook.assist

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.gosu821.ebook.MainActivity
import com.gosu821.ebook.content.AssetContentSource
import com.gosu821.ebook.content.ContentRepository
import com.gosu821.ebook.content.ContentSet
import com.gosu821.ebook.content.ContentSource
import com.gosu821.ebook.guide.Guide
import com.gosu821.ebook.guide.GuideEngine
import com.gosu821.ebook.overlay.AxisReader
import com.gosu821.ebook.overlay.PriceMapper
import com.gosu821.ebook.progress.DataStoreProgressStore
import com.gosu821.ebook.progress.Progress
import com.gosu821.ebook.progress.ProgressRules
import com.gosu821.ebook.trade.Side
import com.gosu821.ebook.ui.theme.N
import com.gosu821.ebook.ui.theme.XauTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Everything the bubble UI reads and changes. Compose state, main thread only. */
class BubbleState {
    var expanded by mutableStateOf(false)
    var tab by mutableStateOf(0)
    var screen by mutableStateOf(ScreenContext())
    var content by mutableStateOf<ContentSet?>(null)
    var progress by mutableStateOf(Progress())
    var guideSteps by mutableStateOf<Map<String, Set<Int>>>(emptyMap())
    /** Lesson picked by hand in the bubble; null = automatic. */
    var chosen by mutableStateOf<String?>(null)
    /** Lesson last opened in the app (automatic mode follows it). */
    var viewing by mutableStateOf<String?>(null)
    /** Lessons whose guide was restarted: steps count as done only when ticked in the bubble. */
    var restarted by mutableStateOf<Set<String>>(emptySet())
    /** Saves chosen/restarted; set by the service. */
    var persist: () -> Unit = {}

    var side by mutableStateOf(Side.BUY)
    var entry by mutableStateOf("")
    var stop by mutableStateOf("")
    var target by mutableStateOf("")
    var balance by mutableStateOf("1000")
    var riskPct by mutableStateOf("1")
    var showLines by mutableStateOf(false)
    var mapper by mutableStateOf<PriceMapper?>(null)
    var axisStatus by mutableStateOf<String?>(null)

    val guide: Guide?
        get() {
            val c = content ?: return null
            (chosen ?: viewing)?.let { id -> c.guides[id]?.let { return it } }
            val order = c.roadmap.phases.flatMap { it.lessonIds }
            return GuideEngine.guideFor(order, ProgressRules.currentLessonId(c.roadmap, progress), progress.doneLessons, c.guides)
        }

    /** Steps done: ticked in the bubble, or their lesson task is already done. */
    fun doneSteps(g: Guide): Set<Int> = guideSteps[g.id].orEmpty() +
        if (g.lessonId in restarted) emptyList() else g.steps.indices.filter { i -> g.steps[i].taskId?.let { Progress.key(g.lessonId, it) in progress.doneTasks } == true }
}

/**
 * Floating mentor over other apps: a dot you can drag, a panel (Bước / Hỏi / Lệnh) and a
 * pass-through layer that outlines the next button and draws Entry / SL / TP lines.
 */
class BubbleService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val owner = OverlayOwner()
    private lateinit var wm: WindowManager
    private val state = BubbleState()
    private val store by lazy { DataStoreProgressStore(applicationContext) }
    private val prefs by lazy { getSharedPreferences("assist", MODE_PRIVATE) }
    private val axisReader by lazy { AxisReader() }
    private var dot: ComposeView? = null
    private var panel: ComposeView? = null
    private var layer: ComposeView? = null
    private lateinit var dotParams: WindowManager.LayoutParams
    private var axisJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startInForeground()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        owner.start()
        loadPrefs()
        state.persist = ::savePrefs
        prefs.registerOnSharedPreferenceChangeListener(prefListener)
        addLayer()
        addDot()
        scope.launch { AssistHub.screen.collectLatest { state.screen = it } }
        scope.launch { store.progress.collectLatest { state.progress = it } }
        scope.launch {
            state.content = withContext(Dispatchers.IO) {
                runCatching {
                    ContentRepository(AssetContentSource(assets), File(filesDir, "content"), ContentSource { null }).load()
                }.getOrNull()
            }
        }
        running = true
        com.gosu821.ebook.widget.LessonWidget.refresh(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) stopSelf()
        return START_STICKY
    }

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Trợ lý nổi", NotificationManager.IMPORTANCE_MIN))
        val stop = PendingIntent.getService(
            this, 1, Intent(this, BubbleService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        val open = PendingIntent.getActivity(this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_info_details)
            .setContentTitle("Trợ lý XAU EBOOK đang bật")
            .setContentText("Chạm để mở app. Tắt bong bóng ở nút bên dưới.")
            .setContentIntent(open)
            .addAction(0, "Tắt bong bóng", stop)
            .setOngoing(true)
            .build()
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, 7, n, type)
    }

    private fun overlayType() = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

    private fun compose(content: @androidx.compose.runtime.Composable () -> Unit) = ComposeView(this).also { v ->
        owner.attach(v)
        v.setContent { XauTheme { content() } }
    }

    private fun addDot() {
        dotParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = prefs.getInt("dot_x", 24)
            y = prefs.getInt("dot_y", 400)
        }
        dot = compose {
            BubbleDot(
                state,
                onTap = { togglePanel() },
                onDrag = { dx, dy ->
                    dotParams.x += dx.toInt(); dotParams.y += dy.toInt()
                    dot?.let { wm.updateViewLayout(it, dotParams) }
                },
                onDragEnd = { prefs.edit().putInt("dot_x", dotParams.x).putInt("dot_y", dotParams.y).apply() },
            )
        }
        wm.addView(dot, dotParams)
    }

    private fun togglePanel() {
        if (panel != null) { removeView(panel); panel = null; state.expanded = false; return }
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        panel = compose {
            BubblePanel(
                state,
                close = { togglePanel() },
                markStep = ::markStep,
                ask = ::askMentor,
                toggleLines = ::toggleLines,
                savePlanPrefs = ::savePrefs,
            )
        }
        wm.addView(panel, p)
        state.expanded = true
    }

    private fun addLayer() {
        val p = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT, overlayType(),
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            // Android 12+ only lets touches pass through another app's overlay at ≤ 80% opacity.
            alpha = 0.8f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        layer = compose { GuideLayer(state) }
        wm.addView(layer, p)
    }

    private fun markStep(g: Guide, index: Int, done: Boolean) {
        val cur = state.guideSteps[g.id].orEmpty()
        state.guideSteps = state.guideSteps + (g.id to if (done) cur + index else cur - index)
        prefs.edit().putStringSet("steps:${g.id}", state.guideSteps.getValue(g.id).map { it.toString() }.toSet()).apply()
        val task = g.steps[index].taskId ?: return
        scope.launch {
            store.update { p ->
                val k = Progress.key(g.lessonId, task)
                p.copy(doneTasks = if (done) p.doneTasks + k else p.doneTasks - k)
            }
        }
    }

    private fun askMentor(question: String) {
        val lesson = state.guide?.lessonId
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(MainActivity.EXTRA_QUESTION, question)
                .putExtra(MainActivity.EXTRA_LESSON, lesson),
        )
        if (panel != null) togglePanel()
    }

    private fun toggleLines(on: Boolean) {
        state.showLines = on
        axisJob?.cancel()
        state.mapper = null
        state.axisStatus = null
        if (!on) return
        val shooter = AssistHub.screenshotter
        if (shooter == null) {
            state.axisStatus = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) "Cần Android 11 trở lên để đọc trục giá."
            else "Bật Trợ năng XAU EBOOK trong Cài đặt để đọc trục giá."
            return
        }
        axisJob = scope.launch {
            while (true) {
                if (state.screen.inTradingView) {
                    val shot = withContext(Dispatchers.Default) { runCatching { shooter() }.getOrNull() }
                    val m = shot?.let { b -> runCatching { axisReader.read(b) }.getOrNull().also { b.recycle() } }
                    if (m != null) { state.mapper = m; state.axisStatus = null }
                    else if (state.mapper == null) state.axisStatus = "Chưa đọc được trục giá. Thu nhỏ bảng, để trục giá bên phải lộ rõ."
                } else state.axisStatus = "Mở biểu đồ trong TradingView để vẽ vạch."
                delay(1500)
            }
        }
    }

    private val prefListener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
        if (key == "viewing") state.viewing = p.getString("viewing", null)
    }

    private fun loadPrefs() {
        state.chosen = prefs.getString("chosen", null)
        state.viewing = prefs.getString("viewing", null)
        state.restarted = prefs.getStringSet("restarted", emptySet()).orEmpty()
        state.balance = prefs.getString("balance", "1000") ?: "1000"
        state.riskPct = prefs.getString("risk", "1") ?: "1"
        state.guideSteps = prefs.all.filterKeys { it.startsWith("steps:") }
            .mapNotNull { (k, v) -> (v as? Set<*>)?.let { set -> k.removePrefix("steps:") to set.mapNotNull { (it as? String)?.toIntOrNull() }.toSet() } }
            .toMap()
    }

    private fun savePrefs() {
        prefs.edit().putString("balance", state.balance).putString("risk", state.riskPct)
            .putString("chosen", state.chosen).putStringSet("restarted", state.restarted).also { e ->
                prefs.all.keys.filter { it.startsWith("steps:") && it.removePrefix("steps:") !in state.guideSteps }.forEach { e.remove(it) }
            }.apply()
    }

    private fun removeView(v: View?) { if (v != null) runCatching { wm.removeView(v) } }

    override fun onDestroy() {
        running = false
        prefs.unregisterOnSharedPreferenceChangeListener(prefListener)
        com.gosu821.ebook.widget.LessonWidget.refresh(this)
        axisJob?.cancel()
        scope.cancel()
        removeView(panel); removeView(dot); removeView(layer)
        owner.stop()
        runCatching { axisReader.close() }
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "assist"
        const val ACTION_STOP = "com.gosu821.ebook.STOP_BUBBLE"
        @Volatile var running = false
            private set

        fun start(context: Context) {
            context.startForegroundService(Intent(context, BubbleService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BubbleService::class.java))
        }
    }
}
