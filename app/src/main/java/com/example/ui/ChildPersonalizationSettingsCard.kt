package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AchievementCatalog
import com.example.model.ChildModuleId
import com.example.model.ChildPersonalizationHelpers
import com.example.model.ChildProfileProjection
import com.example.model.MathDifficulty

/**
 * Caregiver-only personalization controls for the active child profile:
 * - Manage interests & favorite colors
 * - Enable/disable optional activity modules (My Toolbox always remains available)
 * - Configure mathematical difficulty (independent of age/grade)
 * - Award permanent personal achievements
 * - Customize encouragement messages & gentle reminders
 * - Configure sensory preferences (Calm Mode, Reduce Animations, Sound Effects off by default)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChildPersonalizationSettingsCard(
    profile: ChildProfileProjection,
    isMutating: Boolean,
    onSavePersonalization: (
        interests: List<String>,
        favoriteColors: List<String>,
        enabledModules: List<String>,
        mathDifficulty: MathDifficulty,
        calmModeEnabled: Boolean,
        reduceAnimations: Boolean,
        soundEffectsEnabled: Boolean,
        customEncouragements: List<String>,
        reminders: List<String>,
    ) -> Unit,
    onAwardAchievement: (achievementId: String) -> Unit,
) {
    var interests by remember(profile.childProfileId, profile.interests) { mutableStateOf(profile.interests) }
    var customInterestInput by remember { mutableStateOf("") }
    var favoriteColors by remember(profile.childProfileId, profile.favoriteColors) { mutableStateOf(profile.favoriteColors) }
    var enabledModules by remember(profile.childProfileId, profile.enabledModules) {
        mutableStateOf(
            if (profile.enabledModules.isEmpty()) ChildModuleId.DEFAULT_ENABLED
            else (profile.enabledModules + ChildModuleId.MY_TOOLBOX.name).distinct()
        )
    }
    var mathDifficulty by remember(profile.childProfileId, profile.mathDifficulty) {
        mutableStateOf(profile.parsedMathDifficulty())
    }
    var calmModeEnabled by remember(profile.childProfileId, profile.calmModeEnabled) {
        mutableStateOf(profile.calmModeEnabled)
    }
    var reduceAnimations by remember(profile.childProfileId, profile.reduceAnimations) {
        mutableStateOf(profile.reduceAnimations)
    }
    var soundEffectsEnabled by remember(profile.childProfileId, profile.soundEffectsEnabled) {
        mutableStateOf(profile.soundEffectsEnabled)
    }
    var customEncouragements by remember(profile.childProfileId, profile.customEncouragements) {
        mutableStateOf(profile.customEncouragements)
    }
    var newEncouragementText by remember { mutableStateOf("") }
    var reminders by remember(profile.childProfileId, profile.reminders) {
        mutableStateOf(profile.reminders)
    }
    var newReminderText by remember { mutableStateOf("") }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .testTag("caregiver_personalization_settings_card"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "${profile.childName}'s World & Personalization",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = "Personalize modules, math challenge level, sensory comfort, interests, and lasting achievements. Children can independently choose their theme and decorate My World anytime.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // 1. Enabled Modules
            Text("Activity Modules", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ChildModuleId.entries.forEach { module ->
                    val isMandatoryToolbox = module == ChildModuleId.MY_TOOLBOX
                    val checked = isMandatoryToolbox || module.name in enabledModules
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(module.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (isMandatoryToolbox) "Always available for emotional regulation" else module.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = checked,
                            enabled = !isMandatoryToolbox,
                            onCheckedChange = { enable ->
                                enabledModules = if (enable) {
                                    (enabledModules + module.name).distinct()
                                } else {
                                    enabledModules.filter { it != module.name }
                                }
                            },
                            modifier = Modifier.testTag("module_toggle_${module.name.lowercase()}"),
                        )
                    }
                }
            }

            HorizontalDivider()

            // 2. Math Difficulty (independent of age/grade)
            Text("Math Lab Difficulty", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text(
                text = "Configurable independently of age or grade level. Children can also adjust difficulty themselves inside Math Lab.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MathDifficulty.entries.forEach { diff ->
                    FilterChip(
                        selected = mathDifficulty == diff,
                        onClick = { mathDifficulty = diff },
                        label = { Text(diff.label) },
                        modifier = Modifier.testTag("settings_math_diff_${diff.name.lowercase()}"),
                    )
                }
            }

            HorizontalDivider()

            // 3. Sensory & Calm Preferences
            Text("Calm Mode & Sensory Preferences", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Calm Mode", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Simplifies backgrounds, removes decorative motion & reduces clutter",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = calmModeEnabled,
                    onCheckedChange = { calmModeEnabled = it },
                    modifier = Modifier.testTag("settings_calm_mode_switch"),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Reduce decorative animations", style = MaterialTheme.typography.bodyMedium)
                    Text("Keeps theme colors while turning off sparkle motion", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = reduceAnimations, onCheckedChange = { reduceAnimations = it })
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Sound effects", style = MaterialTheme.typography.bodyMedium)
                    Text("Disabled by default for a calm sensory environment", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = soundEffectsEnabled, onCheckedChange = { soundEffectsEnabled = it })
            }

            HorizontalDivider()

            // 4. Interests & Favorite Colors
            Text("Interests & Hobbies", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ChildPersonalizationHelpers.SUGGESTED_INTERESTS.forEach { interest ->
                    val active = interest in interests
                    FilterChip(
                        selected = active,
                        onClick = {
                            interests = if (active) interests - interest
                            else (interests + interest).distinct().take(12)
                        },
                        label = { Text(interest) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = customInterestInput,
                    onValueChange = { if (it.length <= 40) customInterestInput = it },
                    label = { Text("Add Custom Interest") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = {
                        val clean = customInterestInput.trim()
                        if (clean.isNotBlank() && interests.size < 12) {
                            interests = (interests + clean).distinct()
                            customInterestInput = ""
                        }
                    },
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add interest", modifier = Modifier.size(18.dp))
                }
            }

            Text("Favorite Colors", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ChildPersonalizationHelpers.FAVORITE_COLOR_SWATCHES.forEach { (colorName, _) ->
                    val selected = colorName in favoriteColors
                    FilterChip(
                        selected = selected,
                        onClick = {
                            favoriteColors = if (selected) favoriteColors - colorName
                            else (favoriteColors + colorName).distinct().take(6)
                        },
                        label = { Text(colorName) },
                    )
                }
            }

            HorizontalDivider()

            // 5. Custom Encouragement Messages
            Text("Custom Encouragement Messages", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newEncouragementText,
                    onValueChange = { if (it.length <= 120) newEncouragementText = it },
                    label = { Text("Add supportive message") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = {
                        val clean = newEncouragementText.trim()
                        if (clean.isNotBlank() && customEncouragements.size < 15) {
                            customEncouragements = (customEncouragements + clean).distinct()
                            newEncouragementText = ""
                        }
                    },
                ) { Text("Add") }
            }
            if (customEncouragements.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    customEncouragements.forEach { msg ->
                        InputChip(
                            selected = false,
                            onClick = { customEncouragements = customEncouragements - msg },
                            label = { Text(msg) },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
            }

            // 6. Optional Gentle Reminders
            Text("Optional Gentle Reminders", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = newReminderText,
                    onValueChange = { if (it.length <= 80) newReminderText = it },
                    label = { Text("e.g., Drink water after practice") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = {
                        val clean = newReminderText.trim()
                        if (clean.isNotBlank() && reminders.size < 10) {
                            reminders = (reminders + clean).distinct()
                            newReminderText = ""
                        }
                    },
                ) { Text("Add") }
            }
            if (reminders.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    reminders.forEach { rem ->
                        InputChip(
                            selected = false,
                            onClick = { reminders = reminders - rem },
                            label = { Text(rem) },
                            trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp)) },
                        )
                    }
                }
            }

            Button(
                onClick = {
                    onSavePersonalization(
                        interests,
                        favoriteColors,
                        enabledModules,
                        mathDifficulty,
                        calmModeEnabled,
                        reduceAnimations,
                        soundEffectsEnabled,
                        customEncouragements,
                        reminders,
                    )
                },
                enabled = !isMutating,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_personalization_settings_button"),
            ) {
                Text("Save ${profile.childName}'s Personalization")
            }

            HorizontalDivider()

            // 7. Caregiver-Awarded Permanent Achievements
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("Award a Personal Discovery", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Text(
                text = "Celebrate growth, resilience, and kindness. Awarded discoveries are permanent and never removed by behavior changes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val allEarned = profile.earnedAchievements.keys + profile.caregiverAwardedAchievements.keys
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AchievementCatalog.ALL.forEach { ach ->
                    val alreadyEarned = ach.id in allEarned
                    Surface(
                        color = if (alreadyEarned) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ach.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = ach.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            if (alreadyEarned) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Earned",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Earned", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = { onAwardAchievement(ach.id) },
                                    enabled = !isMutating,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("award_achievement_${ach.id}"),
                                ) {
                                    Text("Award")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
