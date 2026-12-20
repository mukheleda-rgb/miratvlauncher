package com.mokhalad.miratvlauncher.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

private val Context.miraDataStore: DataStore<Preferences> by preferencesDataStore(name = "mira_tv_settings")

class SettingsRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val settingsKey = stringPreferencesKey("mira_settings_json")

    val settingsFlow: Flow<MiraSettings> = context.miraDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val raw = prefs[settingsKey]
            if (raw.isNullOrBlank()) {
                MiraSettings()
            } else {
                runCatching { json.decodeFromString<MiraSettings>(raw).sanitized() }
                    .getOrElse { MiraSettings() }
            }
        }

    private fun mirrorBootPreferences(settings: MiraSettings) {
        context.getSharedPreferences("mira_runtime_state", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("launch_home_on_boot", settings.launchHomeOnBoot)
            .putString("operation_mode", settings.operationMode.name)
            .apply()
    }

    suspend fun update(transform: (MiraSettings) -> MiraSettings) {
        var saved: MiraSettings? = null
        context.miraDataStore.edit { prefs ->
            val current = prefs[settingsKey]?.let {
                runCatching { json.decodeFromString<MiraSettings>(it).sanitized() }.getOrNull()
            } ?: MiraSettings()
            val updated = transform(current).sanitized()
            saved = updated
            prefs[settingsKey] = json.encodeToString(updated)
        }
        saved?.let(::mirrorBootPreferences)
    }

    suspend fun resetToDefaults() {
        val defaults = MiraSettings()
        context.miraDataStore.edit { prefs ->
            prefs[settingsKey] = json.encodeToString(defaults)
        }
        mirrorBootPreferences(defaults)
    }

    fun exportToJson(settings: MiraSettings): String = json.encodeToString(settings)

    suspend fun importFromJson(rawJson: String): Result<MiraSettings> {
        return runCatching {
            require(rawJson.length <= 512 * 1024) { "Backup too large" }
            val parsed = json.decodeFromString<MiraSettings>(rawJson).sanitized()
            context.miraDataStore.edit { prefs ->
                prefs[settingsKey] = json.encodeToString(parsed)
            }
            mirrorBootPreferences(parsed)
            parsed
        }
    }
}
