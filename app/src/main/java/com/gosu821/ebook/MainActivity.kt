package com.gosu821.ebook

import android.content.Intent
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
import com.gosu821.ebook.update.ApkInstaller
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.io.File

class MainActivity : ComponentActivity() {
    private val client by lazy { OkHttpClient() }
    private val syncSettings by lazy { SyncSettings(applicationContext) }
    private val installer by lazy { ApkInstaller(applicationContext, client) }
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
        factory { MentorViewModel(ProviderStore(applicationContext), AiClient(client), ChatStore(File(filesDir, "mentor/chats.json"))) }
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
                    Toast.makeText(this, "Đang tải bản ${u.tag}…", Toast.LENGTH_SHORT).show()
                    lifecycleScope.launch {
                        installer.downloadAndInstall(u).onFailure {
                            Toast.makeText(this@MainActivity, it.message ?: "Lỗi tải bản cập nhật", Toast.LENGTH_LONG).show()
                        }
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
        )
        appVm.setAutoSync(prefs.getInt("auto_sync_min", 15))
        N.eink = prefs.getBoolean("eink", false)
        setContent { XauTheme { AppNav(appVm, mentorVm, actions) } }
    }

    private fun share(text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(send, "Hỏi mentor qua…"))
    }

    override fun onResume() {
        super.onResume()
        mentorVm.reloadProviders()
        appVm.syncNowAsync()
    }
}

private inline fun <reified VM : ViewModel> factory(crossinline create: () -> VM) = object : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
}
