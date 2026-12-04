package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.ChildProfileProjection
import com.example.security.PinSecurityHelper
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.myColorDayDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "my_color_day_prefs"
)

data class CachedChildSnapshot(
    val familyId: String,
    val childProfileId: String,
    val childName: String,
    val childAvatarId: String,
    val avatarOutfit: String = "classic",
    val avatarAccessory: String = "none",
    val selectedTheme: String = "CLASSIC",
    val calmModeEnabled: Boolean = false,
    val currentColor: String,
    val currentDayKey: String,
    val deviceNickname: String,
    val lastSyncedAtMs: Long,
)

data class LocalAppPreferences(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val childModeActive: Boolean = false,
    val hasParentalPin: Boolean = false,
    val deviceAuthForChildExit: Boolean = true,
    val notificationsEnabled: Boolean = false,
    val notifyOnCaregiverUpdate: Boolean = true,
    val notifyOnPositiveMilestone: Boolean = true,
    val checkInReminderEnabled: Boolean = false,
    val checkInHour: Int = 19,
    val checkInMinute: Int = 0,
    val cachedChildSnapshot: CachedChildSnapshot? = null,
    val pairingFailedAttempts: Int = 0,
    val pairingLockoutUntilMs: Long = 0L,
)

class LocalPreferencesRepository(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.myColorDayDataStore)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val CHILD_MODE_ACTIVE = booleanPreferencesKey("child_mode_active")
        val PIN_HASH = stringPreferencesKey("parent_pin_hash")
        val PIN_SALT = stringPreferencesKey("parent_pin_salt")
        val DEVICE_AUTH_FOR_CHILD_EXIT = booleanPreferencesKey("device_auth_for_child_exit")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val NOTIFY_CAREGIVER_UPDATE = booleanPreferencesKey("notify_caregiver_update")
        val NOTIFY_POSITIVE_MILESTONE = booleanPreferencesKey("notify_positive_milestone")
        val CHECK_IN_ENABLED = booleanPreferencesKey("check_in_enabled")
        val CHECK_IN_HOUR = intPreferencesKey("check_in_hour")
        val CHECK_IN_MINUTE = intPreferencesKey("check_in_minute")

        // Sanitized child-device-only cache (never stores caregiver notes or private data)
        val CHILD_FAMILY_ID = stringPreferencesKey("child_cache_family_id")
        val CHILD_PROFILE_ID = stringPreferencesKey("child_cache_profile_id")
        val CHILD_NAME = stringPreferencesKey("child_cache_name")
        val CHILD_AVATAR_ID = stringPreferencesKey("child_cache_avatar_id")
        val CHILD_AVATAR_OUTFIT = stringPreferencesKey("child_cache_avatar_outfit")
        val CHILD_AVATAR_ACCESSORY = stringPreferencesKey("child_cache_avatar_accessory")
        val CHILD_SELECTED_THEME = stringPreferencesKey("child_cache_selected_theme")
        val CHILD_CALM_MODE = booleanPreferencesKey("child_cache_calm_mode")
        val CHILD_COLOR = stringPreferencesKey("child_cache_color")
        val CHILD_DAY_KEY = stringPreferencesKey("child_cache_day_key")
        val CHILD_DEVICE_NICKNAME = stringPreferencesKey("child_cache_device_nickname")
        val CHILD_LAST_SYNC_MS = longPreferencesKey("child_cache_last_sync_ms")

        // Pairing rate-limit guard & persistent installation identifier (never cleared on sign-out)
        val PAIRING_FAILED_ATTEMPTS = intPreferencesKey("pairing_failed_attempts")
        val PAIRING_LOCKOUT_UNTIL_MS = longPreferencesKey("pairing_lockout_until_ms")
        val DEVICE_INSTALL_ID = stringPreferencesKey("device_install_id")
    }

    val preferencesFlow: Flow<LocalAppPreferences> = dataStore.data.map { prefs ->
        val cachedFamilyId = prefs[Keys.CHILD_FAMILY_ID]
        val cachedSnapshot = if (!cachedFamilyId.isNullOrBlank()) {
            CachedChildSnapshot(
                familyId = cachedFamilyId,
                childProfileId = prefs[Keys.CHILD_PROFILE_ID] ?: "primary",
                childName = prefs[Keys.CHILD_NAME] ?: "Explorer",
                childAvatarId = prefs[Keys.CHILD_AVATAR_ID] ?: "star",
                avatarOutfit = prefs[Keys.CHILD_AVATAR_OUTFIT] ?: "classic",
                avatarAccessory = prefs[Keys.CHILD_AVATAR_ACCESSORY] ?: "none",
                selectedTheme = prefs[Keys.CHILD_SELECTED_THEME] ?: "CLASSIC",
                calmModeEnabled = prefs[Keys.CHILD_CALM_MODE] ?: false,
                currentColor = prefs[Keys.CHILD_COLOR] ?: "GREEN",
                currentDayKey = prefs[Keys.CHILD_DAY_KEY] ?: "",
                deviceNickname = prefs[Keys.CHILD_DEVICE_NICKNAME] ?: "Child Device",
                lastSyncedAtMs = prefs[Keys.CHILD_LAST_SYNC_MS] ?: 0L,
            )
        } else {
            null
        }

        LocalAppPreferences(
            themeMode = AppThemeMode.fromRaw(prefs[Keys.THEME_MODE]),
            childModeActive = prefs[Keys.CHILD_MODE_ACTIVE] ?: false,
            hasParentalPin = !prefs[Keys.PIN_HASH].isNullOrBlank() && !prefs[Keys.PIN_SALT].isNullOrBlank(),
            deviceAuthForChildExit = prefs[Keys.DEVICE_AUTH_FOR_CHILD_EXIT] ?: true,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: false,
            notifyOnCaregiverUpdate = prefs[Keys.NOTIFY_CAREGIVER_UPDATE] ?: true,
            notifyOnPositiveMilestone = prefs[Keys.NOTIFY_POSITIVE_MILESTONE] ?: true,
            checkInReminderEnabled = prefs[Keys.CHECK_IN_ENABLED] ?: false,
            checkInHour = prefs[Keys.CHECK_IN_HOUR] ?: 19,
            checkInMinute = prefs[Keys.CHECK_IN_MINUTE] ?: 0,
            cachedChildSnapshot = cachedSnapshot,
            pairingFailedAttempts = prefs[Keys.PAIRING_FAILED_ATTEMPTS] ?: 0,
            pairingLockoutUntilMs = prefs[Keys.PAIRING_LOCKOUT_UNTIL_MS] ?: 0L,
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setChildModeActive(active: Boolean) {
        dataStore.edit { it[Keys.CHILD_MODE_ACTIVE] = active }
    }

    suspend fun saveParentalPin(pin: String) {
        val hashed = PinSecurityHelper.hashPin(pin)
        dataStore.edit {
            it[Keys.PIN_HASH] = hashed.hashBase64
            it[Keys.PIN_SALT] = hashed.saltBase64
        }
    }

    suspend fun clearParentalPin() {
        dataStore.edit {
            it.remove(Keys.PIN_HASH)
            it.remove(Keys.PIN_SALT)
        }
    }

    suspend fun verifyParentalPin(candidatePin: String): Boolean {
        val prefs = dataStore.data.first()
        val hash = prefs[Keys.PIN_HASH] ?: return false
        val salt = prefs[Keys.PIN_SALT] ?: return false
        return PinSecurityHelper.verifyPin(candidatePin, hash, salt)
    }

    suspend fun setDeviceAuthForChildExit(enabled: Boolean) {
        dataStore.edit { it[Keys.DEVICE_AUTH_FOR_CHILD_EXIT] = enabled }
    }

    suspend fun updateNotificationSettings(
        notificationsEnabled: Boolean,
        notifyOnCaregiverUpdate: Boolean,
        notifyOnPositiveMilestone: Boolean,
        checkInReminderEnabled: Boolean,
        checkInHour: Int,
        checkInMinute: Int,
    ) {
        dataStore.edit {
            it[Keys.NOTIFICATIONS_ENABLED] = notificationsEnabled
            it[Keys.NOTIFY_CAREGIVER_UPDATE] = notifyOnCaregiverUpdate
            it[Keys.NOTIFY_POSITIVE_MILESTONE] = notifyOnPositiveMilestone
            it[Keys.CHECK_IN_ENABLED] = checkInReminderEnabled
            it[Keys.CHECK_IN_HOUR] = checkInHour.coerceIn(0, 23)
            it[Keys.CHECK_IN_MINUTE] = checkInMinute.coerceIn(0, 59)
        }
    }

    /**
     * Persists ONLY sanitized child-facing display fields for offline resilience on child devices.
     */
    suspend fun saveChildSnapshot(
        projection: ChildProfileProjection,
        deviceNickname: String,
        syncedAtMs: Long,
    ) {
        dataStore.edit {
            it[Keys.CHILD_FAMILY_ID] = projection.familyId
            it[Keys.CHILD_PROFILE_ID] = projection.childProfileId
            it[Keys.CHILD_NAME] = projection.childName
            it[Keys.CHILD_AVATAR_ID] = projection.childAvatarId
            it[Keys.CHILD_AVATAR_OUTFIT] = projection.avatarOutfit
            it[Keys.CHILD_AVATAR_ACCESSORY] = projection.avatarAccessory
            it[Keys.CHILD_SELECTED_THEME] = projection.selectedTheme
            it[Keys.CHILD_CALM_MODE] = projection.calmModeEnabled
            it[Keys.CHILD_COLOR] = projection.currentColor
            it[Keys.CHILD_DAY_KEY] = projection.currentDayKey
            it[Keys.CHILD_DEVICE_NICKNAME] = deviceNickname
            it[Keys.CHILD_LAST_SYNC_MS] = syncedAtMs
        }
    }

    /**
     * Clears all locally cached family/child info upon revocation or disconnect.
     */
    suspend fun clearChildDeviceLocalCache() {
        dataStore.edit {
            it.remove(Keys.CHILD_FAMILY_ID)
            it.remove(Keys.CHILD_PROFILE_ID)
            it.remove(Keys.CHILD_NAME)
            it.remove(Keys.CHILD_AVATAR_ID)
            it.remove(Keys.CHILD_AVATAR_OUTFIT)
            it.remove(Keys.CHILD_AVATAR_ACCESSORY)
            it.remove(Keys.CHILD_SELECTED_THEME)
            it.remove(Keys.CHILD_CALM_MODE)
            it.remove(Keys.CHILD_COLOR)
            it.remove(Keys.CHILD_DAY_KEY)
            it.remove(Keys.CHILD_DEVICE_NICKNAME)
            it.remove(Keys.CHILD_LAST_SYNC_MS)
        }
    }

    suspend fun recordFailedPairingAttempt(nowMs: Long = System.currentTimeMillis()): Long {
        var lockoutUntil = 0L
        dataStore.edit { prefs ->
            val currentLockout = prefs[Keys.PAIRING_LOCKOUT_UNTIL_MS] ?: 0L
            val attempts = if (currentLockout in 1..nowMs) 1 else (prefs[Keys.PAIRING_FAILED_ATTEMPTS] ?: 0) + 1
            prefs[Keys.PAIRING_FAILED_ATTEMPTS] = attempts
            if (attempts >= 5) {
                lockoutUntil = nowMs + 15L * 60L * 1000L
                prefs[Keys.PAIRING_LOCKOUT_UNTIL_MS] = lockoutUntil
            }
        }
        return lockoutUntil
    }

    suspend fun resetPairingAttempts() {
        dataStore.edit {
            it[Keys.PAIRING_FAILED_ATTEMPTS] = 0
            it[Keys.PAIRING_LOCKOUT_UNTIL_MS] = 0L
        }
    }

    /**
     * Returns a stable, locally persisted random installation UUID used alongside
     * Firebase UID and client IP to prevent anonymous-UID rotation from bypassing
     * server-side pairing rate limits.
     */
    suspend fun getOrCreateDeviceInstallId(): String {
        val existing = dataStore.data.first()[Keys.DEVICE_INSTALL_ID]
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        dataStore.edit { prefs ->
            if (prefs[Keys.DEVICE_INSTALL_ID].isNullOrBlank()) {
                prefs[Keys.DEVICE_INSTALL_ID] = created
            }
        }
        return dataStore.data.first()[Keys.DEVICE_INSTALL_ID] ?: created
    }
}
