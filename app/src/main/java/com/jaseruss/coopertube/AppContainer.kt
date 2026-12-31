package com.jaseruss.coopertube

import android.content.Context
import android.os.SystemClock
import androidx.datastore.preferences.preferencesDataStore
import com.jaseruss.coopertube.data.local.AppDatabase
import com.jaseruss.coopertube.data.local.SettingsDataStore
import com.jaseruss.coopertube.data.remote.GitHubWhitelistSource
import com.jaseruss.coopertube.data.remote.HttpClient
import com.jaseruss.coopertube.data.remote.RssOEmbedMetadataProvider
import com.jaseruss.coopertube.data.remote.WebViewPlaylistIdLoader
import com.jaseruss.coopertube.data.remote.YouTubeMetadataProvider
import com.jaseruss.coopertube.data.repository.ChannelSyncer
import com.jaseruss.coopertube.data.repository.SyncManager
import com.jaseruss.coopertube.data.repository.WhitelistRepository
import com.jaseruss.coopertube.data.security.PinGate
import com.jaseruss.coopertube.data.update.AppUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

/** Creates the app's shared objects by hand, in place of a dependency injection library. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val database by lazy { AppDatabase.create(appContext) }

    private val http by lazy { HttpClient() }

    /** For work that carries on while the user moves between screens. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings by lazy { SettingsDataStore(appContext.settingsDataStore) }

    val pinGate by lazy { PinGate(settings, now = SystemClock::elapsedRealtime) }

    val updater by lazy { AppUpdater(appContext, appScope, http) }

    val whitelistRepository by lazy {
        WhitelistRepository(
            database.channelDao(), database.videoDao(), database.gitHubWhitelistDao(), database.favouriteDao(),
            database.recentDao(),
        )
    }

    val metadata: YouTubeMetadataProvider by lazy { RssOEmbedMetadataProvider(http) }

    val syncManager by lazy {
        SyncManager(
            scope = appScope,
            settings = settings,
            gitHubSource = GitHubWhitelistSource(http),
            gitHubWhitelistDao = database.gitHubWhitelistDao(),
            videoDao = database.videoDao(),
            metadata = metadata,
            repository = whitelistRepository,
            channelSyncer = ChannelSyncer(
                metadata = metadata,
                playlists = WebViewPlaylistIdLoader(appContext),
                channelDao = database.channelDao(),
                videoDao = database.videoDao(),
            ),
        )
    }
}
