package com.notjedi.tally.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
fun HomeRoute() {
    // Placeholder — wired to ViewModel in Task 5
    HomeScreen(state = HomeUiState(loading = false))
}

@Composable
fun HomeScreen(
    state: HomeUiState,
    onTxnClick: (Long) -> Unit = {},
    onAccountClick: (Long) -> Unit = {},
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = if (state.loading) "Loading…" else state.netBalanceText.ifEmpty { "Home" })
    }
}
