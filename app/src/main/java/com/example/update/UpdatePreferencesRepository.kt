package com.example.update

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.updateDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "labmate_update_preferences"
)

data class PersistedUpdatePrefs(
    val autoUpdateEnabled: Boolean = true,
    val lastSuccessfulCheckMs: Long = 0L,
    val lastAttemptCheckMs: Long = 0L,
    val cachedLatestRelease: ReleaseInfo? = null,
    val dismissedVersionCode: Long = 0L,
    val lastNotifiedVersionCode: Long = 0L,
)

interface UpdatePreferencesStore {
    val prefsFlow: Flow<PersistedUpdatePrefs>
    suspend fun readInitial(): PersistedUpdatePrefs
    suspend fun setAutoUpdateEnabled(enabled: Boolean)
    suspend fun recordCheckAttempt(timestampMs: Long)
    suspend fun recordCheckSuccess(timestampMs: Long, release: ReleaseInfo?)
    suspend fun setDismissedVersionCode(versionCode: Long)
    suspend fun setLastNotifiedVersionCode(versionCode: Long)
}

class UpdatePreferencesRepository(
    private val context: Context,
) : UpdatePreferencesStore {

    private object Keys {
        val AUTO_UPDATE_ENABLED = booleanPreferencesKey("auto_update_enabled")
        val LAST_SUCCESSFUL_CHECK_MS = longPreferencesKey("last_successful_check_ms")
        val LAST_ATTEMPT_CHECK_MS = longPreferencesKey("last_attempt_check_ms")
        val CACHED_RELEASE_JSON = stringPreferencesKey("cached_latest_release_json")
        val DISMISSED_VERSION_CODE = longPreferencesKey("dismissed_version_code")
        val LAST_NOTIFIED_VERSION_CODE = longPreferencesKey("last_notified_version_code")
    }

    override val prefsFlow: Flow<PersistedUpdatePrefs> = context.updateDataStore.data.map { prefs ->
        PersistedUpdatePrefs(
            autoUpdateEnabled = prefs[Keys.AUTO_UPDATE_ENABLED] ?: true,
            lastSuccessfulCheckMs = prefs[Keys.LAST_SUCCESSFUL_CHECK_MS] ?: 0L,
            lastAttemptCheckMs = prefs[Keys.LAST_ATTEMPT_CHECK_MS] ?: 0L,
            cachedLatestRelease = ReleaseInfo.fromJsonString(prefs[Keys.CACHED_RELEASE_JSON]),
            dismissedVersionCode = prefs[Keys.DISMISSED_VERSION_CODE] ?: 0L,
            lastNotifiedVersionCode = prefs[Keys.LAST_NOTIFIED_VERSION_CODE] ?: 0L,
        )
    }

    override suspend fun readInitial(): PersistedUpdatePrefs = prefsFlow.first()

    override suspend fun setAutoUpdateEnabled(enabled: Boolean) {
        context.updateDataStore.edit { it[Keys.AUTO_UPDATE_ENABLED] = enabled }
    }

    override suspend fun recordCheckAttempt(timestampMs: Long) {
        context.updateDataStore.edit { it[Keys.LAST_ATTEMPT_CHECK_MS] = timestampMs }
    }

    override suspend fun recordCheckSuccess(timestampMs: Long, release: ReleaseInfo?) {
        context.updateDataStore.edit { prefs ->
            prefs[Keys.LAST_SUCCESSFUL_CHECK_MS] = timestampMs
            prefs[Keys.LAST_ATTEMPT_CHECK_MS] = timestampMs
            if (release != null) {
                prefs[Keys.CACHED_RELEASE_JSON] = release.toJsonString()
            } else {
                prefs.remove(Keys.CACHED_RELEASE_JSON)
            }
        }
    }

    override suspend fun setDismissedVersionCode(versionCode: Long) {
        context.updateDataStore.edit { it[Keys.DISMISSED_VERSION_CODE] = versionCode }
    }

    override suspend fun setLastNotifiedVersionCode(versionCode: Long) {
        context.updateDataStore.edit { it[Keys.LAST_NOTIFIED_VERSION_CODE] = versionCode }
    }
}
