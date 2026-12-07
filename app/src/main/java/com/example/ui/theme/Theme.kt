package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.example.model.AppFontStyle
import com.example.model.AppTheme

val LocalHearthPalette = staticCompositionLocalOf { HeirloomWalnutPalette }
val LocalHearthFontStyle = staticCompositionLocalOf { AppFontStyle.CLASSIC }

object HearthTheme {
    val palette: HearthPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalHearthPalette.current

    val fontStyle: AppFontStyle
        @Composable
        @ReadOnlyComposable
        get() = LocalHearthFontStyle.current
}

val HearthChimeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private fun buildMaterialColorScheme(p: HearthPalette): ColorScheme {
    return if (p.isLight) {
        lightColorScheme(
            primary = p.accent,
            onPrimary = p.onAccent,
            primaryContainer = p.surfaceHighlight,
            onPrimaryContainer = p.accentBright,
            secondary = p.accentBright,
            onSecondary = p.onAccent,
            secondaryContainer = p.surfaceElevated,
            onSecondaryContainer = p.textPrimary,
            tertiary = p.statusActive,
            onTertiary = p.onAccent,
            tertiaryContainer = p.statusActiveContainer,
            onTertiaryContainer = p.statusActive,
            background = p.background,
            onBackground = p.textPrimary,
            surface = p.surfaceDeep,
            onSurface = p.textPrimary,
            surfaceVariant = p.surface,
            onSurfaceVariant = p.textMuted,
            surfaceContainerLowest = p.background,
            surfaceContainerLow = p.surfaceDeep,
            surfaceContainer = p.surface,
            surfaceContainerHigh = p.surfaceElevated,
            surfaceContainerHighest = p.surfaceHighlight,
            outline = p.hairline,
            outlineVariant = p.accentDeep.copy(alpha = 0.28f),
            error = p.statusDanger,
            onError = p.onAccent
        )
    } else {
        darkColorScheme(
            primary = p.accent,
            onPrimary = p.onAccent,
            primaryContainer = p.surfaceHighlight,
            onPrimaryContainer = p.accentBright,
            secondary = p.accentBright,
            onSecondary = p.onAccent,
            secondaryContainer = p.surfaceElevated,
            onSecondaryContainer = p.textPrimary,
            tertiary = p.statusActive,
            onTertiary = p.onAccent,
            tertiaryContainer = p.statusActiveContainer,
            onTertiaryContainer = p.statusActive,
            background = p.background,
            onBackground = p.textPrimary,
            surface = p.surfaceDeep,
            onSurface = p.textPrimary,
            surfaceVariant = p.surface,
            onSurfaceVariant = p.textMuted,
            surfaceContainerLowest = p.background,
            surfaceContainerLow = p.surfaceDeep,
            surfaceContainer = p.surface,
            surfaceContainerHigh = p.surfaceElevated,
            surfaceContainerHighest = p.surfaceHighlight,
            outline = p.hairline,
            outlineVariant = p.accentDeep.copy(alpha = 0.28f),
            error = p.statusDanger,
            onError = p.onAccent
        )
    }
}

@Composable
fun HearthChimeTheme(
    appTheme: AppTheme = AppTheme.HEIRLOOM_WALNUT,
    fontStyle: AppFontStyle = AppFontStyle.CLASSIC,
    content: @Composable () -> Unit
) {
    val palette = remember(appTheme) { paletteFor(appTheme) }
    val colorScheme = remember(palette) { buildMaterialColorScheme(palette) }
    val typography = remember(fontStyle) { typographyFor(fontStyle) }

    CompositionLocalProvider(
        LocalHearthPalette provides palette,
        LocalHearthFontStyle provides fontStyle
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = HearthChimeShapes,
            content = content
        )
    }
}
