package com.example.data

import android.util.Log
import com.example.model.AvatarAccessory
import com.example.model.AvatarOutfit
import com.example.model.CaregiverInvitation
import com.example.model.ChildAvatar
import com.example.model.ChildDeviceMembership
import com.example.model.ChildModuleId
import com.example.model.ChildProfileProjection
import com.example.model.ChildRequest
import com.example.model.ChildRequestType
import com.example.model.ChildThemeId
import com.example.model.ChildWorldScene
import com.example.model.DEFAULT_CHILD_PROFILE_ID
import com.example.model.DeviceSession
import com.example.model.Family
import com.example.model.InviteType
import com.example.model.MathDifficulty
import com.example.security.InviteCodeGenerator
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Date

data class SyncedChildProjection(
    val projection: ChildProfileProjection?,
    val isFromCache: Boolean,
    val hasPendingWrites: Boolean,
)

data class RevokeChildDeviceResult(
    val firestoreRevoked: Boolean,
    val authRevoked: Boolean,
    val alreadyRevoked: Boolean = false,
    val warning: String? = null,
)

/**
 * Thrown when the trusted pairing Cloud Function cannot be reached (network error, timeout,
 * 5xx outage, or undeployed endpoint). Never falls back to direct Firestore writes.
 */
class PairingBackendUnavailableException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/**
 * Dedicated repository for child-device pairing, child-facing projection sync, caregiver
 * device management, and child-initiated requests.
 *
 * Security boundary: Child-device methods NEVER read `/families/{familyId}` or
 * `/families/{familyId}/events`, ensuring private caregiver notes and analytics are never
 * fetched or cached on child devices.
 */
class ChildDeviceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    companion object {
        private const val TAG = "ChildDeviceRepo"
        private const val FUNCTIONS_BASE_URL =
            "https://us-central1-gen-lang-client-0259314891.cloudfunctions.net"
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("An active Firebase session is required.")

    // --- CAREGIVER-SIDE MIGRATION & CHILD PROFILE PROJECTION SYNC ---

    /**
     * Safe idempotent migration: ensures `/families/{familyId}/childProfiles/primary` exists
     * and stays synchronized with the caregiver's Family document.
     */
    suspend fun ensureChildProfileProjection(
        family: Family,
        childProfileId: String = DEFAULT_CHILD_PROFILE_ID,
    ): Result<Unit> {
        val path = "families/${family.id}/childProfiles/$childProfileId"
        return try {
            requireUserId()
            val docRef = db.collection("families")
                .document(family.id)
                .collection("childProfiles")
                .document(childProfileId)
            val alreadyExists = runCatching { docRef.get().await().exists() }.getOrDefault(false)
            val payload = FamilyRepository.buildChildProfileProjectionPayload(
                family = family,
                childProfileId = childProfileId,
                includeAvatarId = !alreadyExists,
            )
            docRef.set(payload, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Allows a paired child device OR caregiver to save ordinary child choices & self-directed
     * progress (theme, avatar/outfit/accessory, Calm Mode, Math Lab, My World, permanent auto-achievements).
     * Strictly matches the child-device allowlist in firestore.rules and NEVER touches behavior color.
     */
    suspend fun updateChildSelfPersonalization(
        familyId: String,
        childProfileId: String = DEFAULT_CHILD_PROFILE_ID,
        selectedTheme: ChildThemeId? = null,
        childAvatarId: String? = null,
        avatarOutfit: String? = null,
        avatarAccessory: String? = null,
        calmModeEnabled: Boolean? = null,
        mathDifficulty: MathDifficulty? = null,
        mathTopicsSolved: Map<String, Long>? = null,
        mathStreakBest: Long? = null,
        worldScene: ChildWorldScene? = null,
        worldSavesCount: Long? = null,
        bodyDetectiveCount: Long? = null,
        explorerSolvedCount: Long? = null,
        earnedAchievements: Map<String, Long>? = null,
    ): Result<Unit> {
        val path = "families/$familyId/childProfiles/$childProfileId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (selectedTheme != null) updates["selectedTheme"] = selectedTheme.name
            if (childAvatarId != null) updates["childAvatarId"] = ChildAvatar.fromId(childAvatarId).id
            if (avatarOutfit != null) updates["avatarOutfit"] = AvatarOutfit.fromId(avatarOutfit).id
            if (avatarAccessory != null) updates["avatarAccessory"] = AvatarAccessory.fromId(avatarAccessory).id
            if (calmModeEnabled != null) updates["calmModeEnabled"] = calmModeEnabled
            if (mathDifficulty != null) updates["mathDifficulty"] = mathDifficulty.name
            if (mathTopicsSolved != null) updates["mathTopicsSolved"] = mathTopicsSolved
            if (mathStreakBest != null) updates["mathStreakBest"] = mathStreakBest.coerceAtLeast(0L)
            if (worldScene != null) updates["worldScene"] = worldScene.toFirestoreMap()
            if (worldSavesCount != null) updates["worldSavesCount"] = worldSavesCount.coerceAtLeast(0L)
            if (bodyDetectiveCount != null) updates["bodyDetectiveCount"] = bodyDetectiveCount.coerceAtLeast(0L)
            if (explorerSolvedCount != null) updates["explorerSolvedCount"] = explorerSolvedCount.coerceAtLeast(0L)
            if (earnedAchievements != null) updates["earnedAchievements"] = earnedAchievements

            db.collection("families")
                .document(familyId)
                .collection("childProfiles")
                .document(childProfileId)
                .update(updates)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Caregiver-only personalization settings update (interests, enabled modules, math difficulty,
     * sensory preferences, custom encouragements, and optional gentle reminders).
     */
    suspend fun updateCaregiverPersonalizationSettings(
        familyId: String,
        childProfileId: String = DEFAULT_CHILD_PROFILE_ID,
        interests: List<String>,
        favoriteColors: List<String>,
        enabledModules: List<String>,
        mathDifficulty: MathDifficulty,
        calmModeEnabled: Boolean,
        reduceAnimations: Boolean,
        soundEffectsEnabled: Boolean,
        customEncouragements: List<String>,
        reminders: List<String>,
    ): Result<Unit> {
        val path = "families/$familyId/childProfiles/$childProfileId"
        return try {
            requireUserId()
            val safeModules = (enabledModules + ChildModuleId.MY_TOOLBOX.name)
                .filter { ChildModuleId.fromRaw(it) != null }
                .distinct()
            val payload = mapOf<String, Any>(
                "interests" to interests.map { it.trim().take(40) }.filter { it.isNotBlank() }.distinct().take(12),
                "favoriteColors" to favoriteColors.map { it.trim().take(24) }.filter { it.isNotBlank() }.distinct().take(6),
                "enabledModules" to safeModules,
                "mathDifficulty" to mathDifficulty.name,
                "calmModeEnabled" to calmModeEnabled,
                "reduceAnimations" to reduceAnimations,
                "soundEffectsEnabled" to soundEffectsEnabled,
                "customEncouragements" to customEncouragements.map { it.trim().take(120) }.filter { it.isNotBlank() }.distinct().take(15),
                "reminders" to reminders.map { it.trim().take(80) }.filter { it.isNotBlank() }.distinct().take(10),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("families")
                .document(familyId)
                .collection("childProfiles")
                .document(childProfileId)
                .update(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Caregiver permanently awards a personal achievement (append-only, never removable).
     */
    suspend fun awardChildAchievement(
        family: Family,
        currentProfile: ChildProfileProjection,
        achievementId: String,
        childProfileId: String = DEFAULT_CHILD_PROFILE_ID,
    ): Result<Unit> {
        val path = "families/${family.id}/childProfiles/$childProfileId"
        return try {
            val uid = requireUserId()
            val caregiverName = (family.memberNames[uid] ?: auth.currentUser?.displayName ?: "Parent").take(40)
            val nowMs = System.currentTimeMillis()
            val mergedEarned = currentProfile.earnedAchievements.toMutableMap().apply {
                putIfAbsent(achievementId, nowMs)
            }
            val mergedAwarded = currentProfile.caregiverAwardedAchievements.toMutableMap().apply {
                putIfAbsent(achievementId, caregiverName)
            }
            db.collection("families")
                .document(family.id)
                .collection("childProfiles")
                .document(childProfileId)
                .update(
                    mapOf(
                        "earnedAchievements" to mergedEarned,
                        "caregiverAwardedAchievements" to mergedAwarded,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CAREGIVER-SIDE CHILD INVITATIONS & DEVICE MANAGEMENT ---

    /**
     * Any authorized caregiver in the family can generate an 8-character single-use child
     * invitation code expiring after 15 minutes by default.
     */
    suspend fun createChildDeviceInvitation(
        family: Family,
        childProfileId: String = DEFAULT_CHILD_PROFILE_ID,
        validMinutes: Int = 15,
    ): Result<CaregiverInvitation> {
        var path = "invitations"
        return try {
            val uid = requireUserId()
            require(uid in family.memberUids) { "Only authorized caregivers can create child pairing codes." }

            // Ensure child-facing projection exists before the child device pairs
            ensureChildProfileProjection(family, childProfileId)

            val code = InviteCodeGenerator.generateCode()
            val inviteRef = db.collection("invitations").document(code)
            path = inviteRef.path

            val boundedMinutes = validMinutes.coerceIn(5, 60)
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + boundedMinutes * 60_000L))
            val caregiverName = (family.memberNames[uid] ?: auth.currentUser?.displayName ?: "Caregiver").take(80)

            val payload = mapOf<String, Any>(
                "inviteType" to InviteType.CHILD_DEVICE.name,
                "familyId" to family.id,
                "childProfileId" to childProfileId,
                "familyChildName" to family.childName.take(40),
                "createdByUid" to uid,
                "createdByName" to caregiverName,
                "status" to "PENDING",
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            inviteRef.set(payload).await()

            Result.success(
                CaregiverInvitation(
                    code = code,
                    inviteType = InviteType.CHILD_DEVICE.name,
                    familyId = family.id,
                    childProfileId = childProfileId,
                    familyChildName = family.childName,
                    createdByUid = uid,
                    createdByName = caregiverName,
                    status = "PENDING",
                    expiresAt = expiresAt,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeChildDevices(familyId: String, currentUserId: String): Flow<List<ChildDeviceMembership>> = flow {
        val path = "families/$familyId/childDevices"
        emitAll(
            db.collection("families")
                .document(familyId)
                .collection("childDevices")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ChildDeviceMembership::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.pairedAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logListenerErrorIfStillSignedIn(currentUserId, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun renameChildDevice(
        familyId: String,
        deviceUid: String,
        newNickname: String,
    ): Result<Unit> {
        val path = "families/$familyId/childDevices/$deviceUid"
        return try {
            requireUserId()
            val clean = newNickname.trim().take(40)
            require(clean.isNotBlank()) { "Please enter a device nickname." }
            db.collection("families")
                .document(familyId)
                .collection("childDevices")
                .document(deviceUid)
                .update(
                    mapOf(
                        "deviceNickname" to clean,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Remotely revokes a paired child device without deleting the child profile, behavior history,
     * or any other family data. Calls the trusted Cloud Function first (atomic read-before-write
     * Firestore revocation + Auth custom-claim/token revocation) and reports partial failures cleanly.
     */
    suspend fun revokeChildDevice(
        familyId: String,
        deviceUid: String,
    ): Result<RevokeChildDeviceResult> {
        val path = "families/$familyId/childDevices/$deviceUid"
        return try {
            val caregiverUid = requireUserId()

            val backendRes = tryCallCloudFunction(
                endpoint = "$FUNCTIONS_BASE_URL/revokeChildDevice",
                body = JSONObject().apply {
                    put("familyId", familyId)
                    put("deviceUid", deviceUid)
                },
            )
            if (backendRes.isSuccess) {
                val json = backendRes.getOrThrow()
                return Result.success(
                    RevokeChildDeviceResult(
                        firestoreRevoked = json.optBoolean("firestoreRevoked", true),
                        authRevoked = json.optBoolean("authRevoked", true),
                        alreadyRevoked = json.optBoolean("alreadyRevoked", false),
                        warning = json.optString("warning").takeIf { it.isNotBlank() },
                    )
                )
            }

            val err = backendRes.exceptionOrNull()
            if (err is CloudFunctionRejectionException) {
                return Result.failure(IllegalStateException(err.message))
            }

            // If the revocation Cloud Function is temporarily unreachable, still revoke Firestore
            // access immediately under caregiver security rules and warn clearly about Auth tokens.
            val deviceRef = db.collection("families")
                .document(familyId)
                .collection("childDevices")
                .document(deviceUid)
            val sessionRef = db.collection("deviceSessions").document(deviceUid)

            val batch = db.batch()
            batch.update(
                deviceRef,
                mapOf(
                    "status" to "REVOKED",
                    "revokedAt" to FieldValue.serverTimestamp(),
                    "revokedByUid" to caregiverUid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                sessionRef,
                mapOf(
                    "status" to "REVOKED",
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(
                RevokeChildDeviceResult(
                    firestoreRevoked = true,
                    authRevoked = false,
                    warning = "Firestore access was blocked immediately, but the backend revocation service was unreachable for Auth token cleanup. Local cache on the child device clears when it reconnects.",
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CAREGIVER-SIDE CHILD REQUESTS ---

    fun observeChildRequests(familyId: String, currentUserId: String): Flow<List<ChildRequest>> = flow {
        val path = "families/$familyId/childRequests"
        emitAll(
            db.collection("families")
                .document(familyId)
                .collection("childRequests")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ChildRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logListenerErrorIfStillSignedIn(currentUserId, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun acknowledgeChildRequest(
        family: Family,
        requestId: String,
    ): Result<Unit> {
        val path = "families/${family.id}/childRequests/$requestId"
        return try {
            val uid = requireUserId()
            val caregiverName = (family.memberNames[uid] ?: auth.currentUser?.displayName ?: "Parent").take(80)
            db.collection("families")
                .document(family.id)
                .collection("childRequests")
                .document(requestId)
                .update(
                    mapOf(
                        "status" to "ACKNOWLEDGED",
                        "acknowledgedByName" to caregiverName,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CHILD-DEVICE-SIDE PAIRING, SYNC & REQUESTS ---

    /**
     * Atomically redeems an 8-character single-use CHILD_DEVICE invitation exclusively through
     * the trusted Cloud Function backend (server-side committed rate limiting, multi-factor abuse
     * protection, atomic redemption, and Auth custom claims).
     *
     * Security guarantee: Never falls back to direct client Firestore writes.
     */
    suspend fun redeemChildInvitation(
        rawCode: String,
        deviceNickname: String,
        installId: String? = null,
    ): Result<DeviceSession> {
        val code = InviteCodeGenerator.normalizeCode(rawCode)
        return try {
            val deviceUid = requireUserId()
            if (code.length != 8 || !code.all { it.isLetterOrDigit() }) {
                return Result.failure(
                    IllegalArgumentException("Please enter the 8-character pairing code from a parent.")
                )
            }
            val cleanNickname = deviceNickname.trim().ifBlank { "Child Device" }.take(40)

            val fnResult = tryCallCloudFunction(
                endpoint = "$FUNCTIONS_BASE_URL/redeemChildInvitation",
                body = JSONObject().apply {
                    put("inviteCode", code)
                    put("deviceNickname", cleanNickname)
                    if (!installId.isNullOrBlank()) {
                        put("installId", installId.trim().take(128))
                    }
                },
            )
            if (fnResult.isSuccess) {
                val json = fnResult.getOrThrow()
                val fid = json.optString("familyId")
                val profileId = json.optString("childProfileId", DEFAULT_CHILD_PROFILE_ID)
                if (fid.isNotBlank()) {
                    // Refresh ID token so new custom claims take effect immediately
                    runCatching { auth.currentUser?.getIdToken(true)?.await() }
                    return Result.success(
                        DeviceSession(
                            id = deviceUid,
                            deviceUid = deviceUid,
                            familyId = fid,
                            childProfileId = profileId,
                            role = "CHILD_DEVICE",
                            status = "ACTIVE",
                            pairedViaInviteCode = code,
                        )
                    )
                }
                return Result.failure(
                    PairingBackendUnavailableException(
                        "Pairing service returned an incomplete response. Please try again."
                    )
                )
            }

            val err = fnResult.exceptionOrNull()
            if (err is CloudFunctionRejectionException) {
                return Result.failure(IllegalStateException(err.message))
            }
            Result.failure(
                PairingBackendUnavailableException(
                    "The pairing service is temporarily unavailable. Check your internet connection or ask a parent to verify Firebase Cloud Functions are deployed, then tap Retry.",
                    err,
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                PairingBackendUnavailableException(
                    "Unable to reach the pairing service right now. Please check your connection and tap Retry.",
                    e,
                )
            )
        }
    }

    fun observeDeviceSession(deviceUid: String): Flow<DeviceSession?> = flow {
        val path = "deviceSessions/$deviceUid"
        emitAll(
            db.collection("deviceSessions")
                .document(deviceUid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            DeviceSession::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logListenerErrorIfStillSignedIn(deviceUid, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeChildDeviceMembership(familyId: String, deviceUid: String): Flow<ChildDeviceMembership?> = flow {
        val path = "families/$familyId/childDevices/$deviceUid"
        emitAll(
            db.collection("families")
                .document(familyId)
                .collection("childDevices")
                .document(deviceUid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            ChildDeviceMembership::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logListenerErrorIfStillSignedIn(deviceUid, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    /**
     * Observes ONLY the sanitized child-facing projection document with MetadataChanges.INCLUDE
     * so the child device knows whether the currently shown state is live or from offline cache.
     */
    fun observeChildProfileProjection(
        familyId: String,
        childProfileId: String,
        deviceUid: String,
    ): Flow<SyncedChildProjection> = flow {
        val path = "families/$familyId/childProfiles/$childProfileId"
        emitAll(
            db.collection("families")
                .document(familyId)
                .collection("childProfiles")
                .document(childProfileId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    val proj = if (snap.exists()) {
                        snap.toObject(
                            ChildProfileProjection::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                    SyncedChildProjection(
                        projection = proj,
                        isFromCache = snap.metadata.isFromCache,
                        hasPendingWrites = snap.metadata.hasPendingWrites(),
                    )
                }
                .catch { error ->
                    logListenerErrorIfStillSignedIn(deviceUid, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeOwnChildRequests(familyId: String, deviceUid: String): Flow<List<ChildRequest>> = flow {
        val path = "families/$familyId/childRequests"
        emitAll(
            db.collection("families")
                .document(familyId)
                .collection("childRequests")
                .whereEqualTo("deviceUid", deviceUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ChildRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                        .take(10)
                }
                .catch { error ->
                    logListenerErrorIfStillSignedIn(deviceUid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun updateDeviceSyncHeartbeat(familyId: String, deviceUid: String): Result<Unit> {
        val path = "families/$familyId/childDevices/$deviceUid"
        return try {
            requireUserId()
            db.collection("families")
                .document(familyId)
                .collection("childDevices")
                .document(deviceUid)
                .update(
                    mapOf(
                        "lastSyncAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Heartbeat errors are non-fatal (e.g., offline)
            Log.d(TAG, "Heartbeat skipped ($path): ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Submits a restricted child-initiated request (break, help, feeling, water/snack, strategy used)
     * for caregivers to review. NEVER modifies the child's behavior color.
     */
    suspend fun sendChildRequest(
        familyId: String,
        childProfileId: String,
        childName: String,
        deviceNickname: String,
        requestType: ChildRequestType,
        detail: String,
    ): Result<Unit> {
        val requestId = InviteCodeGenerator.newClientRequestId("req")
        val path = "families/$familyId/childRequests/$requestId"
        return try {
            val uid = requireUserId()
            val cleanDetail = detail.trim().ifBlank { requestType.title }.take(80)
            val payload = mapOf<String, Any>(
                "familyId" to familyId,
                "childProfileId" to childProfileId,
                "childName" to childName.trim().ifBlank { "Child" }.take(40),
                "deviceUid" to uid,
                "deviceNickname" to deviceNickname.trim().ifBlank { "Child Device" }.take(40),
                "requestType" to requestType.name,
                "detail" to cleanDetail,
                "status" to "NEW",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("families")
                .document(familyId)
                .collection("childRequests")
                .document(requestId)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- CLOUD FUNCTION HTTP BRIDGE (NO EXTRA DEPENDENCIES REQUIRED) ---

    private class CloudFunctionRejectionException(message: String) : Exception(message)

    private suspend fun tryCallCloudFunction(
        endpoint: String,
        body: JSONObject,
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        try {
            val token = auth.currentUser?.getIdToken(false)?.await()?.token
                ?: return@withContext Result.failure(IllegalStateException("Missing Firebase ID token"))

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5_000
                readTimeout = 8_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Authorization", "Bearer $token")
            }

            try {
                conn.outputStream.use { os ->
                    os.write(body.toString().toByteArray(Charsets.UTF_8))
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val rawResponse = stream?.bufferedReader()?.use { it.readText() }.orEmpty()

                if (code in 200..299) {
                    val json = if (rawResponse.isNotBlank()) JSONObject(rawResponse) else JSONObject()
                    Result.success(json)
                } else {
                    val parsedJson = runCatching { JSONObject(rawResponse) }.getOrNull()
                    val serverError = parsedJson?.optString("error")?.takeIf { it.isNotBlank() }
                    val isStructuredRejection =
                        code in listOf(400, 401, 403, 409, 410, 429) ||
                            (code == 404 && serverError != null)
                    if (isStructuredRejection) {
                        Result.failure(
                            CloudFunctionRejectionException(
                                serverError ?: "Request was rejected by the pairing server."
                            )
                        )
                    } else {
                        Result.failure(
                            PairingBackendUnavailableException(
                                "Trusted backend unavailable (HTTP $code)."
                            )
                        )
                    }
                }
            } finally {
                conn.disconnect()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun logListenerErrorIfStillSignedIn(
        expectedUid: String,
        error: Throwable,
        operationType: OperationType,
        path: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: error
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, operationType, path)
        }
    }
}
