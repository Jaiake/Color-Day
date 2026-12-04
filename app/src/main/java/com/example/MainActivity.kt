package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.auth.ChildDeviceAuthHelper
import com.example.auth.GoogleAuthHelper
import com.example.data.ChildDeviceRepository
import com.example.data.FamilyRepository
import com.example.data.LocalAppPreferences
import com.example.data.LocalPreferencesRepository
import com.example.data.PairingBackendUnavailableException
import com.example.notifications.NotificationHelper
import com.example.ui.AuthScreen
import com.example.ui.ChildDevicePairingScreen
import com.example.ui.ChildDeviceRevokedScreen
import com.example.ui.ChildModeScreen
import com.example.ui.ChildPersonalizationCallbacks
import com.example.ui.FamilyOnboardingScreen
import com.example.ui.GuestModeShell
import com.example.ui.HistoryScreen
import com.example.ui.SettingsScreen
import com.example.ui.TodayScreen
import com.example.ui.ToolboxScreen
import com.example.ui.theme.MyColorDayTheme
import com.example.viewmodel.AppViewModel
import com.example.viewmodel.ChildDeviceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

enum class PrimaryDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    TODAY("today", "Today", Icons.Rounded.Today, Icons.Outlined.Today),
    HISTORY("history", "History", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    TOOLBOX("toolbox", "Toolbox", Icons.Rounded.SelfImprovement, Icons.Outlined.SelfImprovement),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
}

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.ensureChannels(this)
        setContent {
            val prefsRepo = remember { LocalPreferencesRepository(applicationContext) }
            val localPrefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = LocalAppPreferences()
            )
            MyColorDayTheme(themeMode = localPrefs.themeMode) {
                MyColorDayRoot(
                    prefsRepo = prefsRepo,
                    localPrefs = localPrefs,
                )
            }
        }
    }
}

@Composable
fun MyColorDayRoot(
    prefsRepo: LocalPreferencesRepository,
    localPrefs: LocalAppPreferences,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val auth = Firebase.auth
    val currentUser by GoogleAuthHelper.authStateFlow(auth)
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    var guestModeActive by rememberSaveable { mutableStateOf(false) }
    var showChildPairingEntry by rememberSaveable { mutableStateOf(false) }
    var isPairingUnauth by remember { mutableStateOf(false) }
    var unauthPairingError by remember { mutableStateOf<String?>(null) }
    var unauthPairingRetryable by remember { mutableStateOf(false) }

    val user = currentUser
    when {
        guestModeActive && user == null -> {
            GuestModeShell(
                localPrefs = localPrefs,
                onSetThemeMode = { mode -> scope.launch { prefsRepo.setThemeMode(mode) } },
                onExitGuestToSignIn = { guestModeActive = false },
            )
        }

        user == null && showChildPairingEntry -> {
            ChildDevicePairingScreen(
                isPairing = isPairingUnauth,
                errorMessage = unauthPairingError,
                lockoutUntilMs = localPrefs.pairingLockoutUntilMs,
                isRetryableError = unauthPairingRetryable,
                onSubmitCode = { code, nickname ->
                    if (isPairingUnauth) return@ChildDevicePairingScreen
                    val now = System.currentTimeMillis()
                    if (localPrefs.pairingLockoutUntilMs > now) {
                        val mins = ((localPrefs.pairingLockoutUntilMs - now) / 60_000L).coerceAtLeast(1L)
                        unauthPairingError = "Too many attempts. Please wait $mins minute(s) and try again."
                        unauthPairingRetryable = false
                        return@ChildDevicePairingScreen
                    }
                    scope.launch {
                        isPairingUnauth = true
                        unauthPairingError = null
                        unauthPairingRetryable = false
                        val authRes = ChildDeviceAuthHelper.ensureAnonymousChildSession(auth)
                        if (authRes.isFailure) {
                            unauthPairingError = authRes.exceptionOrNull()?.localizedMessage
                                ?: "Unable to establish a child device session."
                            unauthPairingRetryable = true
                            isPairingUnauth = false
                            return@launch
                        }
                        val db = FamilyRepository.provideFirestoreInstance(context.applicationContext)
                        val childRepo = ChildDeviceRepository(db, auth)
                        val installId = prefsRepo.getOrCreateDeviceInstallId()
                        val redeemRes = childRepo.redeemChildInvitation(code, nickname, installId)
                        if (redeemRes.isSuccess) {
                            prefsRepo.resetPairingAttempts()
                            showChildPairingEntry = false
                        } else {
                            val err = redeemRes.exceptionOrNull()
                            // Sign back out so the unauth screen cleanly shows the error without leaving a dangling session
                            ChildDeviceAuthHelper.signOutChildDevice(auth)
                            if (err is PairingBackendUnavailableException) {
                                unauthPairingRetryable = true
                                unauthPairingError = err.localizedMessage
                                    ?: "The pairing service is temporarily unavailable. Please tap Retry."
                            } else {
                                val lockout = prefsRepo.recordFailedPairingAttempt()
                                unauthPairingError = if (lockout > System.currentTimeMillis()) {
                                    "Too many incorrect attempts. Please wait 15 minutes before trying again."
                                } else {
                                    err?.localizedMessage ?: "Unable to connect with that pairing code."
                                }
                            }
                        }
                        isPairingUnauth = false
                    }
                },
                onBack = {
                    unauthPairingError = null
                    unauthPairingRetryable = false
                    showChildPairingEntry = false
                },
            )
        }

        user == null -> {
            AuthScreen(
                onAuthSuccess = {
                    guestModeActive = false
                    showChildPairingEntry = false
                },
                onConnectChildDevice = {
                    unauthPairingError = null
                    showChildPairingEntry = true
                },
                onEnterGuestMode = {
                    guestModeActive = true
                },
                allowSilentAutoSignIn = !showChildPairingEntry && !guestModeActive,
            )
        }

        ChildDeviceAuthHelper.isChildDeviceUser(user) -> {
            key(user.uid) {
                PairedChildDeviceShell(
                    deviceUid = user.uid,
                    prefsRepo = prefsRepo,
                )
            }
        }

        else -> {
            key(user.uid) {
                AuthenticatedFamilyShell(
                    currentUserId = user.uid,
                    prefsRepo = prefsRepo,
                )
            }
        }
    }
}

@Composable
private fun PairedChildDeviceShell(
    deviceUid: String,
    prefsRepo: LocalPreferencesRepository,
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val childViewModel: ChildDeviceViewModel = viewModel(
        key = "child_device_$deviceUid",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FamilyRepository.provideFirestoreInstance(app)
                ChildDeviceViewModel(
                    appContext = app,
                    childRepo = ChildDeviceRepository(db),
                    localPrefsRepo = prefsRepo,
                    deviceUid = deviceUid,
                )
            }
        },
    )

    val state by childViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        childViewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    when {
        state.isRevoked -> {
            ChildDeviceRevokedScreen(
                onReconnect = { childViewModel.returnToWelcomeAfterRevocation() },
            )
        }

        state.isLoading -> {
            Scaffold { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        state.effectiveProjection == null -> {
            // Anonymous session exists without an active pairing session yet -> show pairing entry
            ChildDevicePairingScreen(
                isPairing = state.isPairing,
                errorMessage = state.pairingError,
                lockoutUntilMs = state.pairingLockoutUntilMs,
                isRetryableError = state.isRetryablePairingError,
                onSubmitCode = { code, nickname ->
                    childViewModel.redeemPairingCode(code, nickname)
                },
                onBack = {
                    scope.launch {
                        prefsRepo.clearChildDeviceLocalCache()
                        ChildDeviceAuthHelper.signOutChildDevice()
                    }
                },
            )
        }

        else -> {
            val proj = state.effectiveProjection!!
            ChildModeScreen(
                family = proj.toDisplayFamily(),
                childProfile = proj,
                hasParentalPin = false,
                deviceAuthEnabled = false,
                celebrationToken = state.celebrationToken,
                onVerifyPin = { _, _ -> },
                onExitChildMode = {},
                isDedicatedChildDevice = true,
                isOfflineOrStale = state.isOfflineOrStale,
                lastSyncedAtMs = state.lastSyncedAtMs,
                isSubmittingRequest = state.isSubmittingRequest,
                recentChildRequests = state.ownRequests,
                onSendChildRequest = { type, detail ->
                    childViewModel.sendChildRequest(type, detail)
                },
                personalizationCallbacks = ChildPersonalizationCallbacks(
                    onToggleCalmMode = { enabled -> childViewModel.toggleCalmMode(enabled) },
                    onSaveWorldAndAvatar = { avatarId, outfitId, accessoryId, themeId, scene ->
                        childViewModel.saveWorldAndAvatar(avatarId, outfitId, accessoryId, themeId, scene)
                    },
                    onChangeMathDifficulty = { diff -> childViewModel.changeMathDifficulty(diff) },
                    onMathExerciseSolved = { topic, usedHint ->
                        childViewModel.recordMathExerciseSolved(topic, usedHint)
                    },
                    onBodyDetectiveCompleted = { _ -> childViewModel.recordBodyDetectiveCompleted() },
                    onExplorerDiscoverySolved = { isCircuit ->
                        childViewModel.recordExplorerDiscoverySolved(isCircuit)
                    },
                ),
                snackbarHostState = snackbarHostState,
            )
        }
    }
}

@Composable
private fun AuthenticatedFamilyShell(
    currentUserId: String,
    prefsRepo: LocalPreferencesRepository,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AppViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = FamilyRepository.provideFirestoreInstance(app)
                AppViewModel(
                    appContext = app,
                    repository = FamilyRepository(db),
                    childDeviceRepo = ChildDeviceRepository(db),
                    localPrefsRepo = prefsRepo,
                    currentUserId = currentUserId,
                )
            }
        },
    )

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }
    LaunchedEffect(state.errorMessage) {
        val err = state.errorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    val signOutAction: () -> Unit = {
        viewModel.setChildModeActive(false)
        GoogleAuthHelper.signOut(credentialManager = credentialManager, scope = scope)
    }

    when {
        state.isLoading -> {
            Scaffold { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            }
        }

        state.family == null -> {
            FamilyOnboardingScreen(
                isMutating = state.isMutating,
                errorMessage = state.errorMessage,
                accessRevokedNotice = state.accessRevokedNotice,
                onCreateFamily = { name, avatar -> viewModel.createFamily(name, avatar) },
                onAcceptInvitation = { code -> viewModel.acceptInvitation(code) },
                onSignOut = signOutAction,
            )
        }

        state.localPrefs.childModeActive -> {
            ChildModeScreen(
                family = state.family!!,
                childProfile = state.childProfile,
                hasParentalPin = state.localPrefs.hasParentalPin,
                deviceAuthEnabled = state.localPrefs.deviceAuthForChildExit,
                celebrationToken = state.celebrationToken,
                onVerifyPin = { candidate, cb -> viewModel.verifyParentalPin(candidate, cb) },
                onExitChildMode = { viewModel.setChildModeActive(false) },
                isDedicatedChildDevice = false,
                onSendChildRequest = { type, detail -> viewModel.submitChildViewRequest(type, detail) },
                recentChildRequests = state.childRequests.take(3),
                personalizationCallbacks = ChildPersonalizationCallbacks(
                    onToggleCalmMode = { enabled -> viewModel.toggleChildCalmMode(enabled) },
                    onSaveWorldAndAvatar = { avatarId, outfitId, accessoryId, themeId, scene ->
                        viewModel.saveChildWorldAndAvatar(avatarId, outfitId, accessoryId, themeId, scene)
                    },
                    onChangeMathDifficulty = { diff -> viewModel.changeChildMathDifficulty(diff) },
                    onMathExerciseSolved = { topic, usedHint ->
                        viewModel.recordChildMathSolved(topic, usedHint)
                    },
                    onBodyDetectiveCompleted = { _ -> viewModel.recordChildBodyDetectiveCompleted() },
                    onExplorerDiscoverySolved = { isCircuit ->
                        viewModel.recordChildExplorerDiscoverySolved(isCircuit)
                    },
                ),
                snackbarHostState = snackbarHostState,
            )
        }

        else -> {
            val family = state.family!!
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route ?: PrimaryDestination.TODAY.route

            val navigateTo: (PrimaryDestination) -> Unit = { dest ->
                navController.navigate(dest.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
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
                                        modifier = Modifier.testTag("nav_${dest.route}"),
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
                                        modifier = Modifier.testTag("nav_rail_${dest.route}"),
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
                                    todayEvents = state.activeTodayEvents,
                                    childRequests = state.childRequests.filter { !it.isAcknowledged },
                                    lastUndoableEvent = state.lastUndoableEvent,
                                    isMutating = state.isMutating,
                                    isOfflineOrCached = state.isOfflineOrCached,
                                    hasPendingWrites = state.hasPendingWrites,
                                    celebrationToken = state.celebrationToken,
                                    onEnterChildMode = { viewModel.setChildModeActive(true) },
                                    onOpenToolbox = { navigateTo(PrimaryDestination.TOOLBOX) },
                                    onAcknowledgeChildRequest = { reqId -> viewModel.acknowledgeChildRequest(reqId) },
                                    onRecordChange = { type, color, cat, pol, notes, recovery ->
                                        viewModel.recordChartChange(
                                            eventType = type,
                                            targetColor = color,
                                            category = cat,
                                            polarity = pol,
                                            notes = notes,
                                            recoveryEvent = recovery,
                                        )
                                    },
                                    onUndo = { viewModel.undoMostRecentChange() },
                                )
                            }

                            composable(PrimaryDestination.HISTORY.route) {
                                HistoryScreen(
                                    family = family,
                                    events = state.events,
                                    onExportCsv = {
                                        viewModel.buildCsvExport()?.let { csv ->
                                            sharePlainText(
                                                context = context,
                                                subject = "${family.childName}'s My Color Day History (CSV)",
                                                text = csv,
                                                mimeType = "text/csv",
                                            )
                                        }
                                    },
                                )
                            }

                            composable(PrimaryDestination.TOOLBOX.route) {
                                ToolboxScreen(
                                    family = family,
                                    isMutating = state.isMutating,
                                    onLogStrategy = { strategy, clipUp, notes ->
                                        viewModel.logRegulationStrategy(strategy, clipUp, notes)
                                    },
                                )
                            }

                            composable(PrimaryDestination.SETTINGS.route) {
                                SettingsScreen(
                                    family = family,
                                    currentUserId = currentUserId,
                                    invitations = state.invitations,
                                    childDevices = state.childDevices,
                                    childProfile = state.childProfile,
                                    localPrefs = state.localPrefs,
                                    isMutating = state.isMutating,
                                    onSaveFamilySettings = { name, avatar, labels, pos, sup, tz, auto, hour, min, celeb ->
                                        viewModel.updateFamilySettings(
                                            childName = name,
                                            childAvatarId = avatar,
                                            colorLabels = labels,
                                            customPositiveCategories = pos,
                                            customSupportCategories = sup,
                                            timeZoneId = tz,
                                            autoResetEnabled = auto,
                                            resetHour = hour,
                                            resetMinute = min,
                                            celebrationsEnabled = celeb,
                                        )
                                    },
                                    onSaveChildPersonalization = { interests, favColors, modules, mathDiff, calm, reduceAnim, sound, encouragements, reminders ->
                                        viewModel.saveCaregiverPersonalization(
                                            interests = interests,
                                            favoriteColors = favColors,
                                            enabledModules = modules,
                                            mathDifficulty = mathDiff,
                                            calmModeEnabled = calm,
                                            reduceAnimations = reduceAnim,
                                            soundEffectsEnabled = sound,
                                            customEncouragements = encouragements,
                                            reminders = reminders,
                                        )
                                    },
                                    onAwardChildAchievement = { achId ->
                                        viewModel.awardChildAchievement(achId)
                                    },
                                    onGenerateInvite = { viewModel.generateInvitation() },
                                    onGenerateChildInvite = { profileId ->
                                        viewModel.generateChildDeviceInvitation(childProfileId = profileId)
                                    },
                                    onShareInviteCode = { code ->
                                        sharePlainText(
                                            context = context,
                                            subject = "Join ${family.childName}'s My Color Day Family",
                                            text = "You're invited to join ${family.childName}'s private My Color Day chart! Open the app, sign in with Google, choose 'Join with Invite', and enter this single-use code (expires in 48 hours): $code",
                                        )
                                    },
                                    onShareChildInviteCode = { code ->
                                        sharePlainText(
                                            context = context,
                                            subject = "Pair ${family.childName}'s Device on My Color Day",
                                            text = "Open My Color Day on ${family.childName}'s device, tap 'Connect My Device', and enter this single-use pairing code (expires in 15 minutes): $code",
                                        )
                                    },
                                    onRevokeInvite = { code -> viewModel.revokeInvitation(code) },
                                    onRevokeCaregiver = { targetUid -> viewModel.revokeCaregiver(targetUid) },
                                    onRenameChildDevice = { devUid, nick -> viewModel.renameChildDevice(devUid, nick) },
                                    onRevokeChildDevice = { devUid -> viewModel.revokeChildDevice(devUid) },
                                    onLeaveFamily = { viewModel.leaveFamily() },
                                    onSetThemeMode = { viewModel.setThemeMode(it) },
                                    onSaveParentalPin = { pin -> viewModel.saveParentalPin(pin) },
                                    onSetDeviceAuthForChildExit = { viewModel.setDeviceAuthForChildExit(it) },
                                    onUpdateNotificationSettings = { en, cu, pm, ci, h, m ->
                                        viewModel.updateNotificationSettings(en, cu, pm, ci, h, m)
                                    },
                                    onExportCsv = {
                                        viewModel.buildCsvExport()?.let { csv ->
                                            sharePlainText(
                                                context = context,
                                                subject = "${family.childName}'s My Color Day History (CSV)",
                                                text = csv,
                                                mimeType = "text/csv",
                                            )
                                        }
                                    },
                                    onExportJson = {
                                        viewModel.buildJsonExport()?.let { json ->
                                            sharePlainText(
                                                context = context,
                                                subject = "${family.childName}'s My Color Day Export (JSON)",
                                                text = json,
                                                mimeType = "application/json",
                                            )
                                        }
                                    },
                                    onPermanentlyDeleteFamily = { viewModel.permanentlyDeleteFamilyData() },
                                    onSignOut = signOutAction,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun sharePlainText(
    context: Context,
    subject: String,
    text: String,
    mimeType: String = "text/plain",
) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, subject))
}
