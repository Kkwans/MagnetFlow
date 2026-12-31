package com.magnetflow.core.updater

import com.magnetflow.core.network.HttpFetcher
import com.magnetflow.core.network.HttpRequest
import com.magnetflow.core.network.HttpResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class GitHubUpdaterTest {

    private val updater = GitHubUpdater(
        httpFetcher = object : HttpFetcher {
            override suspend fun execute(request: HttpRequest): HttpResponse =
                HttpResponse(200, "[]", request.url, 0L)
        },
    )

    @Test
    fun `selectBestApkAsset matches multi-abi arm64-x86_64 apk for arm64-v8a device`() {
        val assets = Json.parseToJsonElement(
            """
            [
              {
                "name": "MagnetFlow-v1.0.0-rc.3-arm64-x86_64.apk",
                "browser_download_url": "https://github.com/Kkwans/MagnetFlow/releases/download/v1.0.0-rc.3/MagnetFlow-v1.0.0-rc.3-arm64-x86_64.apk",
                "size": 107444601
              },
              {
                "name": "MagnetFlow-v1.0.0-rc.3-arm64-x86_64.apk.sha256",
                "browser_download_url": "https://github.com/Kkwans/MagnetFlow/releases/download/v1.0.0-rc.3/MagnetFlow-v1.0.0-rc.3-arm64-x86_64.apk.sha256",
                "size": 104
              }
            ]
            """.trimIndent(),
        ) as JsonArray

        val picked = updater.selectBestApkAsset(
            assets = assets,
            supportedAbis = listOf("arm64-v8a", "armeabi-v7a"),
        )
        assertNotNull(picked)
        assertEquals("MagnetFlow-v1.0.0-rc.3-arm64-x86_64.apk", picked?.second)
    }

    @Test
    fun `parseReleasesJson keeps prerelease asset url for rc2 updating to rc3`() {
        val body = """
            [
              {
                "tag_name": "v1.0.0-rc.3",
                "prerelease": true,
                "draft": false,
                "body": "V3 release",
                "html_url": "https://github.com/Kkwans/MagnetFlow/releases/tag/v1.0.0-rc.3",
                "published_at": "2026-12-30T12:00:00Z",
                "assets": [
                  {
                    "name": "MagnetFlow-v1.0.0-rc.3-arm64-x86_64.apk",
                    "browser_download_url": "https://github.com/Kkwans/MagnetFlow/releases/download/v1.0.0-rc.3/MagnetFlow-v1.0.0-rc.3-arm64-x86_64.apk",
                    "size": 107444601
                  }
                ]
              }
            ]
        """.trimIndent()
        val res = updater.parseReleasesJson(body, currentVersion = "1.0.0-rc.2", supportedAbis = listOf("arm64-v8a"))
        assertNotNull(res.latestPrerelease?.apkDownloadUrl)
        assertEquals("v1.0.0-rc.3", res.latestPrerelease?.versionTag)
    }
}
