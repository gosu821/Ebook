package com.gosu821.ebook

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.gosu821.ebook.assist.BubbleService
import com.gosu821.ebook.ui.nav.AssistActions
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.gosu821.ebook.ai.AiClient
import com.gosu821.ebook.ai.ProviderStore
import com.gosu821.ebook.content.AssetContentSource
import com.gosu821.ebook.content.CONTENT_BASE_URL
import com.gosu821.ebook.content.ContentRepository
import com.gosu821.ebook.content.HttpContentSource
import com.gosu821.ebook.mentor.ChatStore
import com.gosu821.ebook.mentor.UsageStore
import com.gosu821.ebook.sync.GitHubFiles
import com.gosu821.ebook.mentor.MentorContext
import com.gosu821.ebook.mentor.MentorViewModel
import com.gosu821.ebook.progress.DataStoreProgressStore
import com.gosu821.ebook.progress.ProgressRules
import com.gosu821.ebook.sync.GitHubProgressSync
import com.gosu821.ebook.sync.SyncSettings
import com.gosu821.ebook.ui.AppViewModel
import com.gosu821.ebook.ui.nav.AppActions
import com.gosu821.ebook.ui.nav.AppNav
import com.gosu821.ebook.ui.theme.N
import com.gosu821.ebook.ui.theme.XauTheme
import com.gosu821.ebook.assist.AssistSwitch
import com.gosu821.ebook.update.ApkInstaller
import com.gosu821.ebook.widget.LessonWidget
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File

class MainActivity : ComponentActivity() {
    /** Route to open from the bubble ("Hỏi"), consumed by AppNav. */
    private val deepLink = androidx.compose.runtime.mutableStateOf<String?>(null)

    private val client by lazy { OkHttpClient() }
    private val syncSettings by lazy { SyncSettings(applicationContext) }
    private val installer by lazy { ApkInstaller(applicationContext, client) }
    private val notifier by lazy { com.gosu821.ebook.update.UpdateNotifier(applicationContext) }
    private val versionName by lazy {
        runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: "0.0.0"
    }

    private val appVm: AppViewModel by viewModels {
        factory {
            AppViewModel(
                content = ContentRepository(
                    AssetContentSource(assets), File(filesDir, "content"), HttpContentSource(client, CONTENT_BASE_URL),
                ),
                store = DataStoreProgressStore(applicationContext),
                syncer = GitHubProgressSync(client),
                token = { syncSettings.token },
                releases = installer,
                versionName = versionName,
            )
        }
    }

    private val mentorVm: MentorViewModel by viewModels {
        factory { MentorViewModel(ProviderStore(applicationContext), AiClient(client), ChatStore(File(filesDir, "mentor/chats.json")), UsageStore(File(filesDir, "mentor/usage.json")), GitHubFiles(client), File(filesDir, "mentor/notes.md"), { syncSettings.token }) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("app", MODE_PRIVATE)
        val actions = AppActions(
            shareText = ::share,
            shareLesson = { lesson ->
                appVm.state.value?.let { s ->
                    share(MentorContext.shareText(s.content, lesson, s.progress, "Giải thích lại bài này giúp mình."))
                }
            },
            token = { syncSettings.token },
            saveToken = { t ->
                syncSettings.token = t
                Toast.makeText(this, "Đã lưu token", Toast.LENGTH_SHORT).show()
                appVm.syncNowAsync()
            },
            versionName = versionName,
            installUpdate = {
                appVm.state.value?.update?.let { u ->
                    if (!installer.canInstall()) {
                        Toast.makeText(this, "Cho phép XAU EBOOK cài ứng dụng, rồi bấm Cài lại.", Toast.LENGTH_LONG).show()
                        installer.openInstallPermissionSettings()
                        return@let
                    }
                    if (appVm.state.value?.downloadPercent != null) return@let
                    if (Build.VERSION.SDK_INT >= 33 &&
                        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
                    appVm.setDownloadPercent(-1)
                    lifecycleScope.launch {
                        installer.downloadAndInstall(u) { pct ->
                            appVm.setDownloadPercent(pct ?: -1)
                            notifier.progress(u.tag, pct)
                        }.onSuccess { notifier.done(u.tag) }.onFailure {
                            val msg = it.message ?: "Lỗi tải bản cập nhật"
                            notifier.failed(msg)
                            Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
                        }
                        appVm.setDownloadPercent(null)
                    }
                }
            },
            exportProgress = {
                appVm.state.value?.let { s -> share(ProgressRules.exportText(s.content, s.progress)) }
            },
            onboarded = prefs.getBoolean("onboarded", false),
            setOnboarded = { prefs.edit().putBoolean("onboarded", true).apply() },
            setEink = { on -> N.eink = on; prefs.edit().putBoolean("eink", on).apply() },
            setAutoSync = { min -> prefs.edit().putInt("auto_sync_min", min).apply(); appVm.setAutoSync(min) },
            openUrl = { url -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) },
            assist = AssistActions(
                canDrawOverlays = { Settings.canDrawOverlays(this) },
                accessibilityOn = { isAccessibilityOn() },
                bubbleOn = { BubbleService.running },
                openOverlaySettings = {
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                },
                openAccessibilitySettings = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                openAppDetails = {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
                },
                startBubble = {
                    if (Build.VERSION.SDK_INT >= 33 &&
                        checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
                    BubbleService.start(this)
                    moveTaskToBack(true)
                },
                stopBubble = { AssistSwitch.off(this) },
            ),
            deepLink = { deepLink.value },
            deepLinkHandled = { deepLink.value = null },
        )
        handleIntent(intent)
        appVm.setAutoSync(prefs.getInt("auto_sync_min", 15))
        N.eink = prefs.getBoolean("eink", false)
        lifecycleScope.launch {
            appVm.state.filterNotNull().collect { st ->
                val l = st.currentLessonId?.let { st.content.lessons[it] }
                LessonWidget.save(applicationContext, l?.let { "${it.id} · ${it.title}" })
            }
        }
        setContent { XauTheme { AppNav(appVm, mentorVm, actions) } }
    }

    private fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, "Hỏi mentor qua…"))
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Widget "BẬT TRỢ LÝ": bubble + Accessibility together. */
    private fun turnAssistOn() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Cho phép hiển thị trên app khác, rồi bấm bật lại.", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        BubbleService.start(this)
        if (!isAccessibilityOn() && !AssistSwitch.enableAccessibility(this)) {
            Toast.makeText(this, "Bật \"XAU EBOOK – Trợ lý TradingView\" trong Trợ năng.", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            return
        }
        moveTaskToBack(true)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_ASSIST_ON, false) == true) {
            intent.removeExtra(EXTRA_ASSIST_ON)
            turnAssistOn()
        }
        val q = intent?.getStringExtra(EXTRA_QUESTION) ?: return
        val lesson = intent.getStringExtra(EXTRA_LESSON)
        deepLink.value = "mentor?lesson=${lesson.orEmpty()}&q=${Uri.encode(q)}"
        intent.removeExtra(EXTRA_QUESTION)
    }

    private fun isAccessibilityOn(): Boolean {
        val enabled = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        return enabled.split(':').any { it.startsWith("$packageName/") && it.endsWith("TvAccessibilityService") }
    }

    override fun onResume() {
        super.onResume()
        mentorVm.reloadProviders()
        appVm.syncNowAsync()
        mentorVm.syncMemory(syncSettings.token) { id -> appVm.state.value?.content?.lessons?.get(id)?.title ?: if (id == "general") "Hỏi chung" else id }
    }

    companion object {
        const val EXTRA_ASSIST_ON = "assist_on"
        const val EXTRA_QUESTION = "mentor_question"
        const val EXTRA_LESSON = "mentor_lesson"
    }
}

private inline fun <reified VM : ViewModel> factory(crossinline create: () -> VM) = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
}
