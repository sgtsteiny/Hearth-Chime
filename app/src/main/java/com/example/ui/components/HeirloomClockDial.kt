package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.ui.theme.HearthTheme
import com.example.ui.theme.dialFontResFor
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val ROMAN_NUMERALS = listOf(
    "XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI"
)

/**
 * Only instantiates an infinite animation transition while a chime is actively playing,
 * preventing permanent 60-120 fps GPU recompositions when idle.
 */
@Composable
private fun rememberChimeRipplePhase(isChiming: Boolean): Float {
    if (!isChiming) return 0f
    val rippleTransition = rememberInfiniteTransition(label = "chime_ripple")
    val phase by rippleTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ripple_phase"
    )
    return phase
}

/**
 * Custom heirloom grandfather clock dial with reactive theme bezels, aged dial face,
 * selectable font Roman numerals, ornate spade hands, on-demand chime ripples, and
 * foreground-gated swinging pendulum.
 */
@Composable
fun HeirloomClockDial(
    currentTimeMillis: Long,
    isChiming: Boolean,
    showPendulum: Boolean = true,
    animatePendulum: Boolean = true,
    showSecondsHand: Boolean = false,
    dimFactor: Float = 1f,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = HearthTheme.palette
    val fontStyle = HearthTheme.fontStyle
    val fontRes = dialFontResFor(fontStyle)

    val dialTypeface = remember(context, fontRes) {
        try {
            ResourcesCompat.getFont(context, fontRes) ?: Typeface.SERIF
        } catch (_: Exception) {
            Typeface.SERIF
        }
    }
    val boldDialTypeface = remember(dialTypeface) {
        Typeface.create(dialTypeface, Typeface.BOLD)
    }
    val italicDialTypeface = remember(dialTypeface) {
        Typeface.create(dialTypeface, Typeface.ITALIC)
    }

    // Hoisted native Paint objects to prevent per-frame heap allocations during Canvas draw
    val numeralPaint = remember(boldDialTypeface) {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = boldDialTypeface
        }
    }
    val brandPaint = remember(italicDialTypeface) {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = italicDialTypeface
        }
    }

    // Pendulum animation runs strictly while visible and app is in foreground (~30fps cadence to save GPU/battery)
    var pendulumAngleDeg by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(showPendulum, animatePendulum) {
        if (!showPendulum || !animatePendulum) {
            pendulumAngleDeg = 0f
            return@LaunchedEffect
        }
        var lastDrawnNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                // Cap pendulum redraws to ~30 fps for silky motion at half the GPU draw cost
                if (frameNanos - lastDrawnNanos >= 30_000_000L) {
                    lastDrawnNanos = frameNanos
                    val nowSec = (System.currentTimeMillis() % 60_000L) / 1000.0
                    pendulumAngleDeg = (11.5 * cos(PI * nowSec)).toFloat()
                }
            }
        }
    }

    val ripplePhase = rememberChimeRipplePhase(isChiming)

    val cal = remember(currentTimeMillis) {
        Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
    }
    val hour = cal.get(Calendar.HOUR)
    val minute = cal.get(Calendar.MINUTE)
    val second = cal.get(Calendar.SECOND)

    val minuteAngle = (minute + second / 60f) * 6f
    val hourAngle = ((hour % 12) + minute / 60f) * 30f
    val secondAngle = second * 6f

    val dialContentDesc = stringResource(R.string.cd_clock_dial)

    Column(
        modifier = modifier
            .widthIn(max = 340.dp)
            .semantics { contentDescription = dialContentDesc },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Main Circular Heirloom Clock Face
        Box(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val maxRadius = size.minDimension / 2f

                // 1. Expanding golden chime resonance ripples (only when actively ringing)
                if (isChiming) {
                    for (wave in 0..1) {
                        val p = (ripplePhase + wave * 0.5f) % 1f
                        val waveRadius = maxRadius * (0.86f + p * 0.14f)
                        val waveAlpha = ((1f - p) * 0.52f * dimFactor).coerceIn(0f, 1f)
                        drawCircle(
                            color = palette.accentBright.copy(alpha = waveAlpha),
                            radius = waveRadius,
                            center = center,
                            style = Stroke(width = 3.5.dp.toPx() * (1f - p * 0.5f))
                        )
                    }
                }

                val bezelOuter = maxRadius * 0.90f
                val dialRadius = bezelOuter * 0.875f

                // 2. Soft cabinet drop shadow behind bezel
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Black.copy(alpha = if (palette.isLight) 0.24f else 0.55f), Color.Transparent),
                        center = Offset(center.x, center.y + bezelOuter * 0.05f),
                        radius = bezelOuter * 1.09f
                    ),
                    radius = bezelOuter * 1.09f,
                    center = Offset(center.x, center.y + bezelOuter * 0.05f)
                )

                // 3. Outer burnished metallic bezel ring
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            palette.accentBright.copy(alpha = dimFactor),
                            palette.accent.copy(alpha = dimFactor),
                            palette.accentDeep.copy(alpha = dimFactor),
                            palette.accent.copy(alpha = dimFactor)
                        ),
                        start = Offset(center.x - bezelOuter, center.y - bezelOuter),
                        end = Offset(center.x + bezelOuter, center.y + bezelOuter)
                    ),
                    radius = bezelOuter,
                    center = center
                )

                // Inner milled bevel ring
                drawCircle(
                    color = palette.dialInk.copy(alpha = 0.50f),
                    radius = bezelOuter * 0.91f,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            palette.accentDeep.copy(alpha = dimFactor),
                            palette.accentBright.copy(alpha = dimFactor)
                        ),
                        start = Offset(center.x - dialRadius, center.y - dialRadius),
                        end = Offset(center.x + dialRadius, center.y + dialRadius)
                    ),
                    radius = dialRadius + 2.5.dp.toPx(),
                    center = center
                )

                // 4. Aged dial face with radial vignette
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.dialLight.copy(alpha = dimFactor),
                            palette.dialMid.copy(alpha = dimFactor),
                            palette.dialEdge.copy(alpha = dimFactor)
                        ),
                        center = center,
                        radius = dialRadius
                    ),
                    radius = dialRadius,
                    center = center
                )

                // 5. Classic railway minute track
                val trackOuter = dialRadius * 0.93f
                val trackInner = dialRadius * 0.875f
                drawCircle(
                    color = palette.dialInk.copy(alpha = 0.65f * dimFactor),
                    radius = trackOuter,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
                drawCircle(
                    color = palette.dialInk.copy(alpha = 0.45f * dimFactor),
                    radius = trackInner,
                    center = center,
                    style = Stroke(width = 0.8.dp.toPx())
                )

                for (i in 0 until 60) {
                    val angleRad = Math.toRadians((i * 6 - 90).toDouble())
                    val isHourTick = i % 5 == 0
                    val startR = if (isHourTick) trackInner * 0.985f else trackInner
                    val endR = trackOuter
                    drawLine(
                        color = palette.dialInk.copy(alpha = (if (isHourTick) 0.88f else 0.45f) * dimFactor),
                        start = Offset(
                            center.x + (startR * cos(angleRad)).toFloat(),
                            center.y + (startR * sin(angleRad)).toFloat()
                        ),
                        end = Offset(
                            center.x + (endR * cos(angleRad)).toFloat(),
                            center.y + (endR * sin(angleRad)).toFloat()
                        ),
                        strokeWidth = if (isHourTick) 2.2.dp.toPx() else 0.9.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // 6. Subtle engraved inner filigree ring
                val innerOrnamentR = dialRadius * 0.47f
                drawCircle(
                    color = palette.accentDeep.copy(alpha = 0.34f * dimFactor),
                    radius = innerOrnamentR,
                    center = center,
                    style = Stroke(width = 1.1.dp.toPx())
                )
                drawCircle(
                    color = palette.accentDeep.copy(alpha = 0.2f * dimFactor),
                    radius = innerOrnamentR * 0.92f,
                    center = center,
                    style = Stroke(width = 0.7.dp.toPx())
                )

                // 7. Roman Numerals (I - XII) in user-selected clock typeface
                val numeralRadius = dialRadius * 0.715f
                numeralPaint.color = palette.dialInk.copy(alpha = 0.92f * dimFactor).toArgb()
                numeralPaint.textSize = dialRadius * 0.175f
                val textBoundsOffset = numeralPaint.textSize * 0.34f

                ROMAN_NUMERALS.forEachIndexed { idx, numeral ->
                    val angleRad = Math.toRadians((idx * 30 - 90).toDouble())
                    val x = center.x + (numeralRadius * cos(angleRad)).toFloat()
                    val y = center.y + (numeralRadius * sin(angleRad)).toFloat() + textBoundsOffset
                    drawContext.canvas.nativeCanvas.drawText(numeral, x, y, numeralPaint)
                }

                // Subtle antique maker's inscription below XII
                brandPaint.color = palette.dialSubInk.copy(alpha = 0.65f * dimFactor).toArgb()
                brandPaint.textSize = dialRadius * 0.068f
                drawContext.canvas.nativeCanvas.drawText(
                    "Hearth Chime",
                    center.x,
                    center.y - dialRadius * 0.23f,
                    brandPaint
                )

                // 8. Ornate Heirloom Spade Hour & Minute Hands
                drawHeirloomHand(
                    center = center,
                    angleDeg = hourAngle,
                    length = dialRadius * 0.50f,
                    tail = dialRadius * 0.13f,
                    width = 5.2.dp.toPx(),
                    color = palette.dialInk.copy(alpha = 0.95f * dimFactor),
                    accentColor = palette.accent.copy(alpha = 0.75f * dimFactor),
                    hasSpadeRing = true
                )
                drawHeirloomHand(
                    center = center,
                    angleDeg = minuteAngle,
                    length = dialRadius * 0.73f,
                    tail = dialRadius * 0.16f,
                    width = 3.6.dp.toPx(),
                    color = palette.dialInk.copy(alpha = 0.95f * dimFactor),
                    accentColor = palette.accent.copy(alpha = 0.7f * dimFactor),
                    hasSpadeRing = false
                )

                if (showSecondsHand) {
                    rotate(degrees = secondAngle, pivot = center) {
                        drawLine(
                            color = palette.accentDeep.copy(alpha = 0.85f * dimFactor),
                            start = Offset(center.x, center.y + dialRadius * 0.16f),
                            end = Offset(center.x, center.y - dialRadius * 0.79f),
                            strokeWidth = 1.4.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                }

                // 9. Center Brass Pinion Cap
                drawCircle(
                    color = palette.dialInk.copy(alpha = dimFactor),
                    radius = 7.5.dp.toPx(),
                    center = center
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.accentBright.copy(alpha = dimFactor),
                            palette.accentDeep.copy(alpha = dimFactor)
                        ),
                        center = Offset(center.x - 1.5.dp.toPx(), center.y - 1.5.dp.toPx()),
                        radius = 6.dp.toPx()
                    ),
                    radius = 5.5.dp.toPx(),
                    center = center
                )
            }
        }

        // Recessed Pendulum Window beneath the dial
        if (showPendulum) {
            Spacer(modifier = Modifier.height(2.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth(0.46f)
                    .height(82.dp)
            ) {
                val w = size.width
                val h = size.height
                val windowRect = Size(w, h)

                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            if (palette.isLight) palette.surfaceElevated else palette.background.copy(alpha = 0.96f),
                            if (palette.isLight) palette.surfaceHighlight else palette.surfaceDeep.copy(alpha = 0.88f)
                        )
                    ),
                    size = windowRect,
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                )
                drawRoundRect(
                    color = palette.accent.copy(alpha = 0.45f * dimFactor),
                    size = windowRect,
                    cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                    style = Stroke(width = 1.2.dp.toPx())
                )

                val pivot = Offset(w / 2f, -h * 0.65f)
                val bobDist = h * 1.28f
                val rad = Math.toRadians(pendulumAngleDeg.toDouble())
                val bobCenter = Offset(
                    x = pivot.x + (bobDist * sin(rad)).toFloat(),
                    y = pivot.y + (bobDist * cos(rad)).toFloat()
                )
                val rodStart = Offset(
                    x = pivot.x + (h * 0.68f * sin(rad)).toFloat(),
                    y = pivot.y + (h * 0.68f * cos(rad)).toFloat()
                )

                drawLine(
                    color = palette.accent.copy(alpha = 0.88f * dimFactor),
                    start = rodStart,
                    end = bobCenter,
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                )

                val bobRadius = 17.dp.toPx()
                drawCircle(
                    color = Color.Black.copy(alpha = if (palette.isLight) 0.22f else 0.45f),
                    radius = bobRadius,
                    center = Offset(bobCenter.x + 1.5.dp.toPx(), bobCenter.y + 2.dp.toPx())
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            palette.accentBright.copy(alpha = dimFactor),
                            palette.accent.copy(alpha = dimFactor),
                            palette.accentDeep.copy(alpha = dimFactor)
                        ),
                        center = Offset(bobCenter.x - bobRadius * 0.28f, bobCenter.y - bobRadius * 0.28f),
                        radius = bobRadius * 1.25f
                    ),
                    radius = bobRadius,
                    center = bobCenter
                )
                drawCircle(
                    color = palette.accentBright.copy(alpha = 0.55f * dimFactor),
                    radius = bobRadius * 0.72f,
                    center = bobCenter,
                    style = Stroke(width = 0.9.dp.toPx())
                )
            }
        }
    }
}

private fun DrawScope.drawHeirloomHand(
    center: Offset,
    angleDeg: Float,
    length: Float,
    tail: Float,
    width: Float,
    color: Color,
    accentColor: Color,
    hasSpadeRing: Boolean
) {
    rotate(degrees = angleDeg, pivot = center) {
        val path = Path().apply {
            moveTo(center.x, center.y - length)
            lineTo(center.x + width * 0.52f, center.y - length * 0.28f)
            lineTo(center.x + width * 0.42f, center.y + tail)
            lineTo(center.x - width * 0.42f, center.y + tail)
            lineTo(center.x - width * 0.52f, center.y - length * 0.28f)
            close()
        }
        drawPath(path = path, color = color)

        if (hasSpadeRing) {
            val ringCenter = Offset(center.x, center.y - length * 0.66f)
            drawCircle(
                color = color,
                radius = width * 1.15f,
                center = ringCenter,
                style = Stroke(width = width * 0.36f)
            )
            drawCircle(
                color = accentColor,
                radius = width * 0.5f,
                center = ringCenter
            )
        } else {
            drawLine(
                color = accentColor,
                start = Offset(center.x, center.y - length * 0.18f),
                end = Offset(center.x, center.y - length * 0.72f),
                strokeWidth = width * 0.22f,
                cap = StrokeCap.Round
            )
        }
    }
}
