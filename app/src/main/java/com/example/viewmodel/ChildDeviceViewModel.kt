package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.ChildDeviceAuthHelper
import com.example.data.CachedChildSnapshot
import com.example.data.ChildDeviceRepository
import com.example.data.LocalPreferencesRepository
import com.example.data.NetworkMonitor
import com.example.data.PairingBackendUnavailableException
import com.example.model.ChartColor
import com.example.model.ChildDeviceMembership
import com.example.model.ChildPersonalizationHelpers
import com.example.model.ChildProfileProjection
import com.example.model.ChildRequest
import com.example.model.ChildRequestType
import com.example.model.ChildThemeId
import com.example.model.ChildWorldScene
import com.example.model.DeviceSession
import com.example.model.MathDifficulty
import com.example.model.MathTopic
import com.example.model.AchievementCatalog
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PairedChildDeviceUiState(
    val isLoading: Boolean = true,
    val session: DeviceSession? = null,
    val membership: ChildDeviceMembership? = null,
    val projection: ChildProfileProjection? = null,
    val cachedFallback: CachedChildSnapshot? = null,
    val ownRequests: List<ChildRequest> = emptyList(),
    val isOnline: Boolean = true,
    val isFromCache: Boolean = false,
    val lastSyncedAtMs: Long = 0L,
    val celebrationToken: Long = 0L,
    val isRevoked: Boolean = false,
    val isSubmittingRequest: Boolean = false,
    val isPairing: Boolean = false,
    val pairingError: String? = null,
    val isRetryablePairingError: Boolean = false,
    val pairingLockoutUntilMs: Long = 0L,
) {
    val isOfflineOrStale: Boolean
        get() = !isOnline || isFromCache || (projection == null && cachedFallback != null)

    val effectiveProjection: ChildProfileProjection?
        get() = projection ?: cachedFallback?.let { c ->
            ChildProfileProjection(
                id = c.childProfileId,
                familyId = c.familyId,
                childProfileId = c.childProfileId,
                childName = c.childName,
                childAvatarId = c.childAvatarId,
                avatarOutfit = c.avatarOutfit,
                avatarAccessory = c.avatarAccessory,
                selectedTheme = c.selectedTheme,
                calmModeEnabled = c.calmModeEnabled,
                currentColor = c.currentColor,
                currentDayKey = c.currentDayKey,
            )
        }

    val effectiveDeviceNickname: String
        get() = membership?.deviceNickname?.takeIf { it.isNotBlank() }
            ?: cachedFallback?.deviceNickname
            ?: "Child Device"
}

/**
 * Dedicated ViewModel for paired child devices authenticated via Firebase Anonymous Auth.
 * Strictly isolated from caregiver documents: observes ONLY deviceSessions/{uid},
 * childDevices/{uid}, childProfiles/{childProfileId}, and own childRequests.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChildDeviceViewModel(
    appContext: Context,
    private val childRepo: ChildDeviceRepository,
    private val localPrefsRepo: LocalPreferencesRepository,
    val deviceUid: String,
) : ViewModel() {

    private val _isRevoked = MutableStateFlow(false)
    private val _isPairing = MutableStateFlow(false)
    private val _pairingError = MutableStateFlow<String?>(null)
    private val _isRetryablePairingError = MutableStateFlow(false)
    private val _isSubmittingRequest = MutableStateFlow(false)
    private val _celebrationToken = MutableStateFlow(0L)
    private val _sessionResolved = MutableStateFlow(false)
    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private var lastObservedColor: ChartColor? = null
    private var lastObservedVersion: Long? = null
    private var lastHeartbeatSentMs: Long = 0L

    private val isOnlineFlow: StateFlow<Boolean> = NetworkMonitor.observeIsOnline(appContext)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    private val localPrefsFlow = localPrefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), com.example.data.LocalAppPreferences())

    private val sessionFlow: StateFlow<DeviceSession?> = childRepo.observeDeviceSession(deviceUid)
        .map { session ->
            _sessionResolved.value = true
            session
        }
        .catch { err ->
            _sessionResolved.value = true
            val fsErr = unwrapFirestoreError(err)
            if (fsErr == null && err is CancellationException) throw err
            if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                handleRevocationDetected()
            }
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val activeSessionKeyFlow = sessionFlow
        .map { s ->
            if (s != null && s.isActive && s.familyId.isNotBlank()) {
                s.familyId to s.childProfileId
            } else {
                null
            }
        }
        .distinctUntilChanged()

    private val membershipFlow: StateFlow<ChildDeviceMembership?> = activeSessionKeyFlow
        .flatMapLatest { pair ->
            if (pair == null) flowOf(null)
            else childRepo.observeChildDeviceMembership(pair.first, deviceUid).catch { err ->
                val fsErr = unwrapFirestoreError(err)
                if (fsErr == null && err is CancellationException) throw err
                if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    handleRevocationDetected()
                }
                emit(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val projectionFlow = activeSessionKeyFlow
        .flatMapLatest { pair ->
            if (pair == null) flowOf<com.example.data.SyncedChildProjection?>(null)
            else childRepo.observeChildProfileProjection(pair.first, pair.second, deviceUid)
                .map<com.example.data.SyncedChildProjection, com.example.data.SyncedChildProjection?> { it }
                .catch { err ->
                    val fsErr = unwrapFirestoreError(err)
                    if (fsErr == null && err is CancellationException) throw err
                    if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        handleRevocationDetected()
                    }
                    emit(null)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val ownRequestsFlow: StateFlow<List<ChildRequest>> = activeSessionKeyFlow
        .flatMapLatest { pair ->
            if (pair == null) flowOf(emptyList())
            else childRepo.observeOwnChildRequests(pair.first, deviceUid).catch { err ->
                val fsErr = unwrapFirestoreError(err)
                if (fsErr == null && err is CancellationException) throw err
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val uiState: StateFlow<PairedChildDeviceUiState> = combine(
        combine(sessionFlow, membershipFlow, projectionFlow, ownRequestsFlow, isOnlineFlow) { s, m, p, reqs, online ->
            DataBundle(s, m, p, reqs, online)
        },
        combine(localPrefsFlow, _sessionResolved, _isRevoked, _celebrationToken, _isSubmittingRequest) { lp, res, rev, cel, sub ->
            MetaBundle(lp, res, rev, cel, sub)
        },
        combine(_isPairing, _pairingError, _isRetryablePairingError) { pairing, err, retryable ->
            Triple(pairing, err, retryable)
        },
    ) { data, meta, pairingMeta ->
        val revokedNow = meta.revoked ||
            (data.session != null && !data.session.isActive) ||
            (data.membership != null && !data.membership.isActive)
        val cached = if (revokedNow) null else meta.prefs.cachedChildSnapshot
        val proj = if (revokedNow) null else data.syncedProjection?.projection
        val lastSyncMs = if (proj != null && data.syncedProjection?.isFromCache == false) {
            maxOf(meta.prefs.cachedChildSnapshot?.lastSyncedAtMs ?: 0L, proj.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
        } else {
            cached?.lastSyncedAtMs ?: 0L
        }

        val waitingForProjection = data.session?.isActive == true && !revokedNow && proj == null && cached == null && data.online

        PairedChildDeviceUiState(
            isLoading = (!meta.sessionResolved && cached == null) || waitingForProjection,
            session = data.session,
            membership = data.membership,
            projection = proj,
            cachedFallback = cached,
            ownRequests = if (revokedNow) emptyList() else data.requests,
            isOnline = data.online,
            isFromCache = data.syncedProjection?.isFromCache ?: (proj == null && cached != null),
            lastSyncedAtMs = lastSyncMs,
            celebrationToken = meta.celebrationToken,
            isRevoked = revokedNow,
            isSubmittingRequest = meta.isSubmittingRequest,
            isPairing = pairingMeta.first,
            pairingError = pairingMeta.second,
            isRetryablePairingError = pairingMeta.third,
            pairingLockoutUntilMs = meta.prefs.pairingLockoutUntilMs,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        initialValue = PairedChildDeviceUiState(isLoading = true),
    )

    init {
        // Detect remote revocation immediately and wipe locally cached child data
        viewModelScope.launch {
            combine(sessionFlow, membershipFlow) { s, m -> s to m }.collect { (s, m) ->
                if ((s != null && !s.isActive) || (m != null && !m.isActive)) {
                    handleRevocationDetected()
                }
            }
        }

        // Persist sanitized child-only cache, trigger upward celebration, and update throttled sync heartbeat
        viewModelScope.launch {
            combine(projectionFlow, membershipFlow, isOnlineFlow) { p, m, online ->
                Triple(p, m, online)
            }.collect { (synced, membership, online) ->
                val proj = synced?.projection ?: return@collect
                if (_isRevoked.value) return@collect

                val newColor = proj.currentChartColor()
                val prevVersion = lastObservedVersion
                val prevColor = lastObservedColor
                if (prevVersion != null && proj.chartVersion > prevVersion) {
                    if (prevColor != null && newColor.isHigherThan(prevColor) && proj.celebrationsEnabled) {
                        _celebrationToken.value = System.currentTimeMillis()
                    }
                }
                lastObservedVersion = proj.chartVersion
                lastObservedColor = newColor

                if (!synced.isFromCache && online) {
                    val now = System.currentTimeMillis()
                    val nick = membership?.deviceNickname ?: "Child Device"
                    localPrefsRepo.saveChildSnapshot(proj, nick, now)
                    if (now - lastHeartbeatSentMs >= HEARTBEAT_INTERVAL_MS) {
                        lastHeartbeatSentMs = now
                        childRepo.updateDeviceSyncHeartbeat(proj.familyId, deviceUid)
                    }
                }
            }
        }
    }

    fun redeemPairingCode(rawCode: String, deviceNickname: String) {
        if (_isPairing.value) return
        val now = System.currentTimeMillis()
        val lockout = uiState.value.pairingLockoutUntilMs
        if (lockout > now) {
            val minsLeft = ((lockout - now) / 60_000L).coerceAtLeast(1L)
            _pairingError.value = "Too many attempts. Please wait $minsLeft minute(s) and try again."
            return
        }

        viewModelScope.launch {
            _isPairing.value = true
            _pairingError.value = null
            _isRetryablePairingError.value = false
            val installId = localPrefsRepo.getOrCreateDeviceInstallId()
            childRepo.redeemChildInvitation(rawCode, deviceNickname, installId)
                .onSuccess {
                    localPrefsRepo.resetPairingAttempts()
                    _isRevoked.value = false
                    _snackbarMessages.tryEmit("Connected! Opening your color chart.")
                }
                .onFailure { err ->
                    if (err is PairingBackendUnavailableException) {
                        _isRetryablePairingError.value = true
                        _pairingError.value = err.localizedMessage
                            ?: "The pairing service is temporarily unavailable. Please tap Retry."
                    } else {
                        val newLockout = localPrefsRepo.recordFailedPairingAttempt()
                        _pairingError.value = if (newLockout > System.currentTimeMillis()) {
                            "Too many incorrect attempts. Please wait 15 minutes before trying again."
                        } else {
                            err.localizedMessage ?: "Unable to connect with that code."
                        }
                    }
                }
            _isPairing.value = false
        }
    }

    fun sendChildRequest(requestType: ChildRequestType, detail: String) {
        val state = uiState.value
        val proj = state.effectiveProjection ?: return
        if (state.isRevoked || _isSubmittingRequest.value) return

        viewModelScope.launch {
            _isSubmittingRequest.value = true
            childRepo.sendChildRequest(
                familyId = proj.familyId,
                childProfileId = proj.childProfileId,
                childName = proj.childName,
                deviceNickname = state.effectiveDeviceNickname,
                requestType = requestType,
                detail = detail,
            ).onSuccess {
                _snackbarMessages.tryEmit("Sent to your parents!")
                unlockSelfAdvocacyAchievementIfNeeded(proj)
            }.onFailure { err ->
                val fsErr = unwrapFirestoreError(err)
                if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    handleRevocationDetected()
                } else {
                    _snackbarMessages.tryEmit("Saved offline — will send when back online.")
                }
            }
            _isSubmittingRequest.value = false
        }
    }

    fun toggleCalmMode(enabled: Boolean) {
        val proj = uiState.value.effectiveProjection ?: return
        if (uiState.value.isRevoked) return
        viewModelScope.launch {
            childRepo.updateChildSelfPersonalization(
                familyId = proj.familyId,
                childProfileId = proj.childProfileId,
                calmModeEnabled = enabled,
            ).onSuccess {
                _snackbarMessages.tryEmit(if (enabled) "Calm Mode on" else "Calm Mode off")
            }.onFailure { handlePersonalizationError(it) }
        }
    }

    fun saveWorldAndAvatar(
        avatarId: String,
        outfitId: String,
        accessoryId: String,
        themeId: ChildThemeId,
        scene: ChildWorldScene,
    ) {
        val proj = uiState.value.effectiveProjection ?: return
        if (uiState.value.isRevoked) return
        viewModelScope.launch {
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
            childRepo.updateChildSelfPersonalization(
                familyId = proj.familyId,
                childProfileId = proj.childProfileId,
                selectedTheme = themeId,
                childAvatarId = avatarId,
                avatarOutfit = outfitId,
                avatarAccessory = accessoryId,
                worldScene = scene,
                worldSavesCount = newWorldSaves,
                earnedAchievements = merged,
            ).onSuccess {
                emitAchievementOrSuccess(newlyUnlocked, "Saved your world and theme!")
            }.onFailure { handlePersonalizationError(it) }
        }
    }

    fun changeMathDifficulty(difficulty: MathDifficulty) {
        val proj = uiState.value.effectiveProjection ?: return
        if (uiState.value.isRevoked) return
        viewModelScope.launch {
            childRepo.updateChildSelfPersonalization(
                familyId = proj.familyId,
                childProfileId = proj.childProfileId,
                mathDifficulty = difficulty,
            ).onFailure { handlePersonalizationError(it) }
        }
    }

    fun recordMathExerciseSolved(topic: MathTopic, usedHintOrRetry: Boolean) {
        val proj = uiState.value.effectiveProjection ?: return
        if (uiState.value.isRevoked) return
        viewModelScope.launch {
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
            childRepo.updateChildSelfPersonalization(
                familyId = proj.familyId,
                childProfileId = proj.childProfileId,
                mathTopicsSolved = updatedTopics,
                mathStreakBest = maxOf(proj.mathStreakBest, updatedTopics.values.sum()),
                earnedAchievements = merged,
            ).onSuccess {
                if (newlyUnlocked.isNotEmpty()) emitAchievementOrSuccess(newlyUnlocked, null)
            }.onFailure { handlePersonalizationError(it) }
        }
    }

    fun recordBodyDetectiveCompleted() {
        val proj = uiState.value.effectiveProjection ?: return
        if (uiState.value.isRevoked) return
        viewModelScope.launch {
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
            childRepo.updateChildSelfPersonalization(
                familyId = proj.familyId,
                childProfileId = proj.childProfileId,
                bodyDetectiveCount = newCount,
                earnedAchievements = merged,
            ).onSuccess {
                if (newlyUnlocked.isNotEmpty()) emitAchievementOrSuccess(newlyUnlocked, null)
            }.onFailure { handlePersonalizationError(it) }
        }
    }

    fun recordExplorerDiscoverySolved(isCircuit: Boolean) {
        val proj = uiState.value.effectiveProjection ?: return
        if (uiState.value.isRevoked) return
        viewModelScope.launch {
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
            childRepo.updateChildSelfPersonalization(
                familyId = proj.familyId,
                childProfileId = proj.childProfileId,
                explorerSolvedCount = newCount,
                earnedAchievements = merged,
            ).onSuccess {
                if (newlyUnlocked.isNotEmpty()) emitAchievementOrSuccess(newlyUnlocked, null)
            }.onFailure { handlePersonalizationError(it) }
        }
    }

    private suspend fun unlockSelfAdvocacyAchievementIfNeeded(proj: ChildProfileProjection) {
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
            childRepo.updateChildSelfPersonalization(
                familyId = proj.familyId,
                childProfileId = proj.childProfileId,
                earnedAchievements = merged,
            )
        }
    }

    private fun emitAchievementOrSuccess(newlyUnlocked: Set<String>, fallbackMessage: String?) {
        val firstTitle = newlyUnlocked.firstOrNull()?.let { AchievementCatalog.byId(it)?.title }
        if (firstTitle != null) {
            _snackbarMessages.tryEmit("New Discovery earned: $firstTitle!")
        } else if (fallbackMessage != null) {
            _snackbarMessages.tryEmit(fallbackMessage)
        }
    }

    private fun handlePersonalizationError(err: Throwable) {
        val fsErr = unwrapFirestoreError(err)
        if (fsErr?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            handleRevocationDetected()
        } else {
            _snackbarMessages.tryEmit("Saved locally — will sync when back online.")
        }
    }

    fun clearPairingError() {
        _pairingError.value = null
        _isRetryablePairingError.value = false
    }

    fun returnToWelcomeAfterRevocation() {
        viewModelScope.launch {
            localPrefsRepo.clearChildDeviceLocalCache()
            ChildDeviceAuthHelper.signOutChildDevice()
        }
    }

    private fun handleRevocationDetected() {
        if (_isRevoked.value) return
        _isRevoked.value = true
        Log.i(TAG, "Child device revocation detected for $deviceUid — clearing local cached family data.")
        viewModelScope.launch {
            localPrefsRepo.clearChildDeviceLocalCache()
        }
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private data class DataBundle(
        val session: DeviceSession?,
        val membership: ChildDeviceMembership?,
        val syncedProjection: com.example.data.SyncedChildProjection?,
        val requests: List<ChildRequest>,
        val online: Boolean,
    )

    private data class MetaBundle(
        val prefs: com.example.data.LocalAppPreferences,
        val sessionResolved: Boolean,
        val revoked: Boolean,
        val celebrationToken: Long,
        val isSubmittingRequest: Boolean,
    )

    companion object {
        private const val TAG = "ChildDeviceViewModel"
        private const val STOP_TIMEOUT_MS = 5000L
        private const val HEARTBEAT_INTERVAL_MS = 120_000L
    }
}
