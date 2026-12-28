package com.d1spell.androvanta.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class GithubReleaseRepositoryTest {
    @Test
    fun sortsReleaseListByPublicationTimeNotApiOrder() {
        val releases = listOf(
            release("v0.1.0+95", "2026-12-27T17:58:36Z"),
            release("v0.1.0+117", "2026-12-27T18:55:26Z"),
            release("v0.1.0+54", "2026-12-27T17:21:25Z")
        )

        val sorted = GithubReleaseRepository.sortReleases(releases)

        assertEquals(
            listOf("v0.1.0+117", "v0.1.0+95", "v0.1.0+54"),
            sorted.map { it.tagName }
        )
    }

    @Test
    fun sortsBySemanticVersionThenNumericBuildWhenTimestampsMatch() {
        val instant = "2026-12-27T18:00:00Z"
        val releases = listOf(
            release("v0.1.0+9", instant),
            release("v0.1.0+117", instant),
            release("v0.2.0+1", instant)
        )

        val sorted = GithubReleaseRepository.sortReleases(releases)

        assertEquals(
            listOf("v0.2.0+1", "v0.1.0+117", "v0.1.0+9"),
            sorted.map { it.tagName }
        )
    }

    @Test
    fun semanticVersionComparisonHandlesPrereleaseIdentifiers() {
        assertEquals(1, GithubReleaseRepository.compareVersionTags("v1.0.0", "v1.0.0-rc.3"))
        assertEquals(1, GithubReleaseRepository.compareVersionTags("v1.0.0-rc.10", "v1.0.0-rc.2"))
        assertEquals(-1, GithubReleaseRepository.compareVersionTags("v1.0.0-alpha", "v1.0.0-alpha.1"))
    }

    private fun release(tag: String, timestamp: String) = GithubRelease(
        tagName = tag,
        title = tag,
        publishedAt = Instant.parse(timestamp),
        htmlUrl = "https://github.com/D1spell-tech/androvanta/releases/tag/$tag",
        notes = ""
    )
}
