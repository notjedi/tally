package com.notjedi.tally

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.notjedi.tally.core.domain.CategorySeeder
import com.notjedi.tally.core.settings.Settings
import com.notjedi.tally.core.settings.SettingsRepository
import com.notjedi.tally.design.theme.TallyTheme
import com.notjedi.tally.nav.TallyNavHost
import com.notjedi.tally.theme.toThemeOptions
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var categorySeeder: CategorySeeder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycleScope.launch {
            // Reseed defaults when the bundled taxonomy version increases, else first-run seed.
            val seeded = settingsRepository.settings.first().categorySeedVersion
            if (seeded < CategorySeeder.SEED_VERSION) {
                categorySeeder.reseed()
                settingsRepository.setCategorySeedVersion(CategorySeeder.SEED_VERSION)
            } else {
                categorySeeder.seedIfEmpty()
            }
        }
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = Settings(),
            )
            TallyTheme(
                options = settings.toThemeOptions(),
                effects = settings.animations,
            ) {
                TallyNavHost()
            }
        }
    }
}
