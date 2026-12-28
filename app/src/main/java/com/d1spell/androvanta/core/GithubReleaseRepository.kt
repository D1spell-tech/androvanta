package com.d1spell.androvanta.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant

data class GithubRelease(
    val tagName: String,
    val title: String,
    val publishedAt: Instant,
    val htmlUrl: String,
    val notes: String
)

/**
 * Reads public GitHub Releases without authentication.
 * API order is deliberately ignored: releases can be created or published out of tag order.
 */
object GithubReleaseRepository {
    private const val RELEASES_URL =
        "https://api.github.com/repos/D1spell-tech/androvanta/releases?per_page=100&page="

    suspend fun load(): List<GithubRelease> = withContext(Dispatchers.IO) {
        val all = mutableListOf<GithubRelease>()
        // 10 pages (up to 1,000 releases) keeps a complete practical history without unbounded requests.
        for (page in 1..10) {
            val body = fetchPage(page)
            val itemCount = JSONArray(body).length()
            all += parseAndSort(body)
            if (itemCount < PAGE_SIZE) break
        }
        sortReleases(all)
    }

    private fun fetchPage(page: Int): String {
        val connection = (URL(RELEASES_URL + page).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12_000
            readTimeout = 12_000
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            setRequestProperty("User-Agent", "AndroVanta-Android")
        }
        try {
            val status = connection.responseCode
            if (status !in 200..299) {
                val detail = connection.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IllegalStateException(
                    "GitHub Releases returned HTTP $status" +
                        detail.takeIf(String::isNotBlank)?.let { ": ${it.take(240)}" }.orEmpty()
                )
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    internal fun parseAndSort(json: String): List<GithubRelease> {
        val items = JSONArray(json)
        return buildList(items.length()) {
            for (index in 0 until items.length()) {
                val item = items.optJSONObject(index) ?: continue
                if (item.optBoolean("draft", false) || item.optBoolean("prerelease", false)) continue
                val tag = item.optString("tag_name").takeIf(String::isNotBlank) ?: continue
                val timestamp = item.optString("published_at")
                    .takeIf { it.isNotBlank() && it != "null" }
                    ?: item.optString("created_at").takeIf { it.isNotBlank() && it != "null" }
                    ?: continue
                val instant = runCatching { Instant.parse(timestamp) }.getOrNull() ?: continue
                val url = item.optString("html_url").takeIf(String::isNotBlank) ?: continue
                add(
                    GithubRelease(
                        tagName = tag,
                        title = item.optString("name").takeIf(String::isNotBlank) ?: tag,
                        publishedAt = instant,
                        htmlUrl = url,
                        notes = item.optString("body").orEmpty().trim()
                    )
                )
            }
        }.let(::sortReleases)
    }

    internal fun sortReleases(releases: List<GithubRelease>): List<GithubRelease> =
        releases.sortedWith { first, second ->
            val byTime = second.publishedAt.compareTo(first.publishedAt)
            if (byTime != 0) byTime else compareVersionTags(second.tagName, first.tagName)
        }

    /**
     * Compares vMAJOR.MINOR.PATCH[-PRERELEASE][+BUILD].
     * Numeric build metadata is used as a final display-order tie-breaker, even though
     * SemVer itself intentionally ignores build metadata for precedence.
     */
    internal fun compareVersionTags(first: String, second: String): Int {
        val a = ReleaseVersion.parse(first)
        val b = ReleaseVersion.parse(second)
        if (a == null || b == null) return first.compareTo(second, ignoreCase = true)

        compareValues(a.major, b.major).takeIf { it != 0 }?.let { return it }
        compareValues(a.minor, b.minor).takeIf { it != 0 }?.let { return it }
        compareValues(a.patch, b.patch).takeIf { it != 0 }?.let { return it }

        if (a.preRelease == null && b.preRelease != null) return 1
        if (a.preRelease != null && b.preRelease == null) return -1
        if (a.preRelease != null && b.preRelease != null) {
            val pre = comparePreRelease(a.preRelease, b.preRelease)
            if (pre != 0) return pre
        }
        return compareValues(a.build, b.build)
    }

    private fun comparePreRelease(first: String, second: String): Int {
        val a = first.split('.')
        val b = second.split('.')
        for (index in 0 until minOf(a.size, b.size)) {
            val x = a[index]
            val y = b[index]
            val xn = x.toLongOrNull()
            val yn = y.toLongOrNull()
            val comparison = when {
                xn != null && yn != null -> xn.compareTo(yn)
                xn != null -> -1
                yn != null -> 1
                else -> x.compareTo(y, ignoreCase = true)
            }
            if (comparison != 0) return comparison
        }
        return a.size.compareTo(b.size)
    }

    private data class ReleaseVersion(
        val major: Long,
        val minor: Long,
        val patch: Long,
        val preRelease: String?,
        val build: Long?
    ) {
        companion object {
            private val pattern = Regex(
                """^[vV]?(\d+)\.(\d+)\.(\d+)(?:-([0-9A-Za-z.-]+))?(?:\+(\d+))?$"""
            )

            fun parse(value: String): ReleaseVersion? {
                val match = pattern.matchEntire(value.trim()) ?: return null
                return ReleaseVersion(
                    major = match.groupValues[1].toLongOrNull() ?: return null,
                    minor = match.groupValues[2].toLongOrNull() ?: return null,
                    patch = match.groupValues[3].toLongOrNull() ?: return null,
                    preRelease = match.groupValues[4].takeIf(String::isNotEmpty),
                    build = match.groupValues[5].takeIf(String::isNotEmpty)?.toLongOrNull()
                )
            }
        }
    }

    private const val PAGE_SIZE = 100
}
