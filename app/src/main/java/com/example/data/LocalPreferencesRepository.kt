package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.security.PinSecurityHelper
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.myColorDayDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "my_color_day_prefs"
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
    }

    val preferencesFlow: Flow<LocalAppPreferences> = dataStore.data.map { prefs ->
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
}
