package com.gosu821.ebook.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseCheckerTest {
    @Test
    fun parse_picksApkAsset() {
        val json = """{"tag_name":"v0.2.0","body":"Sửa lỗi","assets":[
            {"name":"notes.txt","browser_download_url":"https://x/notes.txt"},
            {"name":"xau-ebook-v0.2.0.apk","browser_download_url":"https://x/app.apk"}]}"""
        val r = ReleaseChecker.parse(json)!!
        assertEquals("v0.2.0", r.tag)
        assertEquals("https://x/app.apk", r.apkUrl)
        assertEquals("Sửa lỗi", r.notes)
    }

    @Test
    fun parse_nullWithoutApk() {
        assertNull(ReleaseChecker.parse("""{"tag_name":"v1","assets":[]}"""))
        assertNull(ReleaseChecker.parse("{oops"))
    }

    @Test
    fun isNewer_comparesNumerically() {
        assertTrue(ReleaseChecker.isNewer("0.9.0", "v0.10.0"))
        assertFalse(ReleaseChecker.isNewer("0.10.0", "v0.9.0"))
        assertFalse(ReleaseChecker.isNewer("0.1.0", "v0.1.0"))
        assertFalse(ReleaseChecker.isNewer("0.1", "v0.1.0"))
        assertFalse(ReleaseChecker.isNewer("0.1.0", "vbeta"))
    }
}
