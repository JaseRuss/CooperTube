package com.jaseruss.coopertube.data.update

import android.app.ActivityManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.os.SystemClock
import androidx.core.content.IntentCompat
import androidx.core.content.pm.PackageInfoCompat
import com.jaseruss.coopertube.BuildConfig
import com.jaseruss.coopertube.data.remote.HttpClient
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONException

sealed interface UpdateState {
    data object NotChecked : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Downloading(val version: AppVersion) : UpdateState

    /** Downloaded and checked. [needsAdult] means that Android won't install it without being asked to. */
    data class Ready(val version: AppVersion, val needsAdult: Boolean) : UpdateState
    data object Installing : UpdateState
    data class Failed(val reason: String) : UpdateState
}

/**
 * Updates the app from the project's GitHub releases. Installing closes the app, so it waits until nobody
 * is using it. Android itself refuses an update that isn't signed with the same key as this app.
 */
class AppUpdater(
    private val context: Context,
    private val scope: CoroutineScope,
    private val http: HttpClient,
    private val releasesUrl: String = BuildConfig.RELEASES_URL,
) {
    private val _state = MutableStateFlow<UpdateState>(UpdateState.NotChecked)
    val state: StateFlow<UpdateState> = _state.asStateFlow()

    private val folder = File(context.cacheDir, "updates")
    private var checking: Job? = null
    private var checkedAt: Long? = null
    private var isAdultWaiting = false
    private var wasRefused = false

    /** An adult has to allow this once, in Android's settings. */
    val isAllowedToInstall get() = context.packageManager.canRequestPackageInstalls()

    /** Installing would end the pinning and leave a child on the device's home screen. */
    private val isPinned
        get() = context.getSystemService(ActivityManager::class.java).lockTaskModeState !=
            ActivityManager.LOCK_TASK_MODE_NONE

    private val canInstallQuietly
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && isAllowedToInstall && !wasRefused && !isPinned

    fun onAppOpened() {
        val last = checkedAt
        if (last == null || SystemClock.elapsedRealtime() - last > CHECK_EVERY_MS) check() else refreshReady()
    }

    fun onAppLeft() {
        if (_state.value !is UpdateState.Ready) return
        if (canInstallQuietly) install(isAdultAsking = false) else refreshReady()
    }

    fun check() {
        if (checking?.isActive == true || _state.value == UpdateState.Installing) return
        checking = scope.launch {
            _state.value = try {
                findUpdate()
            } catch (e: IOException) {
                UpdateState.Failed(e.message ?: e.javaClass.simpleName)
            } catch (e: JSONException) {
                UpdateState.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    private suspend fun findUpdate(): UpdateState {
        _state.value = UpdateState.Checking
        val release = AppRelease.newest(http.getText(releasesUrl))
        checkedAt = SystemClock.elapsedRealtime()
        val installed = checkNotNull(AppVersion.parse(BuildConfig.VERSION_NAME))
        if (release == null || release.version <= installed) {
            folder.deleteRecursively()
            return UpdateState.UpToDate
        }
        _state.value = UpdateState.Downloading(release.version)
        download(release)
        return UpdateState.Ready(release.version, needsAdult = !canInstallQuietly)
    }

    private suspend fun download(release: AppRelease) = withContext(Dispatchers.IO) {
        folder.deleteRecursively()
        folder.mkdirs()
        val part = File(folder, "download.part")
        val sha256 = http.download(release.apkUrl, part)
        if (release.sha256 != null && !release.sha256.equals(sha256, ignoreCase = true)) {
            throw IOException("The downloaded update is damaged")
        }
        val packages = context.packageManager
        val update = packages.getPackageArchiveInfo(part.path, 0)
        if (update?.packageName != context.packageName) throw IOException("The release holds a different app")
        val installed = packages.getPackageInfo(context.packageName, 0)
        if (PackageInfoCompat.getLongVersionCode(update) <= PackageInfoCompat.getLongVersionCode(installed)) {
            throw IOException("The version inside the APK of ${release.version} isn't newer than this one")
        }
        if (!part.renameTo(apk)) throw IOException("The update couldn't be saved")
    }

    private val apk get() = File(folder, "update.apk")

    /** Installs the downloaded update, which closes the app. */
    fun install(isAdultAsking: Boolean) {
        val ready = _state.value as? UpdateState.Ready ?: return
        isAdultWaiting = isAdultAsking
        _state.value = UpdateState.Installing
        scope.launch(Dispatchers.IO) {
            try {
                startInstalling()
            } catch (e: IOException) {
                _state.value = UpdateState.Failed(e.message ?: "The update to ${ready.version} couldn't be installed")
            }
        }
    }

    private fun startInstalling() {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("CooperTube", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val result = PendingIntent.getBroadcast(
                context, id, Intent(context, UpdateReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or mutable,
            )
            session.commit(result.intentSender)
        }
    }

    /** Android reports here how an install went. After a successful one, this app has already been closed. */
    fun onInstallResult(result: Intent) {
        when (result.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                wasRefused = true
                val question = IntentCompat.getParcelableExtra(result, Intent.EXTRA_INTENT, Intent::class.java)
                if (isAdultWaiting && question != null) {
                    context.startActivity(question.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } else {
                    // Nobody asked for it, so a child must not be shown Android's question
                    val id = result.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
                    runCatching { context.packageManager.packageInstaller.abandonSession(id) }
                }
                check()
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> check()
            else -> _state.value = UpdateState.Failed(
                result.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "Android didn't install the update",
            )
        }
    }

    /** An adult may just have allowed installs, or the app may have been pinned or unpinned. */
    fun refreshReady() {
        val ready = _state.value as? UpdateState.Ready ?: return
        _state.value = ready.copy(needsAdult = !canInstallQuietly)
    }

    private companion object {
        const val CHECK_EVERY_MS = 6 * 60 * 60 * 1000L
    }
}
