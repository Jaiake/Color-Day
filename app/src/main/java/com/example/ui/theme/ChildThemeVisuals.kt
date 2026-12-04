package com.example.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.AvatarAccessory
import com.example.model.AvatarOutfit
import com.example.model.ChildThemeId
import com.example.ui.ChildAvatarBadge

data class ChildThemePalette(
    val themeId: ChildThemeId,
    val bannerStart: Color,
    val bannerEnd: Color,
    val onBanner: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccentSoft: Color,
    val cardBorder: Color,
    val badgeBg: Color,
    val icon: ImageVector,
)

fun childThemePaletteFor(themeId: ChildThemeId, calmMode: Boolean): ChildThemePalette {
    if (calmMode) {
        return ChildThemePalette(
            themeId = themeId,
            bannerStart = Color(0xFF455A64),
            bannerEnd = Color(0xFF546E7A),
            onBanner = Color(0xFFF5F7F8),
            accent = Color(0xFF546E7A),
            accentSoft = Color(0xFFE8EEF1),
            onAccentSoft = Color(0xFF263238),
            cardBorder = Color(0xFFCFD8DC),
            badgeBg = Color(0xFFECEFF1),
            icon = iconForChildTheme(themeId),
        )
    }

    return when (themeId) {
        ChildThemeId.BLOCK_BUILDER -> ChildThemePalette(
            themeId = themeId,
            bannerStart = Color(0xFF2E7D32),
            bannerEnd = Color(0xFF1565C0),
            onBanner = Color(0xFFFFFFFF),
            accent = Color(0xFF2E7D32),
            accentSoft = Color(0xFFE4F4E6),
            onAccentSoft = Color(0xFF1B431E),
            cardBorder = Color(0xFFA5D6A7),
            badgeBg = Color(0xFFDCEFD8),
            icon = Icons.Rounded.GridView,
        )
        ChildThemeId.MATH_LAB -> ChildThemePalette(
            themeId = themeId,
            bannerStart = Color(0xFF1B4332),
            bannerEnd = Color(0xFF283593),
            onBanner = Color(0xFFF6F9F7),
            accent = Color(0xFF3949AB),
            accentSoft = Color(0xFFE8EAF6),
            onAccentSoft = Color(0xFF1A237E),
            cardBorder = Color(0xFF9FA8DA),
            badgeBg = Color(0xFFDCE2F7),
            icon = Icons.Rounded.Calculate,
        )
        ChildThemeId.SOCCER_ARENA -> ChildThemePalette(
            themeId = themeId,
            bannerStart = Color(0xFF1B5E20),
            bannerEnd = Color(0xFF00695C),
            onBanner = Color(0xFFFFFFFF),
            accent = Color(0xFF00796B),
            accentSoft = Color(0xFFE0F2F1),
            onAccentSoft = Color(0xFF004D40),
            cardBorder = Color(0xFF80CBC4),
            badgeBg = Color(0xFFD5EFEA),
            icon = Icons.Rounded.SportsSoccer,
        )
        ChildThemeId.WORLD_EXPLORER -> ChildThemePalette(
            themeId = themeId,
            bannerStart = Color(0xFF0277BD),
            bannerEnd = Color(0xFF00838F),
            onBanner = Color(0xFFFFFFFF),
            accent = Color(0xFF0277BD),
            accentSoft = Color(0xFFE1F5FE),
            onAccentSoft = Color(0xFF01579B),
            cardBorder = Color(0xFF81D4FA),
            badgeBg = Color(0xFFD6EEF9),
            icon = Icons.Rounded.Public,
        )
        ChildThemeId.SPACE_EXPLORER -> ChildThemePalette(
            themeId = themeId,
            bannerStart = Color(0xFF1A237E),
            bannerEnd = Color(0xFF4A148C),
            onBanner = Color(0xFFF3E5F5),
            accent = Color(0xFF5E35B1),
            accentSoft = Color(0xFFEDE7F6),
            onAccentSoft = Color(0xFF311B92),
            cardBorder = Color(0xFFB39DDB),
            badgeBg = Color(0xFFE1D8F5),
            icon = Icons.Rounded.RocketLaunch,
        )
        ChildThemeId.CLASSIC -> ChildThemePalette(
            themeId = themeId,
            bannerStart = Color(0xFF7B3FA0),
            bannerEnd = Color(0xFFD4528A),
            onBanner = Color(0xFFFFFFFF),
            accent = Color(0xFF7B3FA0),
            accentSoft = Color(0xFFF5E6FA),
            onAccentSoft = Color(0xFF3D1756),
            cardBorder = Color(0xFFD8B4E8),
            badgeBg = Color(0xFFEFDCF7),
            icon = Icons.Rounded.AutoAwesome,
        )
    }
}

fun iconForChildTheme(themeId: ChildThemeId): ImageVector = when (themeId) {
    ChildThemeId.BLOCK_BUILDER -> Icons.Rounded.GridView
    ChildThemeId.MATH_LAB -> Icons.Rounded.Calculate
    ChildThemeId.SOCCER_ARENA -> Icons.Rounded.SportsSoccer
    ChildThemeId.WORLD_EXPLORER -> Icons.Rounded.Public
    ChildThemeId.SPACE_EXPLORER -> Icons.Rounded.RocketLaunch
    ChildThemeId.CLASSIC -> Icons.Rounded.AutoAwesome
}

/**
 * Original procedural Canvas environment backdrop for each of the 6 themes.
 * Automatically simplifies into a calm low-stimulation surface when `calmMode` is true.
 */
@Composable
fun ThemeEnvironmentBackdrop(
    themeId: ChildThemeId,
    calmMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = childThemePaletteFor(themeId, calmMode)
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(palette.bannerStart, palette.bannerEnd),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            )
        )
        if (calmMode) {
            // Minimal, calming subtle horizon line only
            drawLine(
                color = Color.White.copy(alpha = 0.14f),
                start = Offset(0f, size.height * 0.78f),
                end = Offset(size.width, size.height * 0.78f),
                strokeWidth = 2f,
            )
            return@Canvas
        }

        val w = size.width
        val h = size.height
        when (themeId) {
            ChildThemeId.BLOCK_BUILDER -> {
                // Voxel-inspired stepped hills, blocks, and blocky clouds
                val blockSize = (h * 0.16f).coerceIn(18f, 36f)
                // Soft sky pixel clouds
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    topLeft = Offset(w * 0.08f, h * 0.12f),
                    size = Size(blockSize * 2.6f, blockSize * 0.8f),
                    cornerRadius = CornerRadius(4f, 4f),
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.12f),
                    topLeft = Offset(w * 0.66f, h * 0.16f),
                    size = Size(blockSize * 3.1f, blockSize * 0.85f),
                    cornerRadius = CornerRadius(4f, 4f),
                )
                // Stepped voxel terrain along bottom
                val steps = listOf(0.74f, 0.68f, 0.78f, 0.62f, 0.72f, 0.80f, 0.66f, 0.74f)
                val colW = w / steps.size
                steps.forEachIndexed { i, topFrac ->
                    val topY = h * topFrac
                    drawRect(
                        color = Color(0xFF43A047).copy(alpha = 0.35f),
                        topLeft = Offset(i * colW, topY),
                        size = Size(colW + 1f, h - topY),
                    )
                    drawRect(
                        color = Color(0xFF81C784).copy(alpha = 0.45f),
                        topLeft = Offset(i * colW, topY),
                        size = Size(colW + 1f, 7f),
                    )
                }
                // Subtle redstone signal dots
                for (i in 0..4) {
                    drawRect(
                        color = Color(0xFFFF8A80).copy(alpha = 0.42f),
                        topLeft = Offset(w * (0.12f + i * 0.19f), h * 0.86f),
                        size = Size(8f, 8f),
                    )
                }
            }

            ChildThemeId.MATH_LAB -> {
                // Chalkboard geometric grid, concentric circles & golden spiral arcs
                val step = 36f
                var x = 0f
                while (x < w) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(x, 0f),
                        end = Offset(x, h),
                        strokeWidth = 1f,
                    )
                    x += step
                }
                var y = 0f
                while (y < h) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.08f),
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1f,
                    )
                    y += step
                }
                // Geometric compass rings & triangle
                drawCircle(
                    color = Color(0xFFFFF59D).copy(alpha = 0.22f),
                    radius = h * 0.36f,
                    center = Offset(w * 0.86f, h * 0.28f),
                    style = Stroke(width = 2.5f),
                )
                drawCircle(
                    color = Color(0xFF80DEEA).copy(alpha = 0.2f),
                    radius = h * 0.22f,
                    center = Offset(w * 0.86f, h * 0.28f),
                    style = Stroke(width = 2f),
                )
                val tri = Path().apply {
                    moveTo(w * 0.08f, h * 0.86f)
                    lineTo(w * 0.20f, h * 0.56f)
                    lineTo(w * 0.32f, h * 0.86f)
                    close()
                }
                drawPath(tri, color = Color.White.copy(alpha = 0.16f), style = Stroke(width = 2.5f))
            }

            ChildThemeId.SOCCER_ARENA -> {
                // Mow stripes, center pitch circle, penalty box & stadium arc
                val stripeCount = 6
                val stripeW = w / stripeCount
                for (i in 0 until stripeCount step 2) {
                    drawRect(
                        color = Color.White.copy(alpha = 0.06f),
                        topLeft = Offset(i * stripeW, 0f),
                        size = Size(stripeW, h),
                    )
                }
                drawCircle(
                    color = Color.White.copy(alpha = 0.22f),
                    radius = h * 0.36f,
                    center = Offset(w * 0.82f, h * 0.54f),
                    style = Stroke(width = 3f),
                )
                drawLine(
                    color = Color.White.copy(alpha = 0.22f),
                    start = Offset(w * 0.82f, 0f),
                    end = Offset(w * 0.82f, h),
                    strokeWidth = 2.5f,
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.20f),
                    topLeft = Offset(w * 0.03f, h * 0.28f),
                    size = Size(w * 0.18f, h * 0.44f),
                    cornerRadius = CornerRadius(6f, 6f),
                    style = Stroke(width = 2.5f),
                )
            }

            ChildThemeId.WORLD_EXPLORER -> {
                // Latitude/longitude map graticule & stylized continent islands + compass star
                for (i in 1..4) {
                    val yy = h * (i / 5f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.12f),
                        start = Offset(0f, yy),
                        end = Offset(w, yy),
                        strokeWidth = 1.5f,
                    )
                }
                for (i in 1..5) {
                    val xx = w * (i / 6f)
                    drawLine(
                        color = Color.White.copy(alpha = 0.10f),
                        start = Offset(xx, 0f),
                        end = Offset(xx, h),
                        strokeWidth = 1.5f,
                    )
                }
                // Stylized topographic islands
                drawOval(
                    color = Color(0xFFA5D6A7).copy(alpha = 0.24f),
                    topLeft = Offset(w * 0.62f, h * 0.16f),
                    size = Size(w * 0.28f, h * 0.42f),
                )
                drawOval(
                    color = Color(0xFFFFE082).copy(alpha = 0.22f),
                    topLeft = Offset(w * 0.10f, h * 0.52f),
                    size = Size(w * 0.24f, h * 0.34f),
                )
                // Compass rose ring
                drawCircle(
                    color = Color.White.copy(alpha = 0.28f),
                    radius = h * 0.22f,
                    center = Offset(w * 0.86f, h * 0.72f),
                    style = Stroke(width = 2.5f),
                )
            }

            ChildThemeId.SPACE_EXPLORER -> {
                // Starfield, ringed planet & orbital trajectory arc
                val stars = listOf(
                    0.08f to 0.18f, 0.18f to 0.68f, 0.29f to 0.25f, 0.42f to 0.14f,
                    0.54f to 0.72f, 0.64f to 0.22f, 0.76f to 0.82f, 0.91f to 0.20f,
                )
                stars.forEachIndexed { idx, (sx, sy) ->
                    drawCircle(
                        color = Color.White.copy(alpha = if (idx % 2 == 0) 0.55f else 0.30f),
                        radius = if (idx % 3 == 0) 3.5f else 2f,
                        center = Offset(w * sx, h * sy),
                    )
                }
                // Ringed planet
                val planetCenter = Offset(w * 0.84f, h * 0.36f)
                drawCircle(
                    color = Color(0xFFCE93D8).copy(alpha = 0.45f),
                    radius = h * 0.22f,
                    center = planetCenter,
                )
                drawOval(
                    color = Color(0xFFFFF59D).copy(alpha = 0.45f),
                    topLeft = Offset(planetCenter.x - h * 0.38f, planetCenter.y - h * 0.08f),
                    size = Size(h * 0.76f, h * 0.16f),
                    style = Stroke(width = 3f),
                )
            }

            ChildThemeId.CLASSIC -> {
                // Soft warm geometric arcs
                drawCircle(
                    color = Color.White.copy(alpha = 0.12f),
                    radius = h * 0.52f,
                    center = Offset(w * 0.88f, h * 0.20f),
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.09f),
                    radius = h * 0.40f,
                    center = Offset(w * 0.12f, h * 0.85f),
                )
            }
        }
    }
}

/**
 * Enhanced child avatar renderer layering outfit frame ring + base avatar + optional accessory badge.
 */
@Composable
fun PersonalizedChildAvatar(
    avatarId: String,
    outfitId: String,
    accessoryId: String,
    childName: String,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
) {
    val outfit = AvatarOutfit.fromId(outfitId)
    val accessory = AvatarAccessory.fromId(accessoryId)
    val ringColor = when (outfit) {
        AvatarOutfit.CLASSIC -> MaterialTheme.colorScheme.primary
        AvatarOutfit.BUILDER_VEST -> Color(0xFF2E7D32)
        AvatarOutfit.LAB_COAT -> Color(0xFF3949AB)
        AvatarOutfit.SOCCER_JERSEY -> Color(0xFF00897B)
        AvatarOutfit.EXPLORER_JACKET -> Color(0xFFEF6C00)
        AvatarOutfit.SPACE_SUIT -> Color(0xFF5E35B1)
    }

    Box(
        modifier = modifier.size(size + 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(size + 6.dp)
                .clip(CircleShape)
                .background(ringColor.copy(alpha = 0.22f))
                .border(3.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            ChildAvatarBadge(
                avatarId = avatarId,
                childName = childName,
                size = size - 2.dp,
            )
        }

        if (accessory != AvatarAccessory.NONE) {
            val accIcon: ImageVector = when (accessory) {
                AvatarAccessory.GLASSES -> Icons.Rounded.Visibility
                AvatarAccessory.EXPLORER_HAT -> Icons.Rounded.Explore
                AvatarAccessory.CROWN -> Icons.Rounded.Star
                AvatarAccessory.HEADPHONES -> Icons.Rounded.Headphones
                AvatarAccessory.SOCCER_BAND -> Icons.Rounded.SportsSoccer
                AvatarAccessory.MATH_CAP -> Icons.Rounded.School
                AvatarAccessory.SPACE_VISOR -> Icons.Rounded.RocketLaunch
                AvatarAccessory.NONE -> Icons.Rounded.Star
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ringColor,
                shadowElevation = 2.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-1).dp, y = (-1).dp)
                    .size((size.value * 0.40f).coerceIn(22f, 34f).dp),
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(3.dp)) {
                    Icon(
                        imageVector = accIcon,
                        contentDescription = accessory.label,
                        tint = Color.White,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
