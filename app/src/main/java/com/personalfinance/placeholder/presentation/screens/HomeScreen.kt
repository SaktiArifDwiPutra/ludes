package com.personalfinance.placeholder.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.analytics.RecentTransactionSummaryItem
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection
import com.personalfinance.placeholder.presentation.analytics.CashflowBarChartCard
import com.personalfinance.placeholder.presentation.analytics.CategoryBreakdownList
import com.personalfinance.placeholder.presentation.analytics.PeriodSummaryMetricsRow
import com.personalfinance.placeholder.presentation.home.HomeViewModel
import com.personalfinance.placeholder.presentation.theme.FinanceTheme
import com.personalfinance.placeholder.presentation.transactions.TransactionFormDialog
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onOpenTransactions: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onOpenAccounts: () -> Unit = {},
    onOpenNotificationCenter: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showQuickAddDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    val openQuickAdd: () -> Unit = {
        if (uiState.activeAccounts.isEmpty()) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Create an active account in Accounts before recording a transaction.")
            }
        } else {
            viewModel.clearFormError()
            showQuickAddDialog = true
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = openQuickAdd) {
                Icon(imageVector = Icons.Outlined.Add, contentDescription = "Quick add transaction")
            }
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            val semantic = FinanceTheme.semanticColors
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 88.dp
                ),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Net Balance Summary Header
                item {
                    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Total Balance (${uiState.activeAccountCount} active accounts)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = IdrFormatter.format(uiState.totalNetWorth),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "100% local ledger • Internal transfers do not inflate income or expense",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 2. Pending Notification Review Banner (only shown if candidates await confirmation)
                if (uiState.pendingReviewCount > 0) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = semantic.warningContainer,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsActive,
                                        contentDescription = null,
                                        tint = semantic.warning
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "${uiState.pendingReviewCount} detected notification(s) awaiting review",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                TextButton(onClick = onOpenNotificationCenter) {
                                    Text("Review")
                                }
                            }
                        }
                    }
                }

                // 3. Monthly Summary Card + Quick Actions
                item {
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Monthly Summary • ${uiState.currentMonthLabel}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                TextButton(onClick = onOpenAnalytics) {
                                    Text("Analytics")
                                }
                            }
                            PeriodSummaryMetricsRow(summary = uiState.currentMonthSummary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = openQuickAdd,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Add Transaction")
                                }
                                FilledTonalButton(
                                    onClick = onOpenAccounts,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AccountBalanceWallet,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Accounts")
                                }
                            }
                        }
                    }
                }

                // 4. 6-Month Cashflow Mini Chart
                item {
                    CashflowBarChartCard(
                        title = "6-Month Cashflow",
                        subtitle = "Actual income vs. expense (transfers excluded)",
                        buckets = uiState.monthlyTrend,
                        compact = true
                    )
                }

                // 5. Top Spending Categories This Month
                item {
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Top Expenses (${uiState.currentMonthLabel})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                TextButton(onClick = onOpenAnalytics) {
                                    Icon(
                                        imageVector = Icons.Outlined.BarChart,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Details")
                                }
                            }
                            CategoryBreakdownList(
                                items = uiState.topExpenseCategories,
                                emptyMessage = "No expenses recorded in ${uiState.currentMonthLabel} yet."
                            )
                        }
                    }
                }

                // 6. Active Accounts Snapshot
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Accounts Snapshot",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            TextButton(onClick = onOpenAccounts) {
                                Text("Manage")
                            }
                        }
                        if (uiState.accountSnapshots.isEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                Text(
                                    text = "No accounts yet. Open Accounts to create your BCA, SeaBank, e-wallet, or Cash ledger.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                uiState.accountSnapshots.forEach { snapshot ->
                                    OutlinedCard(
                                        modifier = Modifier.width(172.dp),
                                        onClick = onOpenAccounts
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = snapshot.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${snapshot.typeLabel} • ${snapshot.modeBadge}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = IdrFormatter.format(snapshot.displayBalance),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. Recent Transactions
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Transactions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        TextButton(onClick = onOpenTransactions) {
                            Text("See all")
                        }
                    }
                }

                if (uiState.recentTransactions.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "No transactions recorded yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Use Add Transaction to log an income, expense, or transfer, or enable Android Notification Access in Settings.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = uiState.recentTransactions,
                        key = { it.transaction.id }
                    ) { item ->
                        RecentTransactionRow(
                            item = item,
                            onClick = onOpenTransactions
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    if (showQuickAddDialog) {
        TransactionFormDialog(
            editingTransaction = null,
            editingTransfer = null,
            activeAccounts = uiState.activeAccounts,
            incomeCategories = uiState.incomeCategories,
            expenseCategories = uiState.expenseCategories,
            errorMessage = uiState.formErrorMessage,
            onClearError = viewModel::clearFormError,
            onDismiss = {
                viewModel.clearFormError()
                showQuickAddDialog = false
            },
            onSaveIncomeOrExpense = { _, type, amountRaw, accountId, categoryId, description, merchant, occurredAt, note ->
                viewModel.saveQuickIncomeOrExpense(
                    type = type,
                    amountRaw = amountRaw,
                    accountId = accountId,
                    categoryId = categoryId,
                    description = description,
                    merchant = merchant,
                    occurredAt = occurredAt,
                    note = note,
                    onSuccess = { showQuickAddDialog = false }
                )
            },
            onSaveTransfer = { _, fromId, toId, amountRaw, feeRaw, feeCategoryId, description, occurredAt, note ->
                viewModel.saveQuickTransfer(
                    fromAccountId = fromId,
                    toAccountId = toId,
                    amountRaw = amountRaw,
                    feeRaw = feeRaw,
                    feeCategoryId = feeCategoryId,
                    description = description,
                    occurredAt = occurredAt,
                    note = note,
                    onSuccess = { showQuickAddDialog = false }
                )
            }
        )
    }
}

@Composable
private fun RecentTransactionRow(
    item: RecentTransactionSummaryItem,
    onClick: () -> Unit
) {
    val tx = item.transaction
    val semantic = FinanceTheme.semanticColors
    val amountColor = when (tx.type) {
        TransactionType.INCOME -> semantic.income
        TransactionType.EXPENSE -> semantic.expense
        TransactionType.TRANSFER -> semantic.transfer
    }
    val formattedAmount = when (tx.type) {
        TransactionType.INCOME -> IdrFormatter.format(tx.amount, includePlusSign = true)
        TransactionType.EXPENSE -> "-${IdrFormatter.format(tx.amount)}"
        TransactionType.TRANSFER -> {
            val dir = if (tx.transferDirection == TransferDirection.OUTGOING) "→" else "←"
            "$dir ${IdrFormatter.format(tx.amount)}"
        }
    }
    val categoryColor = item.categoryColorHex?.let { Color(it.toInt()) } ?: amountColor

    Surface(
        onClick = onClick,
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(categoryColor)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.merchant?.takeIf { it.isNotBlank() } ?: tx.description,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val catLabel = item.categoryName ?: if (tx.type == TransactionType.TRANSFER) "Transfer" else "Uncategorized"
                val srcLabel = if (tx.source == TransactionSource.NOTIFICATION) "Auto" else "Manual"
                Text(
                    text = "${item.accountName} • $catLabel • $srcLabel • ${DateFormatter.formatDateTime(tx.occurredAt)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = formattedAmount,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = amountColor
            )
        }
    }
}
