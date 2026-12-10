package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ChimeQuarter
import com.example.model.ChimeVoiceStyle
import com.example.model.ClockMelody
import com.example.model.MusicalKeyMath
import com.example.model.RoomAcoustics
import com.example.model.ScheduleMath
import com.example.model.TickTockStyle
import com.example.ui.ClockUiState
import com.example.ui.components.ChimeRodVisualizer
import com.example.ui.theme.HearthTheme
import kotlin.math.roundToInt

@Composable
fun ChimeStudioScreen(
    state: ClockUiState,
    onSelectMelody: (ClockMelody) -> Unit,
    onSelectVoiceStyle: (ChimeVoiceStyle) -> Unit,
    onStrikeRod: (Int) -> Unit,
    onPreviewQuarter: (ChimeQuarter) -> Unit,
    onStopPreview: () -> Unit,
    onPitchChange: (Float) -> Unit,
    onPitchChangeFinished: () -> Unit,
    onTempoChange: (Float) -> Unit,
    onTempoChangeFinished: () -> Unit,
    onVolumePreview: (Float) -> Unit,
    onVolumeCommit: (Float) -> Unit,
    onChimeBoostChange: (Boolean) -> Unit,
    onSelectAcoustics: (RoomAcoustics) -> Unit,
    onTickTockEnabledChange: (Boolean) -> Unit,
    onSelectTickTockStyle: (TickTockStyle) -> Unit,
    onTickTockVolumeChange: (Float) -> Unit,
    onTickTockInNightstandChange: (Boolean) -> Unit,
    onQuarterChimesChange: (Boolean) -> Unit,
    onHalfHourChange: (Boolean) -> Unit,
    onHourMelodyChange: (Boolean) -> Unit,
    onHourStrikesChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = HearthTheme.palette
    val settings = state.settings
    val playback = state.playback
    var localPitchSemitones by remember(settings.pitchSemitones) {
        mutableFloatStateOf(settings.pitchSemitones.roundToInt().toFloat())
    }
    var localChimeVolume by remember(settings.volume) { mutableFloatStateOf(settings.volume) }
    var localTickVolume by remember(settings.tickTockVolume) { mutableFloatStateOf(settings.tickTockVolume) }
    var isMelodiesExpanded by rememberSaveable { mutableStateOf(false) }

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
                        text = "Chime Studio",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.accentBright
                    )
                    Text(
                        text = "Select a heritage melody, tune the brass rods, boost loudness, and audition any quarter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
            }

            // 1. Live Tubular Rod Visualizer + Quarter Audition Bar
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.surface),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(22.dp)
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = settings.selectedMelody.displayName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (playback.isPlaying) {
                                        playback.statusLabel
                                    } else {
                                        val keySummary = MusicalKeyMath.formatKeyLabel(
                                            settings.selectedMelody,
                                            localPitchSemitones
                                        )
                                        "${settings.chimeVoiceStyle.displayName} · $keySummary · Tap any rod to ring"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (playback.isPlaying) palette.accentBright else palette.textMuted
                                )
                            }
                            if (playback.isPlaying) {
                                IconButton(
                                    onClick = onStopPreview,
                                    modifier = Modifier.testTag("studio_stop_preview_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Stop,
                                        contentDescription = "Stop preview",
                                        tint = palette.accentBright
                                    )
                                }
                            }
                        }

                        ChimeRodVisualizer(
                            melody = settings.selectedMelody,
                            pitchSemitones = localPitchSemitones,
                            activeRodIndices = playback.activeRodIndices,
                            isPlaying = playback.isPlaying,
                            onStrikeRod = onStrikeRod
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChimeQuarter.entries.forEach { quarter ->
                                val isThisPlaying =
                                    playback.isPlaying && playback.activeQuarter == quarter
                                Surface(
                                    onClick = {
                                        if (isThisPlaying) onStopPreview() else onPreviewQuarter(quarter)
                                    },
                                    color = if (isThisPlaying) palette.accent else palette.surfaceElevated,
                                    contentColor = if (isThisPlaying) palette.onAccent else palette.textPrimary,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isThisPlaying) palette.accentBright else palette.hairline
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("audition_quarter_${quarter.minuteMark}")
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = quarter.shortLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (quarter == ChimeQuarter.ON_THE_HOUR) "Hour" else "Chime",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isThisPlaying) palette.onAccent else palette.textMuted
                                        )
                                    }
                                }
                            }
                        }

                        if (state.isDeviceNotificationMuted) {
                            Text(
                                text = "Chimes play on your phone's Notification volume (currently muted).",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.accentBright.copy(alpha = 0.88f)
                            )
                        }
                    }
                }
            }

            // 2. Pitch, Speed, Volume, Chime Boost & Room Acoustics Card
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
                        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                                text = "Chime Instrument, Key & Tone",
                                style = MaterialTheme.typography.titleLarge,
                                color = palette.textPrimary
                            )
                        }

                        // Real-World Chime Voice Style Selector (Full-Hour 4 o'clock Audition)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Chime Voice Style",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Tap any instrument to preview a full 4 o'clock hour chime",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ChimeVoiceStyle.entries.forEach { voice ->
                                    val selected = voice == settings.chimeVoiceStyle
                                    Surface(
                                        onClick = { onSelectVoiceStyle(voice) },
                                        color = if (selected) palette.accent else palette.surfaceElevated,
                                        contentColor = if (selected) palette.onAccent else palette.textPrimary,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) palette.accentBright else palette.hairline
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(60.dp)
                                            .testTag("voice_style_${voice.name.lowercase()}")
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        ) {
                                            Text(
                                                text = voice.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = voice.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) palette.onAccent.copy(alpha = 0.9f) else palette.textMuted,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = palette.hairline)

                        // Musical Key Slider (Snaps to all 12 keys C through B)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            val lowKey = MusicalKeyMath.keyNameFor(settings.selectedMelody, -6)
                            val homeKey = MusicalKeyMath.keyNameFor(settings.selectedMelody, 0)
                            val highKey = MusicalKeyMath.keyNameFor(settings.selectedMelody, 6)
                            val matchedNotesSummary = remember(settings.selectedMelody, localPitchSemitones) {
                                val rods = MusicalKeyMath.rodsForMelody(settings.selectedMelody)
                                val notes = MusicalKeyMath.transposedNoteLabels(
                                    settings.selectedMelody,
                                    localPitchSemitones
                                )
                                rods.indices.joinToString(" · ") { idx ->
                                    val badge = rods[idx].badgeLabel
                                    if (settings.selectedMelody == ClockMelody.WESTMINSTER && badge != null) {
                                        "$badge: ${notes[idx]}"
                                    } else {
                                        notes[idx]
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Musical Key",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = MusicalKeyMath.formatKeyLabel(
                                        settings.selectedMelody,
                                        localPitchSemitones
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = palette.accentBright
                                )
                            }
                            Slider(
                                value = localPitchSemitones,
                                onValueChange = { raw ->
                                    val snapped = raw.roundToInt().toFloat().coerceIn(-6f, 6f)
                                    localPitchSemitones = snapped
                                    onPitchChange(snapped)
                                },
                                onValueChangeFinished = onPitchChangeFinished,
                                valueRange = -6f..6f,
                                steps = 11,
                                modifier = Modifier.testTag("chime_pitch_slider"),
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.accentBright,
                                    activeTrackColor = palette.accent,
                                    inactiveTrackColor = palette.surfaceHighlight
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Key of $lowKey (-6)", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                Text("Key of $homeKey (Classic)", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                Text("Key of $highKey (+6)", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Matched notes: $matchedNotesSummary",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.accentBright.copy(alpha = 0.88f),
                                modifier = Modifier.testTag("matched_chime_notes_label")
                            )
                        }

                        HorizontalDivider(color = palette.hairline)

                        // Chime Speed Slider
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Chime Speed",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = ScheduleMath.formatTempoLabel(settings.chimeTempo),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accentBright
                                )
                            }
                            Slider(
                                value = settings.chimeTempo,
                                onValueChange = onTempoChange,
                                onValueChangeFinished = onTempoChangeFinished,
                                valueRange = 0.7f..1.35f,
                                steps = 12,
                                modifier = Modifier.testTag("chime_speed_slider"),
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.accentBright,
                                    activeTrackColor = palette.accent,
                                    inactiveTrackColor = palette.surfaceHighlight
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Stately", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                Text("Classic", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                                Text("Brisk", style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                            }
                        }

                        HorizontalDivider(color = palette.hairline)

                        // Chime Volume Slider (Live Notification Gain + Preview on Release)
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Chime Volume (Notification)",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary
                                    )
                                }
                                Text(
                                    text = "${(localChimeVolume * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accentBright
                                )
                            }
                            Slider(
                                value = localChimeVolume,
                                onValueChange = { updated ->
                                    localChimeVolume = updated
                                    onVolumePreview(updated)
                                },
                                onValueChangeFinished = {
                                    onVolumeCommit(localChimeVolume)
                                },
                                valueRange = 0.1f..1f,
                                modifier = Modifier.testTag("chime_volume_slider"),
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.accentBright,
                                    activeTrackColor = palette.accent,
                                    inactiveTrackColor = palette.surfaceHighlight
                                )
                            )
                            Text(
                                text = "Adjusts playing chimes live · rings a quick preview on release",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textMuted
                            )
                        }

                        // Optional Chime Boost Switch (+8 dB Clean Studio Mastering Lift)
                        SettingToggleRow(
                            title = "Chime Boost",
                            subtitle = "Adds +8 dB clean room-filling loudness & phone-speaker clarity without distortion",
                            checked = settings.chimeBoostEnabled,
                            onCheckedChange = onChimeBoostChange,
                            tag = "chime_boost_switch"
                        )

                        HorizontalDivider(color = palette.hairline)

                        // Room Acoustics Presets
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Room Resonance",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RoomAcoustics.entries.forEach { preset ->
                                    val selected = preset == settings.acoustics
                                    Surface(
                                        onClick = { onSelectAcoustics(preset) },
                                        color = if (selected) palette.accent else palette.surfaceElevated,
                                        contentColor = if (selected) palette.onAccent else palette.textPrimary,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) palette.accentBright else palette.hairline
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(54.dp)
                                            .testTag("acoustics_${preset.name.lowercase()}")
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        ) {
                                            Text(
                                                text = preset.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                            Text(
                                                text = preset.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (selected) palette.onAccent else palette.textMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Expandable Classic Clock Chimes Selector (10 Classics)
            item {
                val chevronRotation by animateFloatAsState(
                    targetValue = if (isMelodiesExpanded) 180f else 0f,
                    label = "melodies_chevron_rotation"
                )
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.surface),
                    border = BorderStroke(
                        1.dp,
                        if (isMelodiesExpanded) palette.accent.copy(alpha = 0.55f) else palette.hairline
                    ),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .clickable(
                                    role = Role.Button,
                                    onClickLabel = if (isMelodiesExpanded) {
                                        "Collapse clock melodies"
                                    } else {
                                        "Expand clock melodies"
                                    }
                                ) {
                                    isMelodiesExpanded = !isMelodiesExpanded
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("melodies_expand_header"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = palette.accentBright,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Classic Clock Chimes",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "${settings.selectedMelody.displayName} · ${settings.selectedMelody.heritageSubtitle}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.accentBright.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = palette.surfaceElevated,
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(1.dp, palette.hairline)
                            ) {
                                Text(
                                    text = "${ClockMelody.entries.size} Chimes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textMuted,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.ExpandMore,
                                contentDescription = if (isMelodiesExpanded) "Collapse melodies" else "Expand melodies",
                                tint = palette.accentBright,
                                modifier = Modifier
                                    .size(24.dp)
                                    .rotate(chevronRotation)
                            )
                        }

                        AnimatedVisibility(
                            visible = isMelodiesExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HorizontalDivider(
                                    color = palette.hairline,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                                ClockMelody.entries.forEach { melody ->
                                    val isSelected = melody == settings.selectedMelody
                                    val borderColor by animateColorAsState(
                                        targetValue = if (isSelected) palette.accent else palette.hairline,
                                        label = "melody_border_${melody.name}"
                                    )

                                    Surface(
                                        onClick = { onSelectMelody(melody) },
                                        color = if (isSelected) palette.surfaceElevated else palette.surface.copy(alpha = 0.65f),
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("melody_card_${melody.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Filled.MusicNote,
                                                contentDescription = null,
                                                tint = if (isSelected) palette.accentBright else palette.accentDeep,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = melody.displayName,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                    color = if (isSelected) palette.accentBright else palette.textPrimary
                                                )
                                                Text(
                                                    text = melody.heritageSubtitle,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = palette.accent.copy(alpha = 0.9f)
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = melody.description,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = palette.textMuted
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            IconButton(
                                                onClick = { onSelectMelody(melody) },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.PlayArrow,
                                                    contentDescription = "Audition ${melody.displayName}",
                                                    tint = palette.accentBright
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Optional Pendulum Tick-Tock Card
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
                                    imageVector = Icons.Filled.GraphicEq,
                                    contentDescription = null,
                                    tint = palette.accentBright,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        text = "Pendulum Tick-Tock",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "Optional mechanical beat on Media volume while viewing the clock",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = palette.textMuted
                                    )
                                }
                            }
                            Switch(
                                checked = settings.tickTockEnabled,
                                onCheckedChange = onTickTockEnabledChange,
                                modifier = Modifier.testTag("studio_tick_tock_switch"),
                                colors = heirloomSwitchColors()
                            )
                        }

                        HorizontalDivider(color = palette.hairline)

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Tick-Tock Sound Profile (tap to preview)",
                                style = MaterialTheme.typography.titleSmall,
                                color = palette.textPrimary
                            )
                            val styles = TickTockStyle.entries
                            for (rowIndex in styles.indices step 2) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    for (colOffset in 0..1) {
                                        val styleOption = styles.getOrNull(rowIndex + colOffset)
                                        if (styleOption != null) {
                                            val selected = styleOption == settings.tickTockStyle
                                            Surface(
                                                onClick = { onSelectTickTockStyle(styleOption) },
                                                color = if (selected) palette.accent.copy(alpha = 0.20f) else palette.surfaceElevated,
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(
                                                    if (selected) 1.5.dp else 1.dp,
                                                    if (selected) palette.accent else palette.hairline
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("tick_style_${styleOption.name.lowercase()}")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = styleOption.displayName,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                        color = if (selected) palette.accentBright else palette.textPrimary
                                                    )
                                                    Text(
                                                        text = styleOption.subtitle,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = palette.textMuted
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (settings.tickTockEnabled) {
                            HorizontalDivider(color = palette.hairline)

                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Tick-Tock Volume",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = palette.textPrimary
                                    )
                                    Text(
                                        text = "${(localTickVolume * 100).roundToInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = palette.accentBright
                                    )
                                }
                                Slider(
                                    value = localTickVolume,
                                    onValueChange = { localTickVolume = it },
                                    onValueChangeFinished = { onTickTockVolumeChange(localTickVolume) },
                                    valueRange = 0.1f..1f,
                                    modifier = Modifier.testTag("tick_tock_volume_slider"),
                                    colors = SliderDefaults.colors(
                                        thumbColor = palette.accentBright,
                                        activeTrackColor = palette.accent,
                                        inactiveTrackColor = palette.surfaceHighlight
                                    )
                                )
                            }

                            SettingToggleRow(
                                title = "Keep Ticking in Nightstand Mode",
                                subtitle = "Pause tick-tock automatically at bedside when off",
                                checked = settings.tickTockInNightstand,
                                onCheckedChange = onTickTockInNightstandChange,
                                tag = "tick_nightstand_switch"
                            )
                        }
                    }
                }
            }

            // 5. Chime Interval Switches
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
                            text = "Active Chime Intervals",
                            style = MaterialTheme.typography.titleLarge,
                            color = palette.textPrimary
                        )

                        SettingToggleRow(
                            title = "Quarter Hours (:15 & :45)",
                            subtitle = "Plays 1st and 3rd melody phrases",
                            checked = settings.playQuarterChimes,
                            onCheckedChange = onQuarterChimesChange,
                            tag = "toggle_quarter_chimes"
                        )
                        HorizontalDivider(color = palette.hairline)

                        SettingToggleRow(
                            title = "Half Hour (:30)",
                            subtitle = "Plays half-hour two-phrase melody",
                            checked = settings.playHalfHourChime,
                            onCheckedChange = onHalfHourChange,
                            tag = "toggle_half_hour"
                        )
                        HorizontalDivider(color = palette.hairline)

                        SettingToggleRow(
                            title = "Full-Hour Melody (:00)",
                            subtitle = "Plays the complete four-phrase cadence",
                            checked = settings.playHourMelody,
                            onCheckedChange = onHourMelodyChange,
                            tag = "toggle_hour_melody"
                        )
                        HorizontalDivider(color = palette.hairline)

                        SettingToggleRow(
                            title = "Hourly Bell Count Strikes",
                            subtitle = "Sounds 1–12 deep gong strikes for the hour",
                            checked = settings.playHourStrikes,
                            onCheckedChange = onHourStrikesChange,
                            tag = "toggle_hour_strikes"
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
internal fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    val palette = HearthTheme.palette

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
            colors = heirloomSwitchColors()
        )
    }
}

@Composable
internal fun heirloomSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = HearthTheme.palette.onAccent,
    checkedTrackColor = HearthTheme.palette.accent,
    uncheckedThumbColor = HearthTheme.palette.textMuted,
    uncheckedTrackColor = HearthTheme.palette.surfaceElevated,
    uncheckedBorderColor = HearthTheme.palette.hairline
)
