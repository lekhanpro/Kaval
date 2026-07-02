package com.kaval.app.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kaval.app.domain.model.AppearanceSettings

object KavalColors {
    val Background = Color(0xFFF4F7FA)
    val BackgroundDark = Color(0xFF08131E)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceDark = Color(0xFF101C28)
    val SurfaceSoft = Color(0xFFEAF1F7)
    val Emergency = Color(0xFFC94040)
    val Warning = Color(0xFFC8792F)
    val Safe = Color(0xFF147C72)
    val Trust = Color(0xFF153A5B)
    val TrustSoft = Color(0xFF2C5E86)
    val Muted = Color(0xFF6B7A88)
    val MutedDark = Color(0xFFB6C2CD)
    val Divider = Color(0xFFDDE6EE)
    val Text = Color(0xFF14202B)
    val TextDark = Color(0xFFEAF2F8)
}

private val DarkScheme = darkColorScheme(
    primary = KavalColors.Trust,
    secondary = KavalColors.Safe,
    tertiary = KavalColors.Warning,
    error = KavalColors.Emergency,
    background = KavalColors.BackgroundDark,
    surface = KavalColors.SurfaceDark,
    surfaceVariant = Color(0xFF152838),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color(0xFF111827),
    onBackground = KavalColors.TextDark,
    onSurface = KavalColors.TextDark,
    outline = Color(0xFF314A5F)
)

private val LightScheme = lightColorScheme(
    primary = KavalColors.Trust,
    secondary = KavalColors.Safe,
    tertiary = KavalColors.Warning,
    error = KavalColors.Emergency,
    background = KavalColors.Background,
    surface = KavalColors.Surface,
    surfaceVariant = KavalColors.SurfaceSoft,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = Color(0xFF212121),
    onBackground = KavalColors.Text,
    onSurface = KavalColors.Text,
    outline = KavalColors.Divider
)

private val HighContrastScheme = darkColorScheme(
    primary = Color(0xFF7CC7FF),
    secondary = Color(0xFF32D583),
    tertiary = Color(0xFFFFC24A),
    error = Color(0xFFFF453A),
    background = Color.Black,
    surface = Color(0xFF101010),
    onPrimary = Color.Black,
    onSecondary = Color.Black,
    onTertiary = Color.Black,
    onBackground = Color.White,
    onSurface = Color.White
)

private val KavalTypography = Typography(
    displaySmall = TextStyle(fontSize = 34.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold),
    headlineMedium = TextStyle(fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.SemiBold),
    headlineSmall = TextStyle(fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.SemiBold),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun KavalTheme(
    settings: AppearanceSettings = AppearanceSettings(),
    content: @Composable () -> Unit
) {
    val useDark = when (settings.themeMode) {
        "Light" -> false
        "System Default" -> isSystemInDarkTheme()
        else -> true
    }
    val scheme: ColorScheme = when {
        settings.themeMode == "Emergency High Contrast" || settings.visualStyle == "High Contrast" -> HighContrastScheme
        settings.themeMode == "Light" -> LightScheme
        settings.themeMode == "Dark" -> DarkScheme
        else -> if (useDark) DarkScheme else LightScheme
    }
    MaterialTheme(colorScheme = scheme, typography = KavalTypography, content = content)
}
