package com.example.ui.child

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Construction
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pattern
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AchievementCatalog
import com.example.model.AchievementCategory
import com.example.model.AchievementDefinition
import com.example.model.ChildProfileProjection
import com.example.ui.theme.childThemePaletteFor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Phase 2: Permanent personal achievement collection ("My Discoveries").
 * Previously earned achievements are permanent and never removed because of behavior changes.
 * No leaderboards, no behavior scores, and no competitive comparisons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChildDiscoveriesView(
    profile: ChildProfileProjection,
) {
    val palette = childThemePaletteFor(profile.parsedTheme(), profile.isQuietVisualMode())
    var selectedCategory by remember { mutableStateOf<AchievementCategory?>(null) }
    val dateFormat = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }

    val earnedIds = remember(profile.earnedAchievements, profile.caregiverAwardedAchievements) {
        profile.earnedAchievements.keys + profile.caregiverAwardedAchievements.keys
    }
    val visibleAchievements = remember(selectedCategory) {
        if (selectedCategory == null) AchievementCatalog.ALL
        else AchievementCatalog.ALL.filter { it.category == selectedCategory }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Permanent collection banner
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = palette.accentSoft),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("discoveries_header_card"),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "My Discoveries",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.onAccentSoft,
                        )
                        Surface(
                            color = palette.accent,
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text(
                                text = "${earnedIds.size} of ${AchievementCatalog.ALL.size} collected",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.onBanner,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Text(
                        text = "Every discovery you earn stays in your collection forever. Behavior colors change, but your accomplishments are lasting.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onAccentSoft.copy(alpha = 0.88f),
                    )
                }
            }

            // Category filter chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All") },
                )
                AchievementCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) },
                    )
                }
            }

            // Achievement cards
            visibleAchievements.forEach { def ->
                val isEarned = def.id in earnedIds
                val earnedAtMs = profile.earnedAchievements[def.id]
                val awardedBy = profile.caregiverAwardedAchievements[def.id]

                AchievementCard(
                    def = def,
                    isEarned = isEarned,
                    earnedDateText = earnedAtMs?.takeIf { it > 0L }?.let { dateFormat.format(Date(it)) },
                    awardedByName = awardedBy,
                    accentColor = palette.accent,
                    accentSoft = palette.accentSoft,
                    borderColor = palette.cardBorder,
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun AchievementCard(
    def: AchievementDefinition,
    isEarned: Boolean,
    earnedDateText: String?,
    awardedByName: String?,
    accentColor: androidx.compose.ui.graphics.Color,
    accentSoft: androidx.compose.ui.graphics.Color,
    borderColor: androidx.compose.ui.graphics.Color,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        border = if (isEarned) BorderStroke(1.5.dp, borderColor) else null,
        colors = CardDefaults.cardColors(
            containerColor = if (isEarned) MaterialTheme.colorScheme.surfaceContainerLowest
            else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("achievement_card_${def.id}"),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Surface(
                color = if (isEarned) accentSoft else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = iconForAchievementKey(def.iconKey),
                        contentDescription = def.title,
                        tint = if (isEarned) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = def.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (isEarned) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Earned",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    text = def.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val statusLabel = when {
                    !awardedByName.isNullOrBlank() -> "Awarded by $awardedByName • ${def.category.label}"
                    isEarned && earnedDateText != null -> "Earned $earnedDateText • ${def.category.label}"
                    isEarned -> "Collected • ${def.category.label}"
                    else -> "How to discover: ${def.autoUnlockHint}"
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isEarned) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isEarned) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isEarned) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            }
        }
    }
}

fun iconForAchievementKey(key: String): ImageVector = when (key) {
    "calculate" -> Icons.Rounded.Calculate
    "pattern" -> Icons.Rounded.Pattern
    "school" -> Icons.Rounded.School
    "psychology" -> Icons.Rounded.Psychology
    "construction" -> Icons.Rounded.Construction
    "bolt" -> Icons.Rounded.Bolt
    "public" -> Icons.Rounded.Public
    "lightbulb" -> Icons.Rounded.Lightbulb
    "search" -> Icons.Rounded.Search
    "record_voice_over" -> Icons.Rounded.RecordVoiceOver
    "emoji_events" -> Icons.Rounded.EmojiEvents
    "groups" -> Icons.Rounded.Groups
    else -> Icons.Rounded.AutoAwesome
}
