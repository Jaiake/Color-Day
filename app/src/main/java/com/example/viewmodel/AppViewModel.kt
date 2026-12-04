package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChildDeviceRepository
import com.example.data.FamilyRepository
import com.example.data.LocalAppPreferences
import com.example.data.LocalPreferencesRepository
import com.example.data.NetworkMonitor
import com.example.data.SyncedFamily
import com.example.model.AchievementCatalog
import com.example.model.BehaviorEvent
import com.example.model.CaregiverInvitation
import com.example.model.CategoryPolarity
import com.example.model.ChartColor
import com.example.model.ChildAvatar
import com.example.model.ChildDeviceMembership
import com.example.model.ChildPersonalizationHelpers
import com.example.model.ChildProfileProjection
import com.example.model.ChildRequest
import com.example.model.ChildRequestType
import com.example.model.ChildThemeId
import com.example.model.ChildWorldScene
import com.example.model.DEFAULT_CHILD_PROFILE_ID
import com.example.model.DailyRoutineClock
import com.example.model.EventType
import com.example.model.Family
import com.example.model.InsightsEngine
import com.example.model.MathDifficulty
import com.example.model.MathTopic
import com.example.model.RegulationStrategy
import com.example.model.UserProfile
import com.example.notifications.NotificationHelper
import com.example.ui.theme.AppThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class FamilyDashboardState(
    val isLoading: Boolean = true,
    val profile: UserProfile? = null,
    val family: Family? = null,
    val childProfile: ChildProfileProjection? = null,
    val events: List<BehaviorEvent> = emptyList(),
    val invitations: List<CaregiverInvitation> = emptyList(),
    val childDevices: List<ChildDeviceMembership> = emptyList(),
    val childRequests: List<ChildRequest> = emptyList(),
    val localPrefs: LocalAppPreferences = LocalAppPreferences(),
    val isMutating: Boolean = false,
    val isOfflineOrCached: Boolean = false,
    val hasPendingWrites: Boolean = false,
    val celebrationToken: Long = 0L,
    val errorMessage: String? = null,
    val accessRevokedNotice: Boolean = false,
) {
    val activeTodayEvents: List<BehaviorEvent>
        get() {
            val dayKey = family?.currentDayKey ?: return emptyList()
            return events.filter { it.dayKey == dayKey }
        }

    val lastUndoableEvent: BehaviorEvent?
        get() {
            val fam = family ?: return null
            val lastId = fam.lastEventId
            if (!lastId.isNullOrBlank()) {
                val match = events.firstOrNull { it.id == lastId && !it.undone }
                if (match != null && match.parsedEventType() != EventType.DAILY_RESET) {
                    return match
                }
            }
            return events.firstOrNull {
                it.dayKey == fam.currentDayKey &&
                    !it.undone &&
                    it.parsedEventType() != EventType.DAILY_RESET &&
                    it.parsedEventType() != EventType.UNDO
            }
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class AppViewModel(
    private val appContext: Context,
    private val repository: FamilyRepository,
    private val childDeviceRepo: ChildDeviceRepository,
    private val localPrefsRepo: LocalPreferencesRepository,
    val currentUserId: String,
) : ViewModel() {

    private val _isMutating = MutableStateFlow(false)
    private val _celebrationToken = MutableStateFlow(0L)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _accessRevoked = MutableStateFlow(false)
    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var lastObservedChartVersion: Long? = null
    private var lastObservedColor: ChartColor? = null
    private var lastSyncedMemberSet: Set<String> = emptySet()
    private var lastBackfilledProjectionKey: String? = null

    private val profileFlow: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            unwrapAndReport("observeUserProfile", error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val familyIdFlow = profileFlow
        .map { it?.familyId?.takeIf { id -> id.isNotBlank() } }
        .distinctUntilChanged()

    private val isOnlineFlow: StateFlow<Boolean> = NetworkMonitor.observeIsOnline(appContext)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    private val syncedFamilyFlow: StateFlow<SyncedFamily?> = familyIdFlow
        .flatMapLatest { fid ->
            if (fid == null) {
                flowOf(null)
            } else {
                repository.observeFamilyWithMetadata(fid, currentUserId)
                    .map<SyncedFamily, SyncedFamily?> { it }
                    .catch { error ->
                        val firestoreError = unwrapFirestoreError(error)
                        if (firestoreError == null && error is CancellationException) throw error
                        if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            _accessRevoked.value = true
                        } else {
                            _errorMessage.value = firestoreError?.message ?: error.message ?: "Unable to load family chart."
                        }
                        emit(null)
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val familyFlow: StateFlow<Family?> = syncedFamilyFlow
        .map { it?.family }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val eventsFlow: StateFlow<List<BehaviorEvent>> = familyIdFlow
        .flatMapLatest { fid ->
            if (fid == null) {
                flowOf(emptyList())
            } else {
                repository.observeEvents(fid, currentUserId).catch { error ->
                    unwrapAndReport("observeEvents", error)
                    emit(emptyList())
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val invitationsFlow: StateFlow<List<CaregiverInvitation>> = repository.observeMyInvitations(currentUserId)
        .catch { error ->
            unwrapAndReport("observeMyInvitations", error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val childDevicesFlow: StateFlow<List<ChildDeviceMembership>> = familyIdFlow
        .flatMapLatest { fid ->
            if (fid == null) flowOf(emptyList())
            else childDeviceRepo.observeChildDevices(fid, currentUserId).catch { error ->
                unwrapAndReport("observeChildDevices", error)
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val childRequestsFlow: StateFlow<List<ChildRequest>> = familyIdFlow
        .flatMapLatest { fid ->
            if (fid == null) flowOf(emptyList())
            else childDeviceRepo.observeChildRequests(fid, currentUserId).catch { error ->
                unwrapAndReport("observeChildRequests", error)
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val childProfileFlow: StateFlow<ChildProfileProjection?> = familyIdFlow
        .flatMapLatest { fid ->
            if (fid == null) flowOf(null)
            else childDeviceRepo.observeChildProfileProjection(fid, DEFAULT_CHILD_PROFILE_ID, currentUserId)
                .map { it.projection }
                .catch { error ->
                    unwrapAndReport("observeChildProfileProjection", error)
                    emit(null)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val localPrefs: StateFlow<LocalAppPreferences> = localPrefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LocalAppPreferences())

    private val _profileBootstrapped = MutableStateFlow(false)

    val uiState: StateFlow<FamilyDashboardState> = combine(
        combine(profileFlow, syncedFamilyFlow, eventsFlow, invitationsFlow, localPrefs) { p, sf, e, i, lp ->
            Tuple5(p, sf, e, i, lp)
        },
        combine(childDevicesFlow, childRequestsFlow, childProfileFlow, isOnlineFlow) { devs, reqs, cp, online ->
            Tuple4(devs, reqs, cp, online)
        },
        combine(_profileBootstrapped, _isMutating, _celebrationToken, _errorMessage, _accessRevoked) { b, m, c, err, rev ->
            Tuple5(b, m, c, err, rev)
        },
    ) { data, childData, meta ->
        val (profile, syncedFamily, events, invitations, prefs) = data
        val family = syncedFamily?.family
        val (childDevices, childRequests, childProfile, online) = childData
        val (bootstrapped, mutating, celebration, err, revoked) = meta
        val waitingForFamily = profile?.familyId?.isNotBlank() == true && family == null && !revoked && err == null
        FamilyDashboardState(
            isLoading = !bootstrapped || waitingForFamily,
            profile = profile,
            family = family,
            childProfile = childProfile,
            events = events,
            invitations = invitations,
            childDevices = childDevices,
            childRequests = childRequests,
            localPrefs = prefs,
            isMutating = mutating,
            isOfflineOrCached = !online || (syncedFamily?.isFromCache == true),
            hasPendingWrites = syncedFamily?.hasPendingWrites == true,
            celebrationToken = celebration,
            errorMessage = err,
            accessRevokedNotice = revoked,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = FamilyDashboardState(isLoading = true),
    )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile()
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Unable to initialize caregiver profile."
                }
            _profileBootstrapped.value = true
        }

        // Observe family updates for auto-reset, remote-update notifications, celebrations, and member sync
        viewModelScope.launch {
            combine(familyFlow, eventsFlow, localPrefs) { fam, evs, prefs ->
                Triple(fam, evs, prefs)
            }.collect { (fam, evs, prefs) ->
                if (fam == null) {
                    lastObservedChartVersion = null
                    lastObservedColor = null
                    return@collect
                }
                _accessRevoked.value = false

                // 0. Safe idempotent migration: ensure sanitized child-facing projection exists
                val projKey = "${fam.id}:${fam.chartVersion}:${fam.childName}:${fam.childAvatarId}"
                if (lastBackfilledProjectionKey == null) {
                    lastBackfilledProjectionKey = projKey
                    childDeviceRepo.ensureChildProfileProjection(fam)
                }

                // 1. Trigger idempotent daily reset if a new family day has started
                if (DailyRoutineClock.shouldTriggerAutoReset(fam, System.currentTimeMillis())) {
                    repository.performDailyResetIfNeeded(fam)
                }

                // 2. If family owner detects a newly joined member, backfill denormalized memberUids on older events
                val currentMembers = fam.memberUids.toSet()
                if (fam.ownerUid == currentUserId && currentMembers != lastSyncedMemberSet && evs.isNotEmpty()) {
                    lastSyncedMemberSet = currentMembers
                    repository.syncEventMemberUids(fam, evs)
                }

                // 3. Detect chart progression for upward celebration & private caregiver notifications
                val prevVersion = lastObservedChartVersion
                val prevColor = lastObservedColor
                val newColor = fam.currentChartColor()
                if (prevVersion != null && fam.chartVersion > prevVersion) {
                    if (prevColor != null && newColor.isHigherThan(prevColor) && fam.celebrationsEnabled) {
                        _celebrationToken.value = System.currentTimeMillis()
                    }
                    if (prefs.notificationsEnabled) {
                        if (prefs.notifyOnCaregiverUpdate && fam.lastUpdatedByUid != currentUserId) {
                            NotificationHelper.showCaregiverUpdateNotification(
                                context = appContext,
                                caregiverName = fam.lastUpdatedByName,
                                newColorLabel = fam.labelFor(newColor),
                            )
                        }
                        if (prefs.notifyOnPositiveMilestone && newColor == ChartColor.PINK && prevColor != ChartColor.PINK) {
                            NotificationHelper.showPositiveMilestoneNotification(
                                context = appContext,
                                milestoneTitle = "Positive milestone reached!",
                                milestoneBody = "${fam.childName} reached ${fam.labelFor(ChartColor.PINK)} today.",
                            )
                        }
                    }
                }
                lastObservedChartVersion = fam.chartVersion
                lastObservedColor = newColor
            }
        }
    }

    // --- ONBOARDING & FAMILY SHARING ---

    fun createFamily(childName: String, avatar: ChildAvatar) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            _errorMessage.value = null
            repository.ensureUserProfile()
            repository.createFamily(childName = childName, avatar = avatar)
                .onSuccess {
                    _accessRevoked.value = false
                    _snackbarMessages.tryEmit(
                        "Welcome! ${ChildPersonalizationHelpers.possessive(childName, "Your child")} chart is ready."
                    )
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not create family."
                }
            _isMutating.value = false
        }
    }

    fun acceptInvitation(code: String) {
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            _errorMessage.value = null
            repository.ensureUserProfile()
            repository.acceptInvitation(code)
                .onSuccess {
                    _accessRevoked.value = false
                    _snackbarMessages.tryEmit("Connected to family! Changes now sync in real time.")
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not accept invitation."
                }
            _isMutating.value = false
        }
    }

    fun generateInvitation(validHours: Int = 48, onCreated: (CaregiverInvitation) -> Unit = {}) {
        val fam = uiState.value.family ?: return
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.createInvitation(fam, validHours)
                .onSuccess { invite ->
                    _snackbarMessages.tryEmit("Single-use invite code ${invite.code} created.")
                    onCreated(invite)
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not generate invitation."
                }
            _isMutating.value = false
        }
    }

    fun generateChildDeviceInvitation(
        childProfileId: String = DEFAULT_CHILD_PROFILE_ID,
        validMinutes: Int = 15,
        onCreated: (CaregiverInvitation) -> Unit = {},
    ) {
        val fam = uiState.value.family ?: return
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            childDeviceRepo.createChildDeviceInvitation(fam, childProfileId, validMinutes)
                .onSuccess { invite ->
                    _snackbarMessages.tryEmit("Child pairing code ${invite.code} created (expires in ${validMinutes}m).")
                    onCreated(invite)
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not generate child pairing code."
                }
            _isMutating.value = false
        }
    }

    fun renameChildDevice(deviceUid: String, newNickname: String) {
        val fam = uiState.value.family ?: return
        viewModelScope.launch {
            childDeviceRepo.renameChildDevice(fam.id, deviceUid, newNickname)
                .onSuccess { _snackbarMessages.tryEmit("Device renamed to ${newNickname.trim()}.") }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Could not rename device." }
        }
    }

    fun revokeChildDevice(deviceUid: String) {
        val fam = uiState.value.family ?: return
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            childDeviceRepo.revokeChildDevice(fam.id, deviceUid)
                .onSuccess { res ->
                    val message = res.warning ?: if (res.alreadyRevoked) {
                        "Device was already revoked. Server access remains blocked and all child history is safe."
                    } else {
                        "Device access revoked immediately. Local cache clears when the device reconnects; all child history remains safe."
                    }
                    _snackbarMessages.tryEmit(message)
                }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Could not revoke device." }
            _isMutating.value = false
        }
    }

    fun acknowledgeChildRequest(requestId: String) {
        val fam = uiState.value.family ?: return
        viewModelScope.launch {
            childDeviceRepo.acknowledgeChildRequest(fam, requestId)
                .onSuccess { _snackbarMessages.tryEmit("Marked request as reviewed.") }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Could not acknowledge request." }
        }
    }

    fun submitChildViewRequest(requestType: ChildRequestType, detail: String) {
        val fam = uiState.value.family ?: return
        val proj = currentOrFallbackChildProfile(fam)
        viewModelScope.launch {
            childDeviceRepo.sendChildRequest(
                familyId = fam.id,
                childProfileId = proj.childProfileId,
                childName = fam.childName,
                deviceNickname = "Parent Device",
                requestType = requestType,
                detail = detail,
            ).onSuccess {
                _snackbarMessages.tryEmit("Shared with caregivers!")
                val merged = ChildPersonalizationHelpers.computeMergedAchievements(
                    existingEarned = proj.earnedAchievements,
                    mathTopicsSolved = proj.mathTopicsSolved,
                    worldPlacedCount = proj.parsedWorldScene().slots.size,
                    worldSavesCount = proj.worldSavesCount,
                    bodyDetectiveCount = proj.bodyDetectiveCount,
                    explorerSolvedCount = proj.explorerSolvedCount,
                    sentSelfAdvocacyRequest = true,
                )
                if (merged.size > proj.earnedAchievements.size) {
                    childDeviceRepo.updateChildSelfPersonalization(
                        familyId = fam.id,
                        childProfileId = proj.childProfileId,
                        earnedAchievements = merged,
                    )
                }
            }
        }
    }

    // --- CHILD PERSONALIZATION (CAREGIVER SETTINGS + TEMPORARY CHILD VIEW) ---

    private fun currentOrFallbackChildProfile(fam: Family): ChildProfileProjection =
        uiState.value.childProfile ?: ChildProfileProjection(
            id = DEFAULT_CHILD_PROFILE_ID,
            familyId = fam.id,
            childProfileId = DEFAULT_CHILD_PROFILE_ID,
            childName = fam.childName,
            childAvatarId = fam.childAvatarId,
            currentColor = fam.currentColor,
            colorLabels = fam.colorLabels,
            currentDayKey = fam.currentDayKey,
            celebrationsEnabled = fam.celebrationsEnabled,
            chartVersion = fam.chartVersion,
        )

    fun saveCaregiverPersonalization(
        interests: List<String>,
        favoriteColors: List<String>,
        enabledModules: List<String>,
        mathDifficulty: MathDifficulty,
        calmModeEnabled: Boolean,
        reduceAnimations: Boolean,
        soundEffectsEnabled: Boolean,
        customEncouragements: List<String>,
        reminders: List<String>,
    ) {
        val fam = uiState.value.family ?: return
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            childDeviceRepo.ensureChildProfileProjection(fam)
            childDeviceRepo.updateCaregiverPersonalizationSettings(
                familyId = fam.id,
                childProfileId = DEFAULT_CHILD_PROFILE_ID,
                interests = interests,
                favoriteColors = favoriteColors,
                enabledModules = enabledModules,
                mathDifficulty = mathDifficulty,
                calmModeEnabled = calmModeEnabled,
                reduceAnimations = reduceAnimations,
                soundEffectsEnabled = soundEffectsEnabled,
                customEncouragements = customEncouragements,
                reminders = reminders,
            ).onSuccess {
                _snackbarMessages.tryEmit("Child personalization saved and synced!")
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not save personalization."
            }
            _isMutating.value = false
        }
    }

    fun awardChildAchievement(achievementId: String) {
        val fam = uiState.value.family ?: return
        val proj = currentOrFallbackChildProfile(fam)
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            childDeviceRepo.ensureChildProfileProjection(fam)
            childDeviceRepo.awardChildAchievement(
                family = fam,
                currentProfile = proj,
                achievementId = achievementId,
            ).onSuccess {
                val title = AchievementCatalog.byId(achievementId)?.title ?: "Discovery"
                _snackbarMessages.tryEmit("Permanently awarded '$title' to ${fam.childName}!")
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not award achievement."
            }
            _isMutating.value = false
        }
    }

    fun toggleChildCalmMode(enabled: Boolean) {
        val fam = uiState.value.family ?: return
        viewModelScope.launch {
            childDeviceRepo.ensureChildProfileProjection(fam)
            childDeviceRepo.updateChildSelfPersonalization(
                familyId = fam.id,
                calmModeEnabled = enabled,
            ).onSuccess {
                _snackbarMessages.tryEmit(if (enabled) "Calm Mode on" else "Calm Mode off")
            }
        }
    }

    fun saveChildWorldAndAvatar(
        avatarId: String,
        outfitId: String,
        accessoryId: String,
        themeId: ChildThemeId,
        scene: ChildWorldScene,
    ) {
        val fam = uiState.value.family ?: return
        val proj = currentOrFallbackChildProfile(fam)
        viewModelScope.launch {
            childDeviceRepo.ensureChildProfileProjection(fam)
            val newWorldSaves = proj.worldSavesCount + 1L
            val merged = ChildPersonalizationHelpers.computeMergedAchievements(
                existingEarned = proj.earnedAchievements,
                mathTopicsSolved = proj.mathTopicsSolved,
                worldPlacedCount = scene.slots.size,
                worldSavesCount = newWorldSaves,
                bodyDetectiveCount = proj.bodyDetectiveCount,
                explorerSolvedCount = proj.explorerSolvedCount,
            )
            val newlyUnlocked = merged.keys - proj.earnedAchievements.keys
            childDeviceRepo.updateChildSelfPersonalization(
                familyId = fam.id,
                selectedTheme = themeId,
                childAvatarId = avatarId,
                avatarOutfit = outfitId,
                avatarAccessory = accessoryId,
                worldScene = scene,
                worldSavesCount = newWorldSaves,
                earnedAchievements = merged,
            ).onSuccess {
                val firstTitle = newlyUnlocked.firstOrNull()?.let { AchievementCatalog.byId(it)?.title }
                _snackbarMessages.tryEmit(
                    if (firstTitle != null) "New Discovery earned: $firstTitle!"
                    else "Saved ${fam.childName}'s world and theme!"
                )
            }
        }
    }

    fun changeChildMathDifficulty(difficulty: MathDifficulty) {
        val fam = uiState.value.family ?: return
        viewModelScope.launch {
            childDeviceRepo.ensureChildProfileProjection(fam)
            childDeviceRepo.updateChildSelfPersonalization(
                familyId = fam.id,
                mathDifficulty = difficulty,
            )
        }
    }

    fun recordChildMathSolved(topic: MathTopic, usedHintOrRetry: Boolean) {
        val fam = uiState.value.family ?: return
        val proj = currentOrFallbackChildProfile(fam)
        viewModelScope.launch {
            childDeviceRepo.ensureChildProfileProjection(fam)
            val updatedTopics = proj.mathTopicsSolved.toMutableMap().apply {
                put(topic.name, (this[topic.name] ?: 0L) + 1L)
            }
            val merged = ChildPersonalizationHelpers.computeMergedAchievements(
                existingEarned = proj.earnedAchievements,
                mathTopicsSolved = updatedTopics,
                worldPlacedCount = proj.parsedWorldScene().slots.size,
                worldSavesCount = proj.worldSavesCount,
                bodyDetectiveCount = proj.bodyDetectiveCount,
                explorerSolvedCount = proj.explorerSolvedCount,
                usedHintOrRetrySuccess = usedHintOrRetry,
            )
            val newlyUnlocked = merged.keys - proj.earnedAchievements.keys
            childDeviceRepo.updateChildSelfPersonalization(
                familyId = fam.id,
                mathTopicsSolved = updatedTopics,
                mathStreakBest = maxOf(proj.mathStreakBest, updatedTopics.values.sum()),
                earnedAchievements = merged,
            ).onSuccess {
                newlyUnlocked.firstOrNull()?.let { AchievementCatalog.byId(it)?.title }?.let { title ->
                    _snackbarMessages.tryEmit("New Discovery earned: $title!")
                }
            }
        }
    }

    fun recordChildBodyDetectiveCompleted() {
        val fam = uiState.value.family ?: return
        val proj = currentOrFallbackChildProfile(fam)
        viewModelScope.launch {
            childDeviceRepo.ensureChildProfileProjection(fam)
            val newCount = proj.bodyDetectiveCount + 1L
            val merged = ChildPersonalizationHelpers.computeMergedAchievements(
                existingEarned = proj.earnedAchievements,
                mathTopicsSolved = proj.mathTopicsSolved,
                worldPlacedCount = proj.parsedWorldScene().slots.size,
                worldSavesCount = proj.worldSavesCount,
                bodyDetectiveCount = newCount,
                explorerSolvedCount = proj.explorerSolvedCount,
            )
            val newlyUnlocked = merged.keys - proj.earnedAchievements.keys
            childDeviceRepo.updateChildSelfPersonalization(
                familyId = fam.id,
                bodyDetectiveCount = newCount,
                earnedAchievements = merged,
            ).onSuccess {
                newlyUnlocked.firstOrNull()?.let { AchievementCatalog.byId(it)?.title }?.let { title ->
                    _snackbarMessages.tryEmit("New Discovery earned: $title!")
                }
            }
        }
    }

    fun recordChildExplorerDiscoverySolved(isCircuit: Boolean) {
        val fam = uiState.value.family ?: return
        val proj = currentOrFallbackChildProfile(fam)
        viewModelScope.launch {
            childDeviceRepo.ensureChildProfileProjection(fam)
            val newCount = proj.explorerSolvedCount + 1L
            val merged = ChildPersonalizationHelpers.computeMergedAchievements(
                existingEarned = proj.earnedAchievements,
                mathTopicsSolved = proj.mathTopicsSolved,
                worldPlacedCount = proj.parsedWorldScene().slots.size,
                worldSavesCount = proj.worldSavesCount,
                bodyDetectiveCount = proj.bodyDetectiveCount,
                explorerSolvedCount = newCount,
                solvedCircuitQuest = isCircuit,
            )
            val newlyUnlocked = merged.keys - proj.earnedAchievements.keys
            childDeviceRepo.updateChildSelfPersonalization(
                familyId = fam.id,
                explorerSolvedCount = newCount,
                earnedAchievements = merged,
            ).onSuccess {
                newlyUnlocked.firstOrNull()?.let { AchievementCatalog.byId(it)?.title }?.let { title ->
                    _snackbarMessages.tryEmit("New Discovery earned: $title!")
                }
            }
        }
    }

    fun revokeInvitation(code: String) {
        viewModelScope.launch {
            repository.revokeInvitation(code)
                .onSuccess { _snackbarMessages.tryEmit("Invitation canceled.") }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Failed to cancel invitation." }
        }
    }

    fun revokeCaregiver(targetUid: String) {
        val fam = uiState.value.family ?: return
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.revokeCaregiverAccess(fam, targetUid, uiState.value.events)
                .onSuccess { _snackbarMessages.tryEmit("Caregiver access revoked immediately.") }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Could not revoke caregiver." }
            _isMutating.value = false
        }
    }

    fun leaveFamily() {
        val fam = uiState.value.family ?: return
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.leaveFamily(fam)
                .onSuccess { _snackbarMessages.tryEmit("You have left this family.") }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Could not leave family." }
            _isMutating.value = false
        }
    }

    // --- CHART ACTIONS & EMOTIONAL REGULATION ---

    fun recordChartChange(
        eventType: EventType,
        targetColor: ChartColor?,
        category: String?,
        polarity: CategoryPolarity,
        notes: String?,
        strategyUsed: String? = null,
        recoveryEvent: Boolean = false,
    ) {
        val fam = uiState.value.family ?: return
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.recordChartChange(
                family = fam,
                eventType = eventType,
                targetColor = targetColor,
                category = category,
                polarity = polarity,
                notes = notes,
                strategyUsed = strategyUsed,
                recoveryEvent = recoveryEvent,
            ).onSuccess { recorded ->
                val prefs = uiState.value.localPrefs
                if (recorded.parsedNewColor().isHigherThan(recorded.parsedPreviousColor()) && fam.celebrationsEnabled) {
                    _celebrationToken.value = System.currentTimeMillis()
                }
                if (prefs.notificationsEnabled && prefs.notifyOnPositiveMilestone && recorded.recoveryEvent) {
                    NotificationHelper.showPositiveMilestoneNotification(
                        context = appContext,
                        milestoneTitle = "Recovery recognized!",
                        milestoneBody = "${fam.childName} used a calming strategy and recovered from a tough moment.",
                    )
                }
                val label = fam.labelFor(recorded.parsedNewColor())
                _snackbarMessages.tryEmit(
                    if (recorded.recoveryEvent) "Recovery recognized! Clip is at $label."
                    else "Updated chart to $label."
                )
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Could not update chart."
            }
            _isMutating.value = false
        }
    }

    fun logRegulationStrategy(
        strategy: RegulationStrategy,
        recognizeRecoveryAndClipUp: Boolean,
        notes: String?,
    ) {
        val fam = uiState.value.family ?: return
        val current = fam.currentChartColor()
        val nextColor = if (recognizeRecoveryAndClipUp) current.clipUp() else current
        val isRecovery = current.isSupportZone() || recognizeRecoveryAndClipUp
        recordChartChange(
            eventType = EventType.REGULATION_STRATEGY,
            targetColor = nextColor,
            category = if (isRecovery) "Recovering after a difficult moment" else "Managing frustration",
            polarity = if (isRecovery) CategoryPolarity.RECOVERY else CategoryPolarity.POSITIVE,
            notes = notes,
            strategyUsed = strategy.title,
            recoveryEvent = isRecovery,
        )
    }

    fun undoMostRecentChange() {
        val fam = uiState.value.family ?: return
        val target = uiState.value.lastUndoableEvent ?: run {
            _snackbarMessages.tryEmit("Nothing to undo for today.")
            return
        }
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            val previousActive = uiState.value.events.firstOrNull {
                it.id != target.id &&
                    it.dayKey == fam.currentDayKey &&
                    !it.undone &&
                    it.parsedEventType() != EventType.DAILY_RESET &&
                    it.parsedEventType() != EventType.UNDO
            }?.id

            repository.undoLastEvent(fam, target, previousActive)
                .onSuccess {
                    val restoredLabel = fam.labelFor(target.parsedPreviousColor())
                    _snackbarMessages.tryEmit("Undid last change. Clip returned to $restoredLabel.")
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Unable to undo last change."
                }
            _isMutating.value = false
        }
    }

    // --- SETTINGS, CHILD MODE SECURITY & DATA PRIVACY ---

    fun updateFamilySettings(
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
    ) {
        val fam = uiState.value.family ?: return
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.updateFamilySettings(
                familyId = fam.id,
                childName = childName,
                childAvatarId = childAvatarId,
                colorLabels = colorLabels,
                customPositiveCategories = customPositiveCategories,
                customSupportCategories = customSupportCategories,
                timeZoneId = timeZoneId,
                autoResetEnabled = autoResetEnabled,
                resetHour = resetHour,
                resetMinute = resetMinute,
                celebrationsEnabled = celebrationsEnabled,
            ).onSuccess {
                _snackbarMessages.tryEmit("Family settings saved and synced.")
            }.onFailure { err ->
                _errorMessage.value = err.localizedMessage ?: "Failed to save settings."
            }
            _isMutating.value = false
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { localPrefsRepo.setThemeMode(mode) }
    }

    fun setChildModeActive(active: Boolean) {
        viewModelScope.launch { localPrefsRepo.setChildModeActive(active) }
    }

    fun saveParentalPin(pin: String, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            runCatching { localPrefsRepo.saveParentalPin(pin) }
                .onSuccess {
                    _snackbarMessages.tryEmit("Parental PIN saved securely on this device.")
                    onSaved()
                }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Invalid PIN." }
        }
    }

    fun verifyParentalPin(candidate: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = localPrefsRepo.verifyParentalPin(candidate)
            onResult(ok)
        }
    }

    fun setDeviceAuthForChildExit(enabled: Boolean) {
        viewModelScope.launch { localPrefsRepo.setDeviceAuthForChildExit(enabled) }
    }

    fun updateNotificationSettings(
        notificationsEnabled: Boolean,
        notifyOnCaregiverUpdate: Boolean,
        notifyOnPositiveMilestone: Boolean,
        checkInReminderEnabled: Boolean,
        checkInHour: Int,
        checkInMinute: Int,
    ) {
        viewModelScope.launch {
            localPrefsRepo.updateNotificationSettings(
                notificationsEnabled = notificationsEnabled,
                notifyOnCaregiverUpdate = notifyOnCaregiverUpdate,
                notifyOnPositiveMilestone = notifyOnPositiveMilestone,
                checkInReminderEnabled = checkInReminderEnabled,
                checkInHour = checkInHour,
                checkInMinute = checkInMinute,
            )
            NotificationHelper.ensureChannels(appContext)
            NotificationHelper.scheduleDailyCheckIn(
                context = appContext,
                enabled = notificationsEnabled && checkInReminderEnabled,
                hour = checkInHour,
                minute = checkInMinute,
            )
            _snackbarMessages.tryEmit("Notification preferences updated.")
        }
    }

    fun buildCsvExport(): String? {
        val fam = uiState.value.family ?: return null
        return InsightsEngine.exportEventsToCsv(fam, uiState.value.events)
    }

    fun buildJsonExport(): String? {
        val fam = uiState.value.family ?: return null
        return InsightsEngine.exportFamilyJson(fam, uiState.value.events)
    }

    fun permanentlyDeleteFamilyData() {
        val fam = uiState.value.family ?: return
        if (_isMutating.value) return
        viewModelScope.launch {
            _isMutating.value = true
            repository.deleteAllFamilyData(
                family = fam,
                events = uiState.value.events,
                invitations = uiState.value.invitations,
                childDevices = uiState.value.childDevices,
                childRequests = uiState.value.childRequests,
            )
                .onSuccess {
                    localPrefsRepo.setChildModeActive(false)
                    _snackbarMessages.tryEmit("All family records have been permanently deleted.")
                }
                .onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to delete family data."
                }
            _isMutating.value = false
        }
    }

    fun clearError() {
        _errorMessage.value = null
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private fun unwrapAndReport(source: String, error: Throwable) {
        val firestoreError = unwrapFirestoreError(error)
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Stream error in $source", root)
        _errorMessage.value = root.message ?: "Sync interrupted. Offline changes remain safely cached."
    }

    private data class Tuple4<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
    private data class Tuple5<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)

    companion object {
        private const val TAG = "AppViewModel"
        private const val STOP_TIMEOUT_MS = 5000L
    }
}
