package com.dutyalert.app.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "duty_alert_prefs")

data class AlertSettings(
    val monitoringEnabled: Boolean = false,
    val folderOnlyMode: Boolean = false,
    val vibrationEnabled: Boolean = true,
    val fullScreenAlarmEnabled: Boolean = true,
    val bypassDndEnabled: Boolean = false,
    val fuzzyThreshold: Float = 0.80f, // 0.60 (loose) .. 1.00 (exact)
    val notificationWindowMinutes: Int = 5,
    val alarmSoundUri: String = "", // Empty => default system alarm sound
    val alarmSoundName: String = "Default Alarm",
    val imagesFolderUri: String = "",
    val documentsFolderUri: String = "",
    val lastScanTimestamp: Long = 0L,
    val lastActiveGroupName: String = "",
    val lastGroupNotificationTime: Long = 0L
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val FOLDER_ONLY_MODE = booleanPreferencesKey("folder_only_mode")
        val VIBRATION_ENABLED = booleanPreferencesKey("vibration_enabled")
        val FULL_SCREEN_ALARM_ENABLED = booleanPreferencesKey("full_screen_alarm_enabled")
        val BYPASS_DND_ENABLED = booleanPreferencesKey("bypass_dnd_enabled")
        val FUZZY_THRESHOLD = floatPreferencesKey("fuzzy_threshold")
        val NOTIFICATION_WINDOW_MINUTES = intPreferencesKey("notification_window_minutes")
        val ALARM_SOUND_URI = stringPreferencesKey("alarm_sound_uri")
        val ALARM_SOUND_NAME = stringPreferencesKey("alarm_sound_name")
        val IMAGES_FOLDER_URI = stringPreferencesKey("images_folder_uri")
        val DOCUMENTS_FOLDER_URI = stringPreferencesKey("documents_folder_uri")
        val LAST_SCAN_TIMESTAMP = longPreferencesKey("last_scan_timestamp")
        val LAST_ACTIVE_GROUP_NAME = stringPreferencesKey("last_active_group_name")
        val LAST_GROUP_NOTIFICATION_TIME = longPreferencesKey("last_group_notification_time")
    }

    val settingsFlow: Flow<AlertSettings> = context.dataStore.data.map { prefs ->
        AlertSettings(
            monitoringEnabled = prefs[Keys.MONITORING_ENABLED] ?: false,
            folderOnlyMode = prefs[Keys.FOLDER_ONLY_MODE] ?: false,
            vibrationEnabled = prefs[Keys.VIBRATION_ENABLED] ?: true,
            fullScreenAlarmEnabled = prefs[Keys.FULL_SCREEN_ALARM_ENABLED] ?: true,
            bypassDndEnabled = prefs[Keys.BYPASS_DND_ENABLED] ?: false,
            fuzzyThreshold = prefs[Keys.FUZZY_THRESHOLD] ?: 0.80f,
            notificationWindowMinutes = prefs[Keys.NOTIFICATION_WINDOW_MINUTES] ?: 5,
            alarmSoundUri = prefs[Keys.ALARM_SOUND_URI] ?: "",
            alarmSoundName = prefs[Keys.ALARM_SOUND_NAME] ?: "Default Alarm",
            imagesFolderUri = prefs[Keys.IMAGES_FOLDER_URI] ?: "",
            documentsFolderUri = prefs[Keys.DOCUMENTS_FOLDER_URI] ?: "",
            lastScanTimestamp = prefs[Keys.LAST_SCAN_TIMESTAMP] ?: 0L,
            lastActiveGroupName = prefs[Keys.LAST_ACTIVE_GROUP_NAME] ?: "",
            lastGroupNotificationTime = prefs[Keys.LAST_GROUP_NOTIFICATION_TIME] ?: 0L
        )
    }

    suspend fun getSettings(): AlertSettings = settingsFlow.first()

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.MONITORING_ENABLED] = enabled }
    }

    suspend fun setFolderOnlyMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FOLDER_ONLY_MODE] = enabled }
    }

    suspend fun setVibrationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VIBRATION_ENABLED] = enabled }
    }

    suspend fun setFullScreenAlarmEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FULL_SCREEN_ALARM_ENABLED] = enabled }
    }

    suspend fun setBypassDndEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BYPASS_DND_ENABLED] = enabled }
    }

    suspend fun setFuzzyThreshold(threshold: Float) {
        context.dataStore.edit { it[Keys.FUZZY_THRESHOLD] = threshold.coerceIn(0.60f, 1.0f) }
    }

    suspend fun setNotificationWindowMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.NOTIFICATION_WINDOW_MINUTES] = minutes.coerceIn(1, 30) }
    }

    suspend fun setAlarmSound(uri: String, name: String) {
        context.dataStore.edit {
            it[Keys.ALARM_SOUND_URI] = uri
            it[Keys.ALARM_SOUND_NAME] = name
        }
    }

    suspend fun setImagesFolderUri(uri: String) {
        context.dataStore.edit { it[Keys.IMAGES_FOLDER_URI] = uri }
    }

    suspend fun setDocumentsFolderUri(uri: String) {
        context.dataStore.edit { it[Keys.DOCUMENTS_FOLDER_URI] = uri }
    }

    suspend fun setLastScanTimestamp(timestamp: Long) {
        context.dataStore.edit { it[Keys.LAST_SCAN_TIMESTAMP] = timestamp }
    }

    suspend fun recordGroupNotification(groupName: String, timestamp: Long = System.currentTimeMillis()) {
        context.dataStore.edit {
            it[Keys.LAST_ACTIVE_GROUP_NAME] = groupName
            it[Keys.LAST_GROUP_NOTIFICATION_TIME] = timestamp
        }
    }
}
