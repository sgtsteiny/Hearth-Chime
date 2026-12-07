package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.example.model.AppTheme

val OledBlack = Color(0xFF000000)

@Immutable
data class HearthPalette(
    val isLight: Boolean,
    val background: Color,
    val surfaceDeep: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceHighlight: Color,
    val accent: Color,
    val accentBright: Color,
    val accentDeep: Color,
    val hairline: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val statusActive: Color,
    val statusActiveContainer: Color,
    val statusQuiet: Color,
    val statusDanger: Color,
    val dialLight: Color,
    val dialMid: Color,
    val dialEdge: Color,
    val dialInk: Color,
    val dialSubInk: Color,
    val aodGlow: Color,
    val aodMuted: Color,
    val backdropAlpha: Float
)

val HeirloomWalnutPalette = HearthPalette(
    isLight = false,
    background = Color(0xFF150E0A),
    surfaceDeep = Color(0xFF1F140E),
    surface = Color(0xFF2B1C14),
    surfaceElevated = Color(0xFF38251B),
    surfaceHighlight = Color(0xFF4A3123),
    accent = Color(0xFFD4A553),
    accentBright = Color(0xFFE9C67F),
    accentDeep = Color(0xFF9B7130),
    hairline = Color(0x52D4A553),
    onAccent = Color(0xFF241610),
    textPrimary = Color(0xFFF6ECDD),
    textMuted = Color(0xFFCBBBA4),
    statusActive = Color(0xFF88A37A),
    statusActiveContainer = Color(0xFF283024),
    statusQuiet = Color(0xFF7B90B1),
    statusDanger = Color(0xFFD57B6B),
    dialLight = Color(0xFFFAF2E1),
    dialMid = Color(0xFFECDEC0),
    dialEdge = Color(0xFFD5BE93),
    dialInk = Color(0xFF241610),
    dialSubInk = Color(0xFF4F3828),
    aodGlow = Color(0xFFD9AE60),
    aodMuted = Color(0xFF6B5335),
    backdropAlpha = 0.30f
)

val MidnightBrassPalette = HearthPalette(
    isLight = false,
    background = Color(0xFF0A101B),
    surfaceDeep = Color(0xFF101929),
    surface = Color(0xFF172338),
    surfaceElevated = Color(0xFF20304B),
    surfaceHighlight = Color(0xFF2B3F60),
    accent = Color(0xFFD8B979),
    accentBright = Color(0xFFF0D9A6),
    accentDeep = Color(0xFF917849),
    hairline = Color(0x4DD8B979),
    onAccent = Color(0xFF0F1726),
    textPrimary = Color(0xFFF0F4FA),
    textMuted = Color(0xFFAAB8CE),
    statusActive = Color(0xFF79B89D),
    statusActiveContainer = Color(0xFF18312B),
    statusQuiet = Color(0xFF8CA6D9),
    statusDanger = Color(0xFFE0837B),
    dialLight = Color(0xFFF6F7FA),
    dialMid = Color(0xFFE5EAF2),
    dialEdge = Color(0xFFC8D3E3),
    dialInk = Color(0xFF121C2D),
    dialSubInk = Color(0xFF3E506E),
    aodGlow = Color(0xFFE0C896),
    aodMuted = Color(0xFF5D6B82),
    backdropAlpha = 0.08f
)

val ParlorEmeraldPalette = HearthPalette(
    isLight = false,
    background = Color(0xFF091511),
    surfaceDeep = Color(0xFF10211B),
    surface = Color(0xFF162E26),
    surfaceElevated = Color(0xFF1E3D32),
    surfaceHighlight = Color(0xFF284F41),
    accent = Color(0xFFD6946E),
    accentBright = Color(0xFFEDB899),
    accentDeep = Color(0xFF975F41),
    hairline = Color(0x52D6946E),
    onAccent = Color(0xFF141D18),
    textPrimary = Color(0xFFF2F3EC),
    textMuted = Color(0xFFB3C4BA),
    statusActive = Color(0xFF88C499),
    statusActiveContainer = Color(0xFF1A3828),
    statusQuiet = Color(0xFF84A9B8),
    statusDanger = Color(0xFFDF7E72),
    dialLight = Color(0xFFF8F4EA),
    dialMid = Color(0xFFECE3D0),
    dialEdge = Color(0xFFD5C4A7),
    dialInk = Color(0xFF172720),
    dialSubInk = Color(0xFF3F594C),
    aodGlow = Color(0xFFDFA07D),
    aodMuted = Color(0xFF635247),
    backdropAlpha = 0.12f
)

val ObsidianAmberPalette = HearthPalette(
    isLight = false,
    background = Color(0xFF0E0F12),
    surfaceDeep = Color(0xFF16181D),
    surface = Color(0xFF1F2229),
    surfaceElevated = Color(0xFF292D36),
    surfaceHighlight = Color(0xFF363B47),
    accent = Color(0xFFE5A446),
    accentBright = Color(0xFFF8C678),
    accentDeep = Color(0xFFA06B22),
    hairline = Color(0x4DE5A446),
    onAccent = Color(0xFF16130E),
    textPrimary = Color(0xFFF5F4F1),
    textMuted = Color(0xFFB3B6BE),
    statusActive = Color(0xFF7FB38A),
    statusActiveContainer = Color(0xFF1E2D22),
    statusQuiet = Color(0xFF889AB8),
    statusDanger = Color(0xFFE27C72),
    dialLight = Color(0xFFF3F3F1),
    dialMid = Color(0xFFE3E4E0),
    dialEdge = Color(0xFFC9CAC4),
    dialInk = Color(0xFF16181D),
    dialSubInk = Color(0xFF4A4E59),
    aodGlow = Color(0xFFEAAD54),
    aodMuted = Color(0xFF6B5A42),
    backdropAlpha = 0.06f
)

val IvoryParchmentPalette = HearthPalette(
    isLight = true,
    background = Color(0xFFF6F0E4),
    surfaceDeep = Color(0xFFEEE5D4),
    surface = Color(0xFFFFFBF3),
    surfaceElevated = Color(0xFFF3E9D8),
    surfaceHighlight = Color(0xFFE4D5BC),
    accent = Color(0xFF8C5D23),
    accentBright = Color(0xFF6D4414),
    accentDeep = Color(0xFFB38444),
    hairline = Color(0x4A8C5D23),
    onAccent = Color(0xFFFFFBF3),
    textPrimary = Color(0xFF241710),
    textMuted = Color(0xFF655344),
    statusActive = Color(0xFF3E6F49),
    statusActiveContainer = Color(0xFFE1EDE2),
    statusQuiet = Color(0xFF49648B),
    statusDanger = Color(0xFFB54A3E),
    dialLight = Color(0xFFFFFDF8),
    dialMid = Color(0xFFF5ECDA),
    dialEdge = Color(0xFFDFCEB0),
    dialInk = Color(0xFF21140E),
    dialSubInk = Color(0xFF5A4331),
    aodGlow = Color(0xFFD9AE60),
    aodMuted = Color(0xFF6B5335),
    backdropAlpha = 0.06f
)

fun paletteFor(theme: AppTheme): HearthPalette = when (theme) {
    AppTheme.HEIRLOOM_WALNUT -> HeirloomWalnutPalette
    AppTheme.MIDNIGHT_BRASS -> MidnightBrassPalette
    AppTheme.PARLOR_EMERALD -> ParlorEmeraldPalette
    AppTheme.OBSIDIAN_AMBER -> ObsidianAmberPalette
    AppTheme.IVORY_PARCHMENT -> IvoryParchmentPalette
}
