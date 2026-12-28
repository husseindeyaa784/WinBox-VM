package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val ColorBorderFill = androidx.compose.ui.graphics.Color(0xFF26344B)

private val WinBoxDarkColorScheme = darkColorScheme(
    primary = WinSky,
    onPrimary = OnSkyDark,
    primaryContainer = WinCobalt,
    onPrimaryContainer = TextPrimary,
    secondary = HyperEmerald,
    onSecondary = OnSkyDark,
    secondaryContainer = HyperEmeraldSoft,
    onSecondaryContainer = HyperEmerald,
    tertiary = StandbyAmber,
    onTertiary = OnSkyDark,
    tertiaryContainer = StandbyAmberSoft,
    onTertiaryContainer = StandbyAmber,
    error = PowerRose,
    onError = TextPrimary,
    errorContainer = PowerRoseSoft,
    onErrorContainer = PowerRose,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = CarbonSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = TerminalBg,
    surfaceContainerLow = CarbonSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = ElevatedSlate,
    surfaceContainerHighest = ColorBorderFill,
    outline = HairlineStrong,
    outlineVariant = HairlineBorder
)

val WinBoxShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun WinBoxTheme(
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = WinBoxDarkColorScheme,
            typography = WinBoxTypography,
            shapes = WinBoxShapes,
            content = content
        )
    }
}
