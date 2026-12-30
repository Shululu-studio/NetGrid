package com.shululutechhub.netgrid.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val NgBackground = Color(0xFF0D1117)
val NgSurface = Color(0xFF161B22)
val NgElevated = Color(0xFF1E242E)
val NgBorder = Color(0xFF28313E)

val NgTextPrimary = Color(0xFFF4F6FA)
val NgTextSecondary = Color(0xFF9CA3AF)
val NgTextMuted = Color(0xFF6B7280)

val NgQualityExcellent = Color(0xFF3B82F6)
val NgQualityGood = Color(0xFF22C55E)
val NgQualityFair = Color(0xFFF59E0B)
val NgQualityWeak = Color(0xFFFB923C)
val NgQualityPoor = Color(0xFFEF4444)
val NgCyanAccent = Color(0xFF22D3EE)

private val NetGridDarkScheme = darkColorScheme(
    primary = NgQualityExcellent,
    onPrimary = Color.White,
    secondary = NgQualityGood,
    onSecondary = Color.Black,
    tertiary = NgQualityFair,
    background = NgBackground,
    onBackground = NgTextPrimary,
    surface = NgSurface,
    onSurface = NgTextPrimary,
    surfaceVariant = NgElevated,
    onSurfaceVariant = NgTextSecondary,
    outline = NgBorder,
    error = NgQualityPoor,
    onError = Color.White
)

private val NetGridTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        color = NgTextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        color = NgTextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        color = NgTextPrimary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        color = NgTextSecondary
    )
)

@Composable
fun NetGridTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = NetGridDarkScheme,
        typography = NetGridTypography,
        content = content
    )
}
