package com.jaseruss.coopertube.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppSettings(
    /** True once an adult has set the PIN on first launch. */
    val isSetupComplete: Boolean = false,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    /** Null means the GitHub list is turned off and only the local list is used. */
    val githubWhitelistUrl: String? = DEFAULT_GITHUB_WHITELIST_URL,
    val githubLastSyncedAt: Long? = null,
    val autoPlayNextWhitelisted: Boolean = false,
    val filterShorts: Boolean = false,
    /** Off only helps if a change at YouTube makes the guard break playback. */
    val usePlayerGuard: Boolean = true,
    /** The name of the theme a child picked, or null before the first pick. */
    val theme: String? = null,
) {
    companion object {
        const val DEFAULT_GITHUB_WHITELIST_URL =
            "https://raw.githubusercontent.com/JaseRuss/CooperTube/main/whitelist.json"
    }
}

class SettingsDataStore(private val dataStore: DataStore<Preferences>) {

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            isSetupComplete = prefs[SETUP_COMPLETE] ?: false,
            pinHash = prefs[PIN_HASH],
            pinSalt = prefs[PIN_SALT],
            // Never set: use the default. Saved as blank: turned off on purpose.
            githubWhitelistUrl = (prefs[GITHUB_URL] ?: AppSettings.DEFAULT_GITHUB_WHITELIST_URL)
                .ifBlank { null },
            githubLastSyncedAt = prefs[GITHUB_LAST_SYNCED_AT],
            autoPlayNextWhitelisted = prefs[AUTO_PLAY_NEXT] ?: false,
            filterShorts = prefs[FILTER_SHORTS] ?: false,
            usePlayerGuard = prefs[PLAYER_GUARD] ?: true,
            theme = prefs[THEME],
        )
    }

    /** Saves the PIN and marks setup as done in one write, so neither can exist without the other. */
    suspend fun savePin(hash: String, salt: String) {
        dataStore.edit {
            it[PIN_HASH] = hash
            it[PIN_SALT] = salt
            it[SETUP_COMPLETE] = true
        }
    }

    /** Pass null or a blank string to turn the GitHub list off. */
    suspend fun setGithubWhitelistUrl(url: String?) {
        dataStore.edit { it[GITHUB_URL] = url?.trim().orEmpty() }
    }

    suspend fun setGithubLastSyncedAt(timeMs: Long) {
        dataStore.edit { it[GITHUB_LAST_SYNCED_AT] = timeMs }
    }

    suspend fun setAutoPlayNextWhitelisted(enabled: Boolean) {
        dataStore.edit { it[AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun setFilterShorts(enabled: Boolean) {
        dataStore.edit { it[FILTER_SHORTS] = enabled }
    }

    suspend fun setPlayerGuard(enabled: Boolean) {
        dataStore.edit { it[PLAYER_GUARD] = enabled }
    }

    suspend fun setTheme(name: String) {
        dataStore.edit { it[THEME] = name }
    }

    private companion object {
        val SETUP_COMPLETE = booleanPreferencesKey("setup_complete")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_SALT = stringPreferencesKey("pin_salt")
        val GITHUB_URL = stringPreferencesKey("github_whitelist_url")
        val GITHUB_LAST_SYNCED_AT = longPreferencesKey("github_last_synced_at")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next_whitelisted")
        val FILTER_SHORTS = booleanPreferencesKey("filter_shorts")
        val PLAYER_GUARD = booleanPreferencesKey("player_guard")
        val THEME = stringPreferencesKey("theme")
    }
}
