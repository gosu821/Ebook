package com.gosu821.ebook.assist

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.annotation.RequiresApi
import com.gosu821.ebook.guide.ScreenNode
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Reads TradingView's screen: which symbol and timeframe are open and where buttons are.
 * For any other app it only notes the package name (to know TradingView is no longer in front).
 */
class TvAccessibilityService : AccessibilityService() {
    private var lastScan = 0L
    private var inTv = false

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        AssistHub.accessibilityOn.value = false
        AssistHub.screenshotter = null
        instance = null
        return super.onUnbind(intent)
    }

    override fun onServiceConnected() {
        instance = this
        AssistHub.accessibilityOn.value = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) AssistHub.screenshotter = { screenshot() }
    }

    companion object {
        /** The running service, so the app can switch it off (disableSelf). */
        @Volatile var instance: TvAccessibilityService? = null
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            inTv = pkg == ScreenContext.TRADINGVIEW_PACKAGE
            if (!inTv) { AssistHub.publish(ScreenContext()); return }
        }
        if (!inTv || pkg != ScreenContext.TRADINGVIEW_PACKAGE) return
        val now = SystemClock.uptimeMillis()
        if (now - lastScan < 400) return
        lastScan = now
        scan()
    }

    private fun scan() {
        val root = rootInActiveWindow ?: return
        val nodes = ArrayList<ScreenNode>(128)
        val r = Rect()
        fun walk(n: AccessibilityNodeInfo?, depth: Int) {
            if (n == null || depth > 40 || nodes.size > 600) return
            val label = (n.text ?: n.contentDescription)?.toString()?.trim()
            if (!label.isNullOrEmpty() && n.isVisibleToUser) {
                n.getBoundsInScreen(r)
                nodes += ScreenNode(label.take(80), r.left, r.top, r.right, r.bottom, n.isClickable || n.parent?.isClickable == true)
            }
            for (i in 0 until n.childCount) walk(n.getChild(i), depth + 1)
        }
        walk(root, 0)
        val texts = nodes.map { it.text }
        val dm = resources.displayMetrics
        AssistHub.publish(
            ScreenContext(
                inTradingView = true,
                symbol = ScreenContext.symbolOf(texts),
                timeframe = ScreenContext.timeframeOf(texts.filter { it.length <= 4 }),
                nodes = nodes,
                screenWidth = dm.widthPixels,
                screenHeight = dm.heightPixels,
            ),
        )
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private suspend fun screenshot(): Bitmap? = suspendCancellableCoroutine { cont ->
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                val hw = Bitmap.wrapHardwareBuffer(result.hardwareBuffer, result.colorSpace)
                val soft = hw?.copy(Bitmap.Config.ARGB_8888, false)
                hw?.recycle()
                result.hardwareBuffer.close()
                if (cont.isActive) cont.resume(soft)
            }
            override fun onFailure(errorCode: Int) { if (cont.isActive) cont.resume(null) }
        })
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        AssistHub.accessibilityOn.value = false
        AssistHub.screenshotter = null
        AssistHub.publish(ScreenContext())
        super.onDestroy()
    }
}
