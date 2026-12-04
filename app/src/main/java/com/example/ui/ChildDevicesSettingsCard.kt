package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.CaregiverInvitation
import com.example.model.ChildDeviceMembership
import com.example.model.DEFAULT_CHILD_PROFILE_ID
import com.example.model.Family
import com.example.model.InviteType
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Caregiver "Child Devices" management card inside Settings.
 * Allows ANY authorized caregiver in the family to:
 * - Select the child profile for pairing
 * - Generate 8-character single-use 15-minute child pairing codes
 * - View code + exact expiration time and cancel pending child invitations
 * - View all paired child devices (nickname, child profile, pairing date, last sync, status)
 * - Rename or remotely revoke connected child devices without deleting child history/profile.
 */
@Composable
fun ChildDevicesSettingsCard(
    family: Family,
    invitations: List<CaregiverInvitation>,
    childDevices: List<ChildDeviceMembership>,
    isMutating: Boolean,
    onGenerateChildInvite: (childProfileId: String) -> Unit,
    onShareChildInviteCode: (String) -> Unit,
    onCancelInvite: (String) -> Unit,
    onRenameChildDevice: (deviceUid: String, newNickname: String) -> Unit,
    onRevokeChildDevice: (deviceUid: String) -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val dateTimeFormatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
    val timeFormatter = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    var selectedProfileId by remember { mutableStateOf(DEFAULT_CHILD_PROFILE_ID) }
    var deviceToRename by remember { mutableStateOf<ChildDeviceMembership?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deviceToRevoke by remember { mutableStateOf<ChildDeviceMembership?>(null) }

    val pendingChildInvites = invitations.filter {
        it.familyId == family.id &&
            it.parsedInviteType() == InviteType.CHILD_DEVICE &&
            it.status == "PENDING"
    }

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        modifier = Modifier
            .widthIn(max = 600.dp)
            .fillMaxWidth()
            .testTag("child_devices_section_card"),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.DevicesOther,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = "Child Devices",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = "Pair a dedicated tablet or phone for ${family.childName} with a single-use 15-minute code. Child devices only see the child-friendly chart and calming tools—never private caregiver notes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // Child Profile Selector
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Profile:",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                FilterChip(
                    selected = selectedProfileId == DEFAULT_CHILD_PROFILE_ID,
                    onClick = { selectedProfileId = DEFAULT_CHILD_PROFILE_ID },
                    label = { Text("${family.childName} (Primary)") },
                    modifier = Modifier.testTag("child_profile_selector_primary"),
                )
            }

            Button(
                onClick = { onGenerateChildInvite(selectedProfileId) },
                enabled = !isMutating,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("generate_child_invite_button"),
            ) {
                Icon(Icons.Rounded.DevicesOther, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Generate Child Pairing Code (15m)")
            }

            if (pendingChildInvites.isNotEmpty()) {
                Text(
                    text = "Pending Child Pairing Codes",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                pendingChildInvites.forEach { inv ->
                    val expiresMs = inv.expiresAt?.toDate()?.time ?: 0L
                    val isExpired = expiresMs in 1..System.currentTimeMillis()
                    val expText = inv.expiresAt?.toDate()?.let { timeFormatter.format(it) } ?: "15 min"
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = inv.code,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                )
                                Text(
                                    text = if (isExpired) {
                                        "Expired • Cancel or generate a new code"
                                    } else {
                                        "For ${inv.familyChildName} • Single-use • Expires at $expText"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            Row {
                                IconButton(onClick = { clipboard.setText(AnnotatedString(inv.code)) }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy child pairing code")
                                }
                                IconButton(onClick = { onShareChildInviteCode(inv.code) }) {
                                    Icon(Icons.Rounded.Share, contentDescription = "Share child pairing code")
                                }
                                IconButton(
                                    onClick = { onCancelInvite(inv.code) },
                                    modifier = Modifier.testTag("cancel_child_invite_${inv.code}"),
                                ) {
                                    Icon(
                                        Icons.Rounded.Close,
                                        contentDescription = "Cancel child invitation",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider()

            val activeCount = childDevices.count { it.isActive }
            Text(
                text = "Connected Child Devices ($activeCount active)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )

            if (childDevices.isEmpty()) {
                Text(
                    text = "No child devices paired yet. Generate a code above and choose 'Connect My Device' on ${family.childName}'s device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                childDevices.forEach { dev ->
                    val pairedDate = dev.pairedAt?.toDate()?.let { dateTimeFormatter.format(it) } ?: "Just paired"
                    val lastSync = dev.lastSyncAt?.toDate()?.let { dateTimeFormatter.format(it) } ?: "Pending sync"
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("child_device_row_${dev.deviceUid}"),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = dev.deviceNickname,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = "Profile: ${dev.childName} • Status: ${if (dev.isActive) "Active" else "Revoked"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (dev.isActive) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                    )
                                }
                                if (dev.isActive) {
                                    Row {
                                        IconButton(
                                            onClick = {
                                                renameInput = dev.deviceNickname
                                                deviceToRename = dev
                                            },
                                            modifier = Modifier.testTag("rename_child_device_${dev.deviceUid}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Edit,
                                                contentDescription = "Rename ${dev.deviceNickname}",
                                            )
                                        }
                                        IconButton(
                                            onClick = { deviceToRevoke = dev },
                                            modifier = Modifier.testTag("revoke_child_device_${dev.deviceUid}"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.LinkOff,
                                                contentDescription = "Revoke access for ${dev.deviceNickname}",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "Paired: $pairedDate • Last sync: $lastSync",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Text(
                text = "Revoking a device blocks future server requests immediately; if the device is currently offline, its local cached chart clears as soon as it reconnects. Revoking never deletes ${family.childName}'s profile or history.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    val targetRename = deviceToRename
    if (targetRename != null) {
        AlertDialog(
            onDismissRequest = { deviceToRename = null },
            title = { Text("Rename Child Device") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { if (it.length <= 40) renameInput = it },
                    label = { Text("Device Nickname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = renameInput.trim()
                        if (cleaned.isNotBlank()) {
                            onRenameChildDevice(targetRename.deviceUid, cleaned)
                        }
                        deviceToRename = null
                    },
                    enabled = renameInput.trim().isNotBlank(),
                ) {
                    Text("Save Name")
                }
            },
            dismissButton = {
                TextButton(onClick = { deviceToRename = null }) { Text("Cancel") }
            },
        )
    }

    val targetRevoke = deviceToRevoke
    if (targetRevoke != null) {
        AlertDialog(
            onDismissRequest = { deviceToRevoke = null },
            title = { Text("Revoke Child Device Access?") },
            text = {
                Text(
                    "\"${targetRevoke.deviceNickname}\" will immediately be blocked from reading or sending server updates, and its local cached chart will clear once it receives the revocation. ${family.childName}'s profile and history will NOT be deleted."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deviceToRevoke = null
                        onRevokeChildDevice(targetRevoke.deviceUid)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Revoke Device")
                }
            },
            dismissButton = {
                TextButton(onClick = { deviceToRevoke = null }) { Text("Cancel") }
            },
        )
    }
}
