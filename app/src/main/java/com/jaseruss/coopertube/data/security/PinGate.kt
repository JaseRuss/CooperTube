package com.jaseruss.coopertube.data.security

import com.jaseruss.coopertube.data.local.SettingsDataStore
import com.jaseruss.coopertube.util.PinHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

sealed interface PinResult {
    data object Correct : PinResult
    data object Wrong : PinResult
    data class Locked(val secondsLeft: Int) : PinResult
}

/**
 * Decides whether the whitelist pages are open. This lives in memory only, so they are always locked
 * again after the app restarts. [now] has to be a clock that the device's date setting can't change.
 */
class PinGate(private val settings: SettingsDataStore, private val now: () -> Long) {
    private var wrongTries = 0
    private var lockedUntil = 0L
    private var leftAt: Long? = null

    var isUnlocked = false
        private set

    suspend fun tryUnlock(pin: String): PinResult {
        val wait = lockedUntil - now()
        if (wait > 0) return PinResult.Locked(((wait + 999) / 1000).toInt())

        val saved = settings.settings.first()
        val isCorrect = saved.pinHash != null && saved.pinSalt != null &&
            withContext(Dispatchers.Default) { PinHasher.matches(pin, saved.pinSalt, saved.pinHash) }
        if (isCorrect) {
            wrongTries = 0
            leftAt = null
            isUnlocked = true
            return PinResult.Correct
        }
        if (++wrongTries >= MAX_TRIES) {
            wrongTries = 0
            lockedUntil = now() + LOCK_MS
            return PinResult.Locked((LOCK_MS / 1000).toInt())
        }
        return PinResult.Wrong
    }

    suspend fun setPin(pin: String) {
        require(PinHasher.isValidPin(pin)) { "A PIN has 4 to 6 digits" }
        val salt = PinHasher.newSalt()
        settings.savePin(withContext(Dispatchers.Default) { PinHasher.hash(pin, salt) }, salt)
    }

    fun lock() {
        isUnlocked = false
    }

    /** Leaving for a moment is fine, such as to copy a link. Being away for longer locks the pages. */
    fun onAppLeft() {
        leftAt = now()
    }

    fun onAppReturned() {
        leftAt?.let { if (now() - it > MAX_AWAY_MS) lock() }
        leftAt = null
    }

    companion object {
        const val MAX_TRIES = 5
        const val LOCK_MS = 30_000L
        const val MAX_AWAY_MS = 60_000L
    }
}
