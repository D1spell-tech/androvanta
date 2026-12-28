/*
 * AndroVanta automatic update client.
 * Copyright (C) 2026 D1spell-tech.
 * SPDX-License-Identifier: GPL-3.0-only
 * See COPYRIGHT.md and LICENSE.
 */
package com.d1spell.androvanta.core

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

data class GithubAppUpdate(
    val tagName: String,
    val title: String,
    val versionCode: Long,
    val releasePageUrl: String,
    val apkUrl: String,
    val apkSizeBytes: Long,
    val checksumUrl: String
)

sealed interface GithubAppUpdateStatus {
    data class UpToDate(val latestTagName: String) : GithubAppUpdateStatus
    data class Available(val update: GithubAppUpdate) : GithubAppUpdateStatus
    data class Failed(val message: String) : GithubAppUpdateStatus
}

/**
 * Checks the latest stable GitHub Release and downloads its universal APK.
 *
 * The APK is checked against the release's SHA-256 asset and its embedded package
 * name/versionCode before it is handed to Android's package installer. Android
 * remains responsible for validating the signing certificate and confirming install.
 */
object GithubAppUpdater {
    private const val LATEST_RELEASE_URL =
        "https://api.github.com/repos/D1spell-tech/androvanta/releases/latest"
    private const val APK_ASSET_NAME = "AndroVanta.apk"
    private const val CHECKSUM_ASSET_NAME = "AndroVanta.apk.sha256"
    private const val MAX_APK_SIZE_BYTES = 150L * 1024L * 1024L
    private const val MAX_CHECKSUM_SIZE_BYTES = 16L * 1024L
    private val buildNumberPattern = Regex("""\+(\d+)$""")

    suspend fun check(currentVersionCode: Long): GithubAppUpdateStatus =
        withContext(Dispatchers.IO) {
            parseLatestRelease(
                fetchText(LATEST_RELEASE_URL, setOf("api.github.com"), 1_048_576L),
                currentVersionCode
            )
        }

    internal fun versionCodeFromTag(tagName: String): Long? =
        buildNumberPattern.find(tagName)?.groupValues?.getOrNull(1)?.toLongOrNull()

    internal fun parseLatestRelease(
        json: String,
        currentVersionCode: Long
    ): GithubAppUpdateStatus {
        val release = JSONObject(json)
        if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) {
            return GithubAppUpdateStatus.Failed("The latest GitHub release is not a stable published release.")
        }

        val tagName = release.optString("tag_name").takeIf { it.isNotBlank() && it != "null" }
            ?: return GithubAppUpdateStatus.Failed("The latest release does not have a tag name.")
        val releaseVersionCode = versionCodeFromTag(tagName)
            ?: return GithubAppUpdateStatus.Failed(
                "Release tag $tagName does not contain the numeric +BUILD suffix used by Android versionCode."
            )
        if (releaseVersionCode > Int.MAX_VALUE) {
            return GithubAppUpdateStatus.Failed("Release versionCode exceeds Android's supported range.")
        }
        if (releaseVersionCode <= currentVersionCode) {
            return GithubAppUpdateStatus.UpToDate(tagName)
        }

        val assets = release.optJSONArray("assets") ?: JSONArray()
        val apk = findAsset(assets, APK_ASSET_NAME)
            ?: return GithubAppUpdateStatus.Failed("The latest release does not contain $APK_ASSET_NAME.")
        val checksum = findAsset(assets, CHECKSUM_ASSET_NAME)
            ?: return GithubAppUpdateStatus.Failed("The latest release does not contain $CHECKSUM_ASSET_NAME.")

        val apkUrl = githubAssetUrl(apk)
            ?: return GithubAppUpdateStatus.Failed("The APK asset does not have a valid HTTPS GitHub download URL.")
        val checksumUrl = githubAssetUrl(checksum)
            ?: return GithubAppUpdateStatus.Failed("The checksum asset does not have a valid HTTPS GitHub download URL.")
        val apkSize = apk.optLong("size", -1L)
        if (apkSize !in 1..MAX_APK_SIZE_BYTES) {
            return GithubAppUpdateStatus.Failed("The APK asset size is missing or exceeds the 150 MiB safety limit.")
        }
        val releasePageUrl = release.optString("html_url")
            .takeIf { it.startsWith("https://github.com/") }
            ?: return GithubAppUpdateStatus.Failed("The latest release has an invalid GitHub page URL.")

        return GithubAppUpdateStatus.Available(
            GithubAppUpdate(
                tagName = tagName,
                title = release.optString("name").takeIf { it.isNotBlank() && it != "null" } ?: tagName,
                versionCode = releaseVersionCode,
                releasePageUrl = releasePageUrl,
                apkUrl = apkUrl,
                apkSizeBytes = apkSize,
                checksumUrl = checksumUrl
            )
        )
    }

    suspend fun downloadAndVerify(
        context: Context,
        update: GithubAppUpdate,
        onProgress: suspend (Int) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val checksumBody = fetchText(
            update.checksumUrl,
            setOf("github.com"),
            MAX_CHECKSUM_SIZE_BYTES
        )
        val expectedHash = Regex("""(?i)\b[0-9a-f]{64}\b""")
            .find(checksumBody)
            ?.value
            ?.lowercase(Locale.ROOT)
            ?: throw IOException("The release checksum file does not contain a valid SHA-256 hash.")

        val updateDirectory = File(context.cacheDir, "updates")
        if (!updateDirectory.exists() && !updateDirectory.mkdirs()) {
            throw IOException("Could not create the update cache directory.")
        }
        val temporaryFile = File(updateDirectory, "AndroVanta-${update.versionCode}.apk.part")
        val verifiedFile = File(updateDirectory, "AndroVanta-${update.versionCode}.apk")
        temporaryFile.delete()

        try {
            downloadFile(update.apkUrl, temporaryFile, update.apkSizeBytes, onProgress)
            val actualHash = sha256(temporaryFile)
            if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                throw IOException("SHA-256 verification failed. The downloaded APK was not kept.")
            }

            @Suppress("DEPRECATION")
            val packageInfo = context.packageManager.getPackageArchiveInfo(temporaryFile.absolutePath, 0)
                ?: throw IOException("Android could not read the downloaded APK.")
            if (packageInfo.packageName != context.packageName) {
                throw IOException("The downloaded APK belongs to a different Android application.")
            }
            val downloadedVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
            if (downloadedVersionCode != update.versionCode) {
                throw IOException(
                    "APK versionCode mismatch: expected ${update.versionCode}, received $downloadedVersionCode."
                )
            }

            if (verifiedFile.exists() && !verifiedFile.delete()) {
                throw IOException("Could not replace the previously cached update APK.")
            }
            if (!temporaryFile.renameTo(verifiedFile)) {
                throw IOException("Could not finalize the verified APK file.")
            }
            verifiedFile
        } catch (error: Exception) {
            temporaryFile.delete()
            throw error
        }
    }

    private fun findAsset(assets: JSONArray, name: String): JSONObject? {
        for (index in 0 until assets.length()) {
            val asset = assets.optJSONObject(index) ?: continue
            if (asset.optString("name") == name) return asset
        }
        return null
    }

    private fun githubAssetUrl(asset: JSONObject): String? {
        val value = asset.optString("browser_download_url")
            .takeIf { it.startsWith("https://") && it != "null" }
            ?: return null
        val parsed = runCatching { URL(value) }.getOrNull() ?: return null
        return value.takeIf { parsed.protocol == "https" && parsed.host.equals("github.com", ignoreCase = true) }
    }

    private fun fetchText(
        rawUrl: String,
        allowedHosts: Set<String>,
        maxBytes: Long
    ): String {
        val url = URL(rawUrl)
        require(url.protocol == "https" && url.host.lowercase(Locale.ROOT) in allowedHosts) {
            "Refusing a non-HTTPS or unexpected update URL."
        }
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "AndroVanta-Android")
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                throw IOException("GitHub update request failed with HTTP $status.")
            }
            if (connection.url.protocol != "https") {
                throw IOException("GitHub redirected the update request to a non-HTTPS URL.")
            }
            val contentLength = connection.contentLengthLong
            if (contentLength > maxBytes) {
                throw IOException("The GitHub update response exceeded the allowed size.")
            }
            val bytes = connection.inputStream.use { input ->
                val output = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(4096)
                var total = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > maxBytes) throw IOException("The GitHub update response exceeded the allowed size.")
                    output.write(buffer, 0, read)
                }
                output.toByteArray()
            }
            return String(bytes, Charsets.UTF_8)
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun downloadFile(
        rawUrl: String,
        destination: File,
        expectedSize: Long,
        onProgress: suspend (Int) -> Unit
    ) {
        val url = URL(rawUrl)
        require(url.protocol == "https" && url.host.equals("github.com", ignoreCase = true)) {
            "Refusing a non-HTTPS or unexpected APK download URL."
        }
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20_000
            readTimeout = 45_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/octet-stream")
            setRequestProperty("User-Agent", "AndroVanta-Android")
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                throw IOException("APK download failed with HTTP $status.")
            }
            if (connection.url.protocol != "https") {
                throw IOException("The APK download was redirected to a non-HTTPS URL.")
            }
            val reportedLength = connection.contentLengthLong
            if (reportedLength > MAX_APK_SIZE_BYTES || (reportedLength > 0 && reportedLength != expectedSize)) {
                throw IOException("The APK download size does not match the GitHub release metadata.")
            }

            var downloaded = 0L
            var lastProgress = -1
            connection.inputStream.buffered().use { input ->
                FileOutputStream(destination).buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        downloaded += count
                        if (downloaded > MAX_APK_SIZE_BYTES || downloaded > expectedSize) {
                            throw IOException("The APK download exceeded its declared size.")
                        }
                        output.write(buffer, 0, count)
                        val progress = ((downloaded * 100L) / expectedSize).toInt().coerceIn(0, 100)
                        if (progress != lastProgress) {
                            lastProgress = progress
                            onProgress(progress)
                        }
                    }
                }
            }
            if (downloaded != expectedSize) {
                throw IOException("The downloaded APK is incomplete: expected $expectedSize bytes, received $downloaded.")
            }
            onProgress(100)
        } finally {
            connection.disconnect()
        }
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { byte ->
            "%02x".format(Locale.ROOT, byte.toInt() and 0xff)
        }
    }
}
