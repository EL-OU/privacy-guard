package com.privacyguard.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.privacyguard.app.data.repo.ThemeMode
import com.privacyguard.app.domain.RiskLevel

object PgColors {
    val Navy950 = Color(0xFF060E1C)
    val Navy900 = Color(0xFF0A1628)
    val Navy800 = Color(0xFF111F36)
    val Navy700 = Color(0xFF1A2C4A)
    val Navy600 = Color(0xFF243A5E)
    val Blue500 = Color(0xFF3D8BFF)
    val Blue300 = Color(0xFF8DB9FF)
    val Blue700 = Color(0xFF1F5FCC)
    val Green400 = Color(0xFF2ED3A0)
    val Green700 = Color(0xFF0E8F6A)
    val Amber = Color(0xFFFFB547)
    val Orange = Color(0xFFFF8A3D)
    val Red = Color(0xFFFF5C6C)
    val Slate100 = Color(0xFFE6EDF7)
    val Slate400 = Color(0xFF8A9BB5)
    val Slate700 = Color(0xFF3B4A63)
}

fun RiskLevel.color(): Color = when (this) {
    RiskLevel.LOW -> PgColors.Green400
    RiskLevel.MEDIUM -> PgColors.Amber
    RiskLevel.HIGH -> PgColors.Orange
    RiskLevel.CRITICAL -> PgColors.Red
}

private val DarkScheme = darkColorScheme(
    primary = PgColors.Blue500,
    onPrimary = Color.White,
    primaryContainer = PgColors.Blue700,
    onPrimaryContainer = Color.White,
    secondary = PgColors.Green400,
    onSecondary = PgColors.Navy950,
    secondaryContainer = Color(0xFF0F3B33),
    onSecondaryContainer = PgColors.Green400,
    tertiary = PgColors.Blue300,
    background = PgColors.Navy900,
    onBackground = PgColors.Slate100,
    surface = PgColors.Navy900,
    onSurface = PgColors.Slate100,
    surfaceVariant = PgColors.Navy700,
    onSurfaceVariant = PgColors.Slate400,
    surfaceContainerLowest = PgColors.Navy950,
    surfaceContainerLow = Color(0xFF0D1A2E),
    surfaceContainer = PgColors.Navy800,
    surfaceContainerHigh = PgColors.Navy700,
    surfaceContainerHighest = PgColors.Navy600,
    outline = PgColors.Slate700,
    outlineVariant = PgColors.Navy600,
    error = PgColors.Red,
    onError = Color.White,
)

private val LightScheme = lightColorScheme(
    primary = PgColors.Blue700,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9E6FF),
    onPrimaryContainer = Color(0xFF0B2A5C),
    secondary = PgColors.Green700,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCFF5E8),
    onSecondaryContainer = Color(0xFF053D2D),
    background = Color(0xFFF5F8FC),
    onBackground = Color(0xFF0E1A2B),
    surface = Color(0xFFF5F8FC),
    onSurface = Color(0xFF0E1A2B),
    surfaceVariant = Color(0xFFE3EAF4),
    onSurfaceVariant = Color(0xFF4A5A72),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F4FA),
    surfaceContainer = Color(0xFFE9EFF7),
    surfaceContainerHigh = Color(0xFFE1E8F2),
    surfaceContainerHighest = Color(0xFFD8E0EC),
    outline = Color(0xFF8A99B0),
    error = Color(0xFFD32F45),
)

private val PgTypography = Typography().let { t ->
    t.copy(
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp),
    )
}

val MonoSmall = TextStyle(fontSize = 12.sp, letterSpacing = 0.sp, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)

@Composable
fun PrivacyGuardTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, typography = PgTypography, content = content)
}
