package com.gosu821.ebook.assist

import android.graphics.Bitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Shared state between the accessibility service and the bubble (same process). */
object AssistHub {
    private val _screen = MutableStateFlow(ScreenContext())
    val screen: StateFlow<ScreenContext> = _screen

    /** True while the accessibility service is connected. */
    val accessibilityOn = MutableStateFlow(false)

    /** Set by the accessibility service on Android 11+; null when screenshots are not possible. */
    @Volatile var screenshotter: (suspend () -> Bitmap?)? = null

    fun publish(ctx: ScreenContext) { _screen.value = ctx }
}
