package com.jaseruss.coopertube.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AppReleaseTest {
    private fun release(tag: String, draft: Boolean = false, asset: String = "CooperTube.apk", digest: String = "sha256:abc") =
        """{"tag_name":"$tag","draft":$draft,"prerelease":true,"assets":[
            {"name":"notes.txt","browser_download_url":"https://example.org/notes"},
            {"name":"$asset","digest":"$digest","browser_download_url":"https://example.org/$tag"}]}"""

    private fun version(text: String) = checkNotNull(AppVersion.parse(text))

    @Test
    fun `versions compare by number`() {
        assertTrue(version("0.10.0") > version("0.9.9"))
        assertTrue(version("v1.0") > version("0.99.99"))
        assertEquals(0, version("1.2").compareTo(version("v1.2.0")))
        listOf("", "latest", "1.2-beta", "v", "1..2").forEach { assertNull(it, AppVersion.parse(it)) }
    }

    @Test
    fun `picks the highest version whatever the order`() {
        val json = "[${release("v0.1.9")},${release("v0.1.10")},${release("v0.1.2")}]"
        assertEquals(AppRelease(version("0.1.10"), "https://example.org/v0.1.10", "abc"), AppRelease.newest(json))
    }

    @Test
    fun `skips drafts, other tags and releases without an APK`() {
        val json = "[${release("v9.0.0", draft = true)},${release("nightly")},${release("v8.0.0", asset = "a.zip")},${release("v0.2.0")}]"
        assertEquals("0.2.0", AppRelease.newest(json)?.version.toString())
        assertNull(AppRelease.newest("[]"))
    }

    @Test
    fun `a release without a checksum still counts`() {
        assertNull(AppRelease.newest("[${release("v1.0.0", digest = "null")}]")?.sha256)
    }
}
