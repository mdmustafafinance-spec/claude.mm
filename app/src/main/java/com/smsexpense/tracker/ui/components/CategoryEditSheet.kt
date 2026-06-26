package com.smsexpense.tracker.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.smsexpense.tracker.data.Transaction
import com.smsexpense.tracker.util.Format

/** Shows the parsed details of one transaction and lets the user re-assign its category. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CategoryEditSheet(
    txn: Transaction,
    onDismiss: () -> Unit,
    onCategorySelected: (String) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text(txn.merchant, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "${Format.money(txn.amount)} · ${Format.dateTime(txn.dateMillis)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            txn.account?.let {
                Text(
                    "Account ••$it",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = txn.rawBody,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp)
            )

            HorizontalDivider(Modifier.padding(vertical = 16.dp))

            Text("Category", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryVisuals.allCategories.forEach { category ->
                    AssistChip(
                        onClick = { onCategorySelected(category) },
                        label = { Text(category) },
                        leadingIcon = {
                            androidx.compose.material3.Icon(
                                imageVector = CategoryVisuals.icon(category),
                                contentDescription = null,
                                tint = CategoryVisuals.color(category)
                            )
                        },
                        colors = if (category == txn.category) {
                            AssistChipDefaults.assistChipColors(
                                containerColor = CategoryVisuals.color(category).copy(alpha = 0.18f)
                            )
                        } else {
                            AssistChipDefaults.assistChipColors()
                        }
                    )
                }
            }
        }
    }
}
