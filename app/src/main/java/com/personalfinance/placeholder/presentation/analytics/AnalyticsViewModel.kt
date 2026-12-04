package com.personalfinance.placeholder.presentation.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalfinance.placeholder.domain.analytics.AnalyticsPeriod
import com.personalfinance.placeholder.domain.analytics.CashflowTrendBucket
import com.personalfinance.placeholder.domain.analytics.CategoryBreakdownItem
import com.personalfinance.placeholder.domain.analytics.FinanceAnalyticsCalculator
import com.personalfinance.placeholder.domain.analytics.MerchantSummaryItem
import com.personalfinance.placeholder.domain.analytics.PeriodSummary
import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.repository.AccountRepository
import com.personalfinance.placeholder.domain.repository.CategoryRepository
import com.personalfinance.placeholder.domain.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class AnalyticsUiState(
    val isLoading: Boolean = true,
    val selectedPeriod: AnalyticsPeriod = AnalyticsPeriod.THIS_MONTH,
    val periodLabel: String = "",
    val selectedAccountId: String? = null,
    val selectedBreakdownType: TransactionType = TransactionType.EXPENSE,
    val availableAccounts: List<Account> = emptyList(),
    val periodSummary: PeriodSummary = PeriodSummary(),
    val trendBuckets: List<CashflowTrendBucket> = emptyList(),
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val merchantSummary: List<MerchantSummaryItem> = emptyList()
)

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    transactionRepository: TransactionRepository,
    accountRepository: AccountRepository,
    categoryRepository: CategoryRepository,
    private val analyticsCalculator: FinanceAnalyticsCalculator,
    private val clock: Clock,
    private val zoneId: ZoneId
) : ViewModel() {

    private val selectedPeriodFlow = MutableStateFlow(AnalyticsPeriod.THIS_MONTH)
    private val selectedAccountIdFlow = MutableStateFlow<String?>(null)
    private val selectedBreakdownTypeFlow = MutableStateFlow(TransactionType.EXPENSE)

    private val filtersFlow = combine(
        selectedPeriodFlow,
        selectedAccountIdFlow,
        selectedBreakdownTypeFlow
    ) { period, accountId, breakdownType ->
        Triple(period, accountId, breakdownType)
    }

    val uiState: StateFlow<AnalyticsUiState> = combine(
        filtersFlow,
        accountRepository.observeAccountBalances(includeArchived = true),
        transactionRepository.observeAllTransactions(),
        categoryRepository.observeCategories(includeArchived = true)
    ) { (period, accountId, breakdownType), accountsWithBalances, allTransactions, allCategories ->
        val referenceDate = Instant.ofEpochMilli(clock.millis()).atZone(zoneId).toLocalDate()
        val bounds = analyticsCalculator.resolvePeriodBounds(
            period = period,
            referenceDate = referenceDate,
            zoneId = zoneId
        )
        val scopedTransactions = analyticsCalculator.filterTransactions(
            transactions = allTransactions,
            bounds = bounds,
            accountId = accountId
        )
        val categoriesById = allCategories.associateBy { it.id }

        AnalyticsUiState(
            isLoading = false,
            selectedPeriod = period,
            periodLabel = bounds.label,
            selectedAccountId = accountId,
            selectedBreakdownType = breakdownType,
            availableAccounts = accountsWithBalances.map { it.account },
            periodSummary = analyticsCalculator.computePeriodSummary(scopedTransactions),
            trendBuckets = analyticsCalculator.computeCashflowTrend(
                scopedTransactions = scopedTransactions,
                period = period,
                referenceDate = referenceDate,
                zoneId = zoneId
            ),
            categoryBreakdown = analyticsCalculator.computeCategoryBreakdown(
                scopedTransactions = scopedTransactions,
                categoriesById = categoriesById,
                targetType = breakdownType
            ),
            merchantSummary = analyticsCalculator.computeMerchantSummary(
                scopedTransactions = scopedTransactions,
                limit = 10
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AnalyticsUiState()
    )

    fun selectPeriod(period: AnalyticsPeriod) {
        selectedPeriodFlow.value = period
    }

    fun selectAccount(accountId: String?) {
        selectedAccountIdFlow.value = accountId
    }

    fun selectBreakdownType(type: TransactionType) {
        if (type == TransactionType.INCOME || type == TransactionType.EXPENSE) {
            selectedBreakdownTypeFlow.value = type
        }
    }
}

