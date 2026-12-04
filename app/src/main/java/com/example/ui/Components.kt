package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.NightShelter
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.SportsSoccer
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wc
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.ChartColor
import com.example.model.ChildAvatar
import com.example.ui.theme.bandFor
import com.example.ui.theme.clipChartPalette
import kotlin.math.cos
import kotlin.math.sin

fun iconForChartColor(color: ChartColor): ImageVector = when (color) {
    ChartColor.PINK -> Icons.Rounded.AutoAwesome
    ChartColor.PURPLE -> Icons.Rounded.ThumbUp
    ChartColor.GREEN -> Icons.Rounded.Eco
    ChartColor.YELLOW -> Icons.Rounded.SelfImprovement
    ChartColor.RED -> Icons.Rounded.VolunteerActivism
}

fun iconForStrategyKey(key: String): ImageVector = when (key) {
    "air" -> Icons.Rounded.Air
    "timer" -> Icons.Rounded.Timer
    "water" -> Icons.Rounded.LocalDrink
    "snack" -> Icons.Rounded.Restaurant
    "bathroom" -> Icons.Rounded.Wc
    "help" -> Icons.Rounded.SupportAgent
    "quiet" -> Icons.Rounded.NightShelter
    "movement" -> Icons.AutoMirrored.Rounded.DirectionsRun
    "mood" -> Icons.Rounded.Mood
    else -> Icons.Rounded.SelfImprovement
}

@Composable
fun ChildAvatarBadge(
    avatarId: String,
    childName: String,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier,
) {
    val avatar = ChildAvatar.fromId(avatarId)
    val palette = MaterialTheme.clipChartPalette
    val borderColor = MaterialTheme.colorScheme.surfaceContainerLowest

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .border(2.5.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        when (avatar) {
            ChildAvatar.STAR -> Image(
                painter = painterResource(id = R.drawable.img_avatar_star_1796325593183),
                contentDescription = "$childName's Sunny Star avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            ChildAvatar.FOX -> Image(
                painter = painterResource(id = R.drawable.img_avatar_fox_1796325593859),
                contentDescription = "$childName's Cozy Fox avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            ChildAvatar.OWL -> Image(
                painter = painterResource(id = R.drawable.img_avatar_owl_1796325595399),
                contentDescription = "$childName's Kind Owl avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            ChildAvatar.SUN -> VectorAvatarCircle(
                bg = palette.yellow.softFill,
                fg = palette.yellow.border,
                icon = Icons.Rounded.WbSunny,
                desc = "$childName's Bright Sun avatar",
                iconSize = size * 0.56f,
            )
            ChildAvatar.HEART -> VectorAvatarCircle(
                bg = palette.pink.softFill,
                fg = palette.pink.fill,
                icon = Icons.Rounded.Favorite,
                desc = "$childName's Warm Heart avatar",
                iconSize = size * 0.56f,
            )
            ChildAvatar.LEAF -> VectorAvatarCircle(
                bg = palette.green.softFill,
                fg = palette.green.fill,
                icon = Icons.Rounded.Eco,
                desc = "$childName's Happy Leaf avatar",
                iconSize = size * 0.56f,
            )
            ChildAvatar.ROBOT -> VectorAvatarCircle(
                bg = Color(0xFFE3F2FD),
                fg = Color(0xFF1565C0),
                icon = androidx.compose.material.icons.Icons.Rounded.SmartToy,
                desc = "$childName's Circuit Bot avatar",
                iconSize = size * 0.56f,
            )
            ChildAvatar.EXPLORER -> VectorAvatarCircle(
                bg = Color(0xFFE0F7FA),
                fg = Color(0xFF00838F),
                icon = androidx.compose.material.icons.Icons.Rounded.Explore,
                desc = "$childName's Compass Scout avatar",
                iconSize = size * 0.56f,
            )
            ChildAvatar.ASTRONAUT -> VectorAvatarCircle(
                bg = Color(0xFFEDE7F6),
                fg = Color(0xFF5E35B1),
                icon = androidx.compose.material.icons.Icons.Rounded.RocketLaunch,
                desc = "$childName's Star Explorer avatar",
                iconSize = size * 0.56f,
            )
            ChildAvatar.SOCCER -> VectorAvatarCircle(
                bg = Color(0xFFE8F5E9),
                fg = Color(0xFF2E7D32),
                icon = androidx.compose.material.icons.Icons.Rounded.SportsSoccer,
                desc = "$childName's Striker avatar",
                iconSize = size * 0.56f,
            )
        }
    }
}

@Composable
private fun VectorAvatarCircle(
    bg: Color,
    fg: Color,
    icon: ImageVector,
    desc: String,
    iconSize: Dp,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = desc,
            tint = fg,
            modifier = Modifier.size(iconSize),
        )
    }
}

/**
 * Gentle non-overwhelming celebration sparkle burst rendered when the child clips upward.
 */
@Composable
fun GentleSparkleOverlay(
    triggerToken: Long,
    modifier: Modifier = Modifier,
) {
    val progress = remember { Animatable(1f) }
    val palette = MaterialTheme.clipChartPalette
    val colors = remember(palette) {
        listOf(
            palette.pink.fill,
            palette.purple.fill,
            palette.green.fill,
            palette.yellow.fill,
        )
    }

    LaunchedEffect(triggerToken) {
        if (triggerToken > 0L) {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1200, easing = LinearEasing),
            )
        }
    }

    if (progress.value < 0.99f) {
        Canvas(modifier = modifier.fillMaxSize()) {
            val p = progress.value
            val alpha = (1f - p).coerceIn(0f, 1f)
            val centerX = size.width / 2f
            val centerY = size.height * 0.35f
            val particleCount = 18
            for (i in 0 until particleCount) {
                val angle = (i.toDouble() / particleCount) * Math.PI * 2.0
                val radius = (size.minDimension * 0.12f) + (size.minDimension * 0.36f * p)
                val x = centerX + (cos(angle) * radius).toFloat()
                val y = centerY + (sin(angle) * radius).toFloat() - (40f * p)
                val dotRadius = (7f + (i % 3) * 3f) * (1f - p * 0.4f)
                drawCircle(
                    color = colors[i % colors.size].copy(alpha = alpha),
                    radius = dotRadius,
                    center = Offset(x, y),
                )
            }
        }
    }
}

/**
 * Accessible 4-digit Parental PIN dialog used for setting a PIN or unlocking Child Mode.
 */
@Composable
fun ParentalPinDialog(
    title: String,
    subtitle: String,
    errorText: String?,
    showBiometricOption: Boolean = false,
    onBiometricClick: (() -> Unit)? = null,
    onPinComplete: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var enteredPin by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(4) { idx ->
                        val filled = idx < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }
                if (!errorText.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = errorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(16.dp))
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("", "0", "DEL"),
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            row.forEach { key ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    when (key) {
                                        "" -> Spacer(Modifier.size(48.dp))
                                        "DEL" -> Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .testTag("pin_key_backspace")
                                                .clickable {
                                                    if (enteredPin.isNotEmpty()) {
                                                        enteredPin = enteredPin.dropLast(1)
                                                    }
                                                },
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                                    contentDescription = "Delete digit",
                                                )
                                            }
                                        }
                                        else -> Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            modifier = Modifier
                                                .size(52.dp)
                                                .testTag("pin_key_$key")
                                                .clickable {
                                                    if (enteredPin.length < 4) {
                                                        val updated = enteredPin + key
                                                        enteredPin = updated
                                                        if (updated.length == 4) {
                                                            onPinComplete(updated)
                                                            enteredPin = ""
                                                        }
                                                    }
                                                },
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = key,
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (showBiometricOption && onBiometricClick != null) {
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = onBiometricClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pin_use_device_auth_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fingerprint,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Use Device Lock / Biometrics")
                    }
                }
            }
        },
        confirmButton = {
            if (enteredPin.length == 4) {
                Button(onClick = {
                    val code = enteredPin
                    enteredPin = ""
                    onPinComplete(code)
                }) {
                    Text("Confirm")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("pin_cancel_button"),
            ) {
                Text("Cancel")
            }
        },
    )
}

@Composable
fun ColorPillBadge(
    color: ChartColor,
    label: String,
    modifier: Modifier = Modifier,
) {
    val band = MaterialTheme.clipChartPalette.bandFor(color)
    Surface(
        color = band.softFill,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Icon(
                imageVector = iconForChartColor(color),
                contentDescription = null,
                tint = band.contentOnSoft,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = band.contentOnSoft,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
