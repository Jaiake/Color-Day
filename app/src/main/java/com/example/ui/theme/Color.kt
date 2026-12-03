package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Warm Storybook Light Palette
val WarmCream = Color(0xFFFFFBF5)
val SoftPeachSurface = Color(0xFFFFF3E6)
val CardWarmWhite = Color(0xFFFFFFFF)
val DeepCocoaInk = Color(0xFF2D2430)
val MutedPlumInk = Color(0xFF5F5466)
val SoftWarmOutline = Color(0xFFE7DCE2)

val PrimaryBerry = Color(0xFF6B4FA0)
val OnPrimaryWhite = Color(0xFFFFFFFF)
val PrimaryContainerLilac = Color(0xFFEDE2FF)
val OnPrimaryContainerPlum = Color(0xFF2B1354)

val SecondarySage = Color(0xFF2F7D57)
val OnSecondaryWhite = Color(0xFFFFFFFF)
val SecondaryContainerMint = Color(0xFFD6F4E3)
val OnSecondaryContainerForest = Color(0xFF0E3924)

val TertiaryApricot = Color(0xFFB35C2E)
val TertiaryContainerPeach = Color(0xFFFFE1CE)
val OnTertiaryContainerBrown = Color(0xFF431D08)

val ErrorSoftCoral = Color(0xFFBA3F3F)
val ErrorContainerRose = Color(0xFFFFDAD8)
val OnErrorContainerCrimson = Color(0xFF4A0C0E)

// Cozy Bedtime Dark Palette
val TwilightCanvas = Color(0xFF16141F)
val TwilightSurface = Color(0xFF1F1C2B)
val TwilightSurfaceHigh = Color(0xFF2B273A)
val SoftCloudInk = Color(0xFFF3EDF7)
val MutedLavenderInk = Color(0xFFC7BDD0)
val TwilightOutline = Color(0xFF453E54)

val PrimaryDarkLilac = Color(0xFFD5BEFF)
val OnPrimaryDarkPlum = Color(0xFF391D6E)
val PrimaryContainerDark = Color(0xFF4F3585)
val OnPrimaryContainerLight = Color(0xFFEDE2FF)

val SecondaryDarkMint = Color(0xFF8CD9B0)
val OnSecondaryDarkForest = Color(0xFF0A3822)
val SecondaryContainerDark = Color(0xFF1E573B)
val OnSecondaryContainerLight = Color(0xFFD6F4E3)

val TertiaryDarkPeach = Color(0xFFFFB68D)
val OnTertiaryDarkBrown = Color(0xFF50220A)
val TertiaryContainerDark = Color(0xFF733818)
val OnTertiaryContainerLight = Color(0xFFFFE1CE)

@Immutable
data class ChartBandColors(
    val fill: Color,
    val softFill: Color,
    val border: Color,
    val contentOnFill: Color,
    val contentOnSoft: Color,
)

@Immutable
data class ClipChartPalette(
    val pink: ChartBandColors,
    val purple: ChartBandColors,
    val green: ChartBandColors,
    val yellow: ChartBandColors,
    val red: ChartBandColors,
)

val LightClipChartPalette = ClipChartPalette(
    pink = ChartBandColors(
        fill = Color(0xFFF06292),
        softFill = Color(0xFFFFE4EE),
        border = Color(0xFFD83B73),
        contentOnFill = Color(0xFFFFFFFF),
        contentOnSoft = Color(0xFF7B153D),
    ),
    purple = ChartBandColors(
        fill = Color(0xFF8E63CE),
        softFill = Color(0xFFF0E6FF),
        border = Color(0xFF6A40A8),
        contentOnFill = Color(0xFFFFFFFF),
        contentOnSoft = Color(0xFF3D1D70),
    ),
    green = ChartBandColors(
        fill = Color(0xFF43A56D),
        softFill = Color(0xFFE0F7EA),
        border = Color(0xFF2B7E4F),
        contentOnFill = Color(0xFFFFFFFF),
        contentOnSoft = Color(0xFF144D2D),
    ),
    yellow = ChartBandColors(
        fill = Color(0xFFF4BD2A),
        softFill = Color(0xFFFFF5D1),
        border = Color(0xFFC9910A),
        contentOnFill = Color(0xFF3A2800),
        contentOnSoft = Color(0xFF5E4100),
    ),
    red = ChartBandColors(
        fill = Color(0xFFE5645A),
        softFill = Color(0xFFFFE6E4),
        border = Color(0xFFC04037),
        contentOnFill = Color(0xFFFFFFFF),
        contentOnSoft = Color(0xFF6B1813),
    ),
)

val DarkClipChartPalette = ClipChartPalette(
    pink = ChartBandColors(
        fill = Color(0xFFD84F80),
        softFill = Color(0xFF451E2E),
        border = Color(0xFFFF8AB4),
        contentOnFill = Color(0xFFFFFFFF),
        contentOnSoft = Color(0xFFFFD3E2),
    ),
    purple = ChartBandColors(
        fill = Color(0xFF7B54B8),
        softFill = Color(0xFF32234C),
        border = Color(0xFFC4A7F7),
        contentOnFill = Color(0xFFFFFFFF),
        contentOnSoft = Color(0xFFE9DBFF),
    ),
    green = ChartBandColors(
        fill = Color(0xFF348C5A),
        softFill = Color(0xFF1B3A29),
        border = Color(0xFF7AD6A2),
        contentOnFill = Color(0xFFFFFFFF),
        contentOnSoft = Color(0xFFD2F5E0),
    ),
    yellow = ChartBandColors(
        fill = Color(0xFFD19E1D),
        softFill = Color(0xFF3F3214),
        border = Color(0xFFFFD86B),
        contentOnFill = Color(0xFF231800),
        contentOnSoft = Color(0xFFFFECB3),
    ),
    red = ChartBandColors(
        fill = Color(0xFFC8544B),
        softFill = Color(0xFF44201E),
        border = Color(0xFFFF9A92),
        contentOnFill = Color(0xFFFFFFFF),
        contentOnSoft = Color(0xFFFFD5D2),
    ),
)
