package com.personalfinance.placeholder.domain.analytics

import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionType

enum class AnalyticsPeriod(val label: String) {
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Month"),
    LAST_7_DAYS("Last 7 Days"),
    LAST_30_DAYS("Last 30 Days"),
    LAST_3_MONTHS("Last 3 Months"),
    ALL_TIME("All Time")
}

data class PeriodBounds(
    val period: AnalyticsPeriod,
    val label: String,
    val startEpochMillis: Long?,
    val endEpochMillis: Long?
)

/**
 * Aggregated actual cashflow totals for a selected period.
 * Transfers and dismissed records are strictly excluded from [totalIncome], [totalExpense], and [netCashflow].
 */
data class PeriodSummary(
    val totalIncome: Long = 0L,
    val totalExpense: Long = 0L,
    val netCashflow: Long = 0L,
    val incomeCount: Int = 0,
    val expenseCount: Int = 0,
    val excludedTransferCount: Int = 0
)

data class CashflowTrendBucket(
    val key: String,
    val label: String,
    val income: Long,
    val expense: Long,
    val startEpochMillis: Long
) {
    val net: Long get() = income - expense
}

data class CategoryBreakdownItem(
    val categoryId: String?,
    val categoryName: String,
    val colorHex: Long,
    val amount: Long,
    val transactionCount: Int,
    /** Share of total in basis points (`0..10_000`, where `2550` = `25.5%`). */
    val percentageBasisPoints: Int
) {
    val shareFraction: Float get() = percentageBasisPoints / 10_000f
    val formattedPercentage: String
        get() = "${percentageBasisPoints / 100}.${(percentageBasisPoints % 100) / 10}%"
}

data class MerchantSummaryItem(
    val normalizedKey: String,
    val displayName: String,
    val totalSpent: Long,
    val transactionCount: Int,
    val averageAmount: Long,
    val shareBasisPoints: Int,
    val latestOccurredAt: Long
) {
    val shareFraction: Float get() = shareBasisPoints / 10_000f
    val formattedShare: String
        get() = "${shareBasisPoints / 100}.${(shareBasisPoints % 100) / 10}%"
}

data class RecentTransactionSummaryItem(
    val transaction: Transaction,
    val accountName: String,
    val categoryName: String?,
    val categoryColorHex: Long?
)

data class AccountBalanceSnapshot(
    val accountId: String,
    val name: String,
    val typeLabel: String,
    val modeBadge: String,
    val displayBalance: Long
)

