package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.ClockMelody
import com.example.model.MusicalKeyMath
import com.example.ui.theme.HearthTheme

/**
 * Interactive row of hanging tubular chime rods with live transposed musical note labels.
 * Supports simultaneous multi-rod illumination (e.g. Westminster dual-rod 5+3 hour strikes)
 * and direct tapping on any rod to ring its individual bell.
 */
@Composable
fun ChimeRodVisualizer(
    melody: ClockMelody,
    pitchSemitones: Float,
    activeRodIndices: Set<Int>,
    isPlaying: Boolean,
    onStrikeRod: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = HearthTheme.palette
    val rods = remember(melody) { MusicalKeyMath.rodsForMelody(melody) }
    val noteLabels = remember(melody, pitchSemitones) {
        MusicalKeyMath.transposedNoteLabels(melody, pitchSemitones)
    }
    val count = rods.size.coerceAtLeast(1)
    val isCompact = count > 4
    val cdRoot = stringResource(R.string.cd_chime_rods)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = cdRoot }
    ) {
        // Top antique brass mounting bridge bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            palette.accentDeep.copy(alpha = 0.55f),
                            palette.accent.copy(alpha = 0.85f),
                            palette.accentDeep.copy(alpha = 0.55f)
                        )
                    )
                )
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(if (isCompact) 2.dp else 6.dp),
            verticalAlignment = Alignment.Top
        ) {
            rods.forEachIndexed { idx, spec ->
                val isStruck = isPlaying && (idx in activeRodIndices)
                val glow by animateFloatAsState(
                    targetValue = if (isStruck) 1f else 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "rod_glow_$idx"
                )
                val noteLabel = noteLabels.getOrElse(idx) { "" }
                val badge = spec.badgeLabel
                val rodDescription = if (badge != null) {
                    "Strike bell $badge, note $noteLabel"
                } else {
                    "Strike chime rod ${idx + 1}, note $noteLabel"
                }

                val pillBg by animateColorAsState(
                    targetValue = if (isStruck) palette.accent else palette.surfaceElevated,
                    label = "rod_pill_bg_$idx"
                )
                val pillFg by animateColorAsState(
                    targetValue = if (isStruck) palette.onAccent else palette.textPrimary,
                    label = "rod_pill_fg_$idx"
                )

                // Longest (lowest pitch) on the left -> shortest (highest pitch) on the right
                val lengthFraction = if (count == 1) {
                    0.92f
                } else {
                    1f - (idx.toFloat() / (count - 1).toFloat()) * 0.34f
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 96.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .semantics(mergeDescendants = true) {
                            contentDescription = rodDescription
                        }
                        .clickable(
                            role = Role.Button,
                            onClick = { onStrikeRod(idx) }
                        )
                        .padding(bottom = 4.dp)
                        .testTag("chime_rod_$idx")
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                    ) {
                        val rodWidth = if (isCompact) {
                            (size.width * 0.30f).coerceIn(6.dp.toPx(), 10.dp.toPx())
                        } else {
                            (size.width * 0.22f).coerceIn(9.dp.toPx(), 14.dp.toPx())
                        }
                        val maxRodLen = size.height - 6.dp.toPx()
                        val rodLen = maxRodLen * lengthFraction + (glow * 3.dp.toPx())
                        val x = (size.width - rodWidth) / 2f

                        if (glow > 0.04f) {
                            drawRoundRect(
                                color = palette.accentBright.copy(alpha = glow * 0.42f),
                                topLeft = Offset(x - 4.dp.toPx(), 0f),
                                size = Size(rodWidth + 8.dp.toPx(), rodLen + 3.dp.toPx()),
                                cornerRadius = CornerRadius(rodWidth, rodWidth)
                            )
                        }

                        val brush = if (glow > 0.12f) {
                            Brush.verticalGradient(
                                colors = listOf(palette.accentBright, palette.accent, palette.accentBright)
                            )
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(
                                    palette.accent.copy(alpha = 0.85f),
                                    palette.accentDeep.copy(alpha = 0.68f),
                                    palette.surfaceHighlight.copy(alpha = 0.92f)
                                )
                            )
                        }

                        drawRoundRect(
                            brush = brush,
                            topLeft = Offset(x, 0f),
                            size = Size(rodWidth, rodLen),
                            cornerRadius = CornerRadius(rodWidth / 2f, rodWidth / 2f)
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Live key-matched musical note pill
                    Surface(
                        color = pillBg,
                        contentColor = pillFg,
                        shape = RoundedCornerShape(7.dp)
                    ) {
                        Text(
                            text = noteLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (isCompact) 10.sp else 11.5.sp,
                                fontWeight = if (isStruck) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            maxLines = 1,
                            softWrap = false,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(
                                horizontal = if (isCompact) 3.dp else 7.dp,
                                vertical = 2.dp
                            )
                        )
                    }

                    if (badge != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (isStruck) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isStruck) palette.accentBright else palette.textMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
