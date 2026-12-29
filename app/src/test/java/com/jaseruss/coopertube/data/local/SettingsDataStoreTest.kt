package com.jaseruss.coopertube.data.local

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsDataStoreTest {
    private class InMemoryDataStore : DataStore<Preferences> {
        override val data = MutableStateFlow(emptyPreferences())
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            transform(data.value).also { data.value = it }
    }

    private val store = SettingsDataStore(InMemoryDataStore())

    @Test
    fun `starts with the defaults`() = runTest {
        assertEquals(AppSettings(), store.settings.first())
    }

    @Test
    fun `saving a PIN completes setup`() = runTest {
        store.savePin("hash", "salt")
        assertEquals(
            AppSettings(isSetupComplete = true, pinHash = "hash", pinSalt = "salt"),
            store.settings.first(),
        )
    }

    @Test
    fun `clearing the GitHub address turns the GitHub list off`() = runTest {
        store.setGithubWhitelistUrl("  https://example.org/list.json ")
        assertEquals("https://example.org/list.json", store.settings.first().githubWhitelistUrl)
        store.setGithubWhitelistUrl("  ")
        assertNull(store.settings.first().githubWhitelistUrl)
    }
}
