package com.smsexpense.tracker.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.smsexpense.tracker.data.Transaction
import com.smsexpense.tracker.ui.components.DonutChart
import com.smsexpense.tracker.ui.components.PeriodSelector
import com.smsexpense.tracker.ui.components.SummaryCards
import com.smsexpense.tracker.ui.components.TransactionRow
import com.smsexpense.tracker.viewmodel.ExpenseViewModel

@Composable
fun DashboardScreen(
    vm: ExpenseViewModel,
    onTransactionClick: (Transaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val period by vm.period.collectAsStateWithLifecycle()
    val spent by vm.totalSpent.collectAsStateWithLifecycle()
    val received by vm.totalReceived.collectAsStateWithLifecycle()
    val categoryTotals by vm.categoryTotals.collectAsStateWithLifecycle()
    val transactions by vm.transactions.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 88.dp, top = 8.dp)
    ) {
        item {
            PeriodSelector(
                selected = period,
                onSelect = vm::setPeriod,
                modifier = Modifier.padding(bottom = 12.dp)
            )
        }
        item {
            SummaryCards(
                spent = spent,
                received = received,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        item {
            if (categoryTotals.isNotEmpty()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            "Spending by category",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        DonutChart(totals = categoryTotals)
                    }
                }
            }
        }
        item {
            Text(
                "Recent transactions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp)
            )
        }

        if (transactions.isEmpty()) {
            item { EmptyState() }
        } else {
            items(transactions, key = { it.id }) { txn ->
                TransactionRow(txn = txn, onClick = { onTransactionClick(txn) })
                HorizontalDivider(
                    modifier = Modifier.padding(start = 68.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            "No transactions yet for this period.\nTap refresh to scan your SMS inbox.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
