package com.notjedi.tally

import android.animation.ValueAnimator
import android.app.UiModeManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notjedi.tally.core.data.format.MoneyFormatter
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.settings.ThemeMode
import com.notjedi.tally.core.ui.LocalAuthenticator
import com.notjedi.tally.core.ui.LocalMoneyFormatter
import com.notjedi.tally.core.ui.LocalShowPersonPhotos
import com.notjedi.tally.lock.BiometricAuthenticator
import com.notjedi.tally.lock.LockScreen
import com.notjedi.tally.shell.AppViewModel
import com.notjedi.tally.shell.TallyAppShell
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
// A FragmentActivity because Android's biometric prompt is built on fragments.
class MainActivity : FragmentActivity() {
    @Inject lateinit var formatter: MoneyFormatter

    private val appViewModel: AppViewModel by viewModels()
    private val authenticator by lazy { BiometricAuthenticator(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Keep the splash up until first-run seeding is done, so no screen sees an empty database,
        // and (Android 12+, animations on) until the tally mark has finished drawing.
        val shownAt = SystemClock.uptimeMillis()
        val drawMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && ValueAnimator.areAnimatorsEnabled()) SPLASH_DRAW_MS else 0L
        installSplashScreen().apply {
            setKeepOnScreenCondition { !appViewModel.state.value.ready || SystemClock.uptimeMillis() - shownAt < drawMs }
            // Two steps so the tally mark never sits on top of Home: first the mark shrinks away on
            // the plain background, then the empty background fades into the first screen.
            setOnExitAnimationListener { splash ->
                splash.iconView.animate().alpha(0f).scaleX(0.8f).scaleY(0.8f).setDuration(180L)
                    .withEndAction {
                        splash.view.animate().alpha(0f).setDuration(150L).withEndAction { splash.remove() }.start()
                    }
                    .start()
            }
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by appViewModel.state.collectAsStateWithLifecycle()
            // The splash is drawn by Android before Tally runs, so tell it Tally's theme choice;
            // otherwise it always follows the system's dark mode.
            LaunchedEffect(state.ready, state.prefs.theme) {
                if (state.ready) syncSplashTheme(state.prefs.theme)
            }
            val dark = when (state.prefs.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Status and nav bar icons follow Tally's theme, not the phone's: dark icons on paper.
            DisposableEffect(dark) {
                val transparent = android.graphics.Color.TRANSPARENT
                enableEdgeToEdge(
                    statusBarStyle = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent),
                    navigationBarStyle = if (dark) SystemBarStyle.dark(transparent) else SystemBarStyle.light(transparent, transparent),
                )
                onDispose {}
            }
            TallyTheme(darkTheme = dark) {
                CompositionLocalProvider(
                    LocalMoneyFormatter provides formatter,
                    LocalShowPersonPhotos provides state.prefs.showPersonPhotos,
                    LocalAuthenticator provides authenticator,
                ) {
                    if (state.ready) LockedApp(state.prefs.appLock)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        appViewModel.lock.onForeground(SystemClock.elapsedRealtime(), appViewModel.state.value.prefs.appLock)
    }

    override fun onStop() {
        super.onStop()
        appViewModel.lock.onBackground(SystemClock.elapsedRealtime())
    }

    /**
     * The app, with the lock screen on top while locked. The app stays composed underneath so you
     * come back to the screen you left; it's hidden from touch, TalkBack and the recents preview.
     */
    @Composable
    private fun LockedApp(lockEnabled: Boolean) {
        val lock = appViewModel.lock
        val scope = rememberCoroutineScope()
        val locked = lockEnabled && lock.locked
        // With the lock off there's nothing to unlock; this also keeps turning it on from locking you out.
        LaunchedEffect(lockEnabled) { if (!lockEnabled) lock.unlock() }
        LaunchedEffect(lockEnabled) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(!lockEnabled)
        }
        Box(Modifier.fillMaxSize()) {
            Box(if (locked) Modifier.clearAndSetSemantics {} else Modifier) { TallyAppShell() }
            if (locked) {
                LockScreen(
                    onUnlock = {
                        if (!lock.authenticating) scope.launch {
                            lock.authenticating = true
                            val ok = authenticator.authenticate("Unlock Tally")
                            lock.authenticating = false
                            if (ok) lock.unlock()
                        }
                    },
                    onLeave = { moveTaskToBack(true) },
                )
            }
        }
    }
}

/** Length of the splash tally-mark animation in drawable-v31/ic_splash.xml. */
private const val SPLASH_DRAW_MS = 960L

private fun Context.syncSplashTheme(theme: ThemeMode) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val mode = when (theme) {
        ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
        ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
        ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
    }
    getSystemService(UiModeManager::class.java).setApplicationNightMode(mode)
}
