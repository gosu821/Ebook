package com.gosu821.ebook.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/** Shows the update download percent in the status bar. Silent no-op without notification permission. */
class UpdateNotifier(private val context: Context) {
    private val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun allowed() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun builder(title: String) = NotificationCompat.Builder(context, CHANNEL)
        .setSmallIcon(android.R.drawable.stat_sys_download)
        .setContentTitle(title)
        .setOnlyAlertOnce(true)

    /** [percent] null = unknown size (indeterminate bar). */
    fun progress(tag: String, percent: Int?) {
        if (!allowed()) return
        ensureChannel()
        val b = builder("Đang tải XAU EBOOK $tag").setOngoing(true)
            .setContentText(percent?.let { "$it%" } ?: "Đang tải…")
        b.setProgress(100, percent ?: 0, percent == null)
        nm.notify(ID, b.build())
    }

    fun done(tag: String) = finish("Đã tải xong $tag", "Mở trình cài đặt để cập nhật.")
    fun failed(message: String) = finish("Tải bản cập nhật thất bại", message)

    private fun finish(title: String, text: String) {
        if (!allowed()) return
        ensureChannel()
        nm.notify(ID, builder(title).setContentText(text).setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setOngoing(false).setAutoCancel(true).build())
    }

    private fun ensureChannel() {
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Cập nhật ứng dụng", NotificationManager.IMPORTANCE_LOW))
    }

    private companion object { const val CHANNEL = "update"; const val ID = 4201 }
}
