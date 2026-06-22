package com.notjedi.tally.ui.pickers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.notjedi.tally.core.db.entity.AccountEntity
import com.notjedi.tally.core.domain.BrandRegistry
import com.notjedi.tally.ui.components.brandLogoRes
import com.notjedi.tally.design.components.BrandLogo

/**
 * A stateless bottom sheet for picking an account.
 * Each row shows the bank [BrandLogo] plus the account name and a type / last-4 subtitle.
 * [accounts] is the full list; [onPick] fires with the selected account id.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountPickerSheet(
    accounts: List<AccountEntity>,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(bottom = 16.dp)) {
            Text(
                text = "Select account",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            HorizontalDivider()
            LazyColumn {
                items(accounts, key = { it.id }) { account ->
                    val tint = BrandRegistry.brandColorArgb(account.issuerBank ?: account.name)
                        ?.let { Color(it) } ?: MaterialTheme.colorScheme.secondaryContainer
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(account.id) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        BrandLogo(
                            name = account.issuerBank ?: account.name,
                            tint = tint,
                            logoRes = brandLogoRes(account.issuerBank ?: account.name),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = account.name,
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            Text(
                                text = accountSubtitle(account),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** "Credit card • •••• 1234" style subtitle. */
private fun accountSubtitle(account: AccountEntity): String {
    val type = account.type.name.replace('_', ' ').lowercase()
        .replaceFirstChar { it.uppercase() }
    return account.last4?.let { "$type • •••• $it" } ?: type
}
