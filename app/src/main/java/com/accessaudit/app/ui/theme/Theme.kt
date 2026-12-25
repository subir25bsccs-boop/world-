package com.accessaudit.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val NavyBg = Color(0xFF071120)
val NavyCard = Color(0xFF102038)
val NavyElevated = Color(0xFF172C4D)
val NavyBorder = Color(0xFF243B61)
val RoyalBlue = Color(0xFF1D4ED8)
val CyanAccent = Color(0xFF22D3EE)
val TextLight = Color(0xFFF8FAFC)
val TextMuted = Color(0xFF9FB3D1)

val SeverityCritical = Color(0xFFEF4444)
val SeveritySerious = Color(0xFFF97316)
val SeverityModerate = Color(0xFFFACC15)
val SeverityMinor = Color(0xFF38BDF8)
val PassGreen = Color(0xFF4ADE80)

private val DarkColors = darkColorScheme(
    primary = CyanAccent,
    onPrimary = NavyBg,
    secondary = RoyalBlue,
    onSecondary = Color.White,
    background = NavyBg,
    onBackground = TextLight,
    surface = NavyCard,
    onSurface = TextLight,
    surfaceVariant = NavyElevated,
    onSurfaceVariant = TextMuted,
    outline = NavyBorder,
    error = SeverityCritical,
    onError = Color.White,
)

private val LightColors = lightColorScheme(
    primary = RoyalBlue,
    onPrimary = Color.White,
    secondary = Color(0xFF0B1F3A),
    onSecondary = Color.White,
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0A1628),
    surface = Color.White,
    onSurface = Color(0xFF0A1628),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = Color(0xFFB91C1C),
    onError = Color.White,
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.ExtraBold),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
)

@Composable
fun AccessAuditTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}

fun severityColor(severity: String): Color = when (severity.lowercase()) {
    "critical" -> SeverityCritical
    "serious" -> SeveritySerious
    "moderate" -> SeverityModerate
    "minor" -> SeverityMinor
    else -> TextMuted
}

fun scoreColor(score: Int?): Color = when {
    score == null -> TextMuted
    score >= 85 -> PassGreen
    score >= 65 -> SeverityModerate
    score >= 45 -> SeveritySerious
    else -> SeverityCritical
}
