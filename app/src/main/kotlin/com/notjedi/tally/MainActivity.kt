package com.notjedi.tally

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.notjedi.tally.core.designsystem.theme.TallyTheme
import com.notjedi.tally.gallery.DesignSystemGallery

/**
 * Phase 0: the app only hosts the design-system gallery.
 * Real screens arrive in Phase 1+.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val systemDark = isSystemInDarkTheme()
            var dark by rememberSaveable { mutableStateOf(systemDark) }
            TallyTheme(darkTheme = dark) {
                DesignSystemGallery(dark = dark, onToggleTheme = { dark = !dark })
            }
        }
    }
}
