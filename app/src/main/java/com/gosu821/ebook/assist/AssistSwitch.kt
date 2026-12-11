package com.gosu821.ebook.assist

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

/**
 * One switch for the whole assistant: floating bubble + Accessibility service.
 * Off = both off, so banking apps see no accessibility service running.
 * Android lets an app turn its own Accessibility service OFF freely, but ON only with the
 * WRITE_SECURE_SETTINGS permission (granted once over adb); otherwise the user flips it in Settings.
 */
object AssistSwitch {
    private const val SERVICE_SUFFIX = "TvAccessibilityService"

    /** [list] is the ':'-separated ENABLED_ACCESSIBILITY_SERVICES value. */
    fun hasService(list: String, pkg: String): Boolean =
        list.split(':').any { it.startsWith("$pkg/") && it.endsWith(SERVICE_SUFFIX) }

    fun withService(list: String, pkg: String, component: String): String =
        if (hasService(list, pkg)) list else (list.split(':').filter { it.isNotBlank() } + component).joinToString(":")

    fun withoutService(list: String, pkg: String): String =
        list.split(':').filter { it.isNotBlank() && !(it.startsWith("$pkg/") && it.endsWith(SERVICE_SUFFIX)) }.joinToString(":")

    private fun enabledList(ctx: Context) =
        Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()

    fun accessibilityOn(ctx: Context) = hasService(enabledList(ctx), ctx.packageName)

    fun canSelfEnable(ctx: Context) =
        ctx.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** Enables the Accessibility service; false when the permission is missing (user must do it in Settings). */
    fun enableAccessibility(ctx: Context): Boolean {
        if (!canSelfEnable(ctx)) return false
        val comp = android.content.ComponentName(ctx, TvAccessibilityService::class.java).flattenToString()
        return runCatching {
            Settings.Secure.putString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, withService(enabledList(ctx), ctx.packageName, comp))
            Settings.Secure.putInt(ctx.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        }.isSuccess
    }

    /** Stops the bubble and turns the Accessibility service off. */
    fun off(ctx: Context) {
        BubbleService.stop(ctx)
        TvAccessibilityService.instance?.disableSelf()
        if (canSelfEnable(ctx)) runCatching {
            Settings.Secure.putString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, withoutService(enabledList(ctx), ctx.packageName))
        }
    }
}
