package com.example

import com.example.update.ApkVerifier
import com.example.update.GitHubReleaseClient
import com.example.update.ReleaseCheckResult
import com.example.update.ReleaseInfo
import com.example.update.isAllowedHttpsGitHubUrl
import com.example.update.isValidSha256Hex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GitHubUpdateSystemTest {

    private val validSha = "a1b2c3d4e5f60718293a4b5c6d7e8f90123456789abcdef0123456789abcdef0"

    @Test
    fun `allows only HTTPS official GitHub hosts`() {
        assertTrue(isAllowedHttpsGitHubUrl("https://api.github.com/repos/hardhebro-ui/LabMate/releases/latest"))
        assertTrue(isAllowedHttpsGitHubUrl("https://github.com/hardhebro-ui/LabMate/releases/download/v1.1/LabMate-v1.1.apk"))
        assertTrue(isAllowedHttpsGitHubUrl("https://objects.githubusercontent.com/some/asset"))
        assertTrue(isAllowedHttpsGitHubUrl("https://release-assets.githubusercontent.com/some/asset"))

        assertFalse(isAllowedHttpsGitHubUrl("http://github.com/hardhebro-ui/LabMate/releases/download/v1.1/LabMate.apk"))
        assertFalse(isAllowedHttpsGitHubUrl("https://evil.example.com/LabMate.apk"))
        assertFalse(isAllowedHttpsGitHubUrl("https://github.com.evil.com/LabMate.apk"))
        assertFalse(isAllowedHttpsGitHubUrl("file:///sdcard/LabMate.apk"))
    }

    @Test
    fun `validates 64-char SHA-256 hex strings`() {
        assertTrue(isValidSha256Hex(validSha))
        assertTrue(isValidSha256Hex(validSha.uppercase()))
        assertFalse(isValidSha256Hex("abc123"))
        assertFalse(isValidSha256Hex(validSha.replace('a', 'z')))
    }

    @Test
    fun `parses valid GitHub release with update-metadata json and detects newer version`() {
        val client = GitHubReleaseClient(
            installedVersionCode = 1L,
            installedVersionName = "1.0",
        )
        val releaseJson = """
            {
              "tag_name": "v1.1",
              "draft": false,
              "prerelease": false,
              "published_at": "2026-12-20T12:00:00Z",
              "html_url": "https://github.com/hardhebro-ui/LabMate/releases/tag/v1.1",
              "body": "Bug fixes and polish",
              "assets": [
                {
                  "name": "LabMate-v1.1.apk",
                  "size": 12345678,
                  "browser_download_url": "https://github.com/hardhebro-ui/LabMate/releases/download/v1.1/LabMate-v1.1.apk"
                },
                {
                  "name": "update-metadata.json",
                  "size": 256,
                  "browser_download_url": "https://github.com/hardhebro-ui/LabMate/releases/download/v1.1/update-metadata.json"
                }
              ]
            }
        """.trimIndent()
        val metadataJson = """
            {
              "packageName": "com.aistudio.labmetric.nzqptk",
              "versionCode": 2,
              "versionName": "1.1",
              "apkFileName": "LabMate-v1.1.apk",
              "sha256": "$validSha"
            }
        """.trimIndent()

        val result = client.checkLatestReleaseInternal { url ->
            when {
                url.endsWith("/releases/latest") -> GitHubReleaseClient.HttpTextResponse(200, releaseJson)
                url.endsWith("update-metadata.json") -> GitHubReleaseClient.HttpTextResponse(200, metadataJson)
                else -> GitHubReleaseClient.HttpTextResponse(404, "")
            }
        }

        assertTrue(result is ReleaseCheckResult.UpdateAvailable)
        val release = (result as ReleaseCheckResult.UpdateAvailable).release
        assertEquals("1.1", release.versionName)
        assertEquals(2L, release.versionCode)
        assertEquals(validSha, release.sha256Checksum)
        assertEquals("LabMate-v1.1.apk", release.apkFileName)
        assertEquals("Bug fixes and polish", release.releaseNotes)
    }

    @Test
    fun `returns UpToDate when release versionCode equals installed`() {
        val client = GitHubReleaseClient(installedVersionCode = 2L, installedVersionName = "1.1")
        val releaseJson = """
            {
              "tag_name": "v1.1",
              "draft": false,
              "prerelease": false,
              "body": "versionCode: 2\nSHA-256: $validSha",
              "assets": [
                {
                  "name": "LabMate-v1.1.apk",
                  "size": 1000,
                  "browser_download_url": "https://github.com/hardhebro-ui/LabMate/releases/download/v1.1/LabMate-v1.1.apk"
                }
              ]
            }
        """.trimIndent()

        val result = client.checkLatestReleaseInternal {
            GitHubReleaseClient.HttpTextResponse(200, releaseJson)
        }
        assertTrue(result is ReleaseCheckResult.UpToDate)
    }

    @Test
    fun `rejects release targeting a different package name`() {
        val client = GitHubReleaseClient(installedVersionCode = 1L, installedVersionName = "1.0")
        val releaseJson = """
            {
              "tag_name": "v2.0",
              "assets": [
                {
                  "name": "LabMate-v2.0.apk",
                  "browser_download_url": "https://github.com/hardhebro-ui/LabMate/releases/download/v2.0/LabMate-v2.0.apk"
                },
                {
                  "name": "update-metadata.json",
                  "browser_download_url": "https://github.com/hardhebro-ui/LabMate/releases/download/v2.0/update-metadata.json"
                }
              ]
            }
        """.trimIndent()
        val badMeta = """
            {
              "packageName": "com.other.fakeapp",
              "versionCode": 3,
              "versionName": "2.0",
              "sha256": "$validSha"
            }
        """.trimIndent()

        val result = client.checkLatestReleaseInternal { url ->
            if (url.endsWith("update-metadata.json")) {
                GitHubReleaseClient.HttpTextResponse(200, badMeta)
            } else {
                GitHubReleaseClient.HttpTextResponse(200, releaseJson)
            }
        }
        assertTrue(result is ReleaseCheckResult.InvalidRelease)
    }

    @Test
    fun `rejects release missing SHA-256 checksum`() {
        val client = GitHubReleaseClient(installedVersionCode = 1L, installedVersionName = "1.0")
        val releaseJson = """
            {
              "tag_name": "v1.2",
              "body": "versionCode: 3",
              "assets": [
                {
                  "name": "LabMate-v1.2.apk",
                  "browser_download_url": "https://github.com/hardhebro-ui/LabMate/releases/download/v1.2/LabMate-v1.2.apk"
                }
              ]
            }
        """.trimIndent()

        val result = client.checkLatestReleaseInternal {
            GitHubReleaseClient.HttpTextResponse(200, releaseJson)
        }
        assertTrue(result is ReleaseCheckResult.InvalidRelease)
    }

    @Test
    fun `handles 404 as NoPublishedRelease and 429 as RateLimited`() {
        val client = GitHubReleaseClient(installedVersionCode = 1L, installedVersionName = "1.0")
        assertEquals(
            ReleaseCheckResult.NoPublishedRelease,
            client.checkLatestReleaseInternal { GitHubReleaseClient.HttpTextResponse(404, "") },
        )
        assertEquals(
            ReleaseCheckResult.RateLimited,
            client.checkLatestReleaseInternal { GitHubReleaseClient.HttpTextResponse(429, "") },
        )
    }

    @Test
    fun `extracts checksum from SHA256SUMS file`() {
        val otherHash = "0".repeat(64)
        val content = """
            $otherHash  other-file.apk
            $validSha  LabMate-v1.1.apk
        """.trimIndent()
        assertEquals(
            validSha,
            GitHubReleaseClient.extractSha256ForAsset(content, "LabMate-v1.1.apk"),
        )
        assertNull(ApkVerifier.hexToBytes("not-a-hash"))
        assertNotNull(ApkVerifier.hexToBytes(validSha))
    }

    @Test
    fun `signature compatibility requires overlapping signer digests`() {
        assertTrue(ApkVerifier.areSignaturesCompatible(setOf("abc", "def"), setOf("def", "ghi")))
        assertFalse(ApkVerifier.areSignaturesCompatible(setOf("abc"), setOf("xyz")))
        assertFalse(ApkVerifier.areSignaturesCompatible(emptySet(), setOf("abc")))
    }

    @Test
    fun `ReleaseInfo round-trips cleanly via JSON`() {
        val original = ReleaseInfo(
            tagName = "v1.1",
            versionName = "1.1",
            versionCode = 2L,
            releaseNotes = "Added auto-updater",
            apkFileName = "LabMate-v1.1.apk",
            apkDownloadUrl = "https://github.com/hardhebro-ui/LabMate/releases/download/v1.1/LabMate-v1.1.apk",
            apkSizeBytes = 9_500_000L,
            sha256Checksum = validSha,
            publishedAt = "2026-12-20T00:00:00Z",
            htmlUrl = "https://github.com/hardhebro-ui/LabMate/releases/tag/v1.1",
        )
        val restored = ReleaseInfo.fromJsonString(original.toJsonString())
        assertEquals(original, restored)
    }
}
