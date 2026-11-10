package com.notjedi.tally.lock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLockStateTest {
    private val grace = AppLockState.GRACE_MILLIS

    @Test
    fun startsLocked() {
        assertTrue(AppLockState().locked)
    }

    @Test
    fun shortTripAwayStaysUnlocked() {
        val lock = AppLockState().apply { unlock() }
        lock.onBackground(now = 1_000)
        lock.onForeground(now = 1_000 + grace - 1, lockEnabled = true)
        assertFalse(lock.locked)
    }

    @Test
    fun longTripAwayLocks() {
        val lock = AppLockState().apply { unlock() }
        lock.onBackground(now = 1_000)
        lock.onForeground(now = 1_000 + grace, lockEnabled = true)
        assertTrue(lock.locked)
    }

    @Test
    fun lockOffNeverRelocks() {
        val lock = AppLockState().apply { unlock() }
        lock.onBackground(now = 0)
        lock.onForeground(now = grace * 10, lockEnabled = false)
        assertFalse(lock.locked)
    }

    @Test
    fun leavingForThePinScreenDoesNotCount() {
        // The PIN fallback is its own activity, so Tally goes to the background while you type it.
        val lock = AppLockState().apply { unlock() }
        lock.authenticating = true
        lock.onBackground(now = 0)
        lock.onForeground(now = grace * 2, lockEnabled = true)
        assertFalse(lock.locked)
    }

    @Test
    fun foregroundWithoutBackgroundIsIgnored() {
        val lock = AppLockState().apply { unlock() }
        lock.onForeground(now = grace * 2, lockEnabled = true)
        assertFalse(lock.locked)
    }
}
