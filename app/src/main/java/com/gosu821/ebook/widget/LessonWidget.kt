package com.gosu821.ebook.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.gosu821.ebook.MainActivity
import com.gosu821.ebook.R
import com.gosu821.ebook.assist.AssistSwitch
import com.gosu821.ebook.assist.BubbleService

/** Home-screen widget: current lesson (long titles scroll) and an on/off switch for the floating assistant. */
object LessonWidget {
    private const val PREFS = "widget"
    private const val KEY_LESSON = "lesson"

    /** Saves the lesson line shown in the widget and redraws it. */
    fun save(context: Context, lesson: String?) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY_LESSON, null) == lesson) return
        prefs.edit().putString(KEY_LESSON, lesson).apply()
        refresh(context)
    }

    fun refresh(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val ids = mgr.getAppWidgetIds(ComponentName(context, LessonWidgetProvider::class.java))
        if (ids.isNotEmpty()) render(context, mgr, ids)
    }

    internal fun render(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        val lesson = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_LESSON, null)
        val on = BubbleService.running
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val views = RemoteViews(context.packageName, R.layout.widget_lesson).apply {
            setTextViewText(R.id.widget_lesson, lesson ?: "Mở app để bắt đầu")
            setTextViewText(R.id.widget_toggle, if (on) "TẮT TRỢ LÝ" else "BẬT TRỢ LÝ")
            setTextColor(R.id.widget_toggle, if (on) Color.parseColor("#D71921") else Color.WHITE)
            setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(context, 10, Intent(context, MainActivity::class.java), flags),
            )
            // Off: bubble + Accessibility off right here. On: through the app, which may need to open Settings.
            val toggle = if (on) {
                PendingIntent.getBroadcast(
                    context, 11,
                    Intent(context, LessonWidgetProvider::class.java).setAction(LessonWidgetProvider.ACTION_OFF), flags,
                )
            } else {
                PendingIntent.getActivity(
                    context, 12,
                    Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_ASSIST_ON, true), flags,
                )
            }
            setOnClickPendingIntent(R.id.widget_toggle, toggle)
        }
        mgr.updateAppWidget(ids, views)
    }
}

class LessonWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) = LessonWidget.render(context, mgr, ids)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_OFF) {
            AssistSwitch.off(context)
            LessonWidget.refresh(context)
        } else super.onReceive(context, intent)
    }

    companion object { const val ACTION_OFF = "com.gosu821.ebook.ASSIST_OFF" }
}
