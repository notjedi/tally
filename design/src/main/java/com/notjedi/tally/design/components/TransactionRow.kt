package com.notjedi.tally.design.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * A list row displaying a single transaction.
 *
 * Layout: [BrandLogo tile] [merchant / subtitle column (weight 1)] [amount]
 *
 * The leading tile shows the category [emoji] when present, otherwise the merchant monogram,
 * tinted with [leadingColor] (the resolved brand color, else the category/neutral color).
 * All display text is pre-formatted by the caller — no domain types.
 * [onClick] is nullable; when null the row is non-interactive.
 */
@Composable
fun TransactionRow(
    merchant: String,
    subtitle: String,
    amount: String,
    leadingColor: Color,
    amountColor: Color,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    emoji: String? = null,
    @DrawableRes logoRes: Int? = null,
) {
    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(clickModifier)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandLogo(name = merchant, tint = leadingColor, emoji = emoji, logoRes = logoRes, size = 40.dp)
        Spacer(modifier = Modifier.width(12.dp))
        // Merchant + subtitle column
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = merchant,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        // Trailing amount
        Text(
            text = amount,
            style = MaterialTheme.typography.titleMedium,
            color = amountColor,
            maxLines = 1,
        )
    }
}
