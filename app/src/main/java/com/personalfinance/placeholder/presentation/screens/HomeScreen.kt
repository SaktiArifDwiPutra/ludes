package com.personalfinance.placeholder.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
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
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.analytics.AccountBalanceSnapshot
import com.personalfinance.placeholder.domain.analytics.CashflowTrendBucket
import com.personalfinance.placeholder.domain.analytics.CategoryBreakdownItem
import com.personalfinance.placeholder.domain.analytics.PeriodSummary
import com.personalfinance.placeholder.domain.analytics.RecentTransactionSummaryItem
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection
import com.personalfinance.placeholder.presentation.analytics.CashflowBarChartCard
import com.personalfinance.placeholder.presentation.analytics.CategoryBreakdownList
import com.personalfinance.placeholder.presentation.analytics.PeriodSummaryMetricsRow
import com.personalfinance.placeholder.presentation.home.HomeUiState
import com.personalfinance.placeholder.presentation.home.HomeViewModel
import com.personalfinance.placeholder.presentation.theme.FinanceTheme
import com.personalfinance.placeholder.presentation.theme.PersonalFinanceTheme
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

    HomeDashboardContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onQuickAddClick = openQuickAdd,
        onOpenTransactions = onOpenTransactions,
        onOpenAnalytics = onOpenAnalytics,
        onOpenAccounts = onOpenAccounts,
        onOpenNotificationCenter = onOpenNotificationCenter,
        modifier = modifier
    )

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
internal fun HomeDashboardContent(
    uiState: HomeUiState,
    snackbarHostState: SnackbarHostState,
    onQuickAddClick: () -> Unit,
    onOpenTransactions: () -> Unit,
    onOpenAnalytics: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenNotificationCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onQuickAddClick,
                modifier = Modifier.testTag("home_quick_add_fab")
            ) {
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
                    .padding(innerPadding)
                    .testTag("home_lazy_column"),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
                    bottom = 96.dp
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
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = IdrFormatter.format(uiState.totalNetWorth),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                autoSize = TextAutoSize.StepBased(minFontSize = 18.sp, maxFontSize = 26.sp)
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
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.NotificationsActive,
                                    contentDescription = null,
                                    tint = semantic.warning
                                )
                                Text(
                                    text = "${uiState.pendingReviewCount} detected notification(s) awaiting review",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onOpenNotificationCenter,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Review", maxLines = 1, softWrap = false)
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Monthly Summary • ${uiState.currentMonthLabel}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onOpenAnalytics,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Text("Analytics", maxLines = 1, softWrap = false)
                                }
                            }
                            PeriodSummaryMetricsRow(summary = uiState.currentMonthSummary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onQuickAddClick,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Add Transaction",
                                        maxLines = 1,
                                        softWrap = false,
                                        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp)
                                    )
                                }
                                FilledTonalButton(
                                    onClick = onOpenAccounts,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AccountBalanceWallet,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Accounts",
                                        maxLines = 1,
                                        softWrap = false,
                                        autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp)
                                    )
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

                // 5. Top Spending Categories This Month (Responsive header prevents Details wrapping)
                item {
                    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TopExpensesHeader(
                                monthLabel = uiState.currentMonthLabel,
                                onOpenAnalytics = onOpenAnalytics
                            )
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Accounts Snapshot",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onOpenAccounts,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text("Manage", maxLines = 1, softWrap = false)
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
                                        modifier = Modifier.widthIn(min = 152.dp, max = 188.dp),
                                        onClick = onOpenAccounts
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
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
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = IdrFormatter.format(snapshot.displayBalance),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false,
                                                autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 14.sp)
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Recent Transactions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onOpenTransactions,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("See all", maxLines = 1, softWrap = false)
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
}

@Composable
internal fun TopExpensesHeader(
    monthLabel: String,
    onOpenAnalytics: () -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val useIconOnlyAction = maxWidth < 270.dp
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Top Expenses ($monthLabel)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .testTag("top_expenses_title")
            )
            if (useIconOnlyAction) {
                IconButton(
                    onClick = onOpenAnalytics,
                    modifier = Modifier
                        .size(40.dp)
                        .semantics { contentDescription = "Details" }
                        .testTag("top_expenses_details_action")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BarChart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                TextButton(
                    onClick = onOpenAnalytics,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("top_expenses_details_action")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BarChart,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Details",
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 14.sp),
                        modifier = Modifier.testTag("top_expenses_details_label")
                    )
                }
            }
        }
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
                color = amountColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Preview(name = "POCO M7 Dark 360dp", showBackground = true, widthDp = 360, heightDp = 780)
@Preview(name = "Narrow Phone Dark 320dp", showBackground = true, widthDp = 320, heightDp = 720)
@Composable
private fun HomeDashboardPreview() {
    PersonalFinanceTheme(darkTheme = true) {
        HomeDashboardContent(
            uiState = HomeUiState(
                isLoading = false,
                totalNetWorth = 12_450_000L,
                activeAccountCount = 3,
                currentMonthLabel = "Desember 2026",
                currentMonthSummary = PeriodSummary(
                    totalIncome = 8_500_000L,
                    totalExpense = 2_340_000L,
                    netCashflow = 6_160_000L,
                    incomeCount = 2,
                    expenseCount = 8,
                    excludedTransferCount = 1
                ),
                monthlyTrend = listOf(
                    CashflowTrendBucket("2026-07", "Jul 26", 0L, 0L, 1L),
                    CashflowTrendBucket("2026-08", "Agu 26", 7_000_000L, 2_100_000L, 2L),
                    CashflowTrendBucket("2026-09", "Sep 26", 0L, 650_000L, 3L),
                    CashflowTrendBucket("2026-10", "Okt 26", 8_200_000L, 45_000L, 4L),
                    CashflowTrendBucket("2026-11", "Nov 26", 7_900_000L, 3_200_000L, 5L),
                    CashflowTrendBucket("2026-12", "Des 26", 8_500_000L, 2_340_000L, 6L)
                ),
                topExpenseCategories = listOf(
                    CategoryBreakdownItem("1", "Food & Drinks", 0xFFE07A5F, 1_120_000L, 5, 4786),
                    CategoryBreakdownItem("2", "Shopping", 0xFF81B29A, 820_000L, 2, 3504),
                    CategoryBreakdownItem("3", "Bills", 0xFF4D908E, 400_000L, 1, 1709)
                ),
                accountSnapshots = listOf(
                    AccountBalanceSnapshot("a1", "myBCA", "Bank", "CALC", 7_200_000L),
                    AccountBalanceSnapshot("a2", "SeaBank", "Bank", "CALC", 4_100_000L),
                    AccountBalanceSnapshot("a3", "GoPay", "E-Wallet", "CALC", 1_150_000L)
                ),
                recentTransactions = listOf(
                    RecentTransactionSummaryItem(
                        transaction = Transaction(
                            id = "t1",
                            type = TransactionType.EXPENSE,
                            amount = 42_000L,
                            description = "QRIS Alfamart",
                            merchant = "Alfamart",
                            occurredAt = 1_796_360_000_000L,
                            accountId = "a1",
                            source = TransactionSource.NOTIFICATION,
                            createdAt = 1L,
                            updatedAt = 1L
                        ),
                        accountName = "myBCA",
                        categoryName = "Shopping",
                        categoryColorHex = 0xFF81B29A
                    )
                ),
                pendingReviewCount = 1
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onQuickAddClick = {},
            onOpenTransactions = {},
            onOpenAnalytics = {},
            onOpenAccounts = {},
            onOpenNotificationCenter = {}
        )
    }
}
