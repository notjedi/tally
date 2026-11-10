package com.notjedi.tally.lock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.notjedi.tally.R
import com.notjedi.tally.core.designsystem.component.TallyButton
import com.notjedi.tally.core.designsystem.icon.TallyIcons
import com.notjedi.tally.core.designsystem.theme.TallyTheme

/**
 * Covers the app while it's locked. Opens the unlock prompt straight away; the button is for
 * when you cancelled it. Back leaves the app instead of reaching the screens underneath.
 */
@Composable
fun LockScreen(onUnlock: () -> Unit, onLeave: () -> Unit, modifier: Modifier = Modifier) {
    val c = TallyTheme.colors
    val t = TallyTheme.typography
    LaunchedEffect(Unit) { onUnlock() }
    BackHandler(onBack = onLeave)
    Box(
        modifier
            .fillMaxSize()
            .background(c.background)
            // Swallow touches so nothing underneath can be tapped.
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(88.dp).clip(CircleShape).background(c.accent), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(132.dp))
            }
            Spacer(Modifier.height(4.dp))
            Text("Tally is locked", style = t.titleMedium, color = c.content)
            Text("Unlock with your fingerprint, face or screen lock", style = t.caption, color = c.contentSecondary)
        }
        TallyButton(
            "Unlock",
            onUnlock,
            icon = TallyIcons.Lock,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 24.dp),
        )
    }
}
