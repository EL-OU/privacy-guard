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
    // Ink (dark backgrounds)
    val Navy950 = Color(0xFF09151A)
    val Navy900 = Color(0xFF0E1C22)
    val Navy800 = Color(0xFF15272E)
    val Navy700 = Color(0xFF1C333B)
    val Navy600 = Color(0xFF26434D)
    // Teal and sand, the realm colours
    val Teal = Color(0xFF4F7F89)
    val TealDeep = Color(0xFF34636C)
    val Sand = Color(0xFFD9D2C7)
    val Ink = Color(0xFF0E1C22)
    // Accents (names kept for compatibility across screens)
    val Blue500 = Color(0xFF7DB4BE)
    val Blue300 = Color(0xFFA9D3DA)
    val Blue700 = Color(0xFF3E6F79)
    val Green400 = Color(0xFF7BD3B4)
    val Green700 = Color(0xFF2F8A6E)
    val Amber = Color(0xFFE8C36A)
    val Orange = Color(0xFFE8935A)
    val Red = Color(0xFFE86A6A)
    val Slate100 = Color(0xFFE8EEF0)
    val Slate400 = Color(0xFF9DB3B9)
    val Slate700 = Color(0xFF35515A)
}

fun RiskLevel.color(): Color = when (this) {
    RiskLevel.LOW -> PgColors.Green400
    RiskLevel.MEDIUM -> PgColors.Amber
    RiskLevel.HIGH -> PgColors.Orange
    RiskLevel.CRITICAL -> PgColors.Red
}

private val DarkScheme = darkColorScheme(
    primary = PgColors.Blue500,
    onPrimary = PgColors.Ink,
    primaryContainer = PgColors.Teal,
    onPrimaryContainer = Color.White,
    secondary = PgColors.Green400,
    onSecondary = PgColors.Ink,
    secondaryContainer = Color(0xFF1F4A44),
    onSecondaryContainer = PgColors.Green400,
    tertiary = PgColors.Sand,
    onTertiary = PgColors.Ink,
    background = PgColors.Navy900,
    onBackground = PgColors.Slate100,
    surface = PgColors.Navy900,
    onSurface = PgColors.Slate100,
    surfaceVariant = PgColors.Navy700,
    onSurfaceVariant = PgColors.Slate400,
    surfaceContainerLowest = PgColors.Navy950,
    surfaceContainerLow = Color(0xFF11222A),
    surfaceContainer = PgColors.Navy800,
    surfaceContainerHigh = PgColors.Navy700,
    surfaceContainerHighest = PgColors.Navy600,
    outline = PgColors.Slate700,
    outlineVariant = PgColors.Navy600,
    error = PgColors.Red,
    onError = PgColors.Ink,
)

private val LightScheme = lightColorScheme(
    primary = PgColors.Blue700,
    onPrimary = Color.White,
    primaryContainer = PgColors.Teal,
    onPrimaryContainer = Color.White,
    secondary = PgColors.Green700,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3EEE4),
    onSecondaryContainer = Color(0xFF0D3B2E),
    tertiary = PgColors.TealDeep,
    background = Color(0xFFF2EEE8),
    onBackground = PgColors.Ink,
    surface = Color(0xFFF2EEE8),
    onSurface = PgColors.Ink,
    surfaceVariant = Color(0xFFE4DED5),
    onSurfaceVariant = Color(0xFF4C5D62),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F4EF),
    surfaceContainer = Color(0xFFEAE4DB),
    surfaceContainerHigh = Color(0xFFE2DBD0),
    surfaceContainerHighest = Color(0xFFD9D2C7),
    outline = Color(0xFF8C9A9E),
    error = Color(0xFFC0392B),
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
