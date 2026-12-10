package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.GitHubUpdateChecker
import com.example.data.GitHubUpdateState
import com.example.model.ChangelogEntry
import com.example.model.ChangelogRepository
import com.example.ui.theme.HearthTheme
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChangelogScreen(
    updateState: GitHubUpdateState,
    lastCheckedMillis: Long?,
    onAutoCheckForUpdates: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = HearthTheme.palette

    LaunchedEffect(Unit) {
        onAutoCheckForUpdates()
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Changelog & Updates",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.accentBright
                    )
                    Text(
                        text = "Release history and one-tap signed updates from GitHub.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
            }

            // Current installed build banner
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.surfaceElevated),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.testTag("changelog_current_version_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.NewReleases,
                                contentDescription = null,
                                tint = palette.accentBright,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Current Build",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textMuted
                                )
                                Text(
                                    text = "Version ${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = palette.textPrimary
                                )
                            }
                        }
                        Surface(
                            color = palette.accent,
                            contentColor = palette.onAccent,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "Installed",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // GitHub Releases Update Card (sgtsteiny/Hearth-Chime)
            item {
                GitHubUpdatesCard(
                    updateState = updateState,
                    lastCheckedMillis = lastCheckedMillis,
                    onCheckForUpdates = onCheckForUpdates,
                    onOpenGitHubUrl = onOpenGitHubUrl
                )
            }

            items(ChangelogRepository.entries, key = { it.buildNumber }) { entry ->
                ChangelogReleaseCard(
                    entry = entry,
                    isCurrent = entry.buildNumber == BuildConfig.VERSION_CODE
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun GitHubUpdatesCard(
    updateState: GitHubUpdateState,
    lastCheckedMillis: Long?,
    onCheckForUpdates: () -> Unit,
    onOpenGitHubUrl: (String) -> Unit
) {
    val palette = HearthTheme.palette
    val isChecking = updateState is GitHubUpdateState.Checking
    val isUpdateAvailable = updateState is GitHubUpdateState.UpdateAvailable

    val badgeText = when (updateState) {
        is GitHubUpdateState.Checking -> "Checking…"
        is GitHubUpdateState.UpdateAvailable -> "v${updateState.latestVersion} Ready"
        is GitHubUpdateState.UpToDate -> "Up to Date"
        is GitHubUpdateState.NoReleasesYet -> "GitHub Linked"
        is GitHubUpdateState.Error -> "Offline"
        is GitHubUpdateState.Idle -> "GitHub"
    }

    val badgeBg = when (updateState) {
        is GitHubUpdateState.UpdateAvailable -> palette.accent
        is GitHubUpdateState.UpToDate -> palette.statusActive.copy(alpha = 0.20f)
        else -> palette.surfaceElevated
    }
    val badgeFg = when (updateState) {
        is GitHubUpdateState.UpdateAvailable -> palette.onAccent
        is GitHubUpdateState.UpToDate -> palette.statusActive
        else -> palette.textMuted
    }

    val hasDirectApk = updateState is GitHubUpdateState.UpdateAvailable &&
        updateState.apkDownloadUrl != null

    val primaryUrl = when (updateState) {
        is GitHubUpdateState.UpdateAvailable -> updateState.apkDownloadUrl ?: updateState.releaseUrl
        is GitHubUpdateState.UpToDate -> updateState.releaseUrl
        is GitHubUpdateState.NoReleasesYet -> GitHubUpdateChecker.REPO_URL
        else -> GitHubUpdateChecker.RELEASES_URL
    }

    val primaryButtonLabel = when (updateState) {
        is GitHubUpdateState.UpdateAvailable -> if (hasDirectApk) {
            "Download v${updateState.latestVersion}"
        } else {
            "Get v${updateState.latestVersion}"
        }
        is GitHubUpdateState.NoReleasesYet -> stringResource(R.string.action_open_github_repo)
        else -> stringResource(R.string.action_open_github_releases)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        border = BorderStroke(
            width = if (isUpdateAvailable) 1.5.dp else 1.dp,
            color = if (isUpdateAvailable) palette.accent else palette.hairline
        ),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("github_updates_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val repoLinkDescription = stringResource(R.string.cd_open_github_repo)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .semantics { contentDescription = repoLinkDescription }
                        .clickable(
                            role = Role.Button,
                            onClick = { onOpenGitHubUrl(GitHubUpdateChecker.REPO_URL) }
                        )
                        .padding(end = 8.dp)
                        .testTag("github_repo_link")
                ) {
                    Icon(
                        imageVector = when (updateState) {
                            is GitHubUpdateState.UpdateAvailable -> Icons.Filled.SystemUpdate
                            is GitHubUpdateState.UpToDate -> Icons.Filled.CheckCircle
                            else -> Icons.Filled.CloudDownload
                        },
                        contentDescription = null,
                        tint = if (isUpdateAvailable) palette.accentBright else palette.accent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "GitHub Updates",
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.textPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = GitHubUpdateChecker.REPO_SLUG,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.accentBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                contentDescription = null,
                                tint = palette.accentBright.copy(alpha = 0.85f),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
                Surface(
                    color = badgeBg,
                    contentColor = badgeFg,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            when (updateState) {
                is GitHubUpdateState.UpdateAvailable -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        val dateSuffix = if (updateState.publishedDate.isNotEmpty()) {
                            " · ${updateState.publishedDate}"
                        } else ""
                        Text(
                            text = "${updateState.releaseTitle}$dateSuffix",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.accentBright
                        )
                        if (updateState.releaseNotes.isNotEmpty()) {
                            Text(
                                text = updateState.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text(
                                text = "A newer signed APK release is ready for direct download.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }
                        val formattedSize = remember(updateState.apkSizeBytes) {
                            GitHubUpdateChecker.formatApkSize(updateState.apkSizeBytes)
                        }
                        if (updateState.apkDownloadUrl != null && (updateState.apkFileName != null || formattedSize != null)) {
                            val apkSummary = listOfNotNull(
                                updateState.apkFileName,
                                formattedSize
                            ).joinToString(" · ")
                            Surface(
                                color = palette.surfaceElevated,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, palette.hairline),
                                modifier = Modifier.testTag("github_apk_info_label")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Download,
                                        contentDescription = null,
                                        tint = palette.accentBright,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = apkSummary,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                is GitHubUpdateState.UpToDate -> {
                    Text(
                        text = "You have the latest published GitHub release (v${updateState.latestVersion}).",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }

                is GitHubUpdateState.Checking -> {
                    Text(
                        text = "Checking ${GitHubUpdateChecker.REPO_SLUG} for newer signed releases…",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }

                is GitHubUpdateState.NoReleasesYet -> {
                    Text(
                        text = "Connected to ${GitHubUpdateChecker.REPO_SLUG}. Push a new version to main (or a v${BuildConfig.VERSION_NAME} tag) to publish your first signed APK release.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }

                is GitHubUpdateState.Error -> {
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }

                is GitHubUpdateState.Idle -> {
                    Text(
                        text = "Tap Check Now to look for newer signed releases on GitHub.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textMuted
                    )
                }
            }

            if (lastCheckedMillis != null && !isChecking) {
                val formattedCheckTime = remember(lastCheckedMillis) {
                    DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault())
                        .format(Date(lastCheckedMillis))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.testTag("github_last_checked_label")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = palette.textMuted.copy(alpha = 0.8f),
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Last checked at $formattedCheckTime",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textMuted.copy(alpha = 0.85f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCheckForUpdates,
                    enabled = !isChecking,
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.6f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.accentBright),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.95f)
                        .height(48.dp)
                        .testTag("github_check_updates_button")
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = palette.accentBright,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_check_updates),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1
                    )
                }

                Button(
                    onClick = { onOpenGitHubUrl(primaryUrl) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.25f)
                        .height(48.dp)
                        .testTag("github_open_releases_button")
                ) {
                    Icon(
                        imageVector = if (hasDirectApk) {
                            Icons.Filled.Download
                        } else {
                            Icons.AutoMirrored.Filled.OpenInNew
                        },
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = primaryButtonLabel,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (updateState is GitHubUpdateState.UpdateAvailable && hasDirectApk) {
                val releaseNotesCd = stringResource(R.string.cd_view_release_notes)
                TextButton(
                    onClick = { onOpenGitHubUrl(updateState.releaseUrl) },
                    colors = ButtonDefaults.textButtonColors(contentColor = palette.accentBright),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = releaseNotesCd }
                        .testTag("github_view_release_notes_link")
                ) {
                    Text(
                        text = stringResource(R.string.action_view_release_notes),
                        style = MaterialTheme.typography.labelMedium
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChangelogReleaseCard(
    entry: ChangelogEntry,
    isCurrent: Boolean
) {
    val palette = HearthTheme.palette

    Card(
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        border = BorderStroke(
            width = if (isCurrent) 1.5.dp else 1.dp,
            color = if (isCurrent) palette.accent.copy(alpha = 0.55f) else palette.hairline
        ),
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("changelog_build_${entry.buildNumber}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = if (isCurrent) palette.accentBright else palette.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "v${entry.versionName} · Build ${entry.buildNumber}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isCurrent) palette.accentBright else palette.textPrimary
                    )
                }
                Surface(
                    color = if (isCurrent) palette.accent.copy(alpha = 0.22f) else palette.surfaceElevated,
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = entry.releaseTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isCurrent) palette.accentBright else palette.textMuted,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = entry.headline,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = palette.textPrimary
            )

            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                entry.changes.forEach { bullet ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 7.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(palette.accent)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = bullet,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
