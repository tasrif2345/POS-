package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalStrings
import com.example.core.stringsFor

private val PosLightColorScheme = lightColorScheme(
    primary = MediumSlateBlue,
    onPrimary = Color.White,
    primaryContainer = SlateBlueContainerLight,
    onPrimaryContainer = MediumSlateBlueDeep,
    secondary = GraphiteBlack,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceVariant,
    onSecondaryContainer = GraphiteBlack,
    tertiary = AmberWarning,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = AmberWarning,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = CrimsonError,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

private val PosDarkColorScheme = darkColorScheme(
    primary = MediumSlateBlueLight,
    onPrimary = Color(0xFF140D3A),
    primaryContainer = SlateBlueContainerDark,
    onPrimaryContainer = Color(0xFFDDD6FE),
    secondary = Color(0xFFE8EAF2),
    onSecondary = Color(0xFF111318),
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkOnSurface,
    tertiary = Color(0xFFF5B65B),
    onTertiary = Color(0xFF2B1B04),
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = Color(0xFFF5B65B),
    error = Color(0xFFF87171),
    onError = Color(0xFF2D0A0A),
    errorContainer = CrimsonContainerDark,
    onErrorContainer = Color(0xFFFCA5A5),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

private val PosShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun UniversalPosTheme(
    themeMode: String = "SYSTEM",
    language: AppLanguage = AppLanguage.BN,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode.uppercase()) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }
    val colors = if (darkTheme) PosDarkColorScheme else PosLightColorScheme
    val typography = buildPosTypography(language == AppLanguage.BN)
    val strings = stringsFor(language)

    CompositionLocalProvider(LocalStrings provides strings) {
        MaterialTheme(
            colorScheme = colors,
            typography = typography,
            shapes = PosShapes,
            content = content
        )
    }
}
