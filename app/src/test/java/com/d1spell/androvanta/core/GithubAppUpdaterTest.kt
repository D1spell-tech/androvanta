package com.d1spell.androvanta.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test

class GithubAppUpdaterTest {
    @Test
    fun extractsNumericBuildFromReleaseTag() {
        assertEquals(126L, GithubAppUpdater.versionCodeFromTag("v0.1.0+126"))
        assertEquals(null, GithubAppUpdater.versionCodeFromTag("v0.1.0"))
        assertEquals(null, GithubAppUpdater.versionCodeFromTag("v0.1.0+beta"))
    }

    @Test
    fun reportsInstalledBuildAsUpToDate() {
        val status = GithubAppUpdater.parseLatestRelease(releaseJson("v0.1.0+126"), 126L)
        assertTrue(status is GithubAppUpdateStatus.UpToDate)
        assertEquals("v0.1.0+126", (status as GithubAppUpdateStatus.UpToDate).latestTagName)
    }

    @Test
    fun detectsNewBuildAndReadsVerifiedReleaseAssets() {
        val status = GithubAppUpdater.parseLatestRelease(releaseJson("v0.1.0+127"), 126L)
        assertTrue(status is GithubAppUpdateStatus.Available)
        val update = (status as GithubAppUpdateStatus.Available).update
        assertEquals(127L, update.versionCode)
        assertEquals("AndroVanta.apk", update.apkUrl.substringAfterLast('/'))
        assertTrue(update.checksumUrl.endsWith("AndroVanta.apk.sha256"))
        assertEquals(1_234_567L, update.apkSizeBytes)
    }

    @Test
    fun refusesUpdateWhenRequiredChecksumAssetIsMissing() {
        val payload = JSONObject(releaseJson("v0.1.0+127"))
        val apkOnly = JSONObject()
            .put("name", "AndroVanta.apk")
            .put(
                "browser_download_url",
                "https://github.com/D1spell-tech/androvanta/releases/download/v0.1.0+127/AndroVanta.apk"
            )
            .put("size", 1_234_567)
        payload.put("assets", JSONArray().put(apkOnly))

        val status = GithubAppUpdater.parseLatestRelease(payload.toString(), 126L)
        assertTrue(status is GithubAppUpdateStatus.Failed)
    }

    private fun releaseJson(tag: String) = """
        {
          "tag_name":"$tag",
          "name":"AndroVanta $tag",
          "html_url":"https://github.com/D1spell-tech/androvanta/releases/tag/$tag",
          "draft":false,
          "prerelease":false,
          "assets":[
            {"name":"AndroVanta.apk","browser_download_url":"https://github.com/D1spell-tech/androvanta/releases/download/$tag/AndroVanta.apk","size":1234567},
            {"name":"AndroVanta.apk.sha256","browser_download_url":"https://github.com/D1spell-tech/androvanta/releases/download/$tag/AndroVanta.apk.sha256","size":90}
          ]
        }
    """.trimIndent()
}
