package com.efina.app.util

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "efina_prefs")

@Singleton
class PreferencesManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    
    private val dataStore = context.dataStore
    
    val theme: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_THEME] ?: Constants.DEFAULT_THEME
    }
    
    val currency: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_CURRENCY] ?: Constants.DEFAULT_CURRENCY
    }
    
    val language: Flow<String> = dataStore.data.map { prefs ->
        prefs[KEY_LANGUAGE] ?: Constants.DEFAULT_LANGUAGE
    }
    
    val onboardingComplete: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_ONBOARDING_COMPLETE] ?: false
    }
    
    val biometricEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_BIOMETRIC_ENABLED] ?: false
    }
    
    suspend fun setTheme(theme: String) {
        dataStore.edit { prefs -> prefs[KEY_THEME] = theme }
    }
    
    suspend fun setCurrency(currency: String) {
        dataStore.edit { prefs -> prefs[KEY_CURRENCY] = currency }
    }
    
    suspend fun setLanguage(language: String) {
        dataStore.edit { prefs -> prefs[KEY_LANGUAGE] = language }
    }
    
    suspend fun setOnboardingComplete(complete: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_ONBOARDING_COMPLETE] = complete }
    }
    
    val updateNotifications: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_UPDATE_NOTIFICATIONS] ?: false
    }

    /** Mirrors the server's animation_level == "disabled" so motion is off at cold start. */
    val animationsEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_ANIMATIONS_ENABLED] ?: true
    }

    suspend fun setAnimationsEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_ANIMATIONS_ENABLED] = enabled }
    }

    /**
     * Kill switch for offline sync.
     *
     * Turning it off stops the flush and the pull. It does NOT drop the queue:
     * queued writes are the user's data, and a switch labelled "sync" must not
     * be the thing that silently deletes them.
     */
    val offlineSyncEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[KEY_OFFLINE_SYNC_ENABLED] ?: true
    }

    suspend fun setOfflineSyncEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_OFFLINE_SYNC_ENABLED] = enabled }
    }

    suspend fun offlineSyncEnabledNow(): Boolean = offlineSyncEnabled.first()
    
    val lastNotifiedVersion: Flow<String?> = dataStore.data.map { prefs ->
        prefs[KEY_LAST_NOTIFIED_VERSION]
    }
    
    suspend fun setBiometricEnabled(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_BIOMETRIC_ENABLED] = enabled }
    }
    
    suspend fun setUpdateNotifications(enabled: Boolean) {
        dataStore.edit { prefs -> prefs[KEY_UPDATE_NOTIFICATIONS] = enabled }
    }
    
    /** Keys of reminders already posted today, e.g. "budget:12:2026-12-13". */
    val firedReminders: Flow<Set<String>> = dataStore.data.map { prefs ->
        prefs[KEY_FIRED_REMINDERS] ?: emptySet()
    }

    suspend fun addFiredReminder(key: String) {
        dataStore.edit { prefs ->
            val next = (prefs[KEY_FIRED_REMINDERS] ?: emptySet()) + key
            prefs[KEY_FIRED_REMINDERS] = next.filter { it.endsWith(todayKey()) }.toSet()
        }
    }

    private fun todayKey(): String = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

    suspend fun setLastNotifiedVersion(version: String) {
        dataStore.edit { prefs -> prefs[KEY_LAST_NOTIFIED_VERSION] = version }
    }
    
    companion object {
        private val KEY_THEME = stringPreferencesKey(Constants.PREFS_THEME)
        private val KEY_CURRENCY = stringPreferencesKey(Constants.PREFS_CURRENCY)
        private val KEY_LANGUAGE = stringPreferencesKey(Constants.PREFS_LANGUAGE)
        private val KEY_ONBOARDING_COMPLETE = booleanPreferencesKey(Constants.PREFS_ONBOARDING_COMPLETE)
        private val KEY_BIOMETRIC_ENABLED = booleanPreferencesKey(Constants.PREFS_BIOMETRIC_ENABLED)
        private val KEY_UPDATE_NOTIFICATIONS = booleanPreferencesKey(Constants.PREFS_UPDATE_NOTIFICATIONS)
        private val KEY_ANIMATIONS_ENABLED = booleanPreferencesKey("animations_enabled")

private val KEY_OFFLINE_SYNC_ENABLED = booleanPreferencesKey("offline_sync_enabled")
        private val KEY_LAST_NOTIFIED_VERSION = stringPreferencesKey(Constants.PREFS_LAST_NOTIFIED_VERSION)
        private val KEY_FIRED_REMINDERS = stringSetPreferencesKey("fired_reminders")
    }
}
