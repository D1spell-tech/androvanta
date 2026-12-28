package com.d1spell.androvanta.core

import org.junit.Assert.assertEquals
import org.junit.Test

class GithubReleaseRepositoryTest {
    @Test
    fun sortsOutOfOrderApiResultsByPublicationTime() {
        val json = """
            [
              {"tag_name":"v0.1.0+95","name":"95","published_at":"2026-12-27T17:58:36Z","created_at":"2026-12-27T17:54:55Z","html_url":"https://github.com/x/y/releases/tag/95","draft":false,"prerelease":false},
              {"tag_name":"v0.1.0+117","name":"117","published_at":"2026-12-27T18:55:26Z","created_at":"2026-12-27T18:50:49Z","html_url":"https://github.com/x/y/releases/tag/117","draft":false,"prerelease":false},
              {"tag_name":"v0.1.0+54","name":"54","published_at":"2026-12-27T17:21:25Z","created_at":"2026-12-27T17:18:32Z","html_url":"https://github.com/x/y/releases/tag/54","draft":false,"prerelease":false}
            ]
        """.trimIndent()

        val result = GithubReleaseRepository.parseAndSort(json)

        assertEquals(listOf("v0.1.0+117", "v0.1.0+95", "v0.1.0+54"), result.map { it.tagName })
    }

    @Test
    fun sortsBySemanticVersionThenNumericBuildWhenTimesMatch() {
        val json = """
            [
              {"tag_name":"v0.1.0+9","published_at":"2026-12-27T18:00:00Z","html_url":"https://github.com/x/y/9"},
              {"tag_name":"v0.1.0+117","published_at":"2026-12-27T18:00:00Z","html_url":"https://github.com/x/y/117"},
              {"tag_name":"v0.2.0+1","published_at":"2026-12-27T18:00:00Z","html_url":"https://github.com/x/y/2"}
            ]
        """.trimIndent()

        val result = GithubReleaseRepository.parseAndSort(json)

        assertEquals(
            listOf("v0.2.0+1", "v0.1.0+117", "v0.1.0+9"),
            result.map { it.tagName }
        )
    }

    @Test
    fun omitsDraftAndPrereleaseEntries() {
        val json = """
            [
              {"tag_name":"v1.0.0","published_at":"2026-12-27T18:00:00Z","html_url":"https://github.com/x/y/1"},
              {"tag_name":"v2.0.0-beta.1","published_at":"2026-12-27T19:00:00Z","html_url":"https://github.com/x/y/2","prerelease":true},
              {"tag_name":"v3.0.0","published_at":"2026-12-27T20:00:00Z","html_url":"https://github.com/x/y/3","draft":true}
            ]
        """.trimIndent()

        assertEquals(listOf("v1.0.0"), GithubReleaseRepository.parseAndSort(json).map { it.tagName })
    }
}
