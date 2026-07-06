package com.kaval.app.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kaval.app.domain.model.AppearanceSettings

data class KavalDesignTokens(
    val name: String,
    val primary: Color,
    val secondary: Color,
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val border: Color,
    val button: Color,
    val buttonText: Color,
    val alert: Color,
    val emergency: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val disabled: Color,
    val icon: Color,
    val navigation: Color,
    val navigationSelected: Color,
    val inputBackground: Color,
    val shadow: Color,
    val radius: Dp,
    val innerRadius: Dp,
    val cardPadding: Dp,
    val contentSpacing: Dp,
    val buttonHeight: Dp,
    val cardElevation: Dp,
    val borderWidth: Dp,
    val isMinimal: Boolean = false,
    val isEmergencyContrast: Boolean = false
)

val LocalKavalTokens = staticCompositionLocalOf { CalmToneTokens }

object KavalThemeTokens {
    val current: KavalDesignTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalKavalTokens.current
}

object KavalColors {
    val Background: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.background
    val BackgroundDark: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.background
    val Surface: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.surface
    val SurfaceDark: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.surface
    val SurfaceSoft: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.surfaceAlt
    val Emergency: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.emergency
    val Warning: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.warning
    val Safe: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.success
    val Trust: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.primary
    val TrustSoft: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.secondary
    val Muted: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.textSecondary
    val MutedDark: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.textSecondary
    val Divider: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.border
    val Text: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.textPrimary
    val TextDark: Color
        @Composable @ReadOnlyComposable get() = KavalThemeTokens.current.textPrimary
}

private val CalmToneTokens = KavalDesignTokens(
    name = "Calm Tone Theme",
    primary = Color(0xFF466D73),
    secondary = Color(0xFF6E8F82),
    background = Color(0xFFF3F7F4),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFE7F0EA),
    textPrimary = Color(0xFF20322E),
    textSecondary = Color(0xFF5F746D),
    border = Color(0xFFCFE0D7),
    button = Color(0xFF466D73),
    buttonText = Color.White,
    alert = Color(0xFFFFF2D8),
    emergency = Color(0xFFC44949),
    success = Color(0xFF287461),
    warning = Color(0xFF9C641F),
    error = Color(0xFFC44949),
    disabled = Color(0xFFAAB9B2),
    icon = Color(0xFF466D73),
    navigation = Color(0xFFFFFFFF),
    navigationSelected = Color(0xFFE0ECE7),
    inputBackground = Color(0xFFFFFFFF),
    shadow = Color(0xFF6E8F82),
    radius = 22.dp,
    innerRadius = 18.dp,
    cardPadding = 18.dp,
    contentSpacing = 12.dp,
    buttonHeight = 54.dp,
    cardElevation = 2.dp,
    borderWidth = 1.dp
)

private val MinimalistTokens = KavalDesignTokens(
    name = "Minimalist Theme",
    primary = Color(0xFF202124),
    secondary = Color(0xFF5A6470),
    background = Color(0xFFFAFAF8),
    surface = Color(0xFFFFFFFF),
    surfaceAlt = Color(0xFFF0F0EC),
    textPrimary = Color(0xFF171717),
    textSecondary = Color(0xFF626262),
    border = Color(0xFFD8D8D2),
    button = Color(0xFF202124),
    buttonText = Color.White,
    alert = Color(0xFFFFF4D6),
    emergency = Color(0xFFB42318),
    success = Color(0xFF247057),
    warning = Color(0xFF986A22),
    error = Color(0xFFB42318),
    disabled = Color(0xFFB9B9B3),
    icon = Color(0xFF343434),
    navigation = Color(0xFFFFFFFF),
    navigationSelected = Color(0xFFECECE7),
    inputBackground = Color(0xFFFFFFFF),
    shadow = Color(0xFF111111),
    radius = 8.dp,
    innerRadius = 6.dp,
    cardPadding = 16.dp,
    contentSpacing = 10.dp,
    buttonHeight = 50.dp,
    cardElevation = 0.dp,
    borderWidth = 1.dp,
    isMinimal = true
)

private val WarmSafetyTokens = KavalDesignTokens(
    name = "Warm Safety Theme",
    primary = Color(0xFF79513D),
    secondary = Color(0xFF7A6E48),
    background = Color(0xFFFFF8EF),
    surface = Color(0xFFFFFCF7),
    surfaceAlt = Color(0xFFF7E8D4),
    textPrimary = Color(0xFF35251D),
    textSecondary = Color(0xFF795F4E),
    border = Color(0xFFE8CFB3),
    button = Color(0xFF79513D),
    buttonText = Color.White,
    alert = Color(0xFFFFE8C2),
    emergency = Color(0xFFC73535),
    success = Color(0xFF43735A),
    warning = Color(0xFFAD681D),
    error = Color(0xFFC73535),
    disabled = Color(0xFFC9B7A7),
    icon = Color(0xFF79513D),
    navigation = Color(0xFFFFFCF7),
    navigationSelected = Color(0xFFF1DEC9),
    inputBackground = Color(0xFFFFFBF5),
    shadow = Color(0xFF9A6A4D),
    radius = 18.dp,
    innerRadius = 14.dp,
    cardPadding = 18.dp,
    contentSpacing = 12.dp,
    buttonHeight = 54.dp,
    cardElevation = 3.dp,
    borderWidth = 1.dp
)

private val DarkProfessionalTokens = KavalDesignTokens(
    name = "Dark Professional Theme",
    primary = Color(0xFF83B7D8),
    secondary = Color(0xFF78C4A8),
    background = Color(0xFF071017),
    surface = Color(0xFF101B24),
    surfaceAlt = Color(0xFF182733),
    textPrimary = Color(0xFFEAF3F7),
    textSecondary = Color(0xFFACC0CA),
    border = Color(0xFF2D4656),
    button = Color(0xFF83B7D8),
    buttonText = Color(0xFF071017),
    alert = Color(0xFF2A2213),
    emergency = Color(0xFFFF5A5F),
    success = Color(0xFF55D19F),
    warning = Color(0xFFFFC15A),
    error = Color(0xFFFF5A5F),
    disabled = Color(0xFF61727B),
    icon = Color(0xFFB9D7E8),
    navigation = Color(0xFF0C1720),
    navigationSelected = Color(0xFF1B3140),
    inputBackground = Color(0xFF101B24),
    shadow = Color.Black,
    radius = 16.dp,
    innerRadius = 12.dp,
    cardPadding = 18.dp,
    contentSpacing = 12.dp,
    buttonHeight = 54.dp,
    cardElevation = 5.dp,
    borderWidth = 1.dp
)

private val HighContrastEmergencyTokens = KavalDesignTokens(
    name = "High-Contrast Emergency Theme",
    primary = Color(0xFFFFFF00),
    secondary = Color(0xFF00E5FF),
    background = Color.Black,
    surface = Color(0xFF101010),
    surfaceAlt = Color(0xFF1C1C1C),
    textPrimary = Color.White,
    textSecondary = Color(0xFFE6E6E6),
    border = Color.White,
    button = Color(0xFFFFFF00),
    buttonText = Color.Black,
    alert = Color(0xFF332500),
    emergency = Color(0xFFFF2D2D),
    success = Color(0xFF00FF85),
    warning = Color(0xFFFFFF00),
    error = Color(0xFFFF2D2D),
    disabled = Color(0xFF7C7C7C),
    icon = Color.White,
    navigation = Color.Black,
    navigationSelected = Color(0xFF2E2E00),
    inputBackground = Color.Black,
    shadow = Color.Black,
    radius = 4.dp,
    innerRadius = 2.dp,
    cardPadding = 18.dp,
    contentSpacing = 12.dp,
    buttonHeight = 58.dp,
    cardElevation = 0.dp,
    borderWidth = 2.dp,
    isEmergencyContrast = true
)

private fun KavalDesignTokens.toColorScheme(isDark: Boolean): ColorScheme {
    return if (isDark || this == DarkProfessionalTokens || this == HighContrastEmergencyTokens) {
        darkColorScheme(
            primary = button,
            secondary = secondary,
            tertiary = warning,
            error = error,
            background = background,
            surface = surface,
            surfaceVariant = surfaceAlt,
            onPrimary = buttonText,
            onSecondary = if (this == HighContrastEmergencyTokens) Color.Black else background,
            onTertiary = if (warning == Color(0xFFFFFF00)) Color.Black else textPrimary,
            onError = Color.White,
            onBackground = textPrimary,
            onSurface = textPrimary,
            onSurfaceVariant = textPrimary,
            outline = border,
            outlineVariant = border.copy(alpha = if (isEmergencyContrast) 1f else 0.55f)
        )
    } else {
        lightColorScheme(
            primary = button,
            secondary = secondary,
            tertiary = warning,
            error = error,
            background = background,
            surface = surface,
            surfaceVariant = surfaceAlt,
            onPrimary = buttonText,
            onSecondary = Color.White,
            onTertiary = textPrimary,
            onError = Color.White,
            onBackground = textPrimary,
            onSurface = textPrimary,
            onSurfaceVariant = textPrimary,
            outline = border,
            outlineVariant = border.copy(alpha = 0.6f)
        )
    }
}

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

private fun themeTokensFor(style: String, mode: String, systemDark: Boolean): KavalDesignTokens {
    val normalizedStyle = when (style) {
        "Calm Blue", "Deep Violet", "Forest Green" -> "Calm Tone Theme"
        "Rose Safety" -> "Warm Safety Theme"
        "Minimal Mono" -> "Minimalist Theme"
        "High Contrast" -> "High-Contrast Emergency Theme"
        else -> style
    }
    if (normalizedStyle == "High-Contrast Emergency Theme") return HighContrastEmergencyTokens
    if (mode == "Dark") return DarkProfessionalTokens
    return when (normalizedStyle) {
        "Minimalist Theme" -> MinimalistTokens
        "Warm Safety Theme" -> WarmSafetyTokens
        "Dark Professional Theme" -> DarkProfessionalTokens
        "High-Contrast Emergency Theme" -> HighContrastEmergencyTokens
        else -> if (mode == "System Default" && systemDark) DarkProfessionalTokens else CalmToneTokens
    }
}

@Composable
fun KavalTheme(
    settings: AppearanceSettings = AppearanceSettings(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val tokens = themeTokensFor(settings.visualStyle, settings.themeMode, systemDark)
    val shapes = Shapes(
        extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(tokens.innerRadius / 2),
        small = androidx.compose.foundation.shape.RoundedCornerShape(tokens.innerRadius),
        medium = androidx.compose.foundation.shape.RoundedCornerShape(tokens.radius),
        large = androidx.compose.foundation.shape.RoundedCornerShape(tokens.radius + 4.dp),
        extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(tokens.radius + 8.dp)
    )
    CompositionLocalProvider(LocalKavalTokens provides tokens) {
        MaterialTheme(
            colorScheme = tokens.toColorScheme(tokens == DarkProfessionalTokens || tokens == HighContrastEmergencyTokens),
            typography = KavalTypography,
            shapes = shapes,
            content = content
        )
    }
}
