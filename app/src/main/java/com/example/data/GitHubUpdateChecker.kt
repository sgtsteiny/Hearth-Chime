package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

sealed interface GitHubUpdateState {
    data object Idle : GitHubUpdateState
    data object Checking : GitHubUpdateState
    data class UpToDate(
        val latestVersion: String,
        val releaseUrl: String
    ) : GitHubUpdateState

    data class UpdateAvailable(
        val latestVersion: String,
        val releaseTitle: String,
        val releaseNotes: String,
        val releaseUrl: String,
        val publishedDate: String,
        val apkDownloadUrl: String? = null,
        val apkFileName: String? = null,
        val apkSizeBytes: Long? = null
    ) : GitHubUpdateState

    data object NoReleasesYet : GitHubUpdateState
    data class Error(val message: String) : GitHubUpdateState
}

/**
 * Lightweight, zero-dependency GitHub Releases checker for sgtsteiny/Hearth-Chime.
 *
 * Uses only the standard INTERNET permission to query the public GitHub Releases API and
 * hands off downloads to the user's browser via validated https://github.com/sgtsteiny/Hearth-Chime URLs.
 */
object GitHubUpdateChecker {

    const val REPO_SLUG = "sgtsteiny/Hearth-Chime"
    const val REPO_URL = "https://github.com/sgtsteiny/Hearth-Chime"
    const val RELEASES_URL = "https://github.com/sgtsteiny/Hearth-Chime/releases"
    private const val RELEASE_DOWNLOAD_PREFIX = "$REPO_URL/releases/download/"
    private const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/sgtsteiny/Hearth-Chime/releases/latest"

    suspend fun fetchLatestRelease(
        currentVersionName: String = BuildConfig.VERSION_NAME
    ): GitHubUpdateState = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(LATEST_RELEASE_API_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "HearthChime-Android/$currentVersionName")
            }

            val code = connection.responseCode
            when (code) {
                HttpURLConnection.HTTP_OK -> {
                    val body = BufferedReader(InputStreamReader(connection.inputStream)).use { reader ->
                        reader.readText()
                    }
                    parseReleaseJson(body, currentVersionName)
                }

                HttpURLConnection.HTTP_NOT_FOUND -> GitHubUpdateState.NoReleasesYet

                HttpURLConnection.HTTP_FORBIDDEN -> GitHubUpdateState.Error(
                    "GitHub rate limit reached. Tap Open GitHub Releases to check directly."
                )

                else -> GitHubUpdateState.Error(
                    "Could not reach GitHub (HTTP $code). You can still open Releases in your browser."
                )
            }
        } catch (_: Exception) {
            GitHubUpdateState.Error(
                "Unable to check right now. Check your connection or open GitHub Releases directly."
            )
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {
            }
        }
    }

    internal fun parseReleaseJson(jsonBody: String, currentVersionName: String): GitHubUpdateState {
        val obj = JSONObject(jsonBody)
        val rawTag = obj.optString("tag_name", "").trim()
        val cleanVersion = rawTag.removePrefix("v").removePrefix("V").trim()
        if (cleanVersion.isEmpty()) return GitHubUpdateState.NoReleasesYet

        val releaseUrl = sanitizeReleaseUrl(obj.optString("html_url", ""))
        val releaseTitle = obj.optString("name", "").trim().ifEmpty { "Hearth Chime v$cleanVersion" }
        val rawNotes = obj.optString("body", "").trim()
        val conciseNotes = rawNotes
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(4)
            .joinToString("\n")
        val publishedDate = obj.optString("published_at", "").take(10)

        var selectedApkUrl: String? = null
        var selectedApkName: String? = null
        var selectedApkSize: Long? = null
        val assets = obj.optJSONArray("assets")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val assetName = asset.optString("name", "").trim()
                if (!assetName.endsWith(".apk", ignoreCase = true)) continue
                val safeDownloadUrl = sanitizeApkDownloadUrl(asset.optString("browser_download_url", ""))
                    ?: continue
                val assetSize = asset.optLong("size", -1L).takeIf { it > 0L }
                val isPreferred = assetName.startsWith("HearthChime", ignoreCase = true)
                if (selectedApkUrl == null || isPreferred) {
                    selectedApkUrl = safeDownloadUrl
                    selectedApkName = assetName
                    selectedApkSize = assetSize
                    if (isPreferred) break
                }
            }
        }

        return if (isNewerVersion(remote = cleanVersion, current = currentVersionName)) {
            GitHubUpdateState.UpdateAvailable(
                latestVersion = cleanVersion,
                releaseTitle = releaseTitle,
                releaseNotes = conciseNotes,
                releaseUrl = releaseUrl,
                publishedDate = publishedDate,
                apkDownloadUrl = selectedApkUrl,
                apkFileName = selectedApkName,
                apkSizeBytes = selectedApkSize
            )
        } else {
            GitHubUpdateState.UpToDate(
                latestVersion = cleanVersion,
                releaseUrl = releaseUrl
            )
        }
    }

    /**
     * Strictly guarantees opened links remain on the official sgtsteiny/Hearth-Chime GitHub repo.
     */
    fun sanitizeReleaseUrl(rawUrl: String?): String {
        val candidate = rawUrl?.trim().orEmpty()
        val isWithinRepo = candidate == REPO_URL ||
            candidate.startsWith("$REPO_URL/") ||
            candidate.startsWith("$REPO_URL?") ||
            candidate.startsWith("$REPO_URL#")
        val hasUnsafePattern = candidate.contains("..") || candidate.any { it.isWhitespace() }
        return if (isWithinRepo && !hasUnsafePattern) candidate else RELEASES_URL
    }

    /**
     * Strictly validates direct APK asset download URLs from the official GitHub Releases path.
     */
    fun sanitizeApkDownloadUrl(rawUrl: String?): String? {
        val candidate = rawUrl?.trim().orEmpty()
        val isValidPrefix = candidate.startsWith(RELEASE_DOWNLOAD_PREFIX)
        val isApkFile = candidate.endsWith(".apk", ignoreCase = true)
        val hasUnsafePattern = candidate.contains("..") || candidate.any { it.isWhitespace() }
        return if (isValidPrefix && isApkFile && !hasUnsafePattern) candidate else null
    }

    /**
     * Formats an APK byte length into a concise human-readable label (e.g. "8.4 MB").
     */
    fun formatApkSize(bytes: Long?): String? {
        if (bytes == null || bytes <= 0L) return null
        return when {
            bytes >= 1_048_576L -> String.format(Locale.US, "%.1f MB", bytes / 1_048_576.0)
            bytes >= 1_024L -> String.format(Locale.US, "%d KB", (bytes + 512L) / 1_024L)
            else -> "$bytes B"
        }
    }

    /**
     * Compares dotted numeric versions (e.g. "5.3" > "5.2", "5.2.1" > "5.2").
     */
    fun isNewerVersion(remote: String, current: String): Boolean {
        val remoteParts = parseNumericParts(remote)
        val currentParts = parseNumericParts(current)
        if (remoteParts.isEmpty()) return false

        val maxLen = maxOf(remoteParts.size, currentParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val c = currentParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    private fun parseNumericParts(version: String): List<Int> {
        val cleaned = version
            .trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        return cleaned.split('.').mapNotNull { it.trim().toIntOrNull() }
    }
}
