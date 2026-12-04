package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.LocalAppPreferences
import com.example.model.CaregiverInvitation
import com.example.model.ChartColor
import com.example.model.ChildAvatar
import com.example.model.ChildDeviceMembership
import com.example.model.ChildProfileProjection
import com.example.model.DailyRoutineClock
import com.example.model.Family
import com.example.model.InviteType
import com.example.model.MathDifficulty
import com.example.notifications.NotificationHelper
import com.example.ui.theme.AppThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    family: Family,
    currentUserId: String,
    invitations: List<CaregiverInvitation>,
    localPrefs: LocalAppPreferences,
    isMutating: Boolean,
    onSaveFamilySettings: (
        childName: String,
        childAvatarId: String,
        colorLabels: Map<String, String>,
        customPositiveCategories: List<String>,
        customSupportCategories: List<String>,
        timeZoneId: String,
        autoResetEnabled: Boolean,
        resetHour: Int,
        resetMinute: Int,
        celebrationsEnabled: Boolean,
    ) -> Unit,
    onGenerateInvite: () -> Unit,
    onShareInviteCode: (String) -> Unit,
    onRevokeInvite: (String) -> Unit,
    onRevokeCaregiver: (String) -> Unit,
    onLeaveFamily: () -> Unit,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onSaveParentalPin: (String) -> Unit,
    onSetDeviceAuthForChildExit: (Boolean) -> Unit,
    onUpdateNotificationSettings: (
        enabled: Boolean,
        caregiverUpdate: Boolean,
        positiveMilestone: Boolean,
        checkInEnabled: Boolean,
        checkInHour: Int,
        checkInMinute: Int,
    ) -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit,
    onPermanentlyDeleteFamily: () -> Unit,
    onSignOut: () -> Unit,
    childDevices: List<ChildDeviceMembership> = emptyList(),
    childProfile: ChildProfileProjection? = null,
    isGuestMode: Boolean = false,
    onGenerateChildInvite: (childProfileId: String) -> Unit = {},
    onShareChildInviteCode: (String) -> Unit = {},
    onRenameChildDevice: (deviceUid: String, newNickname: String) -> Unit = { _, _ -> },
    onRevokeChildDevice: (deviceUid: String) -> Unit = {},
    onSaveChildPersonalization: (
        interests: List<String>,
        favoriteColors: List<String>,
        enabledModules: List<String>,
        mathDifficulty: MathDifficulty,
        calmModeEnabled: Boolean,
        reduceAnimations: Boolean,
        soundEffectsEnabled: Boolean,
        customEncouragements: List<String>,
        reminders: List<String>,
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onAwardChildAchievement: (achievementId: String) -> Unit = {},
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val isOwner = family.ownerUid == currentUserId

    // Editable family settings state synced with current family snapshot
    var childName by remember(family.id, family.childName) { mutableStateOf(family.childName) }
    var avatarId by remember(family.id, family.childAvatarId) { mutableStateOf(family.childAvatarId) }
    val colorLabels = remember(family.id, family.colorLabels) {
        mutableStateMapOf<String, String>().apply {
            ChartColor.entries.forEach { put(it.name, family.labelFor(it)) }
        }
    }
    var customPositive by remember(family.id, family.customPositiveCategories) {
        mutableStateOf(family.customPositiveCategories)
    }
    var customSupport by remember(family.id, family.customSupportCategories) {
        mutableStateOf(family.customSupportCategories)
    }
    var newPositiveText by remember { mutableStateOf("") }
    var newSupportText by remember { mutableStateOf("") }
    var timeZoneId by remember(family.id, family.timeZoneId) { mutableStateOf(family.timeZoneId) }
    var autoResetEnabled by remember(family.id, family.autoResetEnabled) { mutableStateOf(family.autoResetEnabled) }
    var resetHour by remember(family.id, family.resetHour) { mutableIntStateOf(family.resetHour.toInt()) }
    var resetMinute by remember(family.id, family.resetMinute) { mutableIntStateOf(family.resetMinute.toInt()) }
    var celebrationsEnabled by remember(family.id, family.celebrationsEnabled) { mutableStateOf(family.celebrationsEnabled) }

    // Dialog states
    var showPinSetupDialog by remember { mutableStateOf(false) }
    var showTimeZoneDialog by remember { mutableStateOf(false) }
    var caregiverToRevoke by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var deleteConfirmText by remember { mutableStateOf("") }

    // Runtime notification permission launcher for Android 13+
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onUpdateNotificationSettings(
                true,
                localPrefs.notifyOnCaregiverUpdate,
                localPrefs.notifyOnPositiveMilestone,
                localPrefs.checkInReminderEnabled,
                localPrefs.checkInHour,
                localPrefs.checkInMinute,
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth()) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
                Text(
                    text = "Customize ${family.childName}'s chart, caregiver sharing, daily routines, and privacy.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // 1. Child Profile & Customizable Color Labels
        item {
            SettingsSectionCard(
                title = "Child Profile & Chart Labels",
                icon = Icons.Rounded.Palette,
            ) {
                OutlinedTextField(
                    value = childName,
                    onValueChange = { if (it.length <= 40) childName = it },
                    label = { Text("Child's Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_child_name_input"),
                )

                Text("Clip Avatar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ChildAvatar.entries) { avatar ->
                        val selected = avatar.id == avatarId
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(16.dp),
                                )
                                .clickable { avatarId = avatar.id }
                                .padding(8.dp),
                        ) {
                            ChildAvatarBadge(avatarId = avatar.id, childName = childName.ifBlank { "Child" }, size = 48.dp)
                            Spacer(Modifier.height(4.dp))
                            Text(avatar.label, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Customize Color Labels (order stays Pink → Red)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                ChartColor.ORDERED_TOP_TO_BOTTOM.forEach { color ->
                    OutlinedTextField(
                        value = colorLabels[color.name] ?: color.defaultLabel,
                        onValueChange = { if (it.length <= 40) colorLabels[color.name] = it },
                        label = { Text("${color.shortName} label") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("label_input_${color.name.lowercase()}"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Gentle upward celebrations", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Soft sparkle animation when moving upward in Child View",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = celebrationsEnabled,
                        onCheckedChange = { celebrationsEnabled = it },
                    )
                }
            }
        }

        // 2. Custom Behavior Categories
        item {
            SettingsSectionCard(
                title = "Custom Behavior Categories",
                icon = Icons.Rounded.Add,
            ) {
                Text(
                    "Add family-specific positive or support-needed reasons (categories never auto-penalize).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newPositiveText,
                        onValueChange = { if (it.length <= 60) newPositiveText = it },
                        label = { Text("Add Positive Category") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("custom_positive_input"),
                    )
                    FilledTonalButton(
                        onClick = {
                            val clean = newPositiveText.trim()
                            if (clean.isNotBlank() && customPositive.size < 20) {
                                customPositive = (customPositive + clean).distinct()
                                newPositiveText = ""
                            }
                        },
                        modifier = Modifier.testTag("add_custom_positive_button"),
                    ) { Text("Add") }
                }
                if (customPositive.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        customPositive.forEach { cat ->
                            InputChip(
                                selected = false,
                                onClick = { customPositive = customPositive - cat },
                                label = { Text(cat) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove $cat", Modifier.size(16.dp)) },
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newSupportText,
                        onValueChange = { if (it.length <= 60) newSupportText = it },
                        label = { Text("Add Support-Needed Category") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("custom_support_input"),
                    )
                    FilledTonalButton(
                        onClick = {
                            val clean = newSupportText.trim()
                            if (clean.isNotBlank() && customSupport.size < 20) {
                                customSupport = (customSupport + clean).distinct()
                                newSupportText = ""
                            }
                        },
                        modifier = Modifier.testTag("add_custom_support_button"),
                    ) { Text("Add") }
                }
                if (customSupport.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        customSupport.forEach { cat ->
                            InputChip(
                                selected = false,
                                onClick = { customSupport = customSupport - cat },
                                label = { Text(cat) },
                                trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove $cat", Modifier.size(16.dp)) },
                            )
                        }
                    }
                }
            }
        }

        // 3. Daily Routines & Timezone + Save Family Button
        item {
            SettingsSectionCard(
                title = "Daily Routine & Reset",
                icon = Icons.Rounded.Schedule,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Automatic daily reset to Green", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Starts each new day fresh while keeping all past history intact",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = autoResetEnabled,
                        onCheckedChange = { autoResetEnabled = it },
                        modifier = Modifier.testTag("auto_reset_switch"),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Reset time: ${DailyRoutineClock.formatResetTime(resetHour, resetMinute)}", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { resetHour = (resetHour + 23) % 24 }) { Text("-1h") }
                        OutlinedButton(onClick = { resetHour = (resetHour + 1) % 24 }) { Text("+1h") }
                    }
                }

                OutlinedButton(
                    onClick = { showTimeZoneDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Family Time Zone: $timeZoneId")
                }

                Button(
                    onClick = {
                        onSaveFamilySettings(
                            childName,
                            avatarId,
                            colorLabels.toMap(),
                            customPositive,
                            customSupport,
                            timeZoneId,
                            autoResetEnabled,
                            resetHour,
                            resetMinute,
                            celebrationsEnabled,
                        )
                    },
                    enabled = !isMutating,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_family_settings_button"),
                ) {
                    Text("Save & Sync Family Settings")
                }
            }
        }

        // 4. Shared Caregivers & Invitations
        item {
            SettingsSectionCard(
                title = "Shared Caregivers & Invitations",
                icon = Icons.Rounded.GroupAdd,
            ) {
                Text("Authorized Caregivers (${family.memberUids.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                family.memberUids.forEach { memberUid ->
                    val name = family.memberNames[memberUid] ?: "Caregiver"
                    val isMemberOwner = memberUid == family.ownerUid
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            Text(
                                text = if (memberUid == currentUserId) "$name (You)" else name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = if (isMemberOwner) "Family Owner" else "Authorized Caregiver",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isOwner && !isMemberOwner) {
                            IconButton(
                                onClick = { caregiverToRevoke = memberUid to name },
                                modifier = Modifier.testTag("revoke_caregiver_$memberUid"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonRemove,
                                    contentDescription = "Revoke access for $name",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }

                if (isOwner) {
                    HorizontalDivider()
                    Button(
                        onClick = onGenerateInvite,
                        enabled = !isMutating,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_invite_button"),
                    ) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Generate Single-Use Invite (48h)")
                    }

                    val pendingInvites = invitations.filter {
                        it.familyId == family.id &&
                            it.parsedInviteType() == InviteType.CAREGIVER &&
                            it.status == "PENDING"
                    }
                    if (pendingInvites.isNotEmpty()) {
                        Text("Active Pending Invitations", style = MaterialTheme.typography.titleSmall)
                        pendingInvites.forEach { inv ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column {
                                        Text(
                                            text = inv.code,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.ExtraBold,
                                        )
                                        Text(
                                            text = "Caregiver invite • Single-use • 48h",
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    }
                                    Row {
                                        IconButton(onClick = {
                                            clipboard.setText(AnnotatedString(inv.code))
                                        }) {
                                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy invite code")
                                        }
                                        IconButton(onClick = { onShareInviteCode(inv.code) }) {
                                            Icon(Icons.Rounded.Share, contentDescription = "Share invite code")
                                        }
                                        IconButton(onClick = { onRevokeInvite(inv.code) }) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Revoke invite",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = onLeaveFamily,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Leave Shared Family")
                    }
                }
            }
        }

        // 4B. Child Devices (available to BOTH authorized caregivers)
        item {
            ChildDevicesSettingsCard(
                family = family,
                invitations = invitations,
                childDevices = childDevices,
                isMutating = isMutating,
                onGenerateChildInvite = onGenerateChildInvite,
                onShareChildInviteCode = onShareChildInviteCode,
                onCancelInvite = onRevokeInvite,
                onRenameChildDevice = onRenameChildDevice,
                onRevokeChildDevice = onRevokeChildDevice,
            )
        }

        // 4C. Child Experience & Personalization (profile-specific, independent of behavior color)
        item {
            val effectiveChildProfile = childProfile ?: ChildProfileProjection(
                familyId = family.id,
                childName = family.childName,
                childAvatarId = family.childAvatarId,
                currentColor = family.currentColor,
                colorLabels = family.colorLabels,
                currentDayKey = family.currentDayKey,
                celebrationsEnabled = family.celebrationsEnabled,
            )
            ChildPersonalizationSettingsCard(
                profile = effectiveChildProfile,
                isMutating = isMutating,
                onSavePersonalization = onSaveChildPersonalization,
                onAwardAchievement = onAwardChildAchievement,
            )
        }

        // 5. Child Mode Protection
        item {
            SettingsSectionCard(
                title = "Child Mode Protection",
                icon = Icons.Rounded.Lock,
            ) {
                Text(
                    text = if (localPrefs.hasParentalPin) "Parental PIN is set (salted PBKDF2-HMAC-SHA256)."
                    else "No Parental PIN set yet. Set a 4-digit PIN to keep Parent Mode locked.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(
                    onClick = { showPinSetupDialog = true },
                    modifier = Modifier.fillMaxWidth().testTag("setup_parental_pin_button"),
                ) {
                    Text(if (localPrefs.hasParentalPin) "Change Parental PIN" else "Set 4-Digit Parental PIN")
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Allow Device Lock / Biometrics", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Unlock Parent Mode using fingerprint, face, or device PIN",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = localPrefs.deviceAuthForChildExit,
                        onCheckedChange = onSetDeviceAuthForChildExit,
                    )
                }
            }
        }

        // 6. Notifications (Privacy-first lock-screen safe)
        item {
            SettingsSectionCard(
                title = "Caregiver Notifications",
                icon = Icons.Rounded.Notifications,
            ) {
                Text(
                    "Sensitive child details stay hidden on the lock screen by default.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Enable Caregiver Notifications", style = MaterialTheme.typography.titleSmall)
                    Switch(
                        checked = localPrefs.notificationsEnabled,
                        onCheckedChange = { wantEnabled ->
                            if (wantEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !NotificationHelper.hasNotificationPermission(context)
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onUpdateNotificationSettings(
                                    wantEnabled,
                                    localPrefs.notifyOnCaregiverUpdate,
                                    localPrefs.notifyOnPositiveMilestone,
                                    localPrefs.checkInReminderEnabled,
                                    localPrefs.checkInHour,
                                    localPrefs.checkInMinute,
                                )
                            }
                        },
                        modifier = Modifier.testTag("notifications_master_switch"),
                    )
                }

                if (localPrefs.notificationsEnabled) {
                    NotificationToggleRow(
                        label = "Another caregiver updates the chart",
                        checked = localPrefs.notifyOnCaregiverUpdate,
                        onCheckedChange = {
                            onUpdateNotificationSettings(
                                true, it, localPrefs.notifyOnPositiveMilestone,
                                localPrefs.checkInReminderEnabled, localPrefs.checkInHour, localPrefs.checkInMinute,
                            )
                        },
                    )
                    NotificationToggleRow(
                        label = "Positive milestones & recovery moments",
                        checked = localPrefs.notifyOnPositiveMilestone,
                        onCheckedChange = {
                            onUpdateNotificationSettings(
                                true, localPrefs.notifyOnCaregiverUpdate, it,
                                localPrefs.checkInReminderEnabled, localPrefs.checkInHour, localPrefs.checkInMinute,
                            )
                        },
                    )
                    NotificationToggleRow(
                        label = "Daily family check-in (${DailyRoutineClock.formatResetTime(localPrefs.checkInHour, localPrefs.checkInMinute)})",
                        checked = localPrefs.checkInReminderEnabled,
                        onCheckedChange = {
                            onUpdateNotificationSettings(
                                true, localPrefs.notifyOnCaregiverUpdate, localPrefs.notifyOnPositiveMilestone,
                                it, localPrefs.checkInHour, localPrefs.checkInMinute,
                            )
                        },
                    )
                }
            }
        }

        // 7. Appearance
        item {
            SettingsSectionCard(
                title = "Appearance",
                icon = Icons.Rounded.Palette,
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    AppThemeMode.entries.forEachIndexed { idx, mode ->
                        SegmentedButton(
                            selected = localPrefs.themeMode == mode,
                            onClick = { onSetThemeMode(mode) },
                            shape = SegmentedButtonDefaults.itemShape(idx, AppThemeMode.entries.size),
                        ) {
                            Text(
                                when (mode) {
                                    AppThemeMode.SYSTEM -> "Auto"
                                    AppThemeMode.LIGHT -> "Light"
                                    AppThemeMode.DARK -> "Dark"
                                }
                            )
                        }
                    }
                }
            }
        }

        // 8. Privacy, Data Export & Permanent Deletion
        item {
            SettingsSectionCard(
                title = "Privacy & Family Data",
                icon = Icons.Rounded.Shield,
            ) {
                Text(
                    "My Color Day contains no ads, no third-party behavioral analytics, no public profiles, and no location tracking.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = onExportCsv,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export CSV")
                    }
                    OutlinedButton(
                        onClick = onExportJson,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export JSON")
                    }
                }

                if (isOwner) {
                    OutlinedButton(
                        onClick = {
                            deleteConfirmText = ""
                            showDeleteConfirmDialog = true
                        },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth().testTag("delete_family_data_button"),
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Permanently Delete All Family Data")
                    }
                }

                HorizontalDivider()

                FilledTonalButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().testTag("settings_sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isGuestMode) "Exit Guest Mode & Sign In" else "Sign Out")
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    // Dialogs
    if (showPinSetupDialog) {
        ParentalPinDialog(
            title = "Set Parental PIN",
            subtitle = "Choose a 4-digit PIN to protect Parent Mode when handing the device to ${family.childName}.",
            errorText = null,
            onPinComplete = { newPin ->
                showPinSetupDialog = false
                onSaveParentalPin(newPin)
            },
            onDismiss = { showPinSetupDialog = false },
        )
    }

    if (showTimeZoneDialog) {
        AlertDialog(
            onDismissRequest = { showTimeZoneDialog = false },
            title = { Text("Select Family Time Zone") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    DailyRoutineClock.COMMON_TIME_ZONES.forEach { (id, label) ->
                        TextButton(
                            onClick = {
                                timeZoneId = id
                                showTimeZoneDialog = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = if (id == timeZoneId) "✓ $label" else label,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTimeZoneDialog = false }) { Text("Close") }
            },
        )
    }

    val revokeTarget = caregiverToRevoke
    if (revokeTarget != null) {
        AlertDialog(
            onDismissRequest = { caregiverToRevoke = null },
            title = { Text("Revoke Caregiver Access?") },
            text = {
                Text("${revokeTarget.second} will immediately lose access to ${family.childName}'s chart and history.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        caregiverToRevoke = null
                        onRevokeCaregiver(revokeTarget.first)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Revoke Access")
                }
            },
            dismissButton = {
                TextButton(onClick = { caregiverToRevoke = null }) { Text("Cancel") }
            },
        )
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Permanently Delete Family Data?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("This will permanently erase ${family.childName}'s chart, all recorded history, and active invitations for all caregivers. This cannot be undone.")
                    OutlinedTextField(
                        value = deleteConfirmText,
                        onValueChange = { deleteConfirmText = it },
                        label = { Text("Type DELETE to confirm") },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirmDialog = false
                        onPermanentlyDeleteFamily()
                    },
                    enabled = deleteConfirmText.trim().equals("DELETE", ignoreCase = true),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Delete Forever")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            content()
        }
    }
}

@Composable
private fun NotificationToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
