package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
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

private val CUCKOO_ROMAN_NUMERALS = listOf(
    "XII", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X", "XI"
)

/**
 * Handcrafted German Black Forest alpine chalet cuckoo clock displayed on the main screen
 * whenever [com.example.model.ClockMelody.BLACK_FOREST_CUCKOO] is selected.
 *
 * Features:
 * - Steep carved alpine gable roof with overhanging scalloped eaves & timber framing
 * - Animated miniature arched cuckoo door that swings open with a popping, nodding wooden cuckoo bird during chimes
 * - High-contrast carved timber dial with user-selected typography Roman numerals & pierced cream alpine hands
 * - Hanging metallic chains with brass pinecone counterweights & a ~30fps foreground-gated maple-leaf pendulum
 */
@Composable
fun BlackForestCuckooClock(
    currentTimeMillis: Long,
    isChiming: Boolean,
    activeRodIndex: Int,
    animatePendulum: Boolean = true,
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

    // Hoisted Paint object to avoid per-frame allocations in Canvas draw
    val numeralPaint = remember(boldDialTypeface) {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = boldDialTypeface
        }
    }

    // Smooth spring animations for cuckoo door open & rhythmic bird nod ("Cuck-" = 1, "-oo!" = 0)
    val doorOpenProgress by animateFloatAsState(
        targetValue = if (isChiming) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "cuckoo_door_open"
    )

    val birdBowAngle by animateFloatAsState(
        targetValue = when {
            !isChiming -> 0f
            activeRodIndex == 1 -> -10f // High "Cuck-" lifts beak slightly
            activeRodIndex == 0 -> 14f  // Low "-oo!" nods warmly forward
            else -> 2f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "cuckoo_bird_nod"
    )

    // Foreground-gated ~30fps pendulum swing (matching v5.0 battery optimization)
    var pendulumAngleDeg by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(animatePendulum) {
        if (!animatePendulum) {
            pendulumAngleDeg = 0f
            return@LaunchedEffect
        }
        var lastDrawnNanos = 0L
        while (true) {
            withFrameNanos { frameNanos ->
                if (frameNanos - lastDrawnNanos >= 30_000_000L) {
                    lastDrawnNanos = frameNanos
                    val nowSec = (System.currentTimeMillis() % 60_000L) / 1000.0
                    pendulumAngleDeg = (12.5 * cos(PI * nowSec)).toFloat()
                }
            }
        }
    }

    val cal = remember(currentTimeMillis) {
        Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
    }
    val hour = cal.get(Calendar.HOUR)
    val minute = cal.get(Calendar.MINUTE)
    val second = cal.get(Calendar.SECOND)
    val minuteAngle = (minute + second / 60f) * 6f
    val hourAngle = ((hour % 12) + minute / 60f) * 30f

    val clockContentDesc = stringResource(R.string.cd_cuckoo_clock)

    // Harmonized Black Forest timber colors derived from active theme palette
    val woodDark = if (palette.isLight) Color(0xFF4A2E1B) else Color(0xFF2B1B11)
    val woodMid = if (palette.isLight) Color(0xFF6B4326) else Color(0xFF452A18)
    val woodWarm = if (palette.isLight) Color(0xFF875632) else Color(0xFF5D3A21)
    val woodTrim = palette.accent
    val woodHighlight = palette.accentBright
    val alpineCream = Color(0xFFF6ECDC)

    Column(
        modifier = modifier
            .widthIn(max = 340.dp)
            .semantics { contentDescription = clockContentDesc }
            .testTag("black_forest_cuckoo_clock"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.90f)
                .aspectRatio(0.84f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val cx = w / 2f

                // Key vertical landmarks inside the chalice/chalet composition
                val roofApexY = h * 0.03f
                val roofEaveY = h * 0.29f
                val houseTopY = h * 0.23f
                val houseBottomY = h * 0.72f
                val houseHalfW = w * 0.34f
                val roofHalfW = w * 0.48f

                // -------------------------------------------------------------
                // 1. Hanging Chains, Brass Pinecone Weights & Leaf Pendulum
                //    (drawn behind the chalet base so they emerge cleanly)
                // -------------------------------------------------------------
                val chainYStart = houseBottomY - 4.dp.toPx()
                val leftChainX = cx - houseHalfW * 0.56f
                val rightChainX = cx + houseHalfW * 0.56f
                val leftWeightY = h * 0.87f
                val rightWeightY = h * 0.91f

                drawCuckooChainAndPinecone(
                    x = leftChainX,
                    topY = chainYStart,
                    weightTopY = leftWeightY,
                    chainColor = woodTrim.copy(alpha = 0.72f),
                    coneBright = woodHighlight,
                    coneDark = woodDark
                )
                drawCuckooChainAndPinecone(
                    x = rightChainX,
                    topY = chainYStart,
                    weightTopY = rightWeightY,
                    chainColor = woodTrim.copy(alpha = 0.72f),
                    coneBright = woodHighlight,
                    coneDark = woodDark
                )

                // Swinging Maple-Leaf Pendulum
                val pendPivot = Offset(cx, houseBottomY - h * 0.04f)
                val pendLen = h * 0.24f
                val rad = Math.toRadians(pendulumAngleDeg.toDouble())
                val leafCenter = Offset(
                    x = pendPivot.x + (pendLen * sin(rad)).toFloat(),
                    y = pendPivot.y + (pendLen * cos(rad)).toFloat()
                )
                drawLine(
                    color = woodMid,
                    start = pendPivot,
                    end = leafCenter,
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = woodTrim.copy(alpha = 0.65f),
                    start = pendPivot,
                    end = leafCenter,
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCarvedMapleLeaf(
                    center = leafCenter,
                    angleDeg = -pendulumAngleDeg,
                    leafRadius = w * 0.068f,
                    woodWarm = woodWarm,
                    woodDark = woodDark,
                    accentColor = woodHighlight
                )

                // -------------------------------------------------------------
                // 2. Chalet Drop Shadow & Carved Timber House Body
                // -------------------------------------------------------------
                val houseRect = Rect(
                    left = cx - houseHalfW,
                    top = houseTopY,
                    right = cx + houseHalfW,
                    bottom = houseBottomY
                )
                // Soft backdrop shadow
                drawRoundRect(
                    color = Color.Black.copy(alpha = if (palette.isLight) 0.18f else 0.44f),
                    topLeft = Offset(houseRect.left + 4.dp.toPx(), houseRect.top + 6.dp.toPx()),
                    size = houseRect.size,
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )

                // Main carved wooden chalet body (pentagon under roof)
                val housePath = Path().apply {
                    moveTo(cx, roofApexY + h * 0.045f)
                    lineTo(houseRect.right, roofEaveY - 4.dp.toPx())
                    lineTo(houseRect.right, houseRect.bottom - 10.dp.toPx())
                    quadraticTo(houseRect.right, houseRect.bottom, houseRect.right - 10.dp.toPx(), houseRect.bottom)
                    lineTo(houseRect.left + 10.dp.toPx(), houseRect.bottom)
                    quadraticTo(houseRect.left, houseRect.bottom, houseRect.left, houseRect.bottom - 10.dp.toPx())
                    lineTo(houseRect.left, roofEaveY - 4.dp.toPx())
                    close()
                }
                drawPath(
                    path = housePath,
                    brush = Brush.verticalGradient(
                        colors = listOf(woodWarm, woodMid, woodDark),
                        startY = roofApexY,
                        endY = houseBottomY
                    )
                )
                drawPath(
                    path = housePath,
                    color = woodTrim.copy(alpha = 0.58f),
                    style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round)
                )

                // Decorative carved alpine timber slats & lower wooden apron trim
                val apronY = houseBottomY - 8.dp.toPx()
                drawLine(
                    color = woodTrim.copy(alpha = 0.35f),
                    start = Offset(houseRect.left + 10.dp.toPx(), apronY),
                    end = Offset(houseRect.right - 10.dp.toPx(), apronY),
                    strokeWidth = 1.2.dp.toPx()
                )
                // Carved wooden gable corner leaves
                drawSmallCornerLeaf(
                    center = Offset(houseRect.left + 16.dp.toPx(), houseBottomY - 22.dp.toPx()),
                    flipX = false,
                    leafSize = 11.dp.toPx(),
                    fill = woodTrim.copy(alpha = 0.55f),
                    stroke = woodDark
                )
                drawSmallCornerLeaf(
                    center = Offset(houseRect.right - 16.dp.toPx(), houseBottomY - 22.dp.toPx()),
                    flipX = true,
                    leafSize = 11.dp.toPx(),
                    fill = woodTrim.copy(alpha = 0.55f),
                    stroke = woodDark
                )

                // -------------------------------------------------------------
                // 3. Steep Alpine Gable Roof with Scalloped Overhanging Eaves
                // -------------------------------------------------------------
                val roofThickness = 14.dp.toPx()
                val roofPath = Path().apply {
                    moveTo(cx, roofApexY)
                    lineTo(cx + roofHalfW, roofEaveY)
                    lineTo(cx + roofHalfW - 10.dp.toPx(), roofEaveY + roofThickness)
                    lineTo(cx, roofApexY + roofThickness * 1.15f)
                    lineTo(cx - roofHalfW + 10.dp.toPx(), roofEaveY + roofThickness)
                    lineTo(cx - roofHalfW, roofEaveY)
                    close()
                }
                drawPath(
                    path = roofPath,
                    brush = Brush.linearGradient(
                        colors = listOf(woodHighlight.copy(alpha = 0.45f), woodMid, woodDark),
                        start = Offset(cx - roofHalfW, roofApexY),
                        end = Offset(cx + roofHalfW, roofEaveY)
                    )
                )
                drawPath(
                    path = roofPath,
                    color = woodTrim.copy(alpha = 0.85f),
                    style = Stroke(width = 2.dp.toPx(), join = StrokeJoin.Round)
                )
                // Ornate brass alpine crest medallion at gable peak
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(woodHighlight, woodTrim, woodDark),
                        center = Offset(cx, roofApexY + 7.dp.toPx()),
                        radius = 8.dp.toPx()
                    ),
                    radius = 6.5.dp.toPx(),
                    center = Offset(cx, roofApexY + 7.dp.toPx())
                )

                // -------------------------------------------------------------
                // 4. Miniature Arched Cuckoo Door & Animated Pop-Out Bird
                // -------------------------------------------------------------
                val doorW = w * 0.145f
                val doorH = h * 0.115f
                val doorTopY = h * 0.185f
                val doorLeft = cx - doorW / 2f
                val doorCenter = Offset(cx, doorTopY + doorH * 0.56f)

                val archPath = Path().apply {
                    moveTo(doorLeft, doorTopY + doorH)
                    lineTo(doorLeft, doorTopY + doorW / 2f)
                    arcTo(
                        rect = Rect(doorLeft, doorTopY, doorLeft + doorW, doorTopY + doorW),
                        startAngleDegrees = 180f,
                        sweepAngleDegrees = 180f,
                        forceMoveTo = false
                    )
                    lineTo(doorLeft + doorW, doorTopY + doorH)
                    close()
                }

                // Dark cozy inner alcove (visible when door opens)
                drawPath(path = archPath, color = Color(0xFF140C07))

                // Swinging wooden door panel (hinged on the left edge)
                val closedFraction = (1f - doorOpenProgress).coerceIn(0f, 1f)
                if (closedFraction > 0.04f) {
                    val swungW = doorW * closedFraction
                    val doorLeaf = Path().apply {
                        moveTo(doorLeft, doorTopY + doorH)
                        lineTo(doorLeft, doorTopY + doorW / 2f)
                        quadraticTo(
                            doorLeft + swungW * 0.5f,
                            doorTopY - 2.dp.toPx(),
                            doorLeft + swungW,
                            doorTopY + doorW / 2f
                        )
                        lineTo(doorLeft + swungW, doorTopY + doorH)
                        close()
                    }
                    drawPath(path = doorLeaf, color = woodWarm)
                    drawPath(
                        path = doorLeaf,
                        color = woodTrim.copy(alpha = 0.8f),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    // Tiny brass door knob
                    drawCircle(
                        color = woodHighlight,
                        radius = 1.8.dp.toPx(),
                        center = Offset(doorLeft + swungW * 0.78f, doorTopY + doorH * 0.62f)
                    )
                } else {
                    // Open door swung outward to the left edge of the frame
                    val openLeaf = Path().apply {
                        moveTo(doorLeft, doorTopY + doorH)
                        lineTo(doorLeft - doorW * 0.36f, doorTopY + doorH + 3.dp.toPx())
                        lineTo(doorLeft - doorW * 0.36f, doorTopY + doorW * 0.45f)
                        lineTo(doorLeft, doorTopY + doorW * 0.48f)
                        close()
                    }
                    drawPath(path = openLeaf, color = woodMid)
                    drawPath(
                        path = openLeaf,
                        color = woodTrim.copy(alpha = 0.75f),
                        style = Stroke(width = 1.1.dp.toPx())
                    )
                }

                // Door frame molding
                drawPath(
                    path = archPath,
                    color = woodTrim.copy(alpha = 0.9f),
                    style = Stroke(width = 1.8.dp.toPx())
                )

                // Animated wooden cuckoo bird popping out while chiming!
                if (doorOpenProgress > 0.08f) {
                    drawPopOutCuckooBird(
                        alcoveCenter = doorCenter,
                        popProgress = doorOpenProgress,
                        bowAngleDeg = birdBowAngle,
                        scale = doorW * 0.62f,
                        bodyColor = woodHighlight,
                        wingColor = woodWarm,
                        beakColor = Color(0xFFF4B942),
                        eyeColor = Color(0xFF1A110B)
                    )
                    // Subtle golden chime resonance arcs beside the singing bird
                    if (isChiming) {
                        val arcAlpha = (doorOpenProgress * 0.68f).coerceIn(0f, 0.7f)
                        for (ring in 0..1) {
                            val r = doorW * (0.78f + ring * 0.28f)
                            drawArc(
                                color = woodHighlight.copy(alpha = arcAlpha * (1f - ring * 0.35f)),
                                startAngle = -35f,
                                sweepAngle = 70f,
                                useCenter = false,
                                topLeft = Offset(doorCenter.x - r, doorCenter.y - r * 0.85f),
                                size = Size(r * 2f, r * 1.7f),
                                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                    }
                }

                // -------------------------------------------------------------
                // 5. Traditional Carved Black Forest Clock Face
                // -------------------------------------------------------------
                val dialCenter = Offset(cx, h * 0.50f)
                val dialRadius = houseHalfW * 0.76f

                // Outer brass & timber bezel
                drawCircle(
                    brush = Brush.linearGradient(
                        colors = listOf(woodHighlight, woodTrim, woodDark),
                        start = Offset(dialCenter.x - dialRadius, dialCenter.y - dialRadius),
                        end = Offset(dialCenter.x + dialRadius, dialCenter.y + dialRadius)
                    ),
                    radius = dialRadius + 4.dp.toPx(),
                    center = dialCenter
                )
                // Deep dark-walnut cuckoo dial face
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(woodMid, woodDark, Color(0xFF1A0F09)),
                        center = dialCenter,
                        radius = dialRadius
                    ),
                    radius = dialRadius,
                    center = dialCenter
                )
                // Inner delicate minute ring
                drawCircle(
                    color = alpineCream.copy(alpha = 0.28f),
                    radius = dialRadius * 0.90f,
                    center = dialCenter,
                    style = Stroke(width = 0.9.dp.toPx())
                )
                drawCircle(
                    color = woodTrim.copy(alpha = 0.38f),
                    radius = dialRadius * 0.50f,
                    center = dialCenter,
                    style = Stroke(width = 0.9.dp.toPx())
                )

                // Minute tick marks
                for (i in 0 until 60) {
                    val angleRad = Math.toRadians((i * 6 - 90).toDouble())
                    val isHour = i % 5 == 0
                    val r0 = dialRadius * if (isHour) 0.84f else 0.875f
                    val r1 = dialRadius * 0.93f
                    drawLine(
                        color = alpineCream.copy(alpha = if (isHour) 0.85f else 0.35f),
                        start = Offset(
                            dialCenter.x + (r0 * cos(angleRad)).toFloat(),
                            dialCenter.y + (r0 * sin(angleRad)).toFloat()
                        ),
                        end = Offset(
                            dialCenter.x + (r1 * cos(angleRad)).toFloat(),
                            dialCenter.y + (r1 * sin(angleRad)).toFloat()
                        ),
                        strokeWidth = if (isHour) 1.8.dp.toPx() else 0.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Crisp high-contrast cream Roman numerals (honoring selected font style)
                val numeralRadius = dialRadius * 0.70f
                numeralPaint.color = alpineCream.toArgb()
                numeralPaint.textSize = dialRadius * 0.21f
                val textYOffset = numeralPaint.textSize * 0.34f
                CUCKOO_ROMAN_NUMERALS.forEachIndexed { idx, numeral ->
                    val angleRad = Math.toRadians((idx * 30 - 90).toDouble())
                    val x = dialCenter.x + (numeralRadius * cos(angleRad)).toFloat()
                    val y = dialCenter.y + (numeralRadius * sin(angleRad)).toFloat() + textYOffset
                    drawContext.canvas.nativeCanvas.drawText(numeral, x, y, numeralPaint)
                }

                // Ornate pierced cream alpine clock hands
                drawAlpineCuckooHand(
                    center = dialCenter,
                    angleDeg = hourAngle,
                    length = dialRadius * 0.50f,
                    tail = dialRadius * 0.14f,
                    width = 4.6.dp.toPx(),
                    color = alpineCream,
                    hasHeartEye = true
                )
                drawAlpineCuckooHand(
                    center = dialCenter,
                    angleDeg = minuteAngle,
                    length = dialRadius * 0.74f,
                    tail = dialRadius * 0.17f,
                    width = 3.2.dp.toPx(),
                    color = alpineCream,
                    hasHeartEye = false
                )

                // Center brass nut
                drawCircle(
                    color = woodDark,
                    radius = 6.dp.toPx(),
                    center = dialCenter
                )
                drawCircle(
                    color = woodHighlight,
                    radius = 3.8.dp.toPx(),
                    center = dialCenter
                )
            }
        }
    }
}

private fun DrawScope.drawCuckooChainAndPinecone(
    x: Float,
    topY: Float,
    weightTopY: Float,
    chainColor: Color,
    coneBright: Color,
    coneDark: Color
) {
    // Beaded metal link chain
    val linkStep = 5.5.dp.toPx()
    var y = topY
    while (y < weightTopY) {
        drawCircle(
            color = chainColor,
            radius = 1.4.dp.toPx(),
            center = Offset(x, y)
        )
        y += linkStep
    }

    // Cast-iron / antique-brass Black Forest pinecone counterweight
    val coneW = 14.dp.toPx()
    val coneH = 26.dp.toPx()
    val conePath = Path().apply {
        moveTo(x, weightTopY)
        cubicTo(
            x + coneW * 0.65f, weightTopY + coneH * 0.18f,
            x + coneW * 0.55f, weightTopY + coneH * 0.72f,
            x, weightTopY + coneH
        )
        cubicTo(
            x - coneW * 0.55f, weightTopY + coneH * 0.72f,
            x - coneW * 0.65f, weightTopY + coneH * 0.18f,
            x, weightTopY
        )
        close()
    }
    drawPath(
        path = conePath,
        brush = Brush.horizontalGradient(
            colors = listOf(coneDark, coneBright.copy(alpha = 0.85f), coneDark),
            startX = x - coneW * 0.6f,
            endX = x + coneW * 0.6f
        )
    )
    // Subtle cross-hatched pinecone scale ridges
    for (row in 1..3) {
        val ry = weightTopY + coneH * (row * 0.24f)
        val halfSpan = coneW * (0.36f - (row - 2) * 0.05f)
        drawLine(
            color = coneDark.copy(alpha = 0.65f),
            start = Offset(x - halfSpan, ry - 2.dp.toPx()),
            end = Offset(x + halfSpan, ry + 2.dp.toPx()),
            strokeWidth = 0.9.dp.toPx()
        )
        drawLine(
            color = coneDark.copy(alpha = 0.65f),
            start = Offset(x + halfSpan, ry - 2.dp.toPx()),
            end = Offset(x - halfSpan, ry + 2.dp.toPx()),
            strokeWidth = 0.9.dp.toPx()
        )
    }
}

private fun DrawScope.drawCarvedMapleLeaf(
    center: Offset,
    angleDeg: Float,
    leafRadius: Float,
    woodWarm: Color,
    woodDark: Color,
    accentColor: Color
) {
    rotate(degrees = angleDeg, pivot = center) {
        val r = leafRadius
        val leafPath = Path().apply {
            moveTo(center.x, center.y - r * 0.92f) // top stem notch
            lineTo(center.x + r * 0.36f, center.y - r * 0.42f)
            lineTo(center.x + r * 0.95f, center.y - r * 0.22f)
            lineTo(center.x + r * 0.55f, center.y + r * 0.20f)
            lineTo(center.x + r * 0.72f, center.y + r * 0.78f)
            lineTo(center.x, center.y + r * 1.05f) // bottom tip
            lineTo(center.x - r * 0.72f, center.y + r * 0.78f)
            lineTo(center.x - r * 0.55f, center.y + r * 0.20f)
            lineTo(center.x - r * 0.95f, center.y - r * 0.22f)
            lineTo(center.x - r * 0.36f, center.y - r * 0.42f)
            close()
        }
        drawPath(
            path = leafPath,
            brush = Brush.verticalGradient(
                colors = listOf(woodWarm, woodDark),
                startY = center.y - r,
                endY = center.y + r
            )
        )
        drawPath(
            path = leafPath,
            color = accentColor.copy(alpha = 0.8f),
            style = Stroke(width = 1.2.dp.toPx(), join = StrokeJoin.Round)
        )
        // Central leaf rib highlight
        drawLine(
            color = accentColor.copy(alpha = 0.55f),
            start = Offset(center.x, center.y - r * 0.65f),
            end = Offset(center.x, center.y + r * 0.75f),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawSmallCornerLeaf(
    center: Offset,
    flipX: Boolean,
    leafSize: Float,
    fill: Color,
    stroke: Color
) {
    val dir = if (flipX) -1f else 1f
    val path = Path().apply {
        moveTo(center.x, center.y - leafSize * 0.7f)
        quadraticTo(center.x + dir * leafSize, center.y - leafSize * 0.15f, center.x + dir * leafSize * 0.25f, center.y + leafSize * 0.75f)
        quadraticTo(center.x - dir * leafSize * 0.45f, center.y + leafSize * 0.2f, center.x, center.y - leafSize * 0.7f)
        close()
    }
    drawPath(path = path, color = fill)
    drawPath(path = path, color = stroke.copy(alpha = 0.55f), style = Stroke(width = 0.9.dp.toPx()))
}

private fun DrawScope.drawPopOutCuckooBird(
    alcoveCenter: Offset,
    popProgress: Float,
    bowAngleDeg: Float,
    scale: Float,
    bodyColor: Color,
    wingColor: Color,
    beakColor: Color,
    eyeColor: Color
) {
    val birdOrigin = Offset(
        x = alcoveCenter.x + scale * 0.28f * popProgress,
        y = alcoveCenter.y + scale * 0.14f * (1f - popProgress)
    )
    rotate(degrees = bowAngleDeg, pivot = birdOrigin) {
        val s = scale * (0.65f + 0.35f * popProgress)
        // Carved bird perch bar
        drawLine(
            color = wingColor,
            start = Offset(alcoveCenter.x - s * 0.5f, birdOrigin.y + s * 0.52f),
            end = Offset(birdOrigin.x + s * 0.55f, birdOrigin.y + s * 0.52f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        // Upturned tail feather
        val tailPath = Path().apply {
            moveTo(birdOrigin.x - s * 0.35f, birdOrigin.y + s * 0.12f)
            lineTo(birdOrigin.x - s * 0.88f, birdOrigin.y - s * 0.22f)
            lineTo(birdOrigin.x - s * 0.72f, birdOrigin.y + s * 0.26f)
            close()
        }
        drawPath(path = tailPath, color = wingColor)

        // Rounded carved cuckoo body
        drawOval(
            color = bodyColor,
            topLeft = Offset(birdOrigin.x - s * 0.48f, birdOrigin.y - s * 0.18f),
            size = Size(s * 0.95f, s * 0.66f)
        )
        // Folded wing accent
        drawOval(
            color = wingColor,
            topLeft = Offset(birdOrigin.x - s * 0.32f, birdOrigin.y - s * 0.02f),
            size = Size(s * 0.58f, s * 0.36f)
        )
        // Head
        val headCenter = Offset(birdOrigin.x + s * 0.40f, birdOrigin.y - s * 0.22f)
        drawCircle(
            color = bodyColor,
            radius = s * 0.32f,
            center = headCenter
        )
        // Open singing beak
        val upperBeak = Path().apply {
            moveTo(headCenter.x + s * 0.24f, headCenter.y - s * 0.08f)
            lineTo(headCenter.x + s * 0.66f, headCenter.y - s * 0.14f)
            lineTo(headCenter.x + s * 0.26f, headCenter.y + s * 0.04f)
            close()
        }
        val lowerBeak = Path().apply {
            moveTo(headCenter.x + s * 0.24f, headCenter.y + s * 0.03f)
            lineTo(headCenter.x + s * 0.60f, headCenter.y + s * 0.18f)
            lineTo(headCenter.x + s * 0.20f, headCenter.y + s * 0.14f)
            close()
        }
        drawPath(path = upperBeak, color = beakColor)
        drawPath(path = lowerBeak, color = beakColor)

        // Bright carved eye
        drawCircle(
            color = eyeColor,
            radius = (s * 0.07f).coerceAtLeast(1.5f),
            center = Offset(headCenter.x + s * 0.10f, headCenter.y - s * 0.06f)
        )
    }
}

private fun DrawScope.drawAlpineCuckooHand(
    center: Offset,
    angleDeg: Float,
    length: Float,
    tail: Float,
    width: Float,
    color: Color,
    hasHeartEye: Boolean
) {
    rotate(degrees = angleDeg, pivot = center) {
        val handPath = Path().apply {
            moveTo(center.x, center.y - length)
            lineTo(center.x + width * 0.48f, center.y - length * 0.26f)
            lineTo(center.x + width * 0.36f, center.y + tail)
            lineTo(center.x - width * 0.36f, center.y + tail)
            lineTo(center.x - width * 0.48f, center.y - length * 0.26f)
            close()
        }
        drawPath(path = handPath, color = color)

        if (hasHeartEye) {
            val ringCenter = Offset(center.x, center.y - length * 0.56f)
            drawCircle(
                color = color,
                radius = width * 1.15f,
                center = ringCenter,
                style = Stroke(width = width * 0.42f)
            )
        }
    }
}
