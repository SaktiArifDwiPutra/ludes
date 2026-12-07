package com.personalfinance.placeholder.presentation.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.analytics.AnalyticsPeriod
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.presentation.analytics.AnalyticsViewModel
import com.personalfinance.placeholder.presentation.analytics.CashflowBarChartCard
import com.personalfinance.placeholder.presentation.analytics.CategoryBreakdownList
import com.personalfinance.placeholder.presentation.analytics.PeriodSummaryMetricsRow
import com.personalfinance.placeholder.presentation.components.SectionPlaceholderState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    modifier: Modifier = Modifier,
    viewModel: AnalyticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var accountMenuExpanded by remember { mutableStateOf(false) }

    if (uiState.isLoading) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .semantics { contentDescription = "Loading analytics" },
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    val hasAnyRecordedActivity = uiState.availableAccounts.isNotEmpty() ||
        uiState.periodSummary.incomeCount > 0 ||
        uiState.periodSummary.expenseCount > 0 ||
        uiState.periodSummary.excludedTransferCount > 0 ||
        uiState.trendBuckets.any { it.income > 0L || it.expense > 0L }

    if (!hasAnyRecordedActivity) {
        SectionPlaceholderState(
            icon = Icons.Outlined.BarChart,
            title = "No analytics yet",
            description = "Record income or expenses in your accounts to unlock cashflow trends, category breakdowns, and top merchant summaries.",
            nextStepHint = "Create an account in Accounts, then add your first transaction",
            modifier = modifier
        )
        return
    }

    val selectedAccountName = uiState.selectedAccountId?.let { id ->
        uiState.availableAccounts.firstOrNull { it.id == id }?.name
    } ?: "All Accounts"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Period & Account Filter Bar
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnalyticsPeriod.entries.forEach { period ->
                        FilterChip(
                            selected = uiState.selectedPeriod == period,
                            onClick = { viewModel.selectPeriod(period) },
                            label = { Text(period.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = uiState.periodLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Box {
                        FilterChip(
                            selected = uiState.selectedAccountId != null,
                            onClick = { accountMenuExpanded = true },
                            label = { Text(selectedAccountName) }
                        )
                        DropdownMenu(
                            expanded = accountMenuExpanded,
                            onDismissRequest = { accountMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("All Accounts") },
                                onClick = {
                                    viewModel.selectAccount(null)
                                    accountMenuExpanded = false
                                }
                            )
                            uiState.availableAccounts.forEach { account ->
                                DropdownMenuItem(
                                    text = { Text(account.name) },
                                    onClick = {
                                        viewModel.selectAccount(account.id)
                                        accountMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Period Summary KPIs
        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Actual Cashflow Summary",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    PeriodSummaryMetricsRow(summary = uiState.periodSummary)
                }
            }
        }

        // 3. Income vs Expense Trend Chart
        item {
            CashflowBarChartCard(
                title = "Income vs. Expense Trend",
                subtitle = "Tap a period column to inspect exact figures",
                buckets = uiState.trendBuckets,
                compact = false
            )
        }

        // 4. Category Breakdown (Expense / Income toggle)
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Category Breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        val types = listOf(TransactionType.EXPENSE to "Expense", TransactionType.INCOME to "Income")
                        types.forEachIndexed { index, (type, label) ->
                            SegmentedButton(
                                selected = uiState.selectedBreakdownType == type,
                                onClick = { viewModel.selectBreakdownType(type) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = types.size)
                            ) {
                                Text(label)
                            }
                        }
                    }

                    CategoryBreakdownList(
                        items = uiState.categoryBreakdown,
                        emptyMessage = if (uiState.selectedBreakdownType == TransactionType.EXPENSE) {
                            "No expenses recorded for the selected filters."
                        } else {
                            "No income recorded for the selected filters."
                        }
                    )
                }
            }
        }

        // 5. Merchant Summary
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Top Merchants & Payees",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (uiState.merchantSummary.isEmpty()) {
                        Text(
                            text = "No merchant expenses recorded for the selected period.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.merchantSummary.forEachIndexed { index, merchant ->
                            if (index > 0) {
                                HorizontalDivider()
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${index + 1}. ${merchant.displayName}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${merchant.transactionCount}x • Avg ${IdrFormatter.format(merchant.averageAmount)} • ${merchant.formattedShare}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = IdrFormatter.format(merchant.totalSpent),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
