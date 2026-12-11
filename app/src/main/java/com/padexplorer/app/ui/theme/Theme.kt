package com.padexplorer.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.padexplorer.app.R

val GoharFontFamily = FontFamily(
    Font(R.font.gohar_medium, FontWeight.Normal),
    Font(R.font.gohar_medium, FontWeight.Medium),
    Font(R.font.gohar_bold, FontWeight.SemiBold),
    Font(R.font.gohar_bold, FontWeight.Bold)
)

// Core Brand Palette
val DeepNavy = Color(0xFF101B2B)
val DeepNavyLight = Color(0xFF1B2B44)
val GoldAccent = Color(0xFFC5A46D)
val GoldAccentDark = Color(0xFF9F7E49)
val LightSurface = Color(0xFFF6F7FB)
val DarkSurface = Color(0xFF0D1420)

private val PadExplorerLightColorScheme = lightColorScheme(
    primary = DeepNavy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E0EE),
    onPrimaryContainer = DeepNavy,
    secondary = GoldAccent,
    onSecondary = DeepNavy,
    secondaryContainer = Color(0xFFF3E7D0),
    onSecondaryContainer = Color(0xFF3A2C12),
    tertiary = Color(0xFF2D5A88),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD5E4F5),
    onTertiaryContainer = Color(0xFF0E2944),
    background = LightSurface,
    onBackground = DeepNavy,
    surface = LightSurface,
    onSurface = DeepNavy,
    surfaceVariant = Color(0xFFE6EAF2),
    onSurfaceVariant = Color(0xFF445063),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF0F3F8),
    surfaceContainer = Color(0xFFEAEFF6),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFD9E0EB),
    outline = Color(0xFF748194),
    outlineVariant = Color(0xFFCBD3DF),
    error = Color(0xFFC62828),
    onError = Color.White,
    errorContainer = Color(0xFFFDEAEA),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val PadExplorerDarkColorScheme = darkColorScheme(
    primary = GoldAccent,
    onPrimary = DeepNavy,
    primaryContainer = Color(0xFF24344D),
    onPrimaryContainer = Color(0xFFF3E7D0),
    secondary = Color(0xFF8AB4E8),
    onSecondary = DarkSurface,
    secondaryContainer = Color(0xFF1D334E),
    onSecondaryContainer = Color(0xFFD5E4F5),
    tertiary = Color(0xFF63C7B2),
    onTertiary = Color(0xFF062922),
    tertiaryContainer = Color(0xFF123F36),
    onTertiaryContainer = Color(0xFFC5F2E7),
    background = DarkSurface,
    onBackground = Color(0xFFE9EEF5),
    surface = DarkSurface,
    onSurface = Color(0xFFE9EEF5),
    surfaceVariant = Color(0xFF182436),
    onSurfaceVariant = Color(0xFFAAB6C8),
    surfaceContainerLowest = Color(0xFF090F18),
    surfaceContainerLow = DeepNavy,
    surfaceContainer = Color(0xFF162235),
    surfaceContainerHigh = Color(0xFF1D2B42),
    surfaceContainerHighest = Color(0xFF25354F),
    outline = Color(0xFF5D6B80),
    outlineVariant = Color(0xFF2A384D),
    error = Color(0xFFEF5350),
    onError = Color(0xFF2B0707),
    errorContainer = Color(0xFF4A1515),
    onErrorContainer = Color(0xFFFFDAD6)
)

@Immutable
data class PadExplorerExtendedColors(
    val accessible: Color,
    val onAccessible: Color,
    val accessibleContainer: Color,
    val readOnly: Color,
    val onReadOnly: Color,
    val readOnlyContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val restricted: Color,
    val onRestricted: Color,
    val restrictedContainer: Color,
    val shizukuConnected: Color,
    val onShizukuConnected: Color,
    val shizukuConnectedContainer: Color,
    val goldAccent: Color,
    val deepNavy: Color
)

private val LightExtendedColors = PadExplorerExtendedColors(
    accessible = Color(0xFF157347),
    onAccessible = Color.White,
    accessibleContainer = Color(0xFFDFF4E8),
    readOnly = Color(0xFF1E5B94),
    onReadOnly = Color.White,
    readOnlyContainer = Color(0xFFDCEAFB),
    warning = Color(0xFFB45309),
    onWarning = Color.White,
    warningContainer = Color(0xFFFEF0D5),
    restricted = Color(0xFFC62828),
    onRestricted = Color.White,
    restrictedContainer = Color(0xFFFDEAEA),
    shizukuConnected = Color(0xFF0D7A6F),
    onShizukuConnected = Color.White,
    shizukuConnectedContainer = Color(0xFFD8F3EF),
    goldAccent = GoldAccent,
    deepNavy = DeepNavy
)

private val DarkExtendedColors = PadExplorerExtendedColors(
    accessible = Color(0xFF4ADE80),
    onAccessible = Color(0xFF052E16),
    accessibleContainer = Color(0xFF123B26),
    readOnly = Color(0xFF7CB8F7),
    onReadOnly = Color(0xFF092340),
    readOnlyContainer = Color(0xFF17314F),
    warning = Color(0xFFFBBF24),
    onWarning = Color(0xFF331D00),
    warningContainer = Color(0xFF3D2A0D),
    restricted = Color(0xFFF87171),
    onRestricted = Color(0xFF3F0909),
    restrictedContainer = Color(0xFF461818),
    shizukuConnected = Color(0xFF34D399),
    onShizukuConnected = Color(0xFF04291E),
    shizukuConnectedContainer = Color(0xFF10382D),
    goldAccent = GoldAccent,
    deepNavy = DeepNavy
)

private val LocalPadExplorerColors = staticCompositionLocalOf { LightExtendedColors }

private val PadExplorerTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 42.sp
    ),
    displayMedium = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp
    ),
    headlineLarge = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 34.sp
    ),
    headlineMedium = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp
    ),
    headlineSmall = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp
    ),
    titleLarge = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    titleSmall = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = GoharFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

object PadExplorerTheme {
    val extendedColors: PadExplorerExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalPadExplorerColors.current
}

@Composable
fun PadExplorerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PadExplorerDarkColorScheme else PadExplorerLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalPadExplorerColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PadExplorerTypography,
            content = content
        )
    }
}
