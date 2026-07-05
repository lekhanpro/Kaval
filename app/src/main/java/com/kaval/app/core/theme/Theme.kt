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

private val VioletLightScheme = lightColorScheme(
    primary = Color(0xFF4A3B7A),
    secondary = Color(0xFF2F7D72),
    tertiary = Color(0xFFB66A3C),
    error = KavalColors.Emergency,
    background = Color(0xFFF7F5FB),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFECE7F6),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF211B2F),
    onSurface = Color(0xFF211B2F),
    outline = Color(0xFFDAD1EA)
)

private val VioletDarkScheme = darkColorScheme(
    primary = Color(0xFFB8A8FF),
    secondary = Color(0xFF75C7B8),
    tertiary = Color(0xFFFFB27C),
    error = Color(0xFFFF897D),
    background = Color(0xFF120F1C),
    surface = Color(0xFF1D182A),
    surfaceVariant = Color(0xFF2C243D),
    onPrimary = Color(0xFF1A132B),
    onSecondary = Color(0xFF08201C),
    onBackground = Color(0xFFF1ECFF),
    onSurface = Color(0xFFF1ECFF),
    outline = Color(0xFF4A3C63)
)

private val RoseLightScheme = lightColorScheme(
    primary = Color(0xFF8F3651),
    secondary = Color(0xFF22766F),
    tertiary = Color(0xFF8B6A22),
    error = KavalColors.Emergency,
    background = Color(0xFFFCF6F7),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF5E4E8),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF2D1A20),
    onSurface = Color(0xFF2D1A20),
    outline = Color(0xFFE8C8D0)
)

private val RoseDarkScheme = darkColorScheme(
    primary = Color(0xFFFFA7BE),
    secondary = Color(0xFF77CFC5),
    tertiary = Color(0xFFE4C367),
    error = Color(0xFFFF8A80),
    background = Color(0xFF1B1014),
    surface = Color(0xFF28181E),
    surfaceVariant = Color(0xFF3A222B),
    onPrimary = Color(0xFF35101B),
    onSecondary = Color(0xFF06211E),
    onBackground = Color(0xFFFFEEF3),
    onSurface = Color(0xFFFFEEF3),
    outline = Color(0xFF613846)
)

private val ForestLightScheme = lightColorScheme(
    primary = Color(0xFF1F5B45),
    secondary = Color(0xFF235E7A),
    tertiary = Color(0xFF94642C),
    error = KavalColors.Emergency,
    background = Color(0xFFF4F8F4),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE1ECE4),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF13231B),
    onSurface = Color(0xFF13231B),
    outline = Color(0xFFC9D9CE)
)

private val ForestDarkScheme = darkColorScheme(
    primary = Color(0xFF8FD2AE),
    secondary = Color(0xFF8AC7E5),
    tertiary = Color(0xFFE9B976),
    error = Color(0xFFFF8A80),
    background = Color(0xFF0D1712),
    surface = Color(0xFF15231B),
    surfaceVariant = Color(0xFF203428),
    onPrimary = Color(0xFF062014),
    onSecondary = Color(0xFF071B25),
    onBackground = Color(0xFFEAF7EE),
    onSurface = Color(0xFFEAF7EE),
    outline = Color(0xFF365442)
)

private val MonoLightScheme = lightColorScheme(
    primary = Color(0xFF2D3436),
    secondary = Color(0xFF4F5B62),
    tertiary = Color(0xFF74624C),
    error = Color(0xFFB3261E),
    background = Color(0xFFF7F7F5),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFE8E8E3),
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = Color(0xFF202124),
    onSurface = Color(0xFF202124),
    outline = Color(0xFFD4D4CE)
)

private val MonoDarkScheme = darkColorScheme(
    primary = Color(0xFFE2E2DD),
    secondary = Color(0xFFB9C0C4),
    tertiary = Color(0xFFD6C0A2),
    error = Color(0xFFFF8A80),
    background = Color(0xFF101110),
    surface = Color(0xFF1B1C1A),
    surfaceVariant = Color(0xFF2B2C29),
    onPrimary = Color(0xFF101110),
    onSecondary = Color(0xFF101110),
    onBackground = Color(0xFFF2F2ED),
    onSurface = Color(0xFFF2F2ED),
    outline = Color(0xFF494A46)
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
        settings.visualStyle == "High Contrast" -> HighContrastScheme
        settings.visualStyle == "Deep Violet" -> if (useDark) VioletDarkScheme else VioletLightScheme
        settings.visualStyle == "Rose Safety" -> if (useDark) RoseDarkScheme else RoseLightScheme
        settings.visualStyle == "Forest Green" -> if (useDark) ForestDarkScheme else ForestLightScheme
        settings.visualStyle == "Minimal Mono" -> if (useDark) MonoDarkScheme else MonoLightScheme
        else -> if (useDark) DarkScheme else LightScheme
    }
    MaterialTheme(colorScheme = scheme, typography = KavalTypography, content = content)
}
