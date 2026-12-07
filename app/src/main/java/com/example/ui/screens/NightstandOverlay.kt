package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessLow
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material.icons.outlined.NightlightRound
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.R
import com.example.model.NightstandOrientation
import com.example.model.NightstandStyle
import com.example.ui.ClockUiState
import com.example.ui.theme.HearthTheme
import com.example.ui.theme.OledBlack
import com.example.ui.theme.displayFontFamilyFor
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Ultra-Low Power Nightstand Clock Mode:
 * - Pure OLED black minimal AOD faces only (Minimalist Analog AOD & Minimalist Digital AOD)
 * - Drives actual hardware window screenBrightness down to 1% bedside minimum and restores on exit
 * - Refreshes once per minute when Seconds are hidden (zero continuous GPU animations)
 * - Subtle 1-minute OLED burn-in pixel drift, bedside Tick-Tock switch, rotation lock, & Quick Mute
 */
@Composable
fun NightstandOverlay(
    state: ClockUiState,
    onSelectStyle: (NightstandStyle) -> Unit,
    onSelectOrientation: (NightstandOrientation) -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onToggleMute: () -> Unit,
    onToggleTickTock: (Boolean) -> Unit,
    onToggleSeconds: () -> Unit,
    onExit: () -> Unit
) {
    BackHandler { onExit() }

    val view = LocalView.current
    val palette = HearthTheme.palette
    val settings = state.settings
    val dim = settings.nightstandBrightness.coerceIn(0.05f, 1f)

    // Keep screen awake, hide system bars, and cleanly restore system brightness on exit
    DisposableEffect(view) {
        val prevKeepScreenOn = view.keepScreenOn
        view.keepScreenOn = true
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            view.keepScreenOn = prevKeepScreenOn
            controller?.show(WindowInsetsCompat.Type.systemBars())
            window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                win.attributes = lp
            }
        }
    }

    // Apply real hardware screen brightness linked to Nightstand dimming slider (0.01..0.55 night curve)
    LaunchedEffect(view, dim) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val hardwareBrightness = (0.01f + ((dim - 0.05f) / 0.95f).coerceIn(0f, 1f) * 0.54f)
            .coerceIn(0.01f, 0.55f)
        val lp = window.attributes
        if (lp.screenBrightness != hardwareBrightness) {
            lp.screenBrightness = hardwareBrightness
            window.attributes = lp
        }
    }

    // Apply Nightstand rotation preference and restore normal orientation cleanly on exit
    DisposableEffect(view, settings.nightstandOrientation) {
        val activity = view.context as? Activity
        val desired = when (settings.nightstandOrientation) {
            NightstandOrientation.AUTO -> ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
            NightstandOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
            NightstandOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
        activity?.requestedOrientation = desired

        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var interactionNonce by remember { mutableLongStateOf(0L) }

    LaunchedEffect(controlsVisible, interactionNonce) {
        if (controlsVisible) {
            delay(4_500L)
            controlsVisible = false
        }
    }

    val style = settings.nightstandStyle
    val visualAlpha = (0.32f + dim * 0.68f).coerceIn(0.32f, 1f)

    // Subtle OLED burn-in drift (shifts gently by a few pixels every minute)
    val currentMinuteBucket = (state.currentTimeMillis / 60_000L).toInt()
    val burnInOffsetX = ((currentMinuteBucket % 7) - 3) * 4
    val burnInOffsetY = (((currentMinuteBucket / 3) % 7) - 3) * 4

    val nightstandCd = stringResource(R.string.cd_nightstand_clock)

    // HUD surfaces stay dark even when the main app uses the light Ivory Parchment theme
    val hudContainer = if (palette.isLight) HearthTheme.palette.dialInk.copy(alpha = 0.94f) else palette.surfaceDeep.copy(alpha = 0.94f)
    val hudPill = if (palette.isLight) HearthTheme.palette.dialSubInk.copy(alpha = 0.68f) else palette.surface
    val hudText = if (palette.isLight) HearthTheme.palette.dialLight else palette.textPrimary
    val hudMuted = if (palette.isLight) HearthTheme.palette.dialEdge else palette.textMuted
    val hudAccent = palette.aodGlow

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                controlsVisible = !controlsVisible
                interactionNonce = System.currentTimeMillis()
            }
            .semantics { contentDescription = nightstandCd }
            .testTag("nightstand_overlay")
    ) {
        val isLandscape = maxWidth > maxHeight
        val clockDialMaxSize = if (isLandscape) {
            (maxHeight * 0.72f).coerceIn(180.dp, 310.dp)
        } else {
            (maxWidth * 0.78f).coerceIn(220.dp, 330.dp)
        }

        // Center Minimal AOD Presentation (Portrait & Landscape adaptive)
        if (isLandscape && style == NightstandStyle.MINIMALIST_ANALOG) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(burnInOffsetX, burnInOffsetY) }
                    .padding(horizontal = 32.dp),
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MinimalistAodAnalogClock(
                    currentTimeMillis = state.currentTimeMillis,
                    isChiming = state.playback.isPlaying,
                    showSeconds = settings.nightstandShowSeconds,
                    dimFactor = visualAlpha,
                    dialSize = clockDialMaxSize
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    LandscapeSideReadout(
                        currentTimeMillis = state.currentTimeMillis,
                        dimFactor = visualAlpha
                    )
                    NightstandStatusWhisper(state = state, dimFactor = visualAlpha)
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(burnInOffsetX, burnInOffsetY) }
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                when (style) {
                    NightstandStyle.MINIMALIST_ANALOG -> {
                        MinimalistAodAnalogClock(
                            currentTimeMillis = state.currentTimeMillis,
                            isChiming = state.playback.isPlaying,
                            showSeconds = settings.nightstandShowSeconds,
                            dimFactor = visualAlpha,
                            dialSize = clockDialMaxSize
                        )
                    }

                    NightstandStyle.MINIMALIST_DIGITAL -> {
                        MinimalistAodDigitalClock(
                            currentTimeMillis = state.currentTimeMillis,
                            showSeconds = settings.nightstandShowSeconds,
                            isLandscape = isLandscape,
                            dimFactor = visualAlpha
                        )
                    }
                }

                Spacer(modifier = Modifier.height(if (isLandscape) 16.dp else 24.dp))

                NightstandStatusWhisper(state = state, dimFactor = visualAlpha)
            }
        }

        // Top Bar (Auto-hides after 4.5s)
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = hudContainer,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.border(
                        1.dp,
                        hudAccent.copy(alpha = 0.35f),
                        RoundedCornerShape(999.dp)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NightlightRound,
                            contentDescription = null,
                            tint = hudAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (settings.nightstandShowSeconds) {
                                "Nightstand AOD · 1s"
                            } else {
                                "Nightstand AOD · Ultra-Low Power"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = hudText
                        )
                    }
                }

                IconButton(
                    onClick = onExit,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(hudContainer)
                        .border(1.dp, hudAccent.copy(alpha = 0.35f), CircleShape)
                        .testTag("nightstand_exit_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close_nightstand),
                        tint = hudText
                    )
                }
            }
        }

        // Bottom Floating Nightstand Controls
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Surface(
                    color = hudContainer,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .widthIn(max = 540.dp)
                        .border(1.dp, hudAccent.copy(alpha = 0.32f), RoundedCornerShape(24.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Minimal AOD Style Selector: Analog AOD | Digital AOD
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            NightstandStyle.entries.forEach { option ->
                                val selected = option == style
                                Surface(
                                    onClick = {
                                        interactionNonce = System.currentTimeMillis()
                                        onSelectStyle(option)
                                    },
                                    color = if (selected) hudAccent else hudPill,
                                    contentColor = if (selected) OledBlack else hudText,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("nightstand_style_${option.name.lowercase()}")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = option.shortLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }

                        // Real Hardware Screen Brightness Slider
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BrightnessLow,
                                contentDescription = "Nightstand screen brightness",
                                tint = hudAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Slider(
                                value = dim,
                                onValueChange = {
                                    interactionNonce = System.currentTimeMillis()
                                    onBrightnessChange(it)
                                },
                                valueRange = 0.05f..1f,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("nightstand_brightness_slider"),
                                colors = SliderDefaults.colors(
                                    thumbColor = hudAccent,
                                    activeTrackColor = hudAccent,
                                    inactiveTrackColor = hudPill
                                )
                            )
                            Text(
                                text = "${(dim * 100).roundToInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = hudMuted,
                                modifier = Modifier.width(40.dp)
                            )
                        }

                        // Bedside Tick-Tock switch row
                        val nightstandTickActive = settings.tickTockEnabled && settings.tickTockInNightstand
                        Surface(
                            color = hudPill,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.GraphicEq,
                                        contentDescription = stringResource(R.string.cd_toggle_tick),
                                        tint = if (nightstandTickActive) hudAccent else hudMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = stringResource(R.string.action_tick_tock),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = hudText
                                        )
                                        Text(
                                            text = settings.tickTockStyle.displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = hudMuted
                                        )
                                    }
                                }
                                Switch(
                                    checked = nightstandTickActive,
                                    onCheckedChange = { enabled ->
                                        interactionNonce = System.currentTimeMillis()
                                        onToggleTickTock(enabled)
                                    },
                                    modifier = Modifier.testTag("nightstand_tick_tock_switch"),
                                    colors = heirloomSwitchColors()
                                )
                            }
                        }

                        // Quick Mute, Rotation Cycle, and Seconds toggle row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = {
                                    interactionNonce = System.currentTimeMillis()
                                    onToggleMute()
                                },
                                color = if (settings.quickMuted) palette.statusQuiet.copy(alpha = 0.25f) else hudPill,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("nightstand_mute_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (settings.quickMuted) {
                                            Icons.AutoMirrored.Filled.VolumeOff
                                        } else {
                                            Icons.AutoMirrored.Filled.VolumeUp
                                        },
                                        contentDescription = stringResource(R.string.cd_toggle_mute),
                                        tint = if (settings.quickMuted) palette.statusQuiet else hudAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = if (settings.quickMuted) "Muted" else "Chimes",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = hudText
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    interactionNonce = System.currentTimeMillis()
                                    val entries = NightstandOrientation.entries
                                    val next = entries[(entries.indexOf(settings.nightstandOrientation) + 1) % entries.size]
                                    onSelectOrientation(next)
                                },
                                color = hudPill,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("nightstand_rotation_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ScreenRotation,
                                        contentDescription = "Cycle nightstand rotation",
                                        tint = hudAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = settings.nightstandOrientation.shortLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = hudText
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    interactionNonce = System.currentTimeMillis()
                                    onToggleSeconds()
                                },
                                color = if (settings.nightstandShowSeconds) {
                                    hudAccent.copy(alpha = 0.22f)
                                } else {
                                    hudPill
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("nightstand_seconds_toggle")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (settings.nightstandShowSeconds) "Sec: On" else "Sec: Off",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (settings.nightstandShowSeconds) hudAccent else hudMuted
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

@Composable
private fun LandscapeSideReadout(
    currentTimeMillis: Long,
    dimFactor: Float
) {
    val palette = HearthTheme.palette
    val displayFont = displayFontFamilyFor(HearthTheme.fontStyle)
    val epochMinute = currentTimeMillis / 60_000L
    val date = remember(epochMinute) { Date(currentTimeMillis) }
    val timeFormatter = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
    val dateFormatter = remember { SimpleDateFormat("EEEE, MMM d", Locale.getDefault()) }

    Column(modifier = Modifier.alpha(dimFactor)) {
        Text(
            text = timeFormatter.format(date),
            fontFamily = displayFont,
            fontSize = 42.sp,
            color = palette.aodGlow
        )
        Text(
            text = dateFormatter.format(date),
            style = MaterialTheme.typography.bodyLarge,
            color = palette.aodMuted
        )
    }
}

@Composable
private fun MinimalistAodAnalogClock(
    currentTimeMillis: Long,
    isChiming: Boolean,
    showSeconds: Boolean,
    dimFactor: Float,
    dialSize: Dp
) {
    val palette = HearthTheme.palette
    val bucket = if (showSeconds) currentTimeMillis / 1_000L else currentTimeMillis / 60_000L
    val cal = remember(bucket) {
        Calendar.getInstance().apply { timeInMillis = currentTimeMillis }
    }
    val hour = cal.get(Calendar.HOUR)
    val minute = cal.get(Calendar.MINUTE)
    val second = if (showSeconds) cal.get(Calendar.SECOND) else 0

    val minuteAngle = (minute + second / 60f) * 6f
    val hourAngle = ((hour % 12) + minute / 60f) * 30f
    val secondAngle = second * 6f

    Canvas(
        modifier = Modifier
            .size(dialSize)
            .aspectRatio(1f)
    ) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension / 2f * 0.92f

        drawCircle(
            color = palette.aodMuted.copy(alpha = (if (isChiming) 0.72f else 0.32f) * dimFactor),
            radius = radius,
            center = center,
            style = Stroke(width = if (isChiming) 1.8.dp.toPx() else 1.dp.toPx())
        )

        for (i in 0 until 12) {
            val angleRad = Math.toRadians((i * 30 - 90).toDouble())
            val isCardinal = i % 3 == 0
            val innerR = radius * (if (isCardinal) 0.83f else 0.89f)
            val outerR = radius * 0.95f
            drawLine(
                color = (if (isCardinal) palette.aodGlow else palette.aodMuted).copy(
                    alpha = (if (isCardinal) 0.92f else 0.65f) * dimFactor
                ),
                start = Offset(
                    center.x + (innerR * cos(angleRad)).toFloat(),
                    center.y + (innerR * sin(angleRad)).toFloat()
                ),
                end = Offset(
                    center.x + (outerR * cos(angleRad)).toFloat(),
                    center.y + (outerR * sin(angleRad)).toFloat()
                ),
                strokeWidth = if (isCardinal) 2.2.dp.toPx() else 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        rotate(degrees = hourAngle, pivot = center) {
            drawLine(
                color = palette.aodGlow.copy(alpha = 0.96f * dimFactor),
                start = Offset(center.x, center.y + radius * 0.10f),
                end = Offset(center.x, center.y - radius * 0.50f),
                strokeWidth = 3.4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        rotate(degrees = minuteAngle, pivot = center) {
            drawLine(
                color = palette.aodGlow.copy(alpha = 0.98f * dimFactor),
                start = Offset(center.x, center.y + radius * 0.12f),
                end = Offset(center.x, center.y - radius * 0.75f),
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        if (showSeconds) {
            rotate(degrees = secondAngle, pivot = center) {
                drawLine(
                    color = palette.aodMuted.copy(alpha = 0.82f * dimFactor),
                    start = Offset(center.x, center.y + radius * 0.14f),
                    end = Offset(center.x, center.y - radius * 0.80f),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        drawCircle(
            color = OledBlack,
            radius = 5.dp.toPx(),
            center = center
        )
        drawCircle(
            color = palette.aodGlow.copy(alpha = 0.95f * dimFactor),
            radius = 4.5.dp.toPx(),
            center = center,
            style = Stroke(width = 1.8.dp.toPx())
        )
    }
}

@Composable
private fun MinimalistAodDigitalClock(
    currentTimeMillis: Long,
    showSeconds: Boolean,
    isLandscape: Boolean,
    dimFactor: Float
) {
    val palette = HearthTheme.palette
    val fontStyle = HearthTheme.fontStyle
    val displayFont = displayFontFamilyFor(fontStyle)
    val isMono = fontStyle == com.example.model.AppFontStyle.MONOSPACED

    val bucket = if (showSeconds) currentTimeMillis / 1_000L else currentTimeMillis / 60_000L
    val date = remember(bucket) { Date(currentTimeMillis) }
    val timeFormatter = remember(showSeconds) {
        SimpleDateFormat(if (showSeconds) "h:mm:ss" else "h:mm", Locale.getDefault())
    }
    val periodFormatter = remember { SimpleDateFormat("a", Locale.getDefault()) }
    val dateFormatter = remember { SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()) }

    val fontSize = when {
        isLandscape && showSeconds -> if (isMono) 72.sp else 86.sp
        isLandscape -> if (isMono) 96.sp else 114.sp
        showSeconds -> if (isMono) 56.sp else 70.sp
        else -> if (isMono) 76.sp else 92.sp
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.alpha(dimFactor)
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = timeFormatter.format(date),
                fontFamily = displayFont,
                fontSize = fontSize,
                lineHeight = fontSize * 1.05f,
                fontWeight = FontWeight.Normal,
                letterSpacing = (-1.5).sp,
                color = palette.aodGlow
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = periodFormatter.format(date).uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.titleMedium,
                color = palette.aodMuted,
                modifier = Modifier.padding(bottom = if (isLandscape) 20.dp else 16.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = dateFormatter.format(date),
            style = MaterialTheme.typography.bodyLarge,
            letterSpacing = 1.2.sp,
            color = palette.aodMuted
        )
    }
}

@Composable
private fun NightstandStatusWhisper(
    state: ClockUiState,
    dimFactor: Float
) {
    val palette = HearthTheme.palette
    val settings = state.settings
    val (icon, text, tint) = when {
        state.playback.isPlaying -> Triple(
            Icons.Filled.NotificationsActive,
            state.playback.statusLabel,
            palette.aodGlow
        )
        !settings.chimesEnabled -> Triple(
            Icons.Filled.NotificationsOff,
            "Chimes Off",
            palette.aodMuted
        )
        settings.quickMuted -> Triple(
            Icons.AutoMirrored.Filled.VolumeOff,
            "Muted",
            palette.statusQuiet
        )
        state.isQuietNow -> Triple(
            Icons.Outlined.NightlightRound,
            "Quiet Hours · Next ${state.nextChime?.formattedTime ?: ""}",
            palette.statusQuiet
        )
        state.nextChime != null -> Triple(
            Icons.Filled.NotificationsActive,
            "Next chime ${state.nextChime.formattedTime}",
            palette.aodMuted
        )
        else -> Triple(
            Icons.Filled.NotificationsOff,
            "No chimes scheduled",
            palette.aodMuted
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.alpha((dimFactor * 0.9f).coerceAtLeast(0.25f))
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = tint
        )
    }
}
