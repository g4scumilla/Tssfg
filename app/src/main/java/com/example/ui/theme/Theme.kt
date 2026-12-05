package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class KuafiSemanticColors(
    val navyPrimary: Color,
    val navySecondary: Color,
    val accentBlue: Color,
    val incomingGreen: Color,
    val outgoingBlue: Color,
    val missedRed: Color,
    val warningAmber: Color,
    val subtleDivider: Color,
    val cardElevated: Color
)

val LocalKuafiColors = staticCompositionLocalOf {
    KuafiSemanticColors(
        navyPrimary = NavyPrimary,
        navySecondary = NavySecondary,
        accentBlue = AccentBlue,
        incomingGreen = CallGreen,
        outgoingBlue = AccentBlue,
        missedRed = CallRed,
        warningAmber = CallAmber,
        subtleDivider = LightBorder,
        cardElevated = WhiteSurface
    )
}

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = TextLightPrimary,
    primaryContainer = AccentBlueSoft,
    onPrimaryContainer = NavyPrimary,
    secondary = NavySecondary,
    onSecondary = TextLightPrimary,
    secondaryContainer = SoftSlateSurface,
    onSecondaryContainer = TextDarkNavy,
    tertiary = AccentBlue,
    onTertiary = TextLightPrimary,
    tertiaryContainer = AccentBlueSoft,
    onTertiaryContainer = NavyPrimary,
    background = LightBackground,
    onBackground = TextDarkNavy,
    surface = WhiteSurface,
    onSurface = TextDarkNavy,
    surfaceVariant = SoftSlateSurface,
    onSurfaceVariant = TextMutedNavy,
    outline = LightBorder,
    outlineVariant = Color(0xFFE6ECF6),
    error = CallRed,
    onError = TextLightPrimary,
    errorContainer = CallRedContainer,
    onErrorContainer = Color(0xFF991B1B)
)

private val DarkColorScheme = darkColorScheme(
    primary = AccentBlue,
    onPrimary = TextLightPrimary,
    primaryContainer = NavySecondary,
    onPrimaryContainer = TextLightPrimary,
    secondary = NavySecondary,
    onSecondary = TextLightPrimary,
    secondaryContainer = NavySurfaceElevated,
    onSecondaryContainer = TextLightPrimary,
    tertiary = AccentBlue,
    onTertiary = TextLightPrimary,
    tertiaryContainer = AccentBlueDarkContainer,
    onTertiaryContainer = TextLightPrimary,
    background = NavyDeep,
    onBackground = TextLightPrimary,
    surface = NavyPrimary,
    onSurface = TextLightPrimary,
    surfaceVariant = NavySecondary,
    onSurfaceVariant = TextLightSecondary,
    outline = Color(0xFF2B3E63),
    outlineVariant = Color(0xFF1F3050),
    error = Color(0xFFEF5350),
    onError = TextLightPrimary,
    errorContainer = Color(0xFF5C1919),
    onErrorContainer = Color(0xFFFFCDD2)
)

private val KuafiShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KuafiPhoneTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) {
        KuafiSemanticColors(
            navyPrimary = NavyPrimary,
            navySecondary = NavySecondary,
            accentBlue = AccentBlue,
            incomingGreen = Color(0xFF4ADE80),
            outgoingBlue = Color(0xFF60A5FA),
            missedRed = Color(0xFFF87171),
            warningAmber = Color(0xFFFBBF24),
            subtleDivider = Color(0xFF233658),
            cardElevated = NavyPrimary
        )
    } else {
        KuafiSemanticColors(
            navyPrimary = NavyPrimary,
            navySecondary = NavySecondary,
            accentBlue = AccentBlue,
            incomingGreen = CallGreen,
            outgoingBlue = AccentBlue,
            missedRed = CallRed,
            warningAmber = CallAmber,
            subtleDivider = LightBorder,
            cardElevated = WhiteSurface
        )
    }

    CompositionLocalProvider(LocalKuafiColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KuafiTypography,
            shapes = KuafiShapes,
            content = content
        )
    }
}
