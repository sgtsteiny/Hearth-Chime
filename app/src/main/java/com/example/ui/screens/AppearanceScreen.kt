package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AppFontStyle
import com.example.model.AppTheme
import com.example.ui.ClockUiState
import com.example.ui.theme.HearthTheme
import com.example.ui.theme.bodyFontFamilyFor
import com.example.ui.theme.displayFontFamilyFor
import com.example.ui.theme.paletteFor

@Composable
fun AppearanceScreen(
    state: ClockUiState,
    onSelectTheme: (AppTheme) -> Unit,
    onSelectFontStyle: (AppFontStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = HearthTheme.palette
    val settings = state.settings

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
                        text = "Appearance",
                        style = MaterialTheme.typography.headlineLarge,
                        color = palette.accentBright
                    )
                    Text(
                        text = "Tailor the clock's typeface and cabinet palette to match your heirloom aesthetic.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
            }

            // 1. Live Typeface & Palette Specimen Preview Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = palette.surface),
                    border = BorderStroke(1.dp, palette.accent.copy(alpha = 0.42f)),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "XII · III · VI · IX",
                            style = MaterialTheme.typography.labelMedium,
                            letterSpacing = 2.2.sp,
                            color = palette.accent
                        )
                        Text(
                            text = "12:00 PM",
                            style = MaterialTheme.typography.displayMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "${settings.appTheme.displayName} · ${settings.fontStyle.displayName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textMuted
                        )
                    }
                }
            }

            // 2. Clock Typeface / Font Selection (Classic, Serif, Monospaced)
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.TextFields,
                        contentDescription = null,
                        tint = palette.accentBright,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Clock Typeface",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                }
            }

            items(AppFontStyle.entries.size) { idx ->
                val option = AppFontStyle.entries[idx]
                val selected = option == settings.fontStyle
                val borderColor by animateColorAsState(
                    targetValue = if (selected) palette.accent else palette.hairline,
                    label = "font_border"
                )
                val optionDisplayFont = displayFontFamilyFor(option)
                val optionBodyFont = bodyFontFamilyFor(option)

                Surface(
                    onClick = { onSelectFontStyle(option) },
                    color = if (selected) palette.surfaceElevated else palette.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("font_style_${option.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = option.displayName,
                                    fontFamily = optionDisplayFont,
                                    fontSize = if (option == AppFontStyle.MONOSPACED) 18.sp else 21.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) palette.accentBright else palette.textPrimary
                                )
                                Text(
                                    text = option.sampleNumerals,
                                    fontFamily = optionDisplayFont,
                                    fontSize = 13.sp,
                                    color = palette.accent
                                )
                            }
                            Text(
                                text = option.subtitle,
                                fontFamily = optionBodyFont,
                                fontSize = 12.5.sp,
                                color = palette.textMuted
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        if (selected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected font style",
                                tint = palette.accentBright,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // 3. Color Theme Switcher (5 Curated Horology Palettes)
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Palette,
                        contentDescription = null,
                        tint = palette.accentBright,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Color Theme",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                }
            }

            items(AppTheme.entries.size) { idx ->
                val themeOption = AppTheme.entries[idx]
                val previewPalette = paletteFor(themeOption)
                val selected = themeOption == settings.appTheme
                val borderColor by animateColorAsState(
                    targetValue = if (selected) palette.accent else palette.hairline,
                    label = "theme_border"
                )

                Surface(
                    onClick = { onSelectTheme(themeOption) },
                    color = if (selected) palette.surfaceElevated else palette.surface,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("theme_${themeOption.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Four-dot palette preview swatch
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ThemeSwatchDot(previewPalette.background, palette.hairline)
                            ThemeSwatchDot(previewPalette.surface, palette.hairline)
                            ThemeSwatchDot(previewPalette.accent, palette.hairline)
                            ThemeSwatchDot(previewPalette.dialLight, palette.hairline)
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = themeOption.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (selected) palette.accentBright else palette.textPrimary
                                )
                                Surface(
                                    color = palette.surfaceHighlight.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(999.dp)
                                ) {
                                    Text(
                                        text = if (themeOption.isLight) "Light" else "Dark",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.textMuted,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = themeOption.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textMuted
                            )
                        }
                        if (selected) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Selected color theme",
                                tint = palette.accentBright,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ThemeSwatchDot(color: Color, borderColor: Color) {
    Box(
        modifier = Modifier
            .size(18.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, borderColor, CircleShape)
    )
}
