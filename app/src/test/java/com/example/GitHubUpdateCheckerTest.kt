package com.example

import com.example.data.GitHubUpdateChecker
import com.example.data.GitHubUpdateState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GitHubUpdateCheckerTest {

    @Test
    fun `parseReleaseJson extracts preferred signed APK asset and size`() {
        val json = """
            {
              "tag_name": "v5.4.0",
              "name": "Hearth Chime v5.4.0",
              "html_url": "https://github.com/sgtsteiny/Hearth-Chime/releases/tag/v5.4.0",
              "published_at": "2026-12-10T18:00:00Z",
              "body": "Fresh chime polish",
              "assets": [
                {
                  "name": "HearthChime-v5.4.0.apk.sha256",
                  "size": 92,
                  "browser_download_url": "https://github.com/sgtsteiny/Hearth-Chime/releases/download/v5.4.0/HearthChime-v5.4.0.apk.sha256"
                },
                {
                  "name": "HearthChime-v5.4.0.apk",
                  "size": 8808038,
                  "browser_download_url": "https://github.com/sgtsteiny/Hearth-Chime/releases/download/v5.4.0/HearthChime-v5.4.0.apk"
                }
              ]
            }
        """.trimIndent()

        val state = GitHubUpdateChecker.parseReleaseJson(json, currentVersionName = "5.3.1")
        assertTrue(state is GitHubUpdateState.UpdateAvailable)
        val available = state as GitHubUpdateState.UpdateAvailable
        assertEquals("5.4.0", available.latestVersion)
        assertEquals(
            "https://github.com/sgtsteiny/Hearth-Chime/releases/download/v5.4.0/HearthChime-v5.4.0.apk",
            available.apkDownloadUrl
        )
        assertEquals("HearthChime-v5.4.0.apk", available.apkFileName)
        assertEquals(8808038L, available.apkSizeBytes)
        assertEquals("8.4 MB", GitHubUpdateChecker.formatApkSize(available.apkSizeBytes))
    }

    @Test
    fun `parseReleaseJson falls back cleanly when no APK asset is attached`() {
        val json = """
            {
              "tag_name": "v5.4.0",
              "name": "Hearth Chime v5.4.0",
              "html_url": "https://github.com/sgtsteiny/Hearth-Chime/releases/tag/v5.4.0",
              "published_at": "2026-12-10T18:00:00Z",
              "body": "Notes only",
              "assets": []
            }
        """.trimIndent()

        val state = GitHubUpdateChecker.parseReleaseJson(json, currentVersionName = "5.3.1")
        assertTrue(state is GitHubUpdateState.UpdateAvailable)
        val available = state as GitHubUpdateState.UpdateAvailable
        assertNull(available.apkDownloadUrl)
        assertNull(available.apkFileName)
        assertNull(available.apkSizeBytes)
        assertEquals(
            "https://github.com/sgtsteiny/Hearth-Chime/releases/tag/v5.4.0",
            available.releaseUrl
        )
    }

    @Test
    fun `sanitizeApkDownloadUrl blocks untrusted hosts, traversal, and non-APK files`() {
        assertNull(GitHubUpdateChecker.sanitizeApkDownloadUrl("https://evil.example/HearthChime.apk"))
        assertNull(
            GitHubUpdateChecker.sanitizeApkDownloadUrl(
                "https://github.com/sgtsteiny/Hearth-Chime-fake/releases/download/v5.4.0/app.apk"
            )
        )
        assertNull(
            GitHubUpdateChecker.sanitizeApkDownloadUrl(
                "https://github.com/sgtsteiny/Hearth-Chime/releases/download/v5.4.0/../other.apk"
            )
        )
        assertNull(
            GitHubUpdateChecker.sanitizeApkDownloadUrl(
                "https://github.com/sgtsteiny/Hearth-Chime/releases/download/v5.4.0/HearthChime.apk.sha256"
            )
        )
        assertEquals(
            "https://github.com/sgtsteiny/Hearth-Chime/releases/download/v5.3.1/HearthChime-v5.3.1.apk",
            GitHubUpdateChecker.sanitizeApkDownloadUrl(
                "https://github.com/sgtsteiny/Hearth-Chime/releases/download/v5.3.1/HearthChime-v5.3.1.apk"
            )
        )
    }

    @Test
    fun `formatApkSize formats megabytes, kilobytes, and rejects invalid sizes`() {
        assertNull(GitHubUpdateChecker.formatApkSize(null))
        assertNull(GitHubUpdateChecker.formatApkSize(0L))
        assertEquals("512 B", GitHubUpdateChecker.formatApkSize(512L))
        assertEquals("120 KB", GitHubUpdateChecker.formatApkSize(122_880L))
        assertEquals("9.5 MB", GitHubUpdateChecker.formatApkSize(9_961_472L))
    }
}
