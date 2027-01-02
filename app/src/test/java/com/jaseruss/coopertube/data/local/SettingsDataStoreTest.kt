package com.jaseruss.coopertube.data.local

import com.jaseruss.coopertube.InMemoryPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SettingsDataStoreTest {
    private val store = SettingsDataStore(InMemoryPreferences())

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

    @Test
    fun `remembers the theme that was picked`() = runTest {
        assertNull(store.settings.first().theme)
        store.setTheme("OCEAN")
        assertEquals("OCEAN", store.settings.first().theme)
    }
}
