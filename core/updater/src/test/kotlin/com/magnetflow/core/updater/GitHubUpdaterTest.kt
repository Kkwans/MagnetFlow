package com.magnetflow.core.updater

import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import com.magnetflow.core.network.HttpResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubUpdaterTest {
    private val dummyFetcher = object : HttpFetcher {
        override suspend fun execute(request: HttpRequest): HttpResponse =
            HttpResponse(statusCode = 200, body = "[]", finalUrl = request.url, latencyMs = 1L)
    }
    private val updater = GitHubUpdater(dummyFetcher)

    @Test
    fun semVerPrereleaseOrderingIsAccurate() {
        assertTrue(GitHubUpdater.compareSemVer("v1.0.0", "v1.0.0-rc.10") > 0)
        assertTrue(GitHubUpdater.compareSemVer("v1.0.0-rc.10", "v1.0.0-rc.2") > 0)
        assertTrue(GitHubUpdater.compareSemVer("v1.0.0-rc.2", "v1.0.0-rc.1") > 0)
        assertTrue(GitHubUpdater.compareSemVer("v1.0.0-rc.1", "v0.1.0") > 0)
        assertEquals(0, GitHubUpdater.compareSemVer("v1.0.0-rc.1", "1.0.0-rc.1"))
        assertFalse(GitHubUpdater.isNewerVersion("v1.0.0-rc.1", "1.0.0-rc.1"))
    }

    @Test
    fun parseReleasesSkipsDraftsAndSelectsStableAndPrerelease() {
        val json = """
            [
              {
                "tag_name": "v2.0.0",
                "draft": true,
                "prerelease": false,
                "body": "draft",
                "html_url": "https://github.com/Kkwans/MagnetFlow/releases/tag/v2.0.0",
                "assets": []
              },
              {
                "tag_name": "v1.1.0-rc.2",
                "draft": false,
                "prerelease": true,
                "body": "rc notes",
                "html_url": "https://github.com/Kkwans/MagnetFlow/releases/tag/v1.1.0-rc.2",
                "assets": [
                  {
                    "name": "MagnetFlow-v1.1.0-rc.2-arm64-x86_64.apk",
                    "browser_download_url": "https://github.com/Kkwans/MagnetFlow/releases/download/v1.1.0-rc.2/MagnetFlow-v1.1.0-rc.2-arm64-x86_64.apk",
                    "size": 124000000
                  }
                ]
              },
              {
                "tag_name": "v1.0.0",
                "draft": false,
                "prerelease": false,
                "body": "stable notes",
                "html_url": "https://github.com/Kkwans/MagnetFlow/releases/tag/v1.0.0",
                "assets": [
                  {
                    "name": "MagnetFlow-v1.0.0-arm64-x86_64.apk",
                    "browser_download_url": "https://github.com/Kkwans/MagnetFlow/releases/download/v1.0.0/MagnetFlow-v1.0.0-arm64-x86_64.apk",
                    "size": 120000000
                  }
                ]
              }
            ]
        """.trimIndent()

        val result = updater.parseReleasesJson(json, currentVersion = "1.0.0-rc.1")
        assertNotNull(result.latestStable)
        assertNotNull(result.latestPrerelease)
        assertEquals("v1.0.0", result.latestStable?.versionTag)
        assertEquals("v1.1.0-rc.2", result.latestPrerelease?.versionTag)
        assertEquals("v1.1.0-rc.2", result.candidates.first().versionTag)
    }

    @Test
    fun hidesOlderPrereleaseWhenNewerStableExists() {
        val json = """
            [
              {
                "tag_name": "v1.0.0-rc.2",
                "draft": false,
                "prerelease": true,
                "body": "rc",
                "html_url": "https://github.com/Kkwans/MagnetFlow/releases/tag/v1.0.0-rc.2",
                "assets": []
              },
              {
                "tag_name": "v1.0.0",
                "draft": false,
                "prerelease": false,
                "body": "stable",
                "html_url": "https://github.com/Kkwans/MagnetFlow/releases/tag/v1.0.0",
                "assets": []
              }
            ]
        """.trimIndent()

        val result = updater.parseReleasesJson(json, currentVersion = "0.1.0")
        assertEquals("v1.0.0", result.latestStable?.versionTag)
        assertNull(result.latestPrerelease)
    }
}
