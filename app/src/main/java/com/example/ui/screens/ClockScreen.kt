package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.NightlightRound
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ClockMelody
import com.example.model.ScheduleMath
import com.example.ui.ClockUiState
import com.example.ui.components.BlackForestCuckooClock
import com.example.ui.components.HeirloomClockDial
import com.example.ui.theme.HearthTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ClockScreen(
    state: ClockUiState,
    onPreviewOrStop: () -> Unit,
    onOpenNightstand: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleTickTock: () -> Unit,
    onRequestExactAlarms: () -> Unit,
    onRequestNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = HearthTheme.palette
    val epochMinute = state.currentTimeMillis / 60_000L
    val date = remember(epochMinute) { Date(state.currentTimeMillis) }
    val timeFormatter = remember { SimpleDateFormat("h:mm", Locale.getDefault()) }
    val amPmFormatter = remember { SimpleDateFormat("a", Locale.getDefault()) }
    val dayFormatter = remember { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()) }

    Box(modifier = modifier.fillMaxSize()) {
        // Subtle tactile cabinet texture tinted gracefully to the active theme
        Image(
            painter = painterResource(id = R.drawable.img_walnut_backdrop_1796288337932),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(palette.backdropAlpha)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            palette.background.copy(alpha = 0.78f),
                            palette.surfaceDeep.copy(alpha = 0.56f),
                            palette.background.copy(alpha = 0.94f)
                        )
                    )
                )
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 700.dp

            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        ClockCenterpiece(state = state)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ClockHeaderAndStatus(
                            state = state,
                            formattedTime = timeFormatter.format(date),
                            amPm = amPmFormatter.format(date),
                            formattedDay = dayFormatter.format(date)
                        )
                        ClockQuickActionDeck(
                            state = state,
                            onPreviewOrStop = onPreviewOrStop,
                            onOpenNightstand = onOpenNightstand,
                            onToggleMute = onToggleMute,
                            onToggleTickTock = onToggleTickTock
                        )
                        PermissionCalloutIfNeeded(
                            state = state,
                            onRequestExactAlarms = onRequestExactAlarms,
                            onRequestNotifications = onRequestNotifications
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Centerpiece Clock: switches smoothly between Heirloom Grandfather Dial & Black Forest Cuckoo Clock
                    ClockCenterpiece(state = state)

                    Spacer(modifier = Modifier.height(14.dp))

                    ClockHeaderAndStatus(
                        state = state,
                        formattedTime = timeFormatter.format(date),
                        amPm = amPmFormatter.format(date),
                        formattedDay = dayFormatter.format(date)
                    )

                    Spacer(modifier = Modifier.height(18.dp))

                    ClockQuickActionDeck(
                        state = state,
                        onPreviewOrStop = onPreviewOrStop,
                        onOpenNightstand = onOpenNightstand,
                        onToggleMute = onToggleMute,
                        onToggleTickTock = onToggleTickTock
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    PermissionCalloutIfNeeded(
                        state = state,
                        onRequestExactAlarms = onRequestExactAlarms,
                        onRequestNotifications = onRequestNotifications
                    )

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ClockCenterpiece(state: ClockUiState) {
    val isCuckoo = state.settings.selectedMelody == ClockMelody.BLACK_FOREST_CUCKOO
    val animatePendulum = state.isAppForeground && !state.isNightstandMode

    AnimatedContent(
        targetState = isCuckoo,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "clock_centerpiece_switch"
    ) { showCuckoo ->
        if (showCuckoo) {
            BlackForestCuckooClock(
                currentTimeMillis = state.currentTimeMillis,
                isChiming = state.playback.isPlaying,
                activeRodIndex = state.playback.activeRodIndex,
                animatePendulum = animatePendulum
            )
        } else {
            HeirloomClockDial(
                currentTimeMillis = state.currentTimeMillis,
                isChiming = state.playback.isPlaying,
                showPendulum = true,
                animatePendulum = animatePendulum
            )
        }
    }
}

@Composable
private fun ClockHeaderAndStatus(
    state: ClockUiState,
    formattedTime: String,
    amPm: String,
    formattedDay: String?
) {
    val palette = HearthTheme.palette

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.widthIn(max = 520.dp)
    ) {
        if (formattedDay != null) {
            Text(
                text = formattedDay,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
        }

        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = formattedTime,
                style = MaterialTheme.typography.displayMedium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = amPm.uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.titleMedium,
                color = palette.accent,
                modifier = Modifier.padding(bottom = 7.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        val settings = state.settings
        val (icon, statusText, badgeColor, contentTint) = when {
            state.isCallActive -> Quad(
                Icons.Filled.PhoneInTalk,
                "Call active · Clock sounds paused",
                palette.statusQuiet.copy(alpha = 0.24f),
                palette.statusQuiet
            )

            state.playback.isPlaying -> Quad(
                Icons.Filled.NotificationsActive,
                if (state.playback.activeStrikeCount > 0 && state.playback.totalHourStrikes > 0) {
                    "${state.playback.statusLabel} · Strike ${state.playback.activeStrikeCount}/${state.playback.totalHourStrikes}"
                } else {
                    state.playback.statusLabel
                },
                palette.accent.copy(alpha = 0.22f),
                palette.accentBright
            )

            !settings.chimesEnabled -> Quad(
                Icons.Filled.NotificationsOff,
                "Background chimes turned off",
                palette.surface,
                palette.textMuted
            )

            settings.quickMuted -> Quad(
                Icons.AutoMirrored.Filled.VolumeOff,
                "Sounds muted · Tap Mute to resume",
                palette.statusQuiet.copy(alpha = 0.20f),
                palette.statusQuiet
            )

            state.isQuietNow -> Quad(
                Icons.Outlined.NightlightRound,
                "Quiet Hours · Resumes ${ScheduleMath.formatMinutesAsTime(settings.silentEndMinutes)}",
                palette.statusQuiet.copy(alpha = 0.22f),
                palette.statusQuiet
            )

            state.nextChime != null -> Quad(
                Icons.Outlined.Schedule,
                "Next: ${state.nextChime.formattedTime} · ${state.nextChime.quarter.displayLabel}",
                palette.statusActive.copy(alpha = 0.16f),
                palette.statusActive
            )

            else -> Quad(
                Icons.Filled.NotificationsOff,
                "Enable a quarter or hour chime in Chimes & Sound",
                palette.surface,
                palette.textMuted
            )
        }

        Surface(
            color = badgeColor,
            shape = RoundedCornerShape(999.dp),
            border = BorderStroke(1.dp, contentTint.copy(alpha = 0.42f)),
            modifier = Modifier.testTag("clock_status_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentTint,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (state.isDeviceNotificationMuted && settings.chimesEnabled && !settings.quickMuted) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Phone Notification sound is muted — chimes follow Notification volume",
                style = MaterialTheme.typography.bodySmall,
                color = palette.accentBright.copy(alpha = 0.88f)
            )
        }
    }
}

@Composable
private fun ClockQuickActionDeck(
    state: ClockUiState,
    onPreviewOrStop: () -> Unit,
    onOpenNightstand: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleTickTock: () -> Unit
) {
    val palette = HearthTheme.palette
    val settings = state.settings

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onPreviewOrStop,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accent,
                    contentColor = palette.onAccent
                ),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 14.dp, horizontal = 16.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("clock_preview_button")
            ) {
                Icon(
                    imageVector = if (state.playback.isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.cd_preview_melody),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (state.playback.isPlaying) {
                        stringResource(R.string.action_stop_chime)
                    } else {
                        stringResource(R.string.action_preview_chime)
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }

            OutlinedButton(
                onClick = onOpenNightstand,
                border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = palette.surface.copy(alpha = 0.9f),
                    contentColor = palette.accentBright
                ),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 14.dp, horizontal = 14.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("clock_nightstand_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Bedtime,
                    contentDescription = stringResource(R.string.cd_open_nightstand),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.action_nightstand),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickToggleTile(
                label = stringResource(R.string.action_tick_tock),
                sublabel = if (settings.tickTockEnabled) settings.tickTockStyle.displayName else "Silent pendulum",
                icon = Icons.Filled.GraphicEq,
                active = settings.tickTockEnabled,
                activeColor = palette.accent,
                contentDesc = stringResource(R.string.cd_toggle_tick),
                onClick = onToggleTickTock,
                modifier = Modifier
                    .weight(1f)
                    .testTag("clock_tick_tock_button")
            )

            QuickToggleTile(
                label = if (settings.quickMuted) {
                    stringResource(R.string.action_muted)
                } else {
                    stringResource(R.string.action_mute)
                },
                sublabel = if (settings.quickMuted) "Alarms paused" else "Chimes ready",
                icon = if (settings.quickMuted) {
                    Icons.AutoMirrored.Filled.VolumeOff
                } else {
                    Icons.AutoMirrored.Filled.VolumeUp
                },
                active = settings.quickMuted,
                activeColor = palette.statusQuiet,
                contentDesc = stringResource(R.string.cd_toggle_mute),
                onClick = onToggleMute,
                modifier = Modifier
                    .weight(1f)
                    .testTag("clock_mute_button")
            )
        }
    }
}

@Composable
private fun QuickToggleTile(
    label: String,
    sublabel: String,
    icon: ImageVector,
    active: Boolean,
    activeColor: Color,
    contentDesc: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = HearthTheme.palette

    Surface(
        onClick = onClick,
        color = if (active) activeColor.copy(alpha = 0.20f) else palette.surface.copy(alpha = 0.9f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (active) activeColor.copy(alpha = 0.65f) else palette.hairline
        ),
        modifier = modifier.height(64.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = if (active) activeColor else palette.textMuted,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.textPrimary,
                    maxLines = 1
                )
                Text(
                    text = sublabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PermissionCalloutIfNeeded(
    state: ClockUiState,
    onRequestExactAlarms: () -> Unit,
    onRequestNotifications: () -> Unit
) {
    val palette = HearthTheme.palette
    val needsExact = state.settings.chimesEnabled && !state.exactAlarmGranted
    val needsNotif = state.settings.chimesEnabled && !state.notificationPermissionGranted
    if (!needsExact && !needsNotif) return

    Card(
        colors = CardDefaults.cardColors(containerColor = palette.surfaceElevated.copy(alpha = 0.95f)),
        border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Ensure On-Time Background Chimes",
                style = MaterialTheme.typography.titleSmall,
                color = palette.accentBright
            )
            Text(
                text = if (needsExact) {
                    "Allow Alarms & Reminders so chimes sound accurately on the quarter-hour while your screen is off."
                } else {
                    "Allow notifications so Android can display the brief ringing indicator while chimes play."
                },
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (needsExact) {
                    OutlinedButton(
                        onClick = onRequestExactAlarms,
                        border = BorderStroke(1.dp, palette.accent),
                        modifier = Modifier.testTag("grant_exact_alarm_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_enable_alarms),
                            color = palette.accentBright
                        )
                    }
                }
                if (needsNotif) {
                    OutlinedButton(
                        onClick = onRequestNotifications,
                        border = BorderStroke(1.dp, palette.accent),
                        modifier = Modifier.testTag("grant_notification_button")
                    ) {
                        Text(
                            text = stringResource(R.string.action_enable_notifications),
                            color = palette.accentBright
                        )
                    }
                }
            }
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
