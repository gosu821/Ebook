package com.gosu821.ebook.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

/** Downloads a release APK into the cache and opens the system installer. */
class ApkInstaller(private val context: Context, private val client: OkHttpClient) : ReleaseSource {

    override suspend fun latest(): ReleaseInfo? = withContext(Dispatchers.IO) {
        runCatching {
            client.newCall(Request.Builder().url(RELEASES_LATEST_URL).header("Accept", "application/vnd.github+json").build())
                .execute().use { r -> if (r.isSuccessful) ReleaseChecker.parse(r.body!!.string()) else null }
        }.getOrNull()
    }

    /** False until the user allows this app to install updates (Android "install unknown apps"). */
    fun canInstall(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** [onProgress] gets 0..100 as bytes arrive, or null when the server gives no size. */
    suspend fun downloadAndInstall(info: ReleaseInfo, onProgress: (Int?) -> Unit = {}): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val file = File(dir, "xau-ebook-${info.tag}.apk")
            client.newCall(Request.Builder().url(info.apkUrl).build()).execute().use { r ->
                check(r.isSuccessful) { "Tải bản cập nhật thất bại (mã ${r.code})" }
                val body = r.body!!
                val total = body.contentLength()
                var read = 0L
                var last = -2
                onProgress(downloadPercent(0, total))
                file.outputStream().use { out ->
                    body.byteStream().use { input ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            read += n
                            val pct = downloadPercent(read, total)
                            if (pct != last) { last = pct ?: -1; onProgress(pct) }
                        }
                    }
                }
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            withContext(Dispatchers.Main) { context.startActivity(intent) }
        }
    }
}
