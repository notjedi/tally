package com.notjedi.tally.core.ui

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * The phone's unlock prompt (fingerprint, face, or the screen-lock PIN as a fallback), as the
 * app provides it. Settings uses it to confirm before turning the app lock on, so you can't lock
 * yourself out with a method that doesn't work.
 */
interface Authenticator {
    /** False when the phone has no fingerprint, face or screen lock set up. */
    fun canAuthenticate(): Boolean

    /** Shows the prompt. True once you've unlocked; false if you cancelled or it failed. */
    suspend fun authenticate(title: String, subtitle: String? = null): Boolean
}

/** Null in previews and screenshot tests. */
val LocalAuthenticator = staticCompositionLocalOf<Authenticator?> { null }
