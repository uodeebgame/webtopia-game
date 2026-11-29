package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

fun buildWebtopiaTypography(largeFontMode: Boolean = false): Typography {
    val scaleFactor = if (largeFontMode) 1.15f else 1.0f
    fun scale(size: Float): androidx.compose.ui.unit.TextUnit = (size * scaleFactor).sp

    return Typography(
        displayLarge = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = scale(32f),
            lineHeight = scale(40f),
            letterSpacing = 1.sp
        ),
        displayMedium = TextStyle(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize = scale(24f),
            lineHeight = scale(32f),
            letterSpacing = 0.5.sp
        ),
        headlineMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = scale(21f),
            lineHeight = scale(28f),
            letterSpacing = 0.25.sp
        ),
        titleLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = scale(19f),
            lineHeight = scale(25f),
            letterSpacing = 0.sp
        ),
        titleMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = scale(17f),
            lineHeight = scale(23f),
            letterSpacing = 0.15.sp
        ),
        titleSmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold,
            fontSize = scale(15f),
            lineHeight = scale(20f),
            letterSpacing = 0.1.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = scale(16f),
            lineHeight = scale(23f),
            letterSpacing = 0.25.sp
        ),
        bodyMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = scale(14f),
            lineHeight = scale(20f),
            letterSpacing = 0.2.sp
        ),
        bodySmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Normal,
            fontSize = scale(13f),
            lineHeight = scale(18f),
            letterSpacing = 0.3.sp
        ),
        labelLarge = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = scale(14.5f),
            lineHeight = scale(20f),
            letterSpacing = 0.3.sp
        ),
        labelMedium = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Medium,
            fontSize = scale(13f),
            lineHeight = scale(17f),
            letterSpacing = 0.3.sp
        ),
        labelSmall = TextStyle(
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.Bold,
            fontSize = scale(12f),
            lineHeight = scale(16f),
            letterSpacing = 0.4.sp
        )
    )
}

val Typography = buildWebtopiaTypography(false)
