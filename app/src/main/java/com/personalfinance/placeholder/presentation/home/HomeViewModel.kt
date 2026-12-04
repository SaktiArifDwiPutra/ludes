package com.personalfinance.placeholder.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.analytics.AccountBalanceSnapshot
import com.personalfinance.placeholder.domain.analytics.AnalyticsPeriod
import com.personalfinance.placeholder.domain.analytics.CashflowTrendBucket
import com.personalfinance.placeholder.domain.analytics.CategoryBreakdownItem
import com.personalfinance.placeholder.domain.analytics.FinanceAnalyticsCalculator
import com.personalfinance.placeholder.domain.analytics.PeriodSummary
import com.personalfinance.placeholder.domain.analytics.RecentTransactionSummaryItem
import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.repository.AccountRepository
import com.personalfinance.placeholder.domain.repository.CategoryRepository
import com.personalfinance.placeholder.domain.repository.NotificationRepository
import com.personalfinance.placeholder.domain.repository.TransactionRepository
import com.personalfinance.placeholder.presentation.transactions.TransactionFormSaver
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class HomeUiState(
    val isLoading: Boolean = true,
    val totalNetWorth: Long = 0L,
    val activeAccountCount: Int = 0,
    val currentMonthLabel: String = "",
    val currentMonthSummary: PeriodSummary = PeriodSummary(),
    val monthlyTrend: List<CashflowTrendBucket> = emptyList(),
    val topExpenseCategories: List<CategoryBreakdownItem> = emptyList(),
    val accountSnapshots: List<AccountBalanceSnapshot> = emptyList(),
    val recentTransactions: List<RecentTransactionSummaryItem> = emptyList(),
    val pendingReviewCount: Int = 0,
    val activeAccounts: List<Account> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val formErrorMessage: String? = null,
    val snackbarMessage: String? = null
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val notificationRepository: NotificationRepository,
    private val analyticsCalculator: FinanceAnalyticsCalculator,
    private val clock: Clock,
    private val zoneId: ZoneId
) : ViewModel() {

    private val formSaver = TransactionFormSaver(transactionRepository)
    private val formErrorFlow = MutableStateFlow<String?>(null)
    private val snackbarFlow = MutableStateFlow<String?>(null)

    private val dataSnapshotFlow = combine(
        accountRepository.observeAccountBalances(includeArchived = false),
        accountRepository.observeAccountBalances(includeArchived = true),
        transactionRepository.observeAllTransactions(),
        categoryRepository.observeCategories(includeArchived = true),
        notificationRepository.observePendingReviewCount()
    ) { activeBalances, allBalances, allTransactions, allCategories, pendingReviewCount ->
        val referenceDate = Instant.ofEpochMilli(clock.millis()).atZone(zoneId).toLocalDate()
        val monthBounds = analyticsCalculator.resolvePeriodBounds(
            period = AnalyticsPeriod.THIS_MONTH,
            referenceDate = referenceDate,
            zoneId = zoneId
        )
        val monthTransactions = analyticsCalculator.filterTransactions(
            transactions = allTransactions,
            bounds = monthBounds
        )

        val categoriesById = allCategories.associateBy { it.id }
        val accountNameById = allBalances.associate { it.account.id to it.account.name }

        val recent = allTransactions
            .asSequence()
            .filter { it.reviewStatus != ReviewStatus.DISMISSED }
            .take(5)
            .map { tx ->
                val cat = tx.categoryId?.let { categoriesById[it] }
                RecentTransactionSummaryItem(
                    transaction = tx,
                    accountName = accountNameById[tx.accountId] ?: "Unknown account",
                    categoryName = cat?.name,
                    categoryColorHex = cat?.colorHex
                )
            }
            .toList()

        val snapshots = activeBalances.map { item ->
            AccountBalanceSnapshot(
                accountId = item.account.id,
                name = item.account.name,
                typeLabel = when (item.account.type) {
                    AccountType.BANK -> "Bank"
                    AccountType.EWALLET -> "E-Wallet"
                    AccountType.CASH -> "Cash"
                    AccountType.CUSTOM -> "Custom"
                },
                modeBadge = when (item.account.balanceMode) {
                    BalanceMode.MANUAL -> "MANUAL"
                    BalanceMode.CALCULATED -> "CALC"
                    BalanceMode.HYBRID -> "HYBRID"
                },
                displayBalance = item.displayBalance
            )
        }

        val activeCategories = allCategories.filter { !it.isArchived }

        HomeUiState(
            isLoading = false,
            totalNetWorth = activeBalances.sumOf { it.displayBalance },
            activeAccountCount = activeBalances.size,
            currentMonthLabel = monthBounds.label,
            currentMonthSummary = analyticsCalculator.computePeriodSummary(monthTransactions),
            monthlyTrend = analyticsCalculator.computeMonthlyTrend(
                allTransactions = allTransactions,
                monthsCount = 6,
                referenceDate = referenceDate,
                zoneId = zoneId
            ),
            topExpenseCategories = analyticsCalculator.computeCategoryBreakdown(
                scopedTransactions = monthTransactions,
                categoriesById = categoriesById,
                targetType = TransactionType.EXPENSE
            ).take(4),
            accountSnapshots = snapshots,
            recentTransactions = recent,
            pendingReviewCount = pendingReviewCount,
            activeAccounts = activeBalances.map { it.account },
            incomeCategories = activeCategories.filter { it.type == CategoryType.INCOME },
            expenseCategories = activeCategories.filter { it.type == CategoryType.EXPENSE }
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        dataSnapshotFlow,
        formErrorFlow,
        snackbarFlow
    ) { snapshot, formError, snackbar ->
        snapshot.copy(
            formErrorMessage = formError,
            snackbarMessage = snackbar
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState()
    )

    fun clearFormError() {
        formErrorFlow.value = null
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    fun saveQuickIncomeOrExpense(
        type: TransactionType,
        amountRaw: String,
        accountId: String?,
        categoryId: String?,
        description: String,
        merchant: String,
        occurredAt: Long,
        note: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            when (
                val result = formSaver.saveIncomeOrExpense(
                    editingId = null,
                    type = type,
                    amountRaw = amountRaw,
                    accountId = accountId,
                    categoryId = categoryId,
                    description = description,
                    merchant = merchant,
                    occurredAt = occurredAt,
                    note = note
                )
            ) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    snackbarFlow.value = "Transaction saved."
                    onSuccess()
                }
                is AppResult.Error -> {
                    formErrorFlow.value = result.message
                }
            }
        }
    }

    fun saveQuickTransfer(
        fromAccountId: String?,
        toAccountId: String?,
        amountRaw: String,
        feeRaw: String,
        feeCategoryId: String?,
        description: String,
        occurredAt: Long,
        note: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            when (
                val result = formSaver.saveTransfer(
                    editingTransferGroupId = null,
                    fromAccountId = fromAccountId,
                    toAccountId = toAccountId,
                    amountRaw = amountRaw,
                    feeRaw = feeRaw,
                    feeCategoryId = feeCategoryId,
                    description = description,
                    occurredAt = occurredAt,
                    note = note
                )
            ) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    snackbarFlow.value = "Transfer recorded."
                    onSuccess()
                }
                is AppResult.Error -> {
                    formErrorFlow.value = result.message
                }
            }
        }
    }
}

