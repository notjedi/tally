package com.notjedi.tally.lock

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * When Tally asks to be unlocked (only while the app lock setting is on):
 * - every fresh launch;
 * - coming back after at least [graceMillis] in the background. Shorter trips, like picking a
 *   contact or glancing at a message, don't lock it.
 *
 * Time comes in as a parameter (elapsed realtime) so this is testable without a clock.
 */
class AppLockState(private val graceMillis: Long = GRACE_MILLIS) {
    /** Locked until the first unlock. The screen only shows it while the setting is on. */
    var locked by mutableStateOf(true)
        private set

    /** Set while the unlock prompt is up: the PIN screen is its own activity and backgrounds Tally. */
    var authenticating = false

    private var backgroundedAt: Long? = null

    fun unlock() {
        locked = false
    }

    fun onBackground(now: Long) {
        if (!authenticating) backgroundedAt = now
    }

    fun onForeground(now: Long, lockEnabled: Boolean) {
        val since = backgroundedAt ?: return
        backgroundedAt = null
        if (lockEnabled && now - since >= graceMillis) locked = true
    }

    companion object {
        const val GRACE_MILLIS = 30_000L
    }
}
