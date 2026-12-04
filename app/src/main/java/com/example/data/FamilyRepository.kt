package com.example.data

import android.content.Context
import com.example.R
import com.example.model.BehaviorEvent
import com.example.model.CaregiverInvitation
import com.example.model.CategoryPolarity
import com.example.model.ChartColor
import com.example.model.ChildAvatar
import com.example.model.ChildDeviceMembership
import com.example.model.ChildRequest
import com.example.model.DEFAULT_CHILD_PROFILE_ID
import com.example.model.DailyRoutineClock
import com.example.model.EventType
import com.example.model.Family
import com.example.model.InviteType
import com.example.model.UserProfile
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
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Date
import java.util.TimeZone

data class SyncedFamily(
    val family: Family?,
    val isFromCache: Boolean,
    val hasPendingWrites: Boolean,
)

/**
 * Primary Firestore repository for My Color Day.
 * Uses the provisioned custom database ID (R.string.firestore_database_id), persistent local
 * caching for offline reliability, transactions + offline WriteBatch fallback for safe
 * concurrent updates, and strict alignment with firestore.rules.
 */
class FamilyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        provideFirestoreInstance(context.applicationContext)
    )

    companion object {
        @Volatile
        private var configuredDbId: String? = null

        fun provideFirestoreInstance(context: Context): FirebaseFirestore {
            val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(databaseId)
            if (configuredDbId != databaseId) {
                synchronized(this) {
                    if (configuredDbId != databaseId) {
                        try {
                            instance.firestoreSettings = firestoreSettings {
                                setLocalCacheSettings(
                                    PersistentCacheSettings.newBuilder()
                                        .setSizeBytes(50L * 1024L * 1024L)
                                        .build()
                                )
                            }
                        } catch (_: IllegalStateException) {
                            // Settings already initialized on this instance
                        }
                        configuredDbId = databaseId
                    }
                }
            }
            return instance
        }

        private const val OFFLINE_COMMIT_ACK_TIMEOUT_MS = 2_500L

        fun buildChildProfileProjectionPayload(
            family: Family,
            childProfileId: String = DEFAULT_CHILD_PROFILE_ID,
            overrideColor: ChartColor? = null,
            overrideDayKey: String? = null,
            overrideChartVersion: Long? = null,
            includeAvatarId: Boolean = true,
        ): Map<String, Any> = buildMap {
            put("familyId", family.id)
            put("childProfileId", childProfileId)
            put("childName", family.childName.trim().ifBlank { "Child" }.take(40))
            if (includeAvatarId) {
                put("childAvatarId", ChildAvatar.fromId(family.childAvatarId).id)
            }
            put("currentColor", (overrideColor ?: family.currentChartColor()).name)
            put("currentDayKey", overrideDayKey ?: family.currentDayKey)
            put("colorLabels", ChartColor.entries.associate { c -> c.name to family.labelFor(c).take(40) })
            put("celebrationsEnabled", family.celebrationsEnabled)
            put("chartVersion", overrideChartVersion ?: family.chartVersion)
            put("updatedAt", FieldValue.serverTimestamp())
        }
    }

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun currentCaregiverDisplayName(): String {
        val user = auth.currentUser
        val candidate = user?.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")?.trim()?.takeIf { it.isNotBlank() }
            ?: "Caregiver"
        return candidate.take(80)
    }

    // --- USER PROFILE ---

    suspend fun ensureUserProfile(): Result<UserProfile> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            val displayName = currentCaregiverDisplayName()
            val email = auth.currentUser?.email?.take(160)
            if (!snap.exists()) {
                val payload = mapOf(
                    "uid" to uid,
                    "displayName" to displayName,
                    "email" to email,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
                Result.success(UserProfile(id = uid, uid = uid, displayName = displayName, email = email))
            } else {
                val existingProfile = snap.toObject(
                    UserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ) ?: UserProfile(id = uid, uid = uid, displayName = displayName, email = email)
                Result.success(existingProfile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logListenerErrorIfStillSignedIn(userId, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    // --- FAMILY OBSERVATION & CREATION ---

    fun observeFamily(familyId: String, currentUserId: String): Flow<Family?> =
        observeFamilyWithMetadata(familyId, currentUserId).map { it.family }

    /**
     * Observes the family document with MetadataChanges.INCLUDE so caregiver screens can clearly
     * distinguish server-confirmed live data from offline cache or locally queued writes.
     */
    fun observeFamilyWithMetadata(familyId: String, currentUserId: String): Flow<SyncedFamily> = flow {
        val path = "families/$familyId"
        emitAll(
            db.collection("families").document(familyId)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    val fam = if (snap.exists()) {
                        snap.toObject(
                            Family::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    } else {
                        null
                    }
                    SyncedFamily(
                        family = fam,
                        isFromCache = snap.metadata.isFromCache,
                        hasPendingWrites = snap.metadata.hasPendingWrites(),
                    )
                }
                .catch { error ->
                    logListenerErrorIfStillSignedIn(currentUserId, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeEvents(familyId: String, currentUserId: String): Flow<List<BehaviorEvent>> = flow {
        val path = "families/$familyId/events"
        emitAll(
            db.collection("families")
                .document(familyId)
                .collection("events")
                .whereArrayContains("memberUids", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        BehaviorEvent::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logListenerErrorIfStillSignedIn(currentUserId, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeMyInvitations(currentUserId: String): Flow<List<CaregiverInvitation>> = flow {
        val path = "invitations"
        emitAll(
            db.collection("invitations")
                .whereEqualTo("createdByUid", currentUserId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        CaregiverInvitation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    logListenerErrorIfStillSignedIn(currentUserId, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createFamily(
        childName: String,
        avatar: ChildAvatar,
        timeZoneId: String = TimeZone.getDefault().id,
    ): Result<String> {
        var path = "families"
        return try {
            val uid = requireUserId()
            val cleanName = childName.trim().ifBlank { "Child" }.take(40)
            val caregiverName = currentCaregiverDisplayName()
            val tz = DailyRoutineClock.safeTimeZone(timeZoneId).id.take(64)
            val todayKey = DailyRoutineClock.effectiveDayKey(
                nowMillis = System.currentTimeMillis(),
                timeZoneId = tz,
                resetHour = 5,
                resetMinute = 0,
            )

            val familyRef = db.collection("families").document()
            path = familyRef.path
            val userRef = db.collection("users").document(uid)

            val familyPayload = mapOf<String, Any>(
                "ownerUid" to uid,
                "memberUids" to listOf(uid),
                "memberNames" to mapOf(uid to caregiverName),
                "childName" to cleanName,
                "childAvatarId" to avatar.id,
                "currentColor" to ChartColor.GREEN.name,
                "currentDayKey" to todayKey,
                "lastUpdatedByUid" to uid,
                "lastUpdatedByName" to caregiverName,
                "chartVersion" to 1L,
                "colorLabels" to ChartColor.defaultLabelsMap(),
                "customPositiveCategories" to emptyList<String>(),
                "customSupportCategories" to emptyList<String>(),
                "timeZoneId" to tz,
                "autoResetEnabled" to true,
                "resetHour" to 5L,
                "resetMinute" to 0L,
                "celebrationsEnabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val childProfileRef = familyRef.collection("childProfiles").document(DEFAULT_CHILD_PROFILE_ID)
            val childProjectionPayload = mapOf<String, Any>(
                "familyId" to familyRef.id,
                "childProfileId" to DEFAULT_CHILD_PROFILE_ID,
                "childName" to cleanName,
                "childAvatarId" to avatar.id,
                "currentColor" to ChartColor.GREEN.name,
                "currentDayKey" to todayKey,
                "colorLabels" to ChartColor.defaultLabelsMap(),
                "celebrationsEnabled" to true,
                "chartVersion" to 1L,
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            val batch = db.batch()
            batch.set(familyRef, familyPayload)
            batch.set(childProfileRef, childProjectionPayload)
            batch.update(
                userRef,
                mapOf(
                    "familyId" to familyRef.id,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(familyRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- INVITATIONS & CAREGIVER SHARING ---

    suspend fun createInvitation(
        family: Family,
        validHours: Int = 48,
    ): Result<CaregiverInvitation> {
        var path = "invitations"
        return try {
            val uid = requireUserId()
            require(family.ownerUid == uid) { "Only the family owner can generate caregiver invitations." }
            val code = InviteCodeGenerator.generateCode()
            val inviteRef = db.collection("invitations").document(code)
            path = inviteRef.path

            val boundedHours = validHours.coerceIn(1, 160) // <= 7 days rule cap
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + boundedHours * 3600_000L))
            val caregiverName = family.memberNames[uid] ?: currentCaregiverDisplayName()

            val payload = mapOf<String, Any>(
                "inviteType" to InviteType.CAREGIVER.name,
                "familyId" to family.id,
                "familyChildName" to family.childName.take(40),
                "createdByUid" to uid,
                "createdByName" to caregiverName.take(80),
                "status" to "PENDING",
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )

            inviteRef.set(payload).await()
            Result.success(
                CaregiverInvitation(
                    code = code,
                    inviteType = InviteType.CAREGIVER.name,
                    familyId = family.id,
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

    suspend fun revokeInvitation(inviteCode: String): Result<Unit> {
        val code = InviteCodeGenerator.normalizeCode(inviteCode)
        val path = "invitations/$code"
        return try {
            requireUserId()
            require(InviteCodeGenerator.isValidCodeFormat(code)) { "Invalid invitation code." }
            db.collection("invitations").document(code).update(
                mapOf(
                    "status" to "REVOKED",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptInvitation(rawCode: String): Result<String> {
        val code = InviteCodeGenerator.normalizeCode(rawCode)
        var path = "invitations/$code"
        return try {
            val uid = requireUserId()
            if (!InviteCodeGenerator.isValidCodeFormat(code)) {
                return Result.failure(IllegalArgumentException("Please enter a valid invitation code."))
            }

            val inviteRef = db.collection("invitations").document(code)
            val inviteSnap = inviteRef.get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Invitation code not found. Double-check the letters and numbers."))
            }

            val invite = inviteSnap.toObject(
                CaregiverInvitation::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            ) ?: return Result.failure(IllegalStateException("Invitation data is incomplete."))

            if (invite.parsedInviteType() != InviteType.CAREGIVER) {
                return Result.failure(
                    IllegalStateException("This code is for pairing a child's device. Use 'Connect My Device' on the child's device instead.")
                )
            }
            if (invite.status != "PENDING") {
                return Result.failure(IllegalStateException("This invitation has already been used or revoked."))
            }
            val expiresAtMillis = invite.expiresAt?.toDate()?.time ?: 0L
            if (expiresAtMillis <= System.currentTimeMillis()) {
                return Result.failure(IllegalStateException("This invitation has expired. Please ask for a new code."))
            }
            if (invite.createdByUid == uid) {
                return Result.failure(IllegalStateException("You created this invitation. Share it with another caregiver to join."))
            }

            val caregiverName = currentCaregiverDisplayName()
            val familyRef = db.collection("families").document(invite.familyId)
            val userRef = db.collection("users").document(uid)
            path = familyRef.path

            // Atomic WriteBatch: rules verify get(invite) is PENDING & unexpired AND getAfter(invite) is ACCEPTED by uid
            val batch = db.batch()
            batch.update(
                inviteRef,
                mapOf(
                    "status" to "ACCEPTED",
                    "usedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                familyRef,
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "memberNames.$uid" to caregiverName,
                    "lastAcceptedInviteCode" to code,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                userRef,
                mapOf(
                    "familyId" to invite.familyId,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(invite.familyId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Synchronizes denormalized memberUids on historical events when a caregiver joins or is revoked.
     */
    suspend fun syncEventMemberUids(family: Family, events: List<BehaviorEvent>): Result<Unit> {
        val path = "families/${family.id}/events"
        return try {
            requireUserId()
            val targetMembers = family.memberUids
            val mismatched = events.filter { it.memberUids.toSet() != targetMembers.toSet() }
            if (mismatched.isEmpty()) return Result.success(Unit)

            mismatched.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ev ->
                    val ref = db.collection("families").document(family.id)
                        .collection("events").document(ev.id)
                    batch.update(
                        ref,
                        mapOf(
                            "memberUids" to targetMembers,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeCaregiverAccess(
        family: Family,
        targetUid: String,
        knownEvents: List<BehaviorEvent>,
    ): Result<Unit> {
        val path = "families/${family.id}"
        return try {
            val uid = requireUserId()
            require(family.ownerUid == uid) { "Only the family owner can revoke caregiver access." }
            require(targetUid != family.ownerUid) { "The family owner cannot be revoked." }

            val updatedMembers = family.memberUids.filter { it != targetUid }
            val familyRef = db.collection("families").document(family.id)
            familyRef.update(
                mapOf(
                    "memberUids" to updatedMembers,
                    "memberNames.$targetUid" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // Immediately remove revoked caregiver from denormalized event memberUids
            knownEvents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ev ->
                    val ref = familyRef.collection("events").document(ev.id)
                    batch.update(
                        ref,
                        mapOf(
                            "memberUids" to updatedMembers,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveFamily(family: Family): Result<Unit> {
        val path = "families/${family.id}"
        return try {
            val uid = requireUserId()
            require(family.ownerUid != uid) { "Family owners should delete the family rather than leave." }
            val familyRef = db.collection("families").document(family.id)
            val userRef = db.collection("users").document(uid)
            val batch = db.batch()
            batch.update(
                familyRef,
                mapOf(
                    "memberUids" to FieldValue.arrayRemove(uid),
                    "memberNames.$uid" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.update(
                userRef,
                mapOf(
                    "familyId" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CHART UPDATES, REGULATION LOGGING, UNDO & DAILY RESET ---

    suspend fun recordChartChange(
        family: Family,
        eventType: EventType,
        targetColor: ChartColor?,
        category: String?,
        polarity: CategoryPolarity,
        notes: String?,
        strategyUsed: String? = null,
        recoveryEvent: Boolean = false,
        clientRequestId: String = InviteCodeGenerator.newClientRequestId("evt"),
    ): Result<BehaviorEvent> {
        val path = "families/${family.id}/events/$clientRequestId"
        return try {
            val uid = requireUserId()
            val caregiverName = (family.memberNames[uid] ?: currentCaregiverDisplayName()).take(80)
            val nowMs = System.currentTimeMillis()
            val dayKey = DailyRoutineClock.effectiveDayKey(
                nowMillis = nowMs,
                timeZoneId = family.timeZoneId,
                resetHour = family.resetHour.toInt(),
                resetMinute = family.resetMinute.toInt(),
            )
            val hourOfDay = DailyRoutineClock.localHourOfDay(nowMs, family.timeZoneId).toLong()
            val cleanCategory = category?.trim()?.takeIf { it.isNotBlank() }?.take(80)
            val cleanNotes = notes?.trim()?.takeIf { it.isNotBlank() }?.take(500)
            val cleanStrategy = strategyUsed?.trim()?.takeIf { it.isNotBlank() }?.take(80)

            val familyRef = db.collection("families").document(family.id)
            val eventRef = familyRef.collection("events").document(clientRequestId)

            val computeNewColor: (ChartColor) -> ChartColor = { current ->
                when (eventType) {
                    EventType.CLIP_UP -> current.clipUp()
                    EventType.CLIP_DOWN -> current.clipDown()
                    EventType.RESET_GREEN, EventType.DAILY_RESET -> ChartColor.GREEN
                    EventType.REGULATION_STRATEGY -> targetColor ?: current
                    else -> targetColor ?: current
                }
            }

            try {
                // Online path: Firestore transaction serializes simultaneous caregiver updates cleanly
                val recorded = db.runTransaction { tx ->
                    val childProfileRef = familyRef.collection("childProfiles").document(DEFAULT_CHILD_PROFILE_ID)
                    val latestFamilySnap = tx.get(familyRef)
                    val existingEventSnap = tx.get(eventRef)
                    val childProfileSnap = tx.get(childProfileRef)
                    if (existingEventSnap.exists()) {
                        // Idempotent duplicate submission guard
                        return@runTransaction existingEventSnap.toObject(
                            BehaviorEvent::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )!!
                    }
                    val latestColor = ChartColor.fromRaw(latestFamilySnap.getString("currentColor"))
                    val latestVersion = latestFamilySnap.getLong("chartVersion") ?: family.chartVersion
                    @Suppress("UNCHECKED_CAST")
                    val latestMembers = (latestFamilySnap.get("memberUids") as? List<String>) ?: family.memberUids
                    val computedNew = computeNewColor(latestColor)
                    val isRecovery = recoveryEvent ||
                        (latestColor.isSupportZone() && computedNew.isHigherThan(latestColor)) ||
                        cleanCategory.equals("Recovering after a difficult moment", ignoreCase = true)

                    val effectivePolarity = if (isRecovery) CategoryPolarity.RECOVERY else polarity

                    val eventPayload = buildEventPayload(
                        familyId = family.id,
                        childProfileId = DEFAULT_CHILD_PROFILE_ID,
                        memberUids = latestMembers,
                        dayKey = dayKey,
                        eventType = eventType,
                        previousColor = latestColor,
                        newColor = computedNew,
                        caregiverUid = uid,
                        caregiverName = caregiverName,
                        category = cleanCategory,
                        polarity = effectivePolarity,
                        strategyUsed = cleanStrategy,
                        recoveryEvent = isRecovery,
                        notes = cleanNotes,
                        clientRequestId = clientRequestId,
                        hourOfDay = hourOfDay,
                    )

                    tx.set(eventRef, eventPayload)
                    tx.update(
                        familyRef,
                        mapOf(
                            "currentColor" to computedNew.name,
                            "currentDayKey" to dayKey,
                            "lastEventId" to clientRequestId,
                            "lastUpdatedByUid" to uid,
                            "lastUpdatedByName" to caregiverName,
                            "chartVersion" to (latestVersion + 1L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    // Preserve child's customized avatar if childProfile already exists
                    tx.set(
                        childProfileRef,
                        buildChildProfileProjectionPayload(
                            family = family,
                            overrideColor = computedNew,
                            overrideDayKey = dayKey,
                            overrideChartVersion = latestVersion + 1L,
                            includeAvatarId = !childProfileSnap.exists(),
                        ),
                        SetOptions.merge(),
                    )
                    BehaviorEvent(
                        id = clientRequestId,
                        familyId = family.id,
                        childProfileId = DEFAULT_CHILD_PROFILE_ID,
                        memberUids = latestMembers,
                        dayKey = dayKey,
                        eventType = eventType.name,
                        previousColor = latestColor.name,
                        newColor = computedNew.name,
                        caregiverUid = uid,
                        caregiverName = caregiverName,
                        category = cleanCategory,
                        categoryPolarity = effectivePolarity.name,
                        strategyUsed = cleanStrategy,
                        recoveryEvent = isRecovery,
                        notes = cleanNotes,
                        undone = false,
                        clientRequestId = clientRequestId,
                        hourOfDay = hourOfDay,
                    )
                }.await()
                Result.success(recorded)
            } catch (txError: FirebaseFirestoreException) {
                if (txError.code != FirebaseFirestoreException.Code.UNAVAILABLE) {
                    throw txError
                }
                // Offline fallback: WriteBatch queues locally with FieldValue.increment(1) & idempotent doc ID.
                // Bounded ack wait prevents UI deadlock while offline (Firestore local cache writes immediately).
                val current = family.currentChartColor()
                val computedNew = computeNewColor(current)
                val isRecovery = recoveryEvent ||
                    (current.isSupportZone() && computedNew.isHigherThan(current)) ||
                    cleanCategory.equals("Recovering after a difficult moment", ignoreCase = true)
                val effectivePolarity = if (isRecovery) CategoryPolarity.RECOVERY else polarity

                val eventPayload = buildEventPayload(
                    familyId = family.id,
                    childProfileId = DEFAULT_CHILD_PROFILE_ID,
                    memberUids = family.memberUids,
                    dayKey = dayKey,
                    eventType = eventType,
                    previousColor = current,
                    newColor = computedNew,
                    caregiverUid = uid,
                    caregiverName = caregiverName,
                    category = cleanCategory,
                    polarity = effectivePolarity,
                    strategyUsed = cleanStrategy,
                    recoveryEvent = isRecovery,
                    notes = cleanNotes,
                    clientRequestId = clientRequestId,
                    hourOfDay = hourOfDay,
                )

                val childProfileRef = familyRef.collection("childProfiles").document(DEFAULT_CHILD_PROFILE_ID)
                val batch = db.batch()
                batch.set(eventRef, eventPayload)
                batch.update(
                    familyRef,
                    mapOf(
                        "currentColor" to computedNew.name,
                        "currentDayKey" to dayKey,
                        "lastEventId" to clientRequestId,
                        "lastUpdatedByUid" to uid,
                        "lastUpdatedByName" to caregiverName,
                        "chartVersion" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                batch.set(
                    childProfileRef,
                    buildChildProfileProjectionPayload(
                        family = family,
                        overrideColor = computedNew,
                        overrideDayKey = dayKey,
                        overrideChartVersion = family.chartVersion + 1L,
                        includeAvatarId = false,
                    ),
                    SetOptions.merge(),
                )
                val commitTask = batch.commit()
                withTimeoutOrNull(OFFLINE_COMMIT_ACK_TIMEOUT_MS) { commitTask.await() }
                Result.success(
                    BehaviorEvent(
                        id = clientRequestId,
                        familyId = family.id,
                        childProfileId = DEFAULT_CHILD_PROFILE_ID,
                        memberUids = family.memberUids,
                        dayKey = dayKey,
                        eventType = eventType.name,
                        previousColor = current.name,
                        newColor = computedNew.name,
                        caregiverUid = uid,
                        caregiverName = caregiverName,
                        category = cleanCategory,
                        categoryPolarity = effectivePolarity.name,
                        strategyUsed = cleanStrategy,
                        recoveryEvent = isRecovery,
                        notes = cleanNotes,
                        undone = false,
                        clientRequestId = clientRequestId,
                        hourOfDay = hourOfDay,
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun undoLastEvent(
        family: Family,
        targetEvent: BehaviorEvent,
        previousActiveEventId: String?,
    ): Result<Unit> {
        val path = "families/${family.id}/events/${targetEvent.id}"
        return try {
            val uid = requireUserId()
            require(!targetEvent.undone) { "This change has already been undone." }
            val caregiverName = (family.memberNames[uid] ?: currentCaregiverDisplayName()).take(80)
            val familyRef = db.collection("families").document(family.id)
            val eventRef = familyRef.collection("events").document(targetEvent.id)

            val batch = db.batch()
            batch.update(
                eventRef,
                mapOf(
                    "undone" to true,
                    "undoneByUid" to uid,
                    "undoneByName" to caregiverName,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            val familyUpdate = mutableMapOf<String, Any>(
                "currentColor" to targetEvent.previousColor,
                "lastUpdatedByUid" to uid,
                "lastUpdatedByName" to caregiverName,
                "chartVersion" to FieldValue.increment(1),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (previousActiveEventId != null) {
                familyUpdate["lastEventId"] = previousActiveEventId
            } else {
                familyUpdate["lastEventId"] = FieldValue.delete()
            }
            val childProfileRef = familyRef.collection("childProfiles").document(DEFAULT_CHILD_PROFILE_ID)
            batch.update(familyRef, familyUpdate)
            batch.set(
                childProfileRef,
                buildChildProfileProjectionPayload(
                    family = family,
                    overrideColor = targetEvent.parsedPreviousColor(),
                    overrideChartVersion = family.chartVersion + 1L,
                    includeAvatarId = false,
                ),
                SetOptions.merge(),
            )
            val commitTask = batch.commit()
            withTimeoutOrNull(OFFLINE_COMMIT_ACK_TIMEOUT_MS) { commitTask.await() }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Idempotent daily auto-reset: starts a new day at GREEN while preserving all previous days' records.
     */
    suspend fun performDailyResetIfNeeded(family: Family, nowMillis: Long = System.currentTimeMillis()): Result<Boolean> {
        if (!DailyRoutineClock.shouldTriggerAutoReset(family, nowMillis)) {
            return Result.success(false)
        }
        val targetDayKey = DailyRoutineClock.effectiveDayKey(
            nowMillis = nowMillis,
            timeZoneId = family.timeZoneId,
            resetHour = family.resetHour.toInt(),
            resetMinute = family.resetMinute.toInt(),
        )
        val resetEventId = "daily_reset_$targetDayKey"
        val path = "families/${family.id}/events/$resetEventId"

        return try {
            val uid = requireUserId()
            val caregiverName = (family.memberNames[uid] ?: currentCaregiverDisplayName()).take(80)
            val familyRef = db.collection("families").document(family.id)
            val eventRef = familyRef.collection("events").document(resetEventId)
            val hourOfDay = DailyRoutineClock.localHourOfDay(nowMillis, family.timeZoneId).toLong()

            val didReset = db.runTransaction { tx ->
                val childProfileRef = familyRef.collection("childProfiles").document(DEFAULT_CHILD_PROFILE_ID)
                val famSnap = tx.get(familyRef)
                val existingReset = tx.get(eventRef)
                val childProfileSnap = tx.get(childProfileRef)
                val currentDay = famSnap.getString("currentDayKey").orEmpty()
                val autoEnabled = famSnap.getBoolean("autoResetEnabled") ?: true
                if (!autoEnabled || currentDay >= targetDayKey || existingReset.exists()) {
                    return@runTransaction false
                }
                val prevColor = ChartColor.fromRaw(famSnap.getString("currentColor"))
                val version = famSnap.getLong("chartVersion") ?: family.chartVersion
                @Suppress("UNCHECKED_CAST")
                val members = (famSnap.get("memberUids") as? List<String>) ?: family.memberUids

                tx.set(
                    eventRef,
                    buildEventPayload(
                        familyId = family.id,
                        childProfileId = DEFAULT_CHILD_PROFILE_ID,
                        memberUids = members,
                        dayKey = targetDayKey,
                        eventType = EventType.DAILY_RESET,
                        previousColor = prevColor,
                        newColor = ChartColor.GREEN,
                        caregiverUid = uid,
                        caregiverName = caregiverName,
                        category = "Fresh start for a new day",
                        polarity = CategoryPolarity.NEUTRAL,
                        strategyUsed = null,
                        recoveryEvent = false,
                        notes = null,
                        clientRequestId = resetEventId,
                        hourOfDay = hourOfDay,
                    ),
                )
                tx.update(
                    familyRef,
                    mapOf(
                        "currentColor" to ChartColor.GREEN.name,
                        "currentDayKey" to targetDayKey,
                        "lastEventId" to FieldValue.delete(),
                        "lastUpdatedByUid" to uid,
                        "lastUpdatedByName" to caregiverName,
                        "chartVersion" to (version + 1L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                tx.set(
                    childProfileRef,
                    buildChildProfileProjectionPayload(
                        family = family,
                        overrideColor = ChartColor.GREEN,
                        overrideDayKey = targetDayKey,
                        overrideChartVersion = version + 1L,
                        includeAvatarId = !childProfileSnap.exists(),
                    ),
                    SetOptions.merge(),
                )
                true
            }.await()
            Result.success(didReset)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- SETTINGS & PRIVACY ---

    suspend fun updateFamilySettings(
        familyId: String,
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
    ): Result<Unit> {
        val path = "families/$familyId"
        return try {
            requireUserId()
            val sanitizedLabels = ChartColor.entries.associate { c ->
                c.name to (colorLabels[c.name]?.trim()?.takeIf { it.isNotBlank() } ?: c.defaultLabel).take(40)
            }
            val sanitizedPositive = customPositiveCategories
                .map { it.trim().take(60) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(20)
            val sanitizedSupport = customSupportCategories
                .map { it.trim().take(60) }
                .filter { it.isNotBlank() }
                .distinct()
                .take(20)

            val cleanChildName = childName.trim().ifBlank { "Child" }.take(40)
            val cleanAvatarId = ChildAvatar.fromId(childAvatarId).id
            val familyRef = db.collection("families").document(familyId)
            val childProfileRef = familyRef.collection("childProfiles").document(DEFAULT_CHILD_PROFILE_ID)

            val snap = familyRef.get().await()
            val currentColor = ChartColor.fromRaw(snap.getString("currentColor"))
            val currentDayKey = snap.getString("currentDayKey").orEmpty()
            val chartVersion = snap.getLong("chartVersion") ?: 1L

            val batch = db.batch()
            batch.update(
                familyRef,
                mapOf(
                    "childName" to cleanChildName,
                    "childAvatarId" to cleanAvatarId,
                    "colorLabels" to sanitizedLabels,
                    "customPositiveCategories" to sanitizedPositive,
                    "customSupportCategories" to sanitizedSupport,
                    "timeZoneId" to DailyRoutineClock.safeTimeZone(timeZoneId).id.take(64),
                    "autoResetEnabled" to autoResetEnabled,
                    "resetHour" to resetHour.coerceIn(0, 23).toLong(),
                    "resetMinute" to resetMinute.coerceIn(0, 59).toLong(),
                    "celebrationsEnabled" to celebrationsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.set(
                childProfileRef,
                mapOf(
                    "familyId" to familyId,
                    "childProfileId" to DEFAULT_CHILD_PROFILE_ID,
                    "childName" to cleanChildName,
                    "childAvatarId" to cleanAvatarId,
                    "currentColor" to currentColor.name,
                    "currentDayKey" to currentDayKey,
                    "colorLabels" to sanitizedLabels,
                    "celebrationsEnabled" to celebrationsEnabled,
                    "chartVersion" to chartVersion,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
                SetOptions.merge(),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Permanently deletes all family events, invitations created by the owner, the family document,
     * and detaches the owner's profile link.
     */
    suspend fun deleteAllFamilyData(
        family: Family,
        events: List<BehaviorEvent>,
        invitations: List<CaregiverInvitation>,
        childDevices: List<ChildDeviceMembership> = emptyList(),
        childRequests: List<ChildRequest> = emptyList(),
    ): Result<Unit> {
        val path = "families/${family.id}"
        return try {
            val uid = requireUserId()
            require(family.ownerUid == uid) { "Only the family owner can permanently delete family data." }

            val familyRef = db.collection("families").document(family.id)
            events.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { ev -> batch.delete(familyRef.collection("events").document(ev.id)) }
                batch.commit().await()
            }

            childRequests.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { req -> batch.delete(familyRef.collection("childRequests").document(req.id)) }
                batch.commit().await()
            }

            if (childDevices.isNotEmpty()) {
                val batch = db.batch()
                childDevices.forEach { dev ->
                    batch.delete(familyRef.collection("childDevices").document(dev.deviceUid))
                    batch.delete(db.collection("deviceSessions").document(dev.deviceUid))
                }
                batch.commit().await()
            }

            val familyInvites = invitations.filter { it.familyId == family.id && it.createdByUid == uid }
            if (familyInvites.isNotEmpty()) {
                val batch = db.batch()
                familyInvites.forEach { inv -> batch.delete(db.collection("invitations").document(inv.code)) }
                batch.commit().await()
            }

            val finalBatch = db.batch()
            finalBatch.delete(familyRef.collection("childProfiles").document(DEFAULT_CHILD_PROFILE_ID))
            finalBatch.delete(familyRef)
            finalBatch.update(
                db.collection("users").document(uid),
                mapOf(
                    "familyId" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            finalBatch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun buildEventPayload(
        familyId: String,
        childProfileId: String = DEFAULT_CHILD_PROFILE_ID,
        memberUids: List<String>,
        dayKey: String,
        eventType: EventType,
        previousColor: ChartColor,
        newColor: ChartColor,
        caregiverUid: String,
        caregiverName: String,
        category: String?,
        polarity: CategoryPolarity,
        strategyUsed: String?,
        recoveryEvent: Boolean,
        notes: String?,
        clientRequestId: String,
        hourOfDay: Long,
    ): Map<String, Any> {
        @Suppress("UNCHECKED_CAST")
        return mapOf(
            "familyId" to familyId,
            "childProfileId" to childProfileId,
            "memberUids" to memberUids,
            "dayKey" to dayKey,
            "eventType" to eventType.name,
            "previousColor" to previousColor.name,
            "newColor" to newColor.name,
            "caregiverUid" to caregiverUid,
            "caregiverName" to caregiverName,
            "category" to category,
            "categoryPolarity" to polarity.name,
            "strategyUsed" to strategyUsed,
            "recoveryEvent" to recoveryEvent,
            "notes" to notes,
            "undone" to false,
            "clientRequestId" to clientRequestId,
            "hourOfDay" to hourOfDay,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null } as Map<String, Any>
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
