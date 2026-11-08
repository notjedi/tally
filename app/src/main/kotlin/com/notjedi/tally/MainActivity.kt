package com.notjedi.tally

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notjedi.tally.core.data.format.MoneyFormatter
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.core.model.settings.ThemeMode
import com.notjedi.tally.core.ui.LocalMoneyFormatter
import com.notjedi.tally.core.ui.LocalShowPersonPhotos
import com.notjedi.tally.shell.AppViewModel
import com.notjedi.tally.shell.TallyAppShell
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var formatter: MoneyFormatter

    private val appViewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // Keep the splash up until first-run seeding is done, so no screen sees an empty database.
        installSplashScreen().setKeepOnScreenCondition { !appViewModel.state.value.ready }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by appViewModel.state.collectAsStateWithLifecycle()
            val dark = when (state.prefs.theme) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            TallyTheme(darkTheme = dark) {
                CompositionLocalProvider(
                    LocalMoneyFormatter provides formatter,
                    LocalShowPersonPhotos provides state.prefs.showPersonPhotos,
                ) {
                    if (state.ready) TallyAppShell()
                }
            }
        }
    }
}
