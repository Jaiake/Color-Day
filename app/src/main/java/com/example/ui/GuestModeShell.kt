package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.PrimaryDestination
import com.example.data.LocalAppPreferences
import com.example.model.AchievementCatalog
import com.example.model.BehaviorEvent
import com.example.model.CategoryPolarity
import com.example.model.ChartColor
import com.example.model.ChildAvatar
import com.example.model.ChildDeviceMembership
import com.example.model.ChildPersonalizationHelpers
import com.example.model.ChildProfileProjection
import com.example.model.ChildRequest
import com.example.model.ChildRequestType
import com.example.model.ChildThemeId
import com.example.model.DEFAULT_CHILD_PROFILE_ID
import com.example.model.DailyRoutineClock
import com.example.model.EventType
import com.example.model.Family
import com.example.model.InsightsEngine
import com.example.model.MathDifficulty
import com.example.ui.theme.AppThemeMode
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.util.Date
import java.util.TimeZone

/**
 * Fully interactive local-only Guest Mode allowing visitors to explore My Color Day
 * (clip chart, logging, regulation toolbox, history & insights, Child View, and settings)
 * before signing in. Performs ZERO Firestore reads/writes and ZERO Firebase Auth calls.
 */
@Composable
fun GuestModeShell(
    localPrefs: LocalAppPreferences,
    onSetThemeMode: (AppThemeMode) -> Unit,
    onExitGuestToSignIn: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val tzId = remember { TimeZone.getDefault().id }
    val todayKey = remember { DailyRoutineClock.effectiveDayKey(System.currentTimeMillis(), tzId, 5, 0) }
    val yesterdayKey = remember {
        DailyRoutineClock.effectiveDayKey(System.currentTimeMillis() - 24L * 3600_000L, tzId, 5, 0)
    }

    var family by remember {
        mutableStateOf(
            Family(
                id = "guest_preview_family",
                ownerUid = "guest_parent",
                memberUids = listOf("guest_parent", "guest_coparent"),
                memberNames = mapOf("guest_parent" to "You (Guest)", "guest_coparent" to "Co-Parent (Demo)"),
                childName = "Alex",
                childAvatarId = ChildAvatar.STAR.id,
                currentColor = ChartColor.GREEN.name,
                currentDayKey = todayKey,
                lastEventId = "guest_evt_2",
                lastUpdatedByUid = "guest_parent",
                lastUpdatedByName = "You (Guest)",
                chartVersion = 2L,
                timeZoneId = tzId,
            )
        )
    }

    var events by remember {
        mutableStateOf(
            listOf(
                BehaviorEvent(
                    id = "guest_evt_2",
                    familyId = "guest_preview_family",
                    memberUids = listOf("guest_parent"),
                    dayKey = todayKey,
                    eventType = EventType.REGULATION_STRATEGY.name,
                    previousColor = ChartColor.YELLOW.name,
                    newColor = ChartColor.GREEN.name,
                    caregiverUid = "guest_parent",
                    caregiverName = "You (Guest)",
                    category = "Recovering after a difficult moment",
                    categoryPolarity = CategoryPolarity.RECOVERY.name,
                    strategyUsed = "Practice slow breathing",
                    recoveryEvent = true,
                    notes = "Took three slow cocoa breaths after homework frustration.",
                    clientRequestId = "guest_evt_2",
                    hourOfDay = 15L,
                    createdAt = Timestamp(Date(System.currentTimeMillis() - 45 * 60_000L)),
                ),
                BehaviorEvent(
                    id = "guest_evt_1",
                    familyId = "guest_preview_family",
                    memberUids = listOf("guest_parent"),
                    dayKey = todayKey,
                    eventType = EventType.CLIP_UP.name,
                    previousColor = ChartColor.GREEN.name,
                    newColor = ChartColor.PURPLE.name,
                    caregiverUid = "guest_coparent",
                    caregiverName = "Co-Parent (Demo)",
                    category = "Helping others",
                    categoryPolarity = CategoryPolarity.POSITIVE.name,
                    notes = "Helped set the breakfast table without being asked.",
                    clientRequestId = "guest_evt_1",
                    hourOfDay = 8L,
                    createdAt = Timestamp(Date(System.currentTimeMillis() - 4 * 3600_000L)),
                ),
                BehaviorEvent(
                    id = "guest_evt_prev",
                    familyId = "guest_preview_family",
                    memberUids = listOf("guest_parent"),
                    dayKey = yesterdayKey,
                    eventType = EventType.CLIP_UP.name,
                    previousColor = ChartColor.PURPLE.name,
                    newColor = ChartColor.PINK.name,
                    caregiverUid = "guest_parent",
                    caregiverName = "You (Guest)",
                    category = "Showing kindness",
                    categoryPolarity = CategoryPolarity.POSITIVE.name,
                    clientRequestId = "guest_evt_prev",
                    hourOfDay = 17L,
                    createdAt = Timestamp(Date(System.currentTimeMillis() - 26 * 3600_000L)),
                ),
            )
        )
    }

    var guestRequests by remember {
        mutableStateOf(
            listOf(
                ChildRequest(
                    id = "guest_req_1",
                    familyId = "guest_preview_family",
                    childProfileId = DEFAULT_CHILD_PROFILE_ID,
                    childName = "Alex",
                    deviceUid = "guest_tablet",
                    deviceNickname = "Alex's Tablet (Demo)",
                    requestType = ChildRequestType.REQUEST_BREAK.name,
                    detail = "Short 5-minute break",
                    status = "NEW",
                    createdAt = Timestamp(Date(System.currentTimeMillis() - 10 * 60_000L)),
                )
            )
        )
    }

    val demoChildDevices = remember {
        listOf(
            ChildDeviceMembership(
                id = "guest_tablet",
                deviceUid = "guest_tablet",
                familyId = "guest_preview_family",
                childProfileId = DEFAULT_CHILD_PROFILE_ID,
                childName = "Alex",
                deviceNickname = "Alex's Tablet (Demo)",
                role = "CHILD_DEVICE",
                status = "ACTIVE",
                pairedAt = Timestamp(Date(System.currentTimeMillis() - 2 * 86_400_000L)),
                lastSyncAt = Timestamp(Date(System.currentTimeMillis() - 2 * 60_000L)),
            )
        )
    }

    var guestChildProfile by remember {
        mutableStateOf(
            ChildProfileProjection(
                id = DEFAULT_CHILD_PROFILE_ID,
                familyId = "guest_preview_family",
                childProfileId = DEFAULT_CHILD_PROFILE_ID,
                childName = "Alex",
                childAvatarId = ChildAvatar.EXPLORER.id,
                avatarOutfit = "emerald_cape",
                avatarAccessory = "compass",
                selectedTheme = ChildThemeId.BLOCK_BUILDER.name,
                interests = listOf("Building & Circuits", "Math Puzzles", "World Maps & Flags", "Soccer"),
                favoriteColors = listOf("Teal", "Purple", "Green"),
                mathDifficulty = MathDifficulty.CHALLENGER.name,
                currentColor = ChartColor.GREEN.name,
                currentDayKey = todayKey,
                earnedAchievements = mapOf(
                    "math_explorer" to (System.currentTimeMillis() - 86_400_000L),
                    "creative_builder" to (System.currentTimeMillis() - 43_200_000L),
                ),
                mathTopicsSolved = mapOf("PATTERNS" to 2L, "ADD_SUB" to 1L),
                worldSavesCount = 1L,
            )
        )
    }

    val syncedGuestProfile = guestChildProfile.copy(
        childName = family.childName,
        currentColor = family.currentColor,
        colorLabels = family.colorLabels,
        currentDayKey = family.currentDayKey,
        celebrationsEnabled = family.celebrationsEnabled,
        chartVersion = family.chartVersion,
    )

    var childViewOpen by remember { mutableStateOf(false) }
    var celebrationToken by remember { mutableLongStateOf(0L) }

    fun showToast(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    if (childViewOpen) {
        ChildModeScreen(
            family = family,
            childProfile = syncedGuestProfile,
            isDedicatedChildDevice = false,
            hasParentalPin = false,
            deviceAuthEnabled = false,
            celebrationToken = celebrationToken,
            onVerifyPin = { _, cb -> cb(true) },
            onExitChildMode = { childViewOpen = false },
            onSendChildRequest = { type, detail ->
                guestRequests = listOf(
                    ChildRequest(
                        id = "guest_req_${System.currentTimeMillis()}",
                        familyId = family.id,
                        childProfileId = DEFAULT_CHILD_PROFILE_ID,
                        childName = family.childName,
                        deviceUid = "guest_preview",
                        deviceNickname = "Guest Child View",
                        requestType = type.name,
                        detail = detail,
                        status = "NEW",
                        createdAt = Timestamp.now(),
                    )
                ) + guestRequests
                val merged = ChildPersonalizationHelpers.computeMergedAchievements(
                    existingEarned = guestChildProfile.earnedAchievements,
                    mathTopicsSolved = guestChildProfile.mathTopicsSolved,
                    worldPlacedCount = guestChildProfile.parsedWorldScene().slots.size,
                    worldSavesCount = guestChildProfile.worldSavesCount,
                    bodyDetectiveCount = guestChildProfile.bodyDetectiveCount,
                    explorerSolvedCount = guestChildProfile.explorerSolvedCount,
                    sentSelfAdvocacyRequest = true,
                )
                guestChildProfile = guestChildProfile.copy(earnedAchievements = merged)
                showToast("Sent in Guest Preview! Switch back to Parent View to see it.")
            },
            recentChildRequests = guestRequests.take(3),
            personalizationCallbacks = ChildPersonalizationCallbacks(
                onToggleCalmMode = { enabled ->
                    guestChildProfile = guestChildProfile.copy(calmModeEnabled = enabled)
                    showToast(if (enabled) "Calm Mode on (Guest preview)" else "Calm Mode off")
                },
                onSaveWorldAndAvatar = { avatarId, outfitId, accessoryId, themeId, scene ->
                    val saves = guestChildProfile.worldSavesCount + 1L
                    val merged = ChildPersonalizationHelpers.computeMergedAchievements(
                        existingEarned = guestChildProfile.earnedAchievements,
                        mathTopicsSolved = guestChildProfile.mathTopicsSolved,
                        worldPlacedCount = scene.slots.size,
                        worldSavesCount = saves,
                        bodyDetectiveCount = guestChildProfile.bodyDetectiveCount,
                        explorerSolvedCount = guestChildProfile.explorerSolvedCount,
                    )
                    guestChildProfile = guestChildProfile.copy(
                        childAvatarId = avatarId,
                        avatarOutfit = outfitId,
                        avatarAccessory = accessoryId,
                        selectedTheme = themeId.name,
                        worldScene = scene.toFirestoreMap(),
                        worldSavesCount = saves,
                        earnedAchievements = merged,
                    )
                    family = family.copy(childAvatarId = avatarId)
                    showToast("World and theme saved in Guest preview!")
                },
                onChangeMathDifficulty = { diff ->
                    guestChildProfile = guestChildProfile.copy(mathDifficulty = diff.name)
                },
                onMathExerciseSolved = { topic, usedHintOrRetry ->
                    val updatedTopics = guestChildProfile.mathTopicsSolved.toMutableMap().apply {
                        put(topic.name, (this[topic.name] ?: 0L) + 1L)
                    }
                    val merged = ChildPersonalizationHelpers.computeMergedAchievements(
                        existingEarned = guestChildProfile.earnedAchievements,
                        mathTopicsSolved = updatedTopics,
                        worldPlacedCount = guestChildProfile.parsedWorldScene().slots.size,
                        worldSavesCount = guestChildProfile.worldSavesCount,
                        bodyDetectiveCount = guestChildProfile.bodyDetectiveCount,
                        explorerSolvedCount = guestChildProfile.explorerSolvedCount,
                        usedHintOrRetrySuccess = usedHintOrRetry,
                    )
                    val newlyUnlocked = (merged.keys - guestChildProfile.earnedAchievements.keys).firstOrNull()
                    guestChildProfile = guestChildProfile.copy(
                        mathTopicsSolved = updatedTopics,
                        earnedAchievements = merged,
                    )
                    newlyUnlocked?.let { AchievementCatalog.byId(it)?.title }?.let { title ->
                        showToast("New Discovery earned: $title!")
                    }
                },
                onBodyDetectiveCompleted = { _ ->
                    val newCount = guestChildProfile.bodyDetectiveCount + 1L
                    val merged = ChildPersonalizationHelpers.computeMergedAchievements(
                        existingEarned = guestChildProfile.earnedAchievements,
                        mathTopicsSolved = guestChildProfile.mathTopicsSolved,
                        worldPlacedCount = guestChildProfile.parsedWorldScene().slots.size,
                        worldSavesCount = guestChildProfile.worldSavesCount,
                        bodyDetectiveCount = newCount,
                        explorerSolvedCount = guestChildProfile.explorerSolvedCount,
                    )
                    guestChildProfile = guestChildProfile.copy(
                        bodyDetectiveCount = newCount,
                        earnedAchievements = merged,
                    )
                },
                onExplorerDiscoverySolved = { isCircuit ->
                    val newCount = guestChildProfile.explorerSolvedCount + 1L
                    val merged = ChildPersonalizationHelpers.computeMergedAchievements(
                        existingEarned = guestChildProfile.earnedAchievements,
                        mathTopicsSolved = guestChildProfile.mathTopicsSolved,
                        worldPlacedCount = guestChildProfile.parsedWorldScene().slots.size,
                        worldSavesCount = guestChildProfile.worldSavesCount,
                        bodyDetectiveCount = guestChildProfile.bodyDetectiveCount,
                        explorerSolvedCount = newCount,
                        solvedCircuitQuest = isCircuit,
                    )
                    guestChildProfile = guestChildProfile.copy(
                        explorerSolvedCount = newCount,
                        earnedAchievements = merged,
                    )
                },
            ),
            snackbarHostState = snackbarHostState,
        )
        return
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: PrimaryDestination.TODAY.route

    val navigateTo: (PrimaryDestination) -> Unit = { dest ->
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val activeTodayEvents = events.filter { it.dayKey == family.currentDayKey }
    val lastUndoable = activeTodayEvents.firstOrNull {
        !it.undone && it.parsedEventType() != EventType.DAILY_RESET && it.parsedEventType() != EventType.UNDO
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("guest_mode_banner"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Explore,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Guest Mode • Local preview only",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                        FilledTonalButton(
                            onClick = onExitGuestToSignIn,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("guest_exit_to_sign_in_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Login,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Sign In")
                        }
                    }
                }
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar {
                        PrimaryDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("guest_nav_${dest.route}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail {
                        PrimaryDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label,
                                    )
                                },
                                label = { Text(dest.label) },
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = PrimaryDestination.TODAY.route,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(PrimaryDestination.TODAY.route) {
                        TodayScreen(
                            family = family,
                            todayEvents = activeTodayEvents,
                            childRequests = guestRequests.filter { !it.isAcknowledged },
                            lastUndoableEvent = lastUndoable,
                            isMutating = false,
                            celebrationToken = celebrationToken,
                            onEnterChildMode = { childViewOpen = true },
                            onOpenToolbox = { navigateTo(PrimaryDestination.TOOLBOX) },
                            onAcknowledgeChildRequest = { reqId ->
                                guestRequests = guestRequests.map {
                                    if (it.id == reqId) it.copy(status = "ACKNOWLEDGED", acknowledgedByName = "You (Guest)")
                                    else it
                                }
                                showToast("Marked request as reviewed (Guest preview).")
                            },
                            onRecordChange = { type, targetColor, cat, pol, notes, recovery ->
                                val prev = family.currentChartColor()
                                val id = "guest_evt_${System.currentTimeMillis()}"
                                val newEvent = BehaviorEvent(
                                    id = id,
                                    familyId = family.id,
                                    memberUids = family.memberUids,
                                    dayKey = family.currentDayKey,
                                    eventType = type.name,
                                    previousColor = prev.name,
                                    newColor = targetColor.name,
                                    caregiverUid = "guest_parent",
                                    caregiverName = "You (Guest)",
                                    category = cat,
                                    categoryPolarity = pol.name,
                                    recoveryEvent = recovery,
                                    notes = notes,
                                    clientRequestId = id,
                                    hourOfDay = DailyRoutineClock.localHourOfDay(System.currentTimeMillis(), tzId).toLong(),
                                    createdAt = Timestamp.now(),
                                )
                                events = listOf(newEvent) + events
                                family = family.copy(
                                    currentColor = targetColor.name,
                                    lastEventId = id,
                                    chartVersion = family.chartVersion + 1L,
                                )
                                if (targetColor.isHigherThan(prev) && family.celebrationsEnabled) {
                                    celebrationToken = System.currentTimeMillis()
                                }
                                showToast("Updated clip to ${family.labelFor(targetColor)} (Guest preview).")
                            },
                            onUndo = {
                                val target = lastUndoable ?: return@TodayScreen
                                events = events.map {
                                    if (it.id == target.id) it.copy(undone = true, undoneByName = "You (Guest)")
                                    else it
                                }
                                family = family.copy(
                                    currentColor = target.previousColor,
                                    chartVersion = family.chartVersion + 1L,
                                )
                                showToast("Undid last change in Guest preview.")
                            },
                        )
                    }

                    composable(PrimaryDestination.HISTORY.route) {
                        HistoryScreen(
                            family = family,
                            events = events,
                            onExportCsv = {
                                val csv = InsightsEngine.exportEventsToCsv(family, events)
                                shareGuestText(context, "${family.childName}'s Guest Preview History (CSV)", csv, "text/csv")
                            },
                        )
                    }

                    composable(PrimaryDestination.TOOLBOX.route) {
                        ToolboxScreen(
                            family = family,
                            isMutating = false,
                            onLogStrategy = { strategy, clipUp, notes ->
                                val prev = family.currentChartColor()
                                val next = if (clipUp) prev.clipUp() else prev
                                val id = "guest_strat_${System.currentTimeMillis()}"
                                val ev = BehaviorEvent(
                                    id = id,
                                    familyId = family.id,
                                    memberUids = family.memberUids,
                                    dayKey = family.currentDayKey,
                                    eventType = EventType.REGULATION_STRATEGY.name,
                                    previousColor = prev.name,
                                    newColor = next.name,
                                    caregiverUid = "guest_parent",
                                    caregiverName = "You (Guest)",
                                    category = "Managing frustration",
                                    categoryPolarity = CategoryPolarity.RECOVERY.name,
                                    strategyUsed = strategy.title,
                                    recoveryEvent = true,
                                    notes = notes,
                                    clientRequestId = id,
                                    hourOfDay = DailyRoutineClock.localHourOfDay(System.currentTimeMillis(), tzId).toLong(),
                                    createdAt = Timestamp.now(),
                                )
                                events = listOf(ev) + events
                                family = family.copy(currentColor = next.name, chartVersion = family.chartVersion + 1L)
                                if (next.isHigherThan(prev) && family.celebrationsEnabled) {
                                    celebrationToken = System.currentTimeMillis()
                                }
                                showToast("Logged '${strategy.title}' in Guest preview.")
                            },
                        )
                    }

                    composable(PrimaryDestination.SETTINGS.route) {
                        SettingsScreen(
                            family = family,
                            currentUserId = "guest_parent",
                            invitations = emptyList(),
                            childDevices = demoChildDevices,
                            childProfile = syncedGuestProfile,
                            localPrefs = localPrefs,
                            isMutating = false,
                            isGuestMode = true,
                            onSaveFamilySettings = { name, avatar, labels, pos, sup, tz, auto, hour, min, celeb ->
                                val cleanName = name.trim().ifBlank { "Child" }
                                family = family.copy(
                                    childName = cleanName,
                                    childAvatarId = avatar,
                                    colorLabels = labels,
                                    customPositiveCategories = pos,
                                    customSupportCategories = sup,
                                    timeZoneId = tz,
                                    autoResetEnabled = auto,
                                    resetHour = hour.toLong(),
                                    resetMinute = min.toLong(),
                                    celebrationsEnabled = celeb,
                                )
                                guestChildProfile = guestChildProfile.copy(
                                    childName = cleanName,
                                    childAvatarId = avatar,
                                )
                                showToast("Saved locally in Guest Mode. Sign in to sync across devices!")
                            },
                            onSaveChildPersonalization = { interests, favColors, modules, mathDiff, calm, reduceAnim, sound, encouragements, reminders ->
                                guestChildProfile = guestChildProfile.copy(
                                    interests = interests,
                                    favoriteColors = favColors,
                                    enabledModules = modules,
                                    mathDifficulty = mathDiff.name,
                                    calmModeEnabled = calm,
                                    reduceAnimations = reduceAnim,
                                    soundEffectsEnabled = sound,
                                    customEncouragements = encouragements,
                                    reminders = reminders,
                                )
                                showToast("Child personalization updated in Guest preview!")
                            },
                            onAwardChildAchievement = { achId ->
                                val title = AchievementCatalog.byId(achId)?.title ?: "Discovery"
                                guestChildProfile = guestChildProfile.copy(
                                    earnedAchievements = guestChildProfile.earnedAchievements + (achId to System.currentTimeMillis()),
                                    caregiverAwardedAchievements = guestChildProfile.caregiverAwardedAchievements + (achId to "You (Guest)"),
                                )
                                showToast("Awarded '$title' in Guest preview!")
                            },
                            onGenerateInvite = { showToast("Sign in as a caregiver to generate live family invite codes.") },
                            onGenerateChildInvite = { showToast("Sign in as a caregiver to pair real child devices.") },
                            onShareInviteCode = { },
                            onRevokeInvite = { },
                            onRevokeCaregiver = { },
                            onRenameChildDevice = { _, _ -> showToast("Sign in to manage connected child devices.") },
                            onRevokeChildDevice = { showToast("Sign in to manage connected child devices.") },
                            onLeaveFamily = { },
                            onSetThemeMode = onSetThemeMode,
                            onSaveParentalPin = { showToast("Sign in to configure Parental PIN protection.") },
                            onSetDeviceAuthForChildExit = { },
                            onUpdateNotificationSettings = { _, _, _, _, _, _ ->
                                showToast("Sign in to configure caregiver notifications.")
                            },
                            onExportCsv = {
                                val csv = InsightsEngine.exportEventsToCsv(family, events)
                                shareGuestText(context, "Guest Preview CSV", csv, "text/csv")
                            },
                            onExportJson = {
                                val json = InsightsEngine.exportFamilyJson(family, events)
                                shareGuestText(context, "Guest Preview JSON", json, "application/json")
                            },
                            onPermanentlyDeleteFamily = { },
                            onSignOut = onExitGuestToSignIn,
                        )
                    }
                }
            }
        }
    }
}

private fun shareGuestText(context: Context, subject: String, text: String, mimeType: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}
