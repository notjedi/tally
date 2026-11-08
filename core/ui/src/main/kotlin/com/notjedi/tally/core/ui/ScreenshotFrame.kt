package com.notjedi.tally.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.notjedi.tally.core.data.format.MoneyFormatter
import com.notjedi.tally.core.designsystem.theme.TallyTheme

/** Theme + locals for previews and screenshot tests. */
@Composable
fun TallyPreview(dark: Boolean = false, showPhotos: Boolean = true, content: @Composable () -> Unit) {
    TallyTheme(darkTheme = dark) {
        CompositionLocalProvider(LocalMoneyFormatter provides MoneyFormatter(), LocalShowPersonPhotos provides showPhotos) {
            content()
        }
    }
}
