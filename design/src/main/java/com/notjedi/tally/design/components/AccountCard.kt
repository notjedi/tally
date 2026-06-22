package com.notjedi.tally.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * A tonal card showing an account's bank logo, name, and balance.
 *
 * Designed for use in a horizontal-scroll row of accounts. Has a minimum width so cards
 * look consistent in a row even with short names.
 *
 * [name] and [balance] are pre-formatted strings — no domain types.
 * The leading [BrandLogo] is tinted with [brandTint] (the resolved bank color) when provided,
 * otherwise [accentColor]; its monogram comes from [name].
 * [onClick] is nullable; when null the card is non-interactive.
 */
@Composable
fun AccountCard(
    name: String,
    balance: String,
    accentColor: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    brandTint: Color? = null,
    @DrawableRes logoRes: Int? = null,
) {
    Card(
        onClick = onClick ?: {},
        enabled = onClick != null,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        shape = MaterialTheme.shapes.large,
        modifier = modifier.widthIn(min = 160.dp),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandLogo(name = name, tint = brandTint ?: accentColor, logoRes = logoRes, size = 40.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    text = balance,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
            }
        }
    }
}
