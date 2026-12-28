package com.mangotini.plaintimer

import com.mangotini.plaintimer.updates.UpdateCheck
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckTest {

    private fun release(
        tag: String,
        body: String,
        assetName: String = "plain-timer-1.2.0-debug.apk",
        url: String = "https://example.test/$assetName",
        htmlUrl: String = "https://github.com/example/releases/tag/$tag"
    ): JSONObject = JSONObject().apply {
        put("tag_name", tag)
        put("body", body)
        put("html_url", htmlUrl)
        put("assets", JSONArray().put(JSONObject().apply {
            put("name", assetName)
            put("browser_download_url", url)
        }))
    }

    @Test
    fun picksNewestVersionedRelease_andIgnoresAndroidLatest() {
        val releases = JSONArray()
            .put(release("android-latest", "Version 9.9.9 · build 99", "plain-timer-9.9.9-debug.apk"))
            .put(release("v1.2.0", "Version 1.2.0 · build 7\n\nWhat is new:\n- Faster timer.", "plain-timer-1.2.0-debug.apk"))
            .put(release("v1.1.0", "Version 1.1.0 · build 3", "plain-timer-1.1.0-debug.apk"))
        val info = UpdateCheck.parseReleasesJson(releases.toString())
        assertNotNull(info)
        assertEquals("1.2.0", info!!.versionName)
        assertEquals(7, info.buildNumber)
        assertEquals("https://example.test/plain-timer-1.2.0-debug.apk", info.apkUrl)
        assertEquals("What is new:\n- Faster timer.", info.notes)
        assertFalse(info.notes.contains("Version 1.2.0"))
    }

    @Test
    fun releaseWithoutMarkerOrApk_isIgnored() {
        val releases = JSONArray()
            .put(release("android-latest", "Catch-up page", "plain-timer-1.0.0-debug.apk"))
        assertNull(UpdateCheck.parseReleasesJson(releases.toString()))
        assertNull(UpdateCheck.parseReleaseJson(JSONObject().put("body", "no marker").toString()))
    }

    @Test
    fun comparesVersionFirst_thenBuildNumber() {
        val newerVersion = com.mangotini.plaintimer.updates.UpdateInfo("1.1.0", 1, "", "", "")
        val sameVersionOldBuild = com.mangotini.plaintimer.updates.UpdateInfo("1.0.0", 1, "", "", "")
        val sameVersionNewBuild = com.mangotini.plaintimer.updates.UpdateInfo("1.0.0", 2, "", "", "")
        val olderVersionHighBuild = com.mangotini.plaintimer.updates.UpdateInfo("0.9.0", 999, "", "", "")

        assertTrue(UpdateCheck.isNewer(newerVersion, "1.0.0", 5))
        assertFalse(UpdateCheck.isNewer(olderVersionHighBuild, "1.0.0", 1))
        assertTrue(UpdateCheck.isNewer(sameVersionNewBuild, "1.0.0", 1))
        assertFalse(UpdateCheck.isNewer(sameVersionOldBuild, "1.0.0", 1))
        assertFalse(UpdateCheck.isNewer(sameVersionOldBuild, "1.0.0", 2))
        assertEquals(0, UpdateCheck.compareVersions("v1.0.0", "1.0.0"))
        assertTrue(UpdateCheck.compareVersions("1.0.10", "1.0.2") > 0)
    }

    @Test
    fun assetAndTagNames_matchTheRepositoryConvention() {
        assertEquals("plain-timer-1.0.0-debug.apk", UpdateCheck.assetNameFor("1.0.0"))
        assertEquals("plain-timer-1.0.0-debug.apk", UpdateCheck.assetNameFor("v1.0.0"))
        assertEquals("v1.0.0", UpdateCheck.releaseTagFor("1.0.0"))
        assertEquals("dirtymangotini-byte/plain-timer-android", UpdateCheck.REPO)
    }

    @Test
    fun cleanNotes_hasAFallback() {
        assertEquals("A new version of Plain Timer is ready.", UpdateCheck.cleanNotes("Version 1.0.0 · build 1"))
    }
}
