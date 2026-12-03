package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.dp
import com.example.model.ChartColor

enum class AppThemeMode(val label: String) {
    SYSTEM("Follow system"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromRaw(raw: String?): AppThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

private val ColorSurfaceLowLight = androidx.compose.ui.graphics.Color(0xFFFFF8F0)
private val ColorSurfaceHighLight = androidx.compose.ui.graphics.Color(0xFFF8EDE3)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryBerry,
    onPrimary = OnPrimaryWhite,
    primaryContainer = PrimaryContainerLilac,
    onPrimaryContainer = OnPrimaryContainerPlum,
    secondary = SecondarySage,
    onSecondary = OnSecondaryWhite,
    secondaryContainer = SecondaryContainerMint,
    onSecondaryContainer = OnSecondaryContainerForest,
    tertiary = TertiaryApricot,
    onTertiary = OnPrimaryWhite,
    tertiaryContainer = TertiaryContainerPeach,
    onTertiaryContainer = OnTertiaryContainerBrown,
    background = WarmCream,
    onBackground = DeepCocoaInk,
    surface = WarmCream,
    onSurface = DeepCocoaInk,
    surfaceVariant = SoftPeachSurface,
    onSurfaceVariant = MutedPlumInk,
    surfaceContainerLowest = CardWarmWhite,
    surfaceContainerLow = ColorSurfaceLowLight,
    surfaceContainer = SoftPeachSurface,
    surfaceContainerHigh = ColorSurfaceHighLight,
    outline = SoftWarmOutline,
    outlineVariant = SoftWarmOutline,
    error = ErrorSoftCoral,
    onError = OnPrimaryWhite,
    errorContainer = ErrorContainerRose,
    onErrorContainer = OnErrorContainerCrimson,
)

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDarkLilac,
    onPrimary = OnPrimaryDarkPlum,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryDarkMint,
    onSecondary = OnSecondaryDarkForest,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryDarkPeach,
    onTertiary = OnTertiaryDarkBrown,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerLight,
    background = TwilightCanvas,
    onBackground = SoftCloudInk,
    surface = TwilightCanvas,
    onSurface = SoftCloudInk,
    surfaceVariant = TwilightSurface,
    onSurfaceVariant = MutedLavenderInk,
    surfaceContainerLowest = TwilightCanvas,
    surfaceContainerLow = TwilightSurface,
    surfaceContainer = TwilightSurface,
    surfaceContainerHigh = TwilightSurfaceHigh,
    outline = TwilightOutline,
    outlineVariant = TwilightOutline,
    error = androidx.compose.ui.graphics.Color(0xFFFFB4AB),
    onError = androidx.compose.ui.graphics.Color(0xFF690005),
    errorContainer = androidx.compose.ui.graphics.Color(0xFF93000A),
    onErrorContainer = androidx.compose.ui.graphics.Color(0xFFFFDAD6),
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

val LocalClipChartPalette = staticCompositionLocalOf { LightClipChartPalette }

val MaterialTheme.clipChartPalette: ClipChartPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalClipChartPalette.current

fun ClipChartPalette.bandFor(color: ChartColor): ChartBandColors = when (color) {
    ChartColor.PINK -> pink
    ChartColor.PURPLE -> purple
    ChartColor.GREEN -> green
    ChartColor.YELLOW -> yellow
    ChartColor.RED -> red
}

@Composable
fun MyColorDayTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val chartPalette = if (darkTheme) DarkClipChartPalette else LightClipChartPalette

    CompositionLocalProvider(LocalClipChartPalette provides chartPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
