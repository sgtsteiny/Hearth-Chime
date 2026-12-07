package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Bedtime
import androidx.compose.material.icons.outlined.NightlightRound
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.NightstandOrientation
import com.example.model.NightstandStyle
import com.example.model.ScheduleMath
import com.example.ui.ClockUiState
import com.example.ui.components.QuietHoursArc
import com.example.ui.theme.HearthTheme
import java.util.Calendar
import kotlin.math.roundToInt

private enum class TimePickerTarget {
    NONE, START, END
}

private val DAY_PILLS = listOf(
    Calendar.SUNDAY to "S",
    Calendar.MONDAY to "M",
    Calendar.TUESDAY to "T",
    Calendar.WEDNESDAY to "W",
    Calendar.THURSDAY to "T",
    Calendar.FRIDAY to "F",
    Calendar.SATURDAY to "S"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    state: ClockUiState,
    onChimesEnabledChange: (Boolean) -> Unit,
    onSilentScheduleEnabledChange: (Boolean) -> Unit,
    onSilentStartMinutesChange: (Int) -> Unit,
    onSilentEndMinutesChange: (Int) -> Unit,
    onToggleSilentDay: (Int) -> Unit,
    onSelectNightstandStyle: (NightstandStyle) -> Unit,
    onSelectNightstandOrientation: (NightstandOrientation) -> Unit,
    onNightstandBrightnessChange: (Float) -> Unit,
    onNightstandShowSecondsChange: (Boolean) -> Unit,
    onOpenNightstand: () -> Unit,
    onAddQuickTile: () -> Unit,
    onRequestExactAlarms: () -> Unit,
    onRequestNotifications: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = HearthTheme.palette
    val settings = state.settings
    var pickerTarget by remember { mutableStateOf(TimePickerTarget.NONE) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Schedule & Nightstand",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.accentBright
                    )
                    Text(
                        text = "Control exact background chimes, recurring quiet hours, Quick Settings tile, and ultra-low-power Nightstand AOD.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
            }

            // 1. Master Background Chimes Toggle
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.surface),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.42f)),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f).padding(end = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.NotificationsActive,
                                contentDescription = null,
                                tint = palette.accentBright,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Background Chimes",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (settings.chimesEnabled) {
                                        "Rings automatically on the exact quarter-hour even when screen is off"
                                    } else {
                                        "Scheduled background chimes are paused (zero wakeups)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.textMuted
                                )
                            }
                        }
                        Switch(
                            checked = settings.chimesEnabled,
                            onCheckedChange = onChimesEnabledChange,
                            modifier = Modifier.testTag("master_chimes_switch"),
                            colors = heirloomSwitchColors()
                        )
                    }
                }
            }

            // 2. Silent Mode Scheduling Card with 24-Hour Quiet Arc
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.surface),
                    border = BorderStroke(1.dp, palette.hairline),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NightlightRound,
                                    contentDescription = null,
                                    tint = palette.statusQuiet,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Silent Mode Schedule",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = if (settings.silentScheduleEnabled) {
                                            ScheduleMath.formatDaysSummary(settings.silentDaysOfWeek)
                                        } else {
                                            "Disabled · Clock chimes day and night"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                            Switch(
                                checked = settings.silentScheduleEnabled,
                                onCheckedChange = onSilentScheduleEnabledChange,
                                modifier = Modifier.testTag("silent_schedule_switch"),
                                colors = heirloomSwitchColors()
                            )
                        }

                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            QuietHoursArc(
                                silentEnabled = settings.silentScheduleEnabled,
                                startMinutes = settings.silentStartMinutes,
                                endMinutes = settings.silentEndMinutes,
                                currentTimeMillis = state.currentTimeMillis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TimeSlotButton(
                                label = "Silence Begins",
                                timeText = ScheduleMath.formatMinutesAsTime(settings.silentStartMinutes),
                                enabled = settings.silentScheduleEnabled,
                                onClick = { pickerTarget = TimePickerTarget.START },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("silent_start_time_button")
                            )
                            TimeSlotButton(
                                label = "Chimes Resume",
                                timeText = ScheduleMath.formatMinutesAsTime(settings.silentEndMinutes),
                                enabled = settings.silentScheduleEnabled,
                                onClick = { pickerTarget = TimePickerTarget.END },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("silent_end_time_button")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Active Silent Days",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                DAY_PILLS.forEach { (calDay, letter) ->
                                    val selected = calDay in settings.silentDaysOfWeek
                                    Surface(
                                        onClick = { onToggleSilentDay(calDay) },
                                        enabled = settings.silentScheduleEnabled,
                                        shape = CircleShape,
                                        color = when {
                                            !settings.silentScheduleEnabled -> palette.surfaceElevated.copy(alpha = 0.45f)
                                            selected -> palette.statusQuiet
                                            else -> palette.surfaceElevated
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected && settings.silentScheduleEnabled) {
                                                palette.textPrimary.copy(alpha = 0.35f)
                                            } else {
                                                palette.hairline
                                            }
                                        ),
                                        modifier = Modifier
                                            .size(42.dp)
                                            .testTag("silent_day_$calDay")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = letter,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected && settings.silentScheduleEnabled) {
                                                    palette.onAccent
                                                } else {
                                                    palette.textMuted
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Quick Settings Drop-Down Tile Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.surface),
                    border = BorderStroke(1.dp, palette.hairline),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = null,
                                tint = palette.accentBright,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Quick Settings Drop-Down Tile",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary
                            )
                        }
                        Text(
                            text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                "Pin Hearth Chime to your Android notification drop-down menu to mute or reactivate chimes in a single tap—long-press to open the app."
                            } else {
                                "Swipe down twice from the top of your screen, tap Edit (pencil icon), and drag the Hearth Chime tile into your Quick Settings."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            Button(
                                onClick = onAddQuickTile,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = palette.accent,
                                    contentColor = palette.onAccent
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("add_quick_tile_button")
                            ) {
                                Text(
                                    text = stringResource(R.string.action_add_quick_tile),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }

            // 4. Ultra-Low Power Nightstand & AOD Defaults Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.surface),
                    border = BorderStroke(1.dp, palette.hairline),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bedtime,
                                    contentDescription = null,
                                    tint = palette.accentBright,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Ultra-Low Power Nightstand",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Pure OLED black minimal AOD with real hardware screen dimming",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                            TextButton(
                                onClick = onOpenNightstand,
                                modifier = Modifier.testTag("schedule_launch_nightstand_button")
                            ) {
                                Text("Launch", color = palette.accentBright)
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NightstandStyle.entries.forEach { option ->
                                val selected = option == settings.nightstandStyle
                                Surface(
                                    onClick = { onSelectNightstandStyle(option) },
                                    color = if (selected) palette.surfaceElevated else palette.surfaceDeep,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) palette.accent else palette.hairline
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("schedule_nightstand_style_${option.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = option.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (selected) palette.accentBright else palette.textPrimary
                                            )
                                            Text(
                                                text = option.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = palette.textMuted
                                            )
                                        }
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = null,
                                                tint = palette.accentBright,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = palette.hairline)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Nightstand Rotation",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NightstandOrientation.entries.forEach { orientation ->
                                    val selected = orientation == settings.nightstandOrientation
                                    Surface(
                                        onClick = { onSelectNightstandOrientation(orientation) },
                                        color = if (selected) palette.accent else palette.surfaceDeep,
                                        contentColor = if (selected) palette.onAccent else palette.textPrimary,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) palette.accentBright else palette.hairline
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(44.dp)
                                            .testTag("schedule_nightstand_orientation_${orientation.name.lowercase()}")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = orientation.shortLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = palette.hairline)

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Hardware Screen Dimming",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "${(settings.nightstandBrightness * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accentBright
                                )
                            }
                            Slider(
                                value = settings.nightstandBrightness,
                                onValueChange = onNightstandBrightnessChange,
                                valueRange = 0.05f..1f,
                                modifier = Modifier.testTag("schedule_nightstand_brightness"),
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.accentBright,
                                    activeTrackColor = palette.accent,
                                    inactiveTrackColor = palette.surfaceHighlight
                                )
                            )
                            Text(
                                text = "Lowers actual screen backlight down to ultra-dim bedside levels and restores brightness on exit.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }

                        SettingToggleRow(
                            title = "Show Seconds in Nightstand Mode",
                            subtitle = "Off refreshes once per minute for maximum overnight battery savings",
                            checked = settings.nightstandShowSeconds,
                            onCheckedChange = onNightstandShowSecondsChange,
                            tag = "schedule_nightstand_seconds"
                        )
                    }
                }
            }

            // 5. Background Reliability Status Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.surface),
                    border = BorderStroke(1.dp, palette.hairline),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Background Chime Reliability",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )

                        PermissionStatusRow(
                            title = "Exact Quarter-Hour Alarms",
                            granted = state.exactAlarmGranted,
                            actionLabel = "Grant",
                            onAction = onRequestExactAlarms
                        )
                        HorizontalDivider(color = palette.hairline)
                        PermissionStatusRow(
                            title = "Chime Playback Notification",
                            granted = state.notificationPermissionGranted,
                            actionLabel = "Allow",
                            onAction = onRequestNotifications
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }

    if (pickerTarget != TimePickerTarget.NONE) {
        val initialMinutes = if (pickerTarget == TimePickerTarget.START) {
            settings.silentStartMinutes
        } else {
            settings.silentEndMinutes
        }
        val timePickerState = rememberTimePickerState(
            initialHour = (initialMinutes / 60).coerceIn(0, 23),
            initialMinute = (initialMinutes % 60).coerceIn(0, 59),
            is24Hour = false
        )

        AlertDialog(
            onDismissRequest = { pickerTarget = TimePickerTarget.NONE },
            containerColor = palette.surfaceDeep,
            titleContentColor = palette.accentBright,
            title = {
                Text(
                    text = if (pickerTarget == TimePickerTarget.START) {
                        "Silence Begins"
                    } else {
                        "Chimes Resume"
                    },
                    style = MaterialTheme.typography.headlineSmall
                )
            },
            text = {
                TimePicker(
                    state = timePickerState,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = palette.surface,
                        selectorColor = palette.accent,
                        containerColor = palette.surfaceDeep,
                        periodSelectorBorderColor = palette.hairline,
                        periodSelectorSelectedContainerColor = palette.accent,
                        periodSelectorSelectedContentColor = palette.onAccent,
                        periodSelectorUnselectedContainerColor = palette.surface,
                        periodSelectorUnselectedContentColor = palette.textMuted,
                        timeSelectorSelectedContainerColor = palette.accent.copy(alpha = 0.25f),
                        timeSelectorSelectedContentColor = palette.accentBright,
                        timeSelectorUnselectedContainerColor = palette.surface,
                        timeSelectorUnselectedContentColor = palette.textPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val chosenMinutes = timePickerState.hour * 60 + timePickerState.minute
                        if (pickerTarget == TimePickerTarget.START) {
                            onSilentStartMinutesChange(chosenMinutes)
                        } else {
                            onSilentEndMinutesChange(chosenMinutes)
                        }
                        pickerTarget = TimePickerTarget.NONE
                    },
                    modifier = Modifier.testTag("time_picker_confirm")
                ) {
                    Text("Save", color = palette.accentBright)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickerTarget = TimePickerTarget.NONE }) {
                    Text("Cancel", color = palette.textMuted)
                }
            }
        )
    }
}

@Composable
private fun TimeSlotButton(
    label: String,
    timeText: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = HearthTheme.palette

    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (enabled) palette.surfaceElevated else palette.surfaceDeep.copy(alpha = 0.5f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (enabled) palette.accent.copy(alpha = 0.45f) else palette.hairline),
        modifier = modifier.height(70.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Schedule,
                    contentDescription = null,
                    tint = if (enabled) palette.accent else palette.textMuted,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.textMuted
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = timeText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (enabled) palette.textPrimary else palette.textMuted
            )
        }
    }
}

@Composable
private fun PermissionStatusRow(
    title: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    val palette = HearthTheme.palette

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (granted) Icons.Filled.CheckCircle else Icons.Filled.WarningAmber,
                contentDescription = null,
                tint = if (granted) palette.statusActive else palette.accentBright,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary
                )
                Text(
                    text = if (granted) "Ready" else "Action recommended",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (granted) palette.statusActive else palette.textMuted
                )
            }
        }
        if (!granted) {
            OutlinedButton(
                onClick = onAction,
                border = BorderStroke(1.dp, palette.accent)
            ) {
                Text(actionLabel, color = palette.accentBright)
            }
        }
    }
}
