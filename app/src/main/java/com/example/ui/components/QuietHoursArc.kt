package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.HearthTheme
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.sin

/**
 * 24-hour radial dial illustrating active chime hours versus scheduled quiet hours,
 * plus a marker for the current time. Uses reactive HearthTheme.palette tokens.
 */
@Composable
fun QuietHoursArc(
    silentEnabled: Boolean,
    startMinutes: Int,
    endMinutes: Int,
    currentTimeMillis: Long,
    modifier: Modifier = Modifier
) {
    val palette = HearthTheme.palette
    val epochMinute = currentTimeMillis / 60_000L
    val nowMinutes = remember(epochMinute) {
        val cal = Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
        cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
    }

    val quietDurationMins = if (!silentEnabled || startMinutes == endMinutes) {
        0
    } else if (startMinutes < endMinutes) {
        endMinutes - startMinutes
    } else {
        (1440 - startMinutes) + endMinutes
    }
    val quietHoursLabel = if (quietDurationMins == 0) {
        "24h active"
    } else {
        val h = quietDurationMins / 60
        val m = quietDurationMins % 60
        if (m == 0) "${h}h quiet" else "${h}h ${m}m quiet"
    }

    val cd = stringResource(R.string.cd_quiet_arc)

    Box(
        modifier = modifier
            .size(164.dp)
            .semantics { contentDescription = cd },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(164.dp)) {
            val strokePx = 12.dp.toPx()
            val inset = strokePx / 2f + 10.dp.toPx()
            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val topLeft = Offset(inset, inset)
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = arcSize.width / 2f

            drawArc(
                color = palette.accent.copy(alpha = 0.78f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx)
            )

            if (silentEnabled && quietDurationMins > 0) {
                val startDeg = (startMinutes / 1440f) * 360f - 90f
                val sweepDeg = (quietDurationMins / 1440f) * 360f
                drawArc(
                    color = palette.statusQuiet,
                    startAngle = startDeg,
                    sweepAngle = sweepDeg,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx + 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }

            for (h in listOf(0, 6, 12, 18)) {
                val rad = Math.toRadians((h / 24.0) * 360.0 - 90.0)
                val inner = radius - strokePx * 0.9f
                val outer = radius - strokePx * 1.45f
                drawLine(
                    color = palette.surfaceHighlight,
                    start = Offset(
                        center.x + (inner * cos(rad)).toFloat(),
                        center.y + (inner * sin(rad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (outer * cos(rad)).toFloat(),
                        center.y + (outer * sin(rad)).toFloat()
                    ),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            val nowRad = Math.toRadians((nowMinutes / 1440.0) * 360.0 - 90.0)
            val beadCenter = Offset(
                center.x + (radius * cos(nowRad)).toFloat(),
                center.y + (radius * sin(nowRad)).toFloat()
            )
            drawCircle(
                color = palette.textPrimary,
                radius = 6.dp.toPx(),
                center = beadCenter
            )
            drawCircle(
                color = palette.accentBright,
                radius = 3.5.dp.toPx(),
                center = beadCenter
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = quietHoursLabel,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Text(
                text = if (silentEnabled) "Quiet window" else "Always chiming",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textMuted
            )
        }
    }
}
