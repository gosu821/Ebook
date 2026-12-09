package com.gosu821.ebook.update

import android.content.Context
import android.content.Intent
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

    suspend fun downloadAndInstall(info: ReleaseInfo): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val file = File(dir, "xau-ebook-${info.tag}.apk")
            client.newCall(Request.Builder().url(info.apkUrl).build()).execute().use { r ->
                check(r.isSuccessful) { "Tải bản cập nhật thất bại (mã ${r.code})" }
                file.outputStream().use { out -> r.body!!.byteStream().copyTo(out) }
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
