package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalDrink
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Terrain
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AchievementCatalog
import com.example.model.ChildModuleId
import com.example.model.ChildPersonalizationHelpers
import com.example.model.ChildProfileProjection
import com.example.model.ChildRequest
import com.example.model.ChildRequestType
import com.example.model.ChildThemeId
import com.example.model.ChildWorldScene
import com.example.model.Family
import com.example.model.MathDifficulty
import com.example.model.MathTopic
import com.example.security.DeviceAuthHelper
import com.example.ui.child.ChildDiscoveriesView
import com.example.ui.child.ChildExplorerStudioView
import com.example.ui.child.ChildMathLabView
import com.example.ui.child.ChildMyWorldView
import com.example.ui.child.ChildToolboxView
import com.example.ui.theme.PersonalizedChildAvatar
import com.example.ui.theme.ThemeEnvironmentBackdrop
import com.example.ui.theme.bandFor
import com.example.ui.theme.childThemePaletteFor
import com.example.ui.theme.clipChartPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ChildSection(
    val routeKey: String,
    val label: String,
    val icon: ImageVector,
) {
    HOME("home", "Home", Icons.Rounded.Home),
    MY_WORLD("world", "My World", Icons.Rounded.Terrain),
    MATH_LAB("math", "Math Lab", Icons.Rounded.Calculate),
    MY_TOOLBOX("toolbox", "Toolbox", Icons.Rounded.SelfImprovement),
    MY_DISCOVERIES("discoveries", "Discoveries", Icons.Rounded.EmojiEvents),
    EXPLORER_STUDIO("explorer", "Explorer", Icons.Rounded.Explore),
}

data class ChildPersonalizationCallbacks(
    val onToggleCalmMode: (Boolean) -> Unit = {},
    val onSaveWorldAndAvatar: (
        avatarId: String,
        outfitId: String,
        accessoryId: String,
        themeId: ChildThemeId,
        scene: ChildWorldScene,
    ) -> Unit = { _, _, _, _, _ -> },
    val onChangeMathDifficulty: (MathDifficulty) -> Unit = {},
    val onMathExerciseSolved: (topic: MathTopic, usedHintOrRetry: Boolean) -> Unit = { _, _ -> },
    val onBodyDetectiveCompleted: (suggestedToolTitle: String) -> Unit = {},
    val onExplorerDiscoverySolved: (isCircuit: Boolean) -> Unit = {},
)

/**
 * Personalized Child Experience Dashboard & Modular Activity Space reused for BOTH:
 * 1. Temporary Child View on a caregiver device (isDedicatedChildDevice = false, protected by PIN/Biometrics).
 * 2. Paired Dedicated Child Device (isDedicatedChildDevice = true, NO exit-to-caregiver option, discreet offline badge).
 *
 * Guiding principles:
 * - Dynamic title & styling driven by the active child profile (never hardcoded to one child).
 * - Preserves the complete five-color behavior chart (Pink → Red), welcoming at every level.
 * - Never exposes private caregiver notes or chart-editing controls.
 * - Access to themes, My World, Math Lab, My Toolbox, and My Discoveries never depends on behavior status.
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
    childProfile: ChildProfileProjection? = null,
    personalizationCallbacks: ChildPersonalizationCallbacks = ChildPersonalizationCallbacks(),
    isDedicatedChildDevice: Boolean = false,
    isOfflineOrStale: Boolean = false,
    lastSyncedAtMs: Long = 0L,
    isSubmittingRequest: Boolean = false,
    recentChildRequests: List<ChildRequest> = emptyList(),
    onSendChildRequest: ((ChildRequestType, String) -> Unit)? = null,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val context = LocalContext.current
    val canUseDeviceAuth = remember(context) { DeviceAuthHelper.canUseDeviceAuthentication(context) }

    // Effective dynamic child profile (falls back gracefully to Family fields if projection isn't loaded yet)
    val effectiveProfile = remember(family, childProfile) {
        childProfile?.copy(
            childName = family.childName.ifBlank { childProfile.childName },
            currentColor = family.currentColor,
            currentDayKey = family.currentDayKey,
            colorLabels = family.colorLabels,
            celebrationsEnabled = family.celebrationsEnabled,
        ) ?: ChildProfileProjection(
            familyId = family.id,
            childName = family.childName,
            childAvatarId = family.childAvatarId,
            currentColor = family.currentColor,
            currentDayKey = family.currentDayKey,
            colorLabels = family.colorLabels,
            celebrationsEnabled = family.celebrationsEnabled,
            chartVersion = family.chartVersion,
        )
    }

    val calmMode = effectiveProfile.isQuietVisualMode()
    val themeId = effectiveProfile.parsedTheme()
    val themePalette = childThemePaletteFor(themeId, calmMode)

    var activeSectionKey by rememberSaveable { mutableStateOf(ChildSection.HOME.routeKey) }
    val activeSection = ChildSection.entries.firstOrNull { it.routeKey == activeSectionKey } ?: ChildSection.HOME

    var showUnlockDialog by remember { mutableStateOf(false) }
    var pinError by remember { mutableStateOf<String?>(null) }

    fun triggerParentUnlock() {
        if (isDedicatedChildDevice) return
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
            showUnlockDialog = true
        }
    }

    // Back behavior: if inside a sub-activity, return to Home dashboard first;
    // on Home, protect caregiver temporary Child View with parental unlock
    BackHandler(enabled = activeSection != ChildSection.HOME || !isDedicatedChildDevice) {
        if (activeSection != ChildSection.HOME) {
            activeSectionKey = ChildSection.HOME.routeKey
        } else if (!isDedicatedChildDevice) {
            triggerParentUnlock()
        }
    }

    // Visible bottom navigation tabs driven by caregiver-enabled modules (Toolbox is ALWAYS present)
    val navSections = remember(effectiveProfile.enabledModules) {
        buildList {
            add(ChildSection.HOME)
            if (effectiveProfile.isModuleEnabled(ChildModuleId.MY_WORLD)) add(ChildSection.MY_WORLD)
            if (effectiveProfile.isModuleEnabled(ChildModuleId.MATH_LAB)) add(ChildSection.MATH_LAB)
            add(ChildSection.MY_TOOLBOX)
            if (effectiveProfile.isModuleEnabled(ChildModuleId.MY_DISCOVERIES)) add(ChildSection.MY_DISCOVERIES)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (activeSection != ChildSection.HOME) {
                        IconButton(
                            onClick = { activeSectionKey = ChildSection.HOME.routeKey },
                            modifier = Modifier.testTag("child_back_to_home_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to ${effectiveProfile.dashboardTitle()}",
                            )
                        }
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (activeSection == ChildSection.HOME) {
                            PersonalizedChildAvatar(
                                avatarId = effectiveProfile.childAvatarId,
                                outfitId = effectiveProfile.avatarOutfit,
                                accessoryId = effectiveProfile.avatarAccessory,
                                childName = effectiveProfile.childName,
                                size = 34.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            text = if (activeSection == ChildSection.HOME) {
                                effectiveProfile.dashboardTitle()
                            } else {
                                activeSection.label
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("child_dashboard_title"),
                        )
                    }
                },
                actions = {
                    // Calm Mode one-tap toggle always accessible to the child
                    FilledTonalButton(
                        onClick = { personalizationCallbacks.onToggleCalmMode(!effectiveProfile.calmModeEnabled) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .testTag("child_calm_mode_toggle"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Spa,
                            contentDescription = if (effectiveProfile.calmModeEnabled) "Calm Mode On" else "Enable Calm Mode",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (effectiveProfile.calmModeEnabled) "Calm On" else "Calm", style = MaterialTheme.typography.labelMedium)
                    }

                    // Paired child devices MUST NOT display an exit-to-caregiver-mode option
                    if (!isDedicatedChildDevice) {
                        FilledTonalButton(
                            onClick = { triggerParentUnlock() },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .testTag("child_mode_unlock_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = "Parent unlock",
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Parents", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                navSections.forEach { section ->
                    val selected = activeSection == section
                    NavigationBarItem(
                        selected = selected,
                        onClick = { activeSectionKey = section.routeKey },
                        icon = { Icon(section.icon, contentDescription = section.label) },
                        label = { Text(section.label, maxLines = 1) },
                        modifier = Modifier.testTag("child_nav_${section.routeKey}"),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (activeSection) {
                ChildSection.HOME -> {
                    ChildHomeDashboardContent(
                        family = family,
                        profile = effectiveProfile,
                        themePalette = themePalette,
                        isDedicatedChildDevice = isDedicatedChildDevice,
                        isOfflineOrStale = isOfflineOrStale,
                        lastSyncedAtMs = lastSyncedAtMs,
                        onOpenSection = { activeSectionKey = it.routeKey },
                    )
                }

                ChildSection.MY_WORLD -> {
                    ChildMyWorldView(
                        profile = effectiveProfile,
                        onSaveWorldAndAvatar = personalizationCallbacks.onSaveWorldAndAvatar,
                    )
                }

                ChildSection.MATH_LAB -> {
                    ChildMathLabView(
                        profile = effectiveProfile,
                        onChangeDifficulty = personalizationCallbacks.onChangeMathDifficulty,
                        onExerciseSolved = personalizationCallbacks.onMathExerciseSolved,
                    )
                }

                ChildSection.MY_TOOLBOX -> {
                    ChildToolboxView(
                        profile = effectiveProfile,
                        isSubmittingRequest = isSubmittingRequest,
                        recentChildRequests = recentChildRequests,
                        onSendChildRequest = onSendChildRequest,
                        onBodyDetectiveCompleted = personalizationCallbacks.onBodyDetectiveCompleted,
                        onToggleCalmMode = personalizationCallbacks.onToggleCalmMode,
                    )
                }

                ChildSection.MY_DISCOVERIES -> {
                    ChildDiscoveriesView(profile = effectiveProfile)
                }

                ChildSection.EXPLORER_STUDIO -> {
                    ChildExplorerStudioView(
                        profile = effectiveProfile,
                        onDiscoverySolved = personalizationCallbacks.onExplorerDiscoverySolved,
                    )
                }
            }

            if (family.celebrationsEnabled && !calmMode) {
                GentleSparkleOverlay(triggerToken = celebrationToken)
            }
        }
    }

    // Parental Unlock Dialog (caregiver temporary Child View only)
    if (showUnlockDialog && !isDedicatedChildDevice) {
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
                    Button(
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChildHomeDashboardContent(
    family: Family,
    profile: ChildProfileProjection,
    themePalette: com.example.ui.theme.ChildThemePalette,
    isDedicatedChildDevice: Boolean,
    isOfflineOrStale: Boolean,
    lastSyncedAtMs: Long,
    onOpenSection: (ChildSection) -> Unit,
) {
    val currentColor = profile.currentChartColor()
    val band = MaterialTheme.clipChartPalette.bandFor(currentColor)
    val calmMode = profile.isQuietVisualMode()
    val supportiveMsg = remember(currentColor, profile.customEncouragements, profile.currentDayKey) {
        ChildPersonalizationHelpers.supportiveMessageFor(
            color = currentColor,
            customEncouragements = profile.customEncouragements,
            daySeed = profile.currentDayKey.hashCode(),
        )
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Discreet offline indicator on dedicated paired child devices
            if (isDedicatedChildDevice && isOfflineOrStale) {
                val timeFormatter = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
                val syncSuffix = if (lastSyncedAtMs > 0L) {
                    "Last synced ${timeFormatter.format(Date(lastSyncedAtMs))} • May be outdated"
                } else {
                    "Showing last saved chart • May be outdated"
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("child_offline_indicator"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = "Offline status",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Column {
                            Text("Offline", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(
                                text = syncSuffix,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Personalized Theme Hero Banner (Environment + Avatar + Current Color Pill + Supportive Message)
            Card(
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("child_hero_environment_card"),
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    ThemeEnvironmentBackdrop(
                        themeId = profile.parsedTheme(),
                        calmMode = calmMode,
                        modifier = Modifier.matchParentSize(),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            PersonalizedChildAvatar(
                                avatarId = profile.childAvatarId,
                                outfitId = profile.avatarOutfit,
                                accessoryId = profile.avatarAccessory,
                                childName = profile.childName,
                                size = 66.dp,
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Welcome back, ${profile.childName}!",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = themePalette.onBanner,
                                )
                                Text(
                                    text = if (calmMode) "Calm Mode • Low-stimulation view"
                                    else "${profile.parsedTheme().displayName} • ${profile.parsedTheme().worldVerb}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = themePalette.onBanner.copy(alpha = 0.88f),
                                )
                            }
                        }

                        // Current Behavior Color status chip (Icon + Label + Color — never color alone)
                        Surface(
                            color = band.softFill,
                            shape = RoundedCornerShape(20.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = iconForChartColor(currentColor),
                                    contentDescription = "${currentColor.shortName}: ${profile.labelFor(currentColor)}",
                                    tint = band.contentOnSoft,
                                    modifier = Modifier.size(30.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${currentColor.shortName} • ${profile.labelFor(currentColor)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = band.contentOnSoft,
                                    )
                                    Text(
                                        text = supportiveMsg,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = band.contentOnSoft,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Optional Gentle Caregiver Reminders
            if (profile.reminders.isNotEmpty() && !calmMode) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, themePalette.cardBorder.copy(alpha = 0.6f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.NotificationsNone, contentDescription = null, tint = themePalette.accent, modifier = Modifier.size(18.dp))
                            Text("Friendly Notes", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        }
                        profile.reminders.take(3).forEach { rem ->
                            Text("• $rem", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }

            // Personal Spaces Grid (My World, Math Lab, My Toolbox, My Discoveries, Explorer Studio)
            Text(
                text = "Explore Your Space",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )

            val cards = buildList {
                if (profile.isModuleEnabled(ChildModuleId.MY_WORLD)) {
                    add(
                        DashboardModuleCardData(
                            section = ChildSection.MY_WORLD,
                            title = "My World",
                            subtitle = "Customize avatar, theme & 2D scene",
                            icon = Icons.Rounded.Terrain,
                            tag = "dashboard_card_my_world",
                        )
                    )
                }
                if (profile.isModuleEnabled(ChildModuleId.MATH_LAB)) {
                    add(
                        DashboardModuleCardData(
                            section = ChildSection.MATH_LAB,
                            title = "Math Lab",
                            subtitle = "${profile.parsedMathDifficulty().label} • Self-paced puzzles",
                            icon = Icons.Rounded.Calculate,
                            tag = "dashboard_card_math_lab",
                        )
                    )
                }
                add(
                    DashboardModuleCardData(
                        section = ChildSection.MY_TOOLBOX,
                        title = "My Toolbox",
                        subtitle = "9 tools + Body Detective",
                        icon = Icons.Rounded.SelfImprovement,
                        tag = "child_calming_ideas_button",
                    )
                )
                if (profile.isModuleEnabled(ChildModuleId.MY_DISCOVERIES)) {
                    add(
                        DashboardModuleCardData(
                            section = ChildSection.MY_DISCOVERIES,
                            title = "My Discoveries",
                            subtitle = "${profile.totalAchievementsCount()} of ${AchievementCatalog.ALL.size} collected",
                            icon = Icons.Rounded.EmojiEvents,
                            tag = "dashboard_card_my_discoveries",
                        )
                    )
                }
                if (profile.isModuleEnabled(ChildModuleId.EXPLORER_STUDIO)) {
                    add(
                        DashboardModuleCardData(
                            section = ChildSection.EXPLORER_STUDIO,
                            title = "Explorer Studio",
                            subtitle = "Maps, flags, circuits & space",
                            icon = Icons.Rounded.Explore,
                            tag = "dashboard_card_explorer_studio",
                        )
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                cards.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { card ->
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.25.dp, themePalette.cardBorder.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag(card.tag)
                                    .clickable { onOpenSection(card.section) },
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        color = themePalette.accentSoft,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.size(44.dp),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = card.icon,
                                                contentDescription = card.title,
                                                tint = themePalette.accent,
                                                modifier = Modifier.size(24.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = card.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = card.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // Complete Five-Color Behavior Chart (Pink → Purple → Green → Yellow → Red) always accessible
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = themePalette.accent,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = "My Color Chart",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                VerticalColorClipChart(
                    family = profile.toDisplayFamily(),
                    currentColor = currentColor,
                    interactive = false,
                    largeChildMode = true,
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

private data class DashboardModuleCardData(
    val section: ChildSection,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tag: String,
)

fun iconForChildRequest(type: ChildRequestType): ImageVector = when (type) {
    ChildRequestType.REQUEST_BREAK -> Icons.Rounded.Timer
    ChildRequestType.ASK_HELP -> Icons.Rounded.SupportAgent
    ChildRequestType.REPORT_FEELING -> Icons.Rounded.Mood
    ChildRequestType.REQUEST_WATER_SNACK -> Icons.Rounded.LocalDrink
    ChildRequestType.USED_STRATEGY -> Icons.Rounded.SelfImprovement
}
