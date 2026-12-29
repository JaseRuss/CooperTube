package com.jaseruss.coopertube

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.jaseruss.coopertube.data.local.AppDatabase
import com.jaseruss.coopertube.data.local.SettingsDataStore
import com.jaseruss.coopertube.data.repository.WhitelistRepository

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/** Creates the app's shared objects by hand, in place of a dependency injection library. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database by lazy { AppDatabase.create(appContext) }

    val settings by lazy { SettingsDataStore(appContext.settingsDataStore) }

    val whitelistRepository by lazy {
        WhitelistRepository(database.channelDao(), database.videoDao(), database.gitHubWhitelistDao())
    }
}
