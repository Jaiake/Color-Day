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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.auth.GoogleAuthHelper
import com.example.data.FamilyRepository
import com.example.data.LocalAppPreferences
import com.example.data.LocalPreferencesRepository
import com.example.notifications.NotificationHelper
import com.example.ui.AuthScreen
import com.example.ui.ChildModeScreen
import com.example.ui.FamilyOnboardingScreen
import com.example.ui.HistoryScreen
import com.example.ui.SettingsScreen
import com.example.ui.TodayScreen
import com.example.ui.ToolboxScreen
import com.example.ui.theme.MyColorDayTheme
import com.example.viewmodel.AppViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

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
                MyColorDayRoot(prefsRepo = prefsRepo)
            }
        }
    }
}

@Composable
fun MyColorDayRoot(
    prefsRepo: LocalPreferencesRepository,
) {
    val auth = Firebase.auth
    val currentUser by GoogleAuthHelper.authStateFlow(auth)
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener updates currentUser reactively */ })
    } else {
        key(user.uid) {
            AuthenticatedFamilyShell(
                currentUserId = user.uid,
                prefsRepo = prefsRepo,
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
                hasParentalPin = state.localPrefs.hasParentalPin,
                deviceAuthEnabled = state.localPrefs.deviceAuthForChildExit,
                celebrationToken = state.celebrationToken,
                onVerifyPin = { candidate, cb -> viewModel.verifyParentalPin(candidate, cb) },
                onExitChildMode = { viewModel.setChildModeActive(false) },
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
                                    lastUndoableEvent = state.lastUndoableEvent,
                                    isMutating = state.isMutating,
                                    celebrationToken = state.celebrationToken,
                                    onEnterChildMode = { viewModel.setChildModeActive(true) },
                                    onOpenToolbox = { navigateTo(PrimaryDestination.TOOLBOX) },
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
                                    onGenerateInvite = { viewModel.generateInvitation() },
                                    onShareInviteCode = { code ->
                                        sharePlainText(
                                            context = context,
                                            subject = "Join ${family.childName}'s My Color Day Family",
                                            text = "You're invited to join ${family.childName}'s private My Color Day chart! Open the app, sign in with Google, choose 'Join with Invite', and enter this single-use code (expires in 48 hours): $code",
                                        )
                                    },
                                    onRevokeInvite = { code -> viewModel.revokeInvitation(code) },
                                    onRevokeCaregiver = { targetUid -> viewModel.revokeCaregiver(targetUid) },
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
