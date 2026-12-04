package com.example.ui

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * Pairing screen allowing a child device to join an existing family using an 8-character
 * caregiver-generated Child Device invitation code without an email address or password.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChildDevicePairingScreen(
    isPairing: Boolean,
    errorMessage: String?,
    lockoutUntilMs: Long,
    onSubmitCode: (code: String, deviceNickname: String) -> Unit,
    onBack: () -> Unit,
    isRetryableError: Boolean = false,
) {
    val defaultModelName = remember {
        Build.MODEL?.trim()?.takeIf { it.isNotBlank() }?.take(32) ?: "Child Tablet"
    }
    var inviteCode by rememberSaveable { mutableStateOf("") }
    var deviceNickname by rememberSaveable { mutableStateOf(defaultModelName) }

    val now = System.currentTimeMillis()
    val isLockedOut = lockoutUntilMs > now
    val minutesRemaining = if (isLockedOut) ((lockoutUntilMs - now) / 60_000L).coerceAtLeast(1L) else 0L

    BackHandler(enabled = !isPairing) { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Connect My Device") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        enabled = !isPairing,
                        modifier = Modifier.testTag("pairing_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to welcome screen",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 500.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DevicesOther,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(38.dp),
                        )
                    }
                }

                Text(
                    text = "Enter Your Family Pairing Code",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = "Ask Mom or Dad to open Settings → Child Devices and generate an 8-character pairing code. No email or password needed!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            if (isRetryableError && !isLockedOut && inviteCode.length == 8) {
                                OutlinedButton(
                                    onClick = { onSubmitCode(inviteCode, deviceNickname) },
                                    enabled = !isPairing,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("pairing_retry_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Retry Connection")
                                }
                            }
                        }
                    }
                }

                if (isLockedOut) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Too many attempts. Please wait $minutesRemaining minute(s) before trying another code.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = inviteCode,
                    onValueChange = { raw ->
                        val cleaned = raw.uppercase().filter { it.isLetterOrDigit() }.take(8)
                        inviteCode = cleaned
                    },
                    label = { Text("8-Character Pairing Code") },
                    placeholder = { Text("e.g., K7M4P9XW") },
                    supportingText = { Text("${inviteCode.length}/8 characters • Codes expire after 15 minutes") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Next,
                    ),
                    enabled = !isPairing && !isLockedOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("child_pairing_code_input"),
                )

                OutlinedTextField(
                    value = deviceNickname,
                    onValueChange = { if (it.length <= 40) deviceNickname = it },
                    label = { Text("Device Name (for parents to recognize)") },
                    placeholder = { Text("e.g., Living Room Tablet") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (!isPairing && !isLockedOut && inviteCode.length == 8) {
                                onSubmitCode(inviteCode, deviceNickname)
                            }
                        }
                    ),
                    enabled = !isPairing && !isLockedOut,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("child_device_nickname_input"),
                )

                Button(
                    onClick = { onSubmitCode(inviteCode, deviceNickname) },
                    enabled = !isPairing && !isLockedOut && inviteCode.length == 8,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("submit_child_pairing_button"),
                ) {
                    if (isPairing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("Connecting...", style = MaterialTheme.typography.titleMedium)
                    } else {
                        Text("Connect to My Color Chart", style = MaterialTheme.typography.titleMedium)
                    }
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Safe Child-Only Access",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "This device will open straight to the kid-friendly Color Chart and Calming Tools. Parents can rename or disconnect this device anytime from Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Shown on a child device once it receives or verifies remote revocation from a caregiver.
 * All local cached family info has already been cleared.
 */
@Composable
fun ChildDeviceRevokedScreen(
    onReconnect: () -> Unit,
) {
    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.LinkOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }

                Text(
                    text = "Device Disconnected",
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = "A parent disconnected this device from the family chart, and local data has been cleared. Ask a parent for a new pairing code anytime to reconnect.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Button(
                    onClick = onReconnect,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("revoked_reconnect_button"),
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Back to Welcome Screen", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
