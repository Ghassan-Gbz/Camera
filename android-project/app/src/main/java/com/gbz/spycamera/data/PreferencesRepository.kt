package com.gbz.spycamera.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gbz.spycamera.domain.AppSettings
import com.gbz.spycamera.domain.CameraLens
import com.gbz.spycamera.domain.ConnectionLogEntry
import com.gbz.spycamera.domain.ConnectionMethod
import com.gbz.spycamera.domain.PairedDevice
import com.gbz.spycamera.domain.VideoProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.gbzDataStore: DataStore<Preferences> by preferencesDataStore(name = "gbz_spy_camera_prefs")

class PreferencesRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val DEFAULT_LENS = stringPreferencesKey("default_lens")
        val DEFAULT_PROFILE = stringPreferencesKey("default_profile")
        val DEFAULT_FPS = intPreferencesKey("default_fps")
        val PREFERRED_METHOD = stringPreferencesKey("preferred_method")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val BATTERY_SAVER = booleanPreferencesKey("battery_saver")
        val LOW_BANDWIDTH = booleanPreferencesKey("low_bandwidth")
        val VIBRATION = booleanPreferencesKey("vibration")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val ALLOW_REMOTE_SWITCH = booleanPreferencesKey("allow_remote_switch")
        val PAIRED_DEVICES = stringPreferencesKey("paired_devices_json")
        val CONNECTION_HISTORY = stringPreferencesKey("connection_history_json")
    }

    val settingsFlow: Flow<AppSettings> = context.gbzDataStore.data.map { prefs ->
        AppSettings(
            defaultLens = runCatching { CameraLens.valueOf(prefs[Keys.DEFAULT_LENS] ?: "REAR") }
                .getOrDefault(CameraLens.REAR),
            defaultProfile = runCatching { VideoProfile.valueOf(prefs[Keys.DEFAULT_PROFILE] ?: "STANDARD") }
                .getOrDefault(VideoProfile.STANDARD),
            defaultFps = prefs[Keys.DEFAULT_FPS] ?: 30,
            preferredMethod = runCatching { ConnectionMethod.valueOf(prefs[Keys.PREFERRED_METHOD] ?: "WIFI_DIRECT") }
                .getOrDefault(ConnectionMethod.WIFI_DIRECT),
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            batterySavingMode = prefs[Keys.BATTERY_SAVER] ?: false,
            lowBandwidthMode = prefs[Keys.LOW_BANDWIDTH] ?: false,
            vibrationEnabled = prefs[Keys.VIBRATION] ?: true,
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            allowRemoteCameraSwitch = prefs[Keys.ALLOW_REMOTE_SWITCH] ?: true
        )
    }

    val pairedDevicesFlow: Flow<List<PairedDevice>> = context.gbzDataStore.data.map { prefs ->
        val raw = prefs[Keys.PAIRED_DEVICES] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<PairedDevice>>(raw) }.getOrDefault(emptyList())
    }

    val historyFlow: Flow<List<ConnectionLogEntry>> = context.gbzDataStore.data.map { prefs ->
        val raw = prefs[Keys.CONNECTION_HISTORY] ?: return@map emptyList()
        runCatching { json.decodeFromString<List<ConnectionLogEntry>>(raw) }.getOrDefault(emptyList())
    }

    suspend fun updateSettings(settings: AppSettings) {
        context.gbzDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_LENS] = settings.defaultLens.name
            prefs[Keys.DEFAULT_PROFILE] = settings.defaultProfile.name
            prefs[Keys.DEFAULT_FPS] = settings.defaultFps
            prefs[Keys.PREFERRED_METHOD] = settings.preferredMethod.name
            prefs[Keys.AUTO_RECONNECT] = settings.autoReconnect
            prefs[Keys.BATTERY_SAVER] = settings.batterySavingMode
            prefs[Keys.LOW_BANDWIDTH] = settings.lowBandwidthMode
            prefs[Keys.VIBRATION] = settings.vibrationEnabled
            prefs[Keys.DARK_THEME] = settings.darkTheme
            prefs[Keys.ALLOW_REMOTE_SWITCH] = settings.allowRemoteCameraSwitch
        }
    }

    suspend fun upsertPairedDevice(device: PairedDevice) {
        context.gbzDataStore.edit { prefs ->
            val current = prefs[Keys.PAIRED_DEVICES]
                ?.let { runCatching { json.decodeFromString<List<PairedDevice>>(it) }.getOrNull() }
                ?: emptyList()
            val updated = (listOf(device) + current.filterNot { it.id == device.id }).take(20)
            prefs[Keys.PAIRED_DEVICES] = json.encodeToString(updated)
        }
    }

    suspend fun removePairedDevice(id: String) {
        context.gbzDataStore.edit { prefs ->
            val current = prefs[Keys.PAIRED_DEVICES]
                ?.let { runCatching { json.decodeFromString<List<PairedDevice>>(it) }.getOrNull() }
                ?: emptyList()
            prefs[Keys.PAIRED_DEVICES] = json.encodeToString(current.filterNot { it.id == id })
        }
    }

    suspend fun appendHistory(entry: ConnectionLogEntry) {
        context.gbzDataStore.edit { prefs ->
            val current = prefs[Keys.CONNECTION_HISTORY]
                ?.let { runCatching { json.decodeFromString<List<ConnectionLogEntry>>(it) }.getOrNull() }
                ?: emptyList()
            val updated = (listOf(entry) + current).take(50)
            prefs[Keys.CONNECTION_HISTORY] = json.encodeToString(updated)
        }
    }

    suspend fun clearHistory() {
        context.gbzDataStore.edit { prefs ->
            prefs.remove(Keys.CONNECTION_HISTORY)
        }
    }
}
