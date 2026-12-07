package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.HearthTheme

/**
 * Animated row of hanging tubular chime rods styled dynamically by the active HearthTheme palette.
 */
@Composable
fun ChimeRodVisualizer(
    rodCount: Int,
    activeRodIndex: Int,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = HearthTheme.palette
    val count = rodCount.coerceIn(1, 8)
    val glowValues = List(count) { idx ->
        val isStruck = isPlaying && activeRodIndex == idx
        animateFloatAsState(
            targetValue = if (isStruck) 1f else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow
            ),
            label = "rod_glow_$idx"
        ).value
    }

    val cd = stringResource(R.string.cd_chime_rods)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .semantics { contentDescription = cd }
    ) {
        val barTopY = 5.dp.toPx()
        drawRoundRect(
            color = palette.accentDeep.copy(alpha = 0.55f),
            topLeft = Offset(0f, 0f),
            size = Size(size.width, 4.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )

        val effectiveSlots = count.coerceAtLeast(4)
        val slotWidth = size.width / effectiveSlots
        val totalSpan = slotWidth * count
        val startOffset = (size.width - totalSpan) / 2f
        val rodWidth = (slotWidth * 0.34f).coerceIn(6.dp.toPx(), 12.dp.toPx())
        val maxRodLen = size.height - barTopY - 4.dp.toPx()

        for (i in 0 until count) {
            val fraction = if (count == 1) 0.92f else 1f - (i.toFloat() / count.toFloat()) * 0.38f
            val glow = glowValues[i]
            val rodLen = maxRodLen * fraction + (glow * 3.dp.toPx())
            val x = startOffset + slotWidth * i + (slotWidth - rodWidth) / 2f

            if (glow > 0.05f) {
                drawRoundRect(
                    color = palette.accentBright.copy(alpha = glow * 0.38f),
                    topLeft = Offset(x - 3.dp.toPx(), barTopY),
                    size = Size(rodWidth + 6.dp.toPx(), rodLen + 2.dp.toPx()),
                    cornerRadius = CornerRadius(rodWidth, rodWidth)
                )
            }

            val brush = if (glow > 0.1f) {
                Brush.verticalGradient(
                    colors = listOf(palette.accentBright, palette.accent, palette.accentBright)
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(
                        palette.accent.copy(alpha = 0.78f),
                        palette.accentDeep.copy(alpha = 0.65f),
                        palette.surfaceHighlight.copy(alpha = 0.9f)
                    )
                )
            }

            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, barTopY),
                size = Size(rodWidth, rodLen),
                cornerRadius = CornerRadius(rodWidth / 2f, rodWidth / 2f)
            )
        }
    }
}
