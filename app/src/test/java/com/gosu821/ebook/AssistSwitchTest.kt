package com.gosu821.ebook

import com.gosu821.ebook.assist.AssistSwitch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AssistSwitchTest {
    private val pkg = "com.gosu821.ebook"
    private val ours = "$pkg/$pkg.assist.TvAccessibilityService"
    private val other = "com.other/com.other.Svc"

    @Test fun detects() {
        assertTrue(AssistSwitch.hasService("$other:$ours", pkg))
        assertFalse(AssistSwitch.hasService(other, pkg))
        assertFalse(AssistSwitch.hasService("", pkg))
    }
    @Test fun addKeepsOthers() = assertEquals("$other:$ours", AssistSwitch.withService(other, pkg, ours))
    @Test fun addToEmpty() = assertEquals(ours, AssistSwitch.withService("", pkg, ours))
    @Test fun addIsIdempotent() = assertEquals("$other:$ours", AssistSwitch.withService("$other:$ours", pkg, ours))
    @Test fun removeKeepsOthers() = assertEquals(other, AssistSwitch.withoutService("$ours:$other", pkg))
    @Test fun removeLast() = assertEquals("", AssistSwitch.withoutService(ours, pkg))
}
