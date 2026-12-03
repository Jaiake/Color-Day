package com.example.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.Family
import com.example.model.RegulationToolboxCatalog
import com.example.security.DeviceAuthHelper
import com.example.ui.theme.bandFor
import com.example.ui.theme.clipChartPalette

/**
 * Dedicated read-only child-facing view.
 * Never displays private caregiver notes or parent controls.
 * Exiting back to Parent Mode requires Device Authentication or Parental PIN.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChildModeScreen(
    family: Family,
    hasParentalPin: Boolean,
    deviceAuthEnabled: Boolean,
    celebrationToken: Long,
    onVerifyPin: (String, (Boolean) -> Unit) -> Unit,
    onExitChildMode: () -> Unit,
) {
    val context = LocalContext.current
    val canUseDeviceAuth = remember(context) { DeviceAuthHelper.canUseDeviceAuthentication(context) }
    val currentColor = family.currentChartColor()
    val band = MaterialTheme.clipChartPalette.bandFor(currentColor)

    var showUnlockDialog by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }
    var showCalmingSheet by remember { mutableStateOf(false) }

    fun triggerParentUnlock() {
        pinError = null
        if (deviceAuthEnabled && canUseDeviceAuth && !hasParentalPin) {
            DeviceAuthHelper.authenticateParent(
                context = context,
                onSuccess = onExitChildMode,
                onError = { /* Stay safely in Child Mode */ },
            )
        } else if (hasParentalPin) {
            showUnlockDialog = true
        } else if (canUseDeviceAuth) {
            DeviceAuthHelper.authenticateParent(
                context = context,
                onSuccess = onExitChildMode,
                onError = { /* Stay safely in Child Mode */ },
            )
        } else {
            // If neither PIN nor device lock is set yet on an emulator, show quick confirm dialog
            showUnlockDialog = true
        }
    }

    // Protect hardware/gesture back button while in Child Mode
    BackHandler {
        triggerParentUnlock()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChildAvatarBadge(
                            avatarId = family.childAvatarId,
                            childName = family.childName,
                            size = 38.dp,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Hi, ${family.childName}!",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                },
                actions = {
                    FilledTonalButton(
                        onClick = { triggerParentUnlock() },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("child_mode_unlock_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Parent unlock",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Parents")
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 580.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Warm, supportive, non-shaming encouragement card
                    Card(
                        shape = RoundedCornerShape(28.dp),
                        colors = CardDefaults.cardColors(containerColor = band.softFill),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = iconForChartColor(currentColor),
                                contentDescription = null,
                                tint = band.contentOnSoft,
                                modifier = Modifier.size(36.dp),
                            )
                            Text(
                                text = family.labelFor(currentColor),
                                style = MaterialTheme.typography.headlineMedium,
                                color = band.contentOnSoft,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = currentColor.childFriendlyMessage,
                                style = MaterialTheme.typography.bodyLarge,
                                color = band.contentOnSoft,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    // Large Read-Only 5-Color Chart
                    VerticalColorClipChart(
                        family = family,
                        currentColor = currentColor,
                        interactive = false,
                        largeChildMode = true,
                    )

                    // Friendly Calming Strategies Card (highlighted when support is needed, always available)
                    Card(
                        shape = RoundedCornerShape(26.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (currentColor.isSupportZone()) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SelfImprovement,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(32.dp),
                            )
                            Text(
                                text = if (currentColor.isSupportZone()) "Need a Cozy Reset?"
                                else "Calming Corner",
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = "Try slow cocoa breathing, a sip of water, or a cozy stretch whenever your feelings get big.",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                            )
                            FilledTonalButton(
                                onClick = { showCalmingSheet = true },
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("child_calming_ideas_button"),
                            ) {
                                Text("Open Calming Tools", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                }
            }

            if (family.celebrationsEnabled) {
                GentleSparkleOverlay(triggerToken = celebrationToken)
            }
        }
    }

    // Calming Ideas Sheet for Aria (simple, accessible, friendly)
    if (showCalmingSheet) {
        ModalBottomSheet(onDismissRequest = { showCalmingSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Pick a Calming Tool",
                    style = MaterialTheme.typography.headlineSmall,
                )
                GuidedBreathingCard()
                RegulationToolboxCatalog.STRATEGIES.drop(1).forEach { strategy ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.size(46.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = iconForStrategyKey(strategy.iconKey),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = strategy.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = strategy.childPrompt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showUnlockDialog) {
        if (hasParentalPin) {
            ParentalPinDialog(
                title = "Parent Unlock",
                subtitle = "Enter your 4-digit Parental PIN to return to caregiver controls.",
                errorText = pinError,
                showBiometricOption = deviceAuthEnabled && canUseDeviceAuth,
                onBiometricClick = {
                    showUnlockDialog = false
                    DeviceAuthHelper.authenticateParent(
                        context = context,
                        onSuccess = onExitChildMode,
                        onError = { msg ->
                            pinError = msg
                            showUnlockDialog = true
                        },
                    )
                },
                onPinComplete = { candidate ->
                    onVerifyPin(candidate) { valid ->
                        if (valid) {
                            showUnlockDialog = false
                            onExitChildMode()
                        } else {
                            pinError = "That PIN didn't match. Please try again."
                        }
                    }
                },
                onDismiss = { showUnlockDialog = false },
            )
        } else {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showUnlockDialog = false },
                title = { Text("Return to Parent Mode?") },
                text = {
                    Text(
                        "Tip: Set a Parental PIN or enable device lock in Settings so Child Mode stays protected."
                    )
                },
                confirmButton = {
                    androidx.compose.material3.Button(
                        onClick = {
                            showUnlockDialog = false
                            onExitChildMode()
                        },
                        modifier = Modifier.testTag("confirm_exit_child_mode_button"),
                    ) {
                        Text("Unlock Parent Mode")
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(onClick = { showUnlockDialog = false }) {
                        Text("Stay in Child View")
                    }
                },
            )
        }
    }
}
