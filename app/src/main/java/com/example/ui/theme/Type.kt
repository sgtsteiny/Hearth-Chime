package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppFontStyle

val CormorantGaramondFamily = FontFamily(
    Font(R.font.cormorant_garamond, FontWeight.Normal),
    Font(R.font.cormorant_garamond, FontWeight.Medium),
    Font(R.font.cormorant_garamond, FontWeight.SemiBold),
    Font(R.font.cormorant_garamond, FontWeight.Bold)
)

val PlusJakartaSansFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold)
)

val PlayfairDisplayFamily = FontFamily(
    Font(R.font.playfair_display, FontWeight.Normal),
    Font(R.font.playfair_display, FontWeight.Medium),
    Font(R.font.playfair_display, FontWeight.SemiBold),
    Font(R.font.playfair_display, FontWeight.Bold)
)

val LoraFamily = FontFamily(
    Font(R.font.lora, FontWeight.Normal),
    Font(R.font.lora, FontWeight.Medium),
    Font(R.font.lora, FontWeight.SemiBold),
    Font(R.font.lora, FontWeight.Bold)
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono, FontWeight.Bold)
)

fun displayFontFamilyFor(fontStyle: AppFontStyle): FontFamily = when (fontStyle) {
    AppFontStyle.CLASSIC -> CormorantGaramondFamily
    AppFontStyle.SERIF -> PlayfairDisplayFamily
    AppFontStyle.MONOSPACED -> JetBrainsMonoFamily
}

fun bodyFontFamilyFor(fontStyle: AppFontStyle): FontFamily = when (fontStyle) {
    AppFontStyle.CLASSIC -> PlusJakartaSansFamily
    AppFontStyle.SERIF -> LoraFamily
    AppFontStyle.MONOSPACED -> JetBrainsMonoFamily
}

fun dialFontResFor(fontStyle: AppFontStyle): Int = when (fontStyle) {
    AppFontStyle.CLASSIC -> R.font.cormorant_garamond
    AppFontStyle.SERIF -> R.font.playfair_display
    AppFontStyle.MONOSPACED -> R.font.jetbrains_mono
}

fun typographyFor(fontStyle: AppFontStyle): Typography {
    val display = displayFontFamilyFor(fontStyle)
    val body = bodyFontFamilyFor(fontStyle)
    val isMono = fontStyle == AppFontStyle.MONOSPACED

    return Typography(
        displayLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (isMono) 46.sp else 54.sp,
            lineHeight = if (isMono) 54.sp else 60.sp,
            letterSpacing = if (isMono) (-1.0).sp else (-0.5).sp
        ),
        displayMedium = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (isMono) 34.sp else 40.sp,
            lineHeight = if (isMono) 42.sp else 46.sp,
            letterSpacing = if (isMono) (-0.8).sp else (-0.25).sp
        ),
        headlineLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = if (isMono) 26.sp else 32.sp,
            lineHeight = if (isMono) 34.sp else 38.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (isMono) 22.sp else 26.sp,
            lineHeight = if (isMono) 28.sp else 32.sp
        ),
        headlineSmall = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (isMono) 19.sp else 22.sp,
            lineHeight = 28.sp
        ),
        titleLarge = TextStyle(
            fontFamily = display,
            fontWeight = FontWeight.Bold,
            fontSize = if (isMono) 18.sp else 22.sp,
            lineHeight = if (isMono) 24.sp else 28.sp
        ),
        titleMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (isMono) 14.5.sp else 16.sp,
            lineHeight = 22.sp,
            letterSpacing = 0.1.sp
        ),
        titleSmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = if (isMono) 13.sp else 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.1.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = if (isMono) 13.5.sp else 15.sp,
            lineHeight = 22.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = if (isMono) 12.5.sp else 13.5.sp,
            lineHeight = 20.sp
        ),
        bodySmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Normal,
            fontSize = if (isMono) 11.sp else 12.sp,
            lineHeight = 16.sp
        ),
        labelLarge = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (isMono) 12.5.sp else 14.sp,
            lineHeight = 20.sp,
            letterSpacing = 0.15.sp
        ),
        labelMedium = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = if (isMono) 11.sp else 12.sp,
            lineHeight = 16.sp,
            letterSpacing = 0.35.sp
        ),
        labelSmall = TextStyle(
            fontFamily = body,
            fontWeight = FontWeight.Medium,
            fontSize = if (isMono) 10.sp else 11.sp,
            lineHeight = 14.sp,
            letterSpacing = 0.45.sp
        )
    )
}
