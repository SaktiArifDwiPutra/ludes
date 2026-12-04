package com.personalfinance.placeholder.domain.analytics

import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure, deterministic analytics engine operating strictly on recorded [Transaction] records.
 *
 * Guarantees:
 * - All monetary math uses exact integer IDR [Long].
 * - [TransactionType.TRANSFER] and [ReviewStatus.DISMISSED] rows never enter income/expense totals,
 *   category breakdowns, cashflow trend bars, or merchant summaries.
 * - Optional transfer fee rows stored as [TransactionType.EXPENSE] are naturally included in expenses.
 * - Zero division-by-zero risks when computing ratios, shares, or averages.
 */
@Singleton
class FinanceAnalyticsCalculator @Inject constructor() {

    private val shortDayFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d/M", DateFormatter.indonesianLocale)
    private val shortMonthYearFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM yy", DateFormatter.indonesianLocale)

    fun resolvePeriodBounds(
        period: AnalyticsPeriod,
        referenceDate: LocalDate,
        zoneId: ZoneId
    ): PeriodBounds {
        return when (period) {
            AnalyticsPeriod.THIS_MONTH -> {
                val month = YearMonth.from(referenceDate)
                PeriodBounds(
                    period = period,
                    label = DateFormatter.formatMonthYear(month),
                    startEpochMillis = month.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli(),
                    endEpochMillis = month.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
                )
            }
            AnalyticsPeriod.LAST_MONTH -> {
                val month = YearMonth.from(referenceDate).minusMonths(1)
                PeriodBounds(
                    period = period,
                    label = DateFormatter.formatMonthYear(month),
                    startEpochMillis = month.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli(),
                    endEpochMillis = month.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
                )
            }
            AnalyticsPeriod.LAST_7_DAYS -> {
                val start = referenceDate.minusDays(6)
                PeriodBounds(
                    period = period,
                    label = "${shortDayFormatter.format(start)} – ${shortDayFormatter.format(referenceDate)}",
                    startEpochMillis = start.atStartOfDay(zoneId).toInstant().toEpochMilli(),
                    endEpochMillis = referenceDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
                )
            }
            AnalyticsPeriod.LAST_30_DAYS -> {
                val start = referenceDate.minusDays(29)
                PeriodBounds(
                    period = period,
                    label = "${shortDayFormatter.format(start)} – ${shortDayFormatter.format(referenceDate)}",
                    startEpochMillis = start.atStartOfDay(zoneId).toInstant().toEpochMilli(),
                    endEpochMillis = referenceDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
                )
            }
            AnalyticsPeriod.LAST_3_MONTHS -> {
                val currentMonth = YearMonth.from(referenceDate)
                val startMonth = currentMonth.minusMonths(2)
                PeriodBounds(
                    period = period,
                    label = "${shortMonthYearFormatter.format(startMonth)} – ${shortMonthYearFormatter.format(currentMonth)}",
                    startEpochMillis = startMonth.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli(),
                    endEpochMillis = currentMonth.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
                )
            }
            AnalyticsPeriod.ALL_TIME -> {
                PeriodBounds(
                    period = period,
                    label = "All recorded history",
                    startEpochMillis = null,
                    endEpochMillis = null
                )
            }
        }
    }

    fun filterTransactions(
        transactions: List<Transaction>,
        bounds: PeriodBounds,
        accountId: String? = null
    ): List<Transaction> = transactions.filter { tx ->
        tx.reviewStatus != ReviewStatus.DISMISSED &&
            (accountId == null || tx.accountId == accountId) &&
            (bounds.startEpochMillis == null || tx.occurredAt >= bounds.startEpochMillis) &&
            (bounds.endEpochMillis == null || tx.occurredAt <= bounds.endEpochMillis)
    }

    fun computePeriodSummary(scopedTransactions: List<Transaction>): PeriodSummary {
        var income = 0L
        var expense = 0L
        var incomeCount = 0
        var expenseCount = 0
        val transferKeys = LinkedHashSet<String>()

        for (tx in scopedTransactions) {
            if (tx.reviewStatus == ReviewStatus.DISMISSED) continue
            when (tx.type) {
                TransactionType.INCOME -> {
                    income += tx.amount
                    incomeCount += 1
                }
                TransactionType.EXPENSE -> {
                    expense += tx.amount
                    expenseCount += 1
                }
                TransactionType.TRANSFER -> {
                    transferKeys.add(tx.transferGroupId ?: tx.id)
                }
            }
        }

        return PeriodSummary(
            totalIncome = income,
            totalExpense = expense,
            netCashflow = income - expense,
            incomeCount = incomeCount,
            expenseCount = expenseCount,
            excludedTransferCount = transferKeys.size
        )
    }

    fun computeCategoryBreakdown(
        scopedTransactions: List<Transaction>,
        categoriesById: Map<String, Category>,
        targetType: TransactionType
    ): List<CategoryBreakdownItem> {
        require(targetType != TransactionType.TRANSFER) {
            "Transfers are excluded from category breakdown."
        }

        val relevant = scopedTransactions.filter {
            it.reviewStatus != ReviewStatus.DISMISSED && it.type == targetType
        }
        if (relevant.isEmpty()) return emptyList()

        val total = relevant.sumOf { it.amount }
        if (total <= 0L) return emptyList()

        return relevant
            .groupBy { it.categoryId }
            .map { (catId, group) ->
                val amount = group.sumOf { it.amount }
                val cat = catId?.let { categoriesById[it] }
                CategoryBreakdownItem(
                    categoryId = cat?.id,
                    categoryName = cat?.name ?: UNCATEGORIZED_LABEL,
                    colorHex = cat?.colorHex ?: UNCATEGORIZED_COLOR_HEX,
                    amount = amount,
                    transactionCount = group.size,
                    percentageBasisPoints = toBasisPoints(amount, total)
                )
            }
            .sortedWith(
                compareByDescending<CategoryBreakdownItem> { it.amount }
                    .thenBy { it.categoryName }
            )
    }

    fun computeMerchantSummary(
        scopedTransactions: List<Transaction>,
        limit: Int = 10
    ): List<MerchantSummaryItem> {
        val expenses = scopedTransactions.filter {
            it.reviewStatus != ReviewStatus.DISMISSED && it.type == TransactionType.EXPENSE
        }
        if (expenses.isEmpty()) return emptyList()

        val totalExpense = expenses.sumOf { it.amount }
        if (totalExpense <= 0L) return emptyList()

        val grouped = LinkedHashMap<String, MutableList<Pair<String, Transaction>>>()
        for (tx in expenses) {
            val rawLabel = tx.merchant?.trim()?.takeIf { it.isNotEmpty() }
                ?: tx.description.trim().takeIf { it.isNotEmpty() }
                ?: continue
            val key = rawLabel.lowercase()
            grouped.getOrPut(key) { mutableListOf() }.add(rawLabel to tx)
        }

        return grouped.entries
            .map { (key, entries) ->
                val totalSpent = entries.sumOf { it.second.amount }
                val count = entries.size
                val preferredDisplay = entries
                    .groupBy { it.first }
                    .maxWithOrNull(
                        compareBy<Map.Entry<String, List<Pair<String, Transaction>>>> { it.value.size }
                            .thenBy { entry -> entry.value.maxOf { it.second.occurredAt } }
                    )
                    ?.key
                    ?: entries.first().first

                MerchantSummaryItem(
                    normalizedKey = key,
                    displayName = preferredDisplay,
                    totalSpent = totalSpent,
                    transactionCount = count,
                    averageAmount = totalSpent / count.toLong(),
                    shareBasisPoints = toBasisPoints(totalSpent, totalExpense),
                    latestOccurredAt = entries.maxOf { it.second.occurredAt }
                )
            }
            .sortedWith(
                compareByDescending<MerchantSummaryItem> { it.totalSpent }
                    .thenByDescending { it.transactionCount }
                    .thenBy { it.displayName }
            )
            .take(limit)
    }

    fun computeCashflowTrend(
        scopedTransactions: List<Transaction>,
        period: AnalyticsPeriod,
        referenceDate: LocalDate,
        zoneId: ZoneId
    ): List<CashflowTrendBucket> {
        val actual = scopedTransactions.filter {
            it.reviewStatus != ReviewStatus.DISMISSED && it.type != TransactionType.TRANSFER
        }

        return when (period) {
            AnalyticsPeriod.LAST_7_DAYS -> buildDailyBuckets(
                transactions = actual,
                startDate = referenceDate.minusDays(6),
                days = 7,
                zoneId = zoneId
            )
            AnalyticsPeriod.THIS_MONTH -> buildMonthWeekBuckets(
                transactions = actual,
                month = YearMonth.from(referenceDate),
                zoneId = zoneId
            )
            AnalyticsPeriod.LAST_MONTH -> buildMonthWeekBuckets(
                transactions = actual,
                month = YearMonth.from(referenceDate).minusMonths(1),
                zoneId = zoneId
            )
            AnalyticsPeriod.LAST_30_DAYS -> buildFixedDaySpanBuckets(
                transactions = actual,
                startDate = referenceDate.minusDays(29),
                totalDays = 30,
                spanDays = 6,
                zoneId = zoneId
            )
            AnalyticsPeriod.LAST_3_MONTHS -> buildMonthlyBucketsFromRange(
                transactions = actual,
                endMonth = YearMonth.from(referenceDate),
                monthsCount = 3,
                zoneId = zoneId
            )
            AnalyticsPeriod.ALL_TIME -> buildAllTimeMonthlyBuckets(
                transactions = actual,
                referenceDate = referenceDate,
                zoneId = zoneId
            )
        }
    }

    fun computeMonthlyTrend(
        allTransactions: List<Transaction>,
        monthsCount: Int,
        referenceDate: LocalDate,
        zoneId: ZoneId,
        accountId: String? = null
    ): List<CashflowTrendBucket> {
        val eligible = allTransactions.filter {
            it.reviewStatus != ReviewStatus.DISMISSED &&
                it.type != TransactionType.TRANSFER &&
                (accountId == null || it.accountId == accountId)
        }
        return buildMonthlyBucketsFromRange(
            transactions = eligible,
            endMonth = YearMonth.from(referenceDate),
            monthsCount = monthsCount,
            zoneId = zoneId
        )
    }

    private fun buildDailyBuckets(
        transactions: List<Transaction>,
        startDate: LocalDate,
        days: Int,
        zoneId: ZoneId
    ): List<CashflowTrendBucket> {
        val byDate = transactions.groupBy {
            Instant.ofEpochMilli(it.occurredAt).atZone(zoneId).toLocalDate()
        }
        return (0 until days).map { offset ->
            val day = startDate.plusDays(offset.toLong())
            val dayTxs = byDate[day].orEmpty()
            CashflowTrendBucket(
                key = day.toString(),
                label = shortDayFormatter.format(day),
                income = dayTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
                expense = dayTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount },
                startEpochMillis = day.atStartOfDay(zoneId).toInstant().toEpochMilli()
            )
        }
    }

    private fun buildMonthWeekBuckets(
        transactions: List<Transaction>,
        month: YearMonth,
        zoneId: ZoneId
    ): List<CashflowTrendBucket> {
        val monthLength = month.lengthOfMonth()
        val spans = buildList {
            var startDay = 1
            while (startDay <= monthLength) {
                val endDay = minOf(startDay + 6, monthLength)
                add(startDay..endDay)
                startDay = endDay + 1
            }
        }
        return spans.mapIndexed { index, range ->
            val startMillis = month.atDay(range.first).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val endMillis = month.atDay(range.last).plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
            val bucketTxs = transactions.filter { it.occurredAt in startMillis..endMillis }
            CashflowTrendBucket(
                key = "$month-w${index + 1}",
                label = "${range.first}-${range.last}",
                income = bucketTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
                expense = bucketTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount },
                startEpochMillis = startMillis
            )
        }
    }

    private fun buildFixedDaySpanBuckets(
        transactions: List<Transaction>,
        startDate: LocalDate,
        totalDays: Int,
        spanDays: Int,
        zoneId: ZoneId
    ): List<CashflowTrendBucket> {
        val buckets = mutableListOf<CashflowTrendBucket>()
        var offset = 0
        while (offset < totalDays) {
            val fromDate = startDate.plusDays(offset.toLong())
            val toExclusiveOffset = minOf(offset + spanDays, totalDays)
            val toDateExclusive = startDate.plusDays(toExclusiveOffset.toLong())
            val startMillis = fromDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
            val endMillis = toDateExclusive.atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
            val bucketTxs = transactions.filter { it.occurredAt in startMillis..endMillis }
            buckets.add(
                CashflowTrendBucket(
                    key = fromDate.toString(),
                    label = shortDayFormatter.format(fromDate),
                    income = bucketTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
                    expense = bucketTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount },
                    startEpochMillis = startMillis
                )
            )
            offset = toExclusiveOffset
        }
        return buckets
    }

    private fun buildMonthlyBucketsFromRange(
        transactions: List<Transaction>,
        endMonth: YearMonth,
        monthsCount: Int,
        zoneId: ZoneId
    ): List<CashflowTrendBucket> {
        val startMonth = endMonth.minusMonths((monthsCount - 1).coerceAtLeast(0).toLong())
        val byMonth = transactions.groupBy {
            YearMonth.from(Instant.ofEpochMilli(it.occurredAt).atZone(zoneId).toLocalDate())
        }
        return (0 until monthsCount).map { idx ->
            val month = startMonth.plusMonths(idx.toLong())
            val monthTxs = byMonth[month].orEmpty()
            CashflowTrendBucket(
                key = month.toString(),
                label = shortMonthYearFormatter.format(month),
                income = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
                expense = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount },
                startEpochMillis = month.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            )
        }
    }

    private fun buildAllTimeMonthlyBuckets(
        transactions: List<Transaction>,
        referenceDate: LocalDate,
        zoneId: ZoneId
    ): List<CashflowTrendBucket> {
        if (transactions.isEmpty()) {
            return buildMonthlyBucketsFromRange(
                transactions = emptyList(),
                endMonth = YearMonth.from(referenceDate),
                monthsCount = 6,
                zoneId = zoneId
            )
        }
        val byMonth = transactions.groupBy {
            YearMonth.from(Instant.ofEpochMilli(it.occurredAt).atZone(zoneId).toLocalDate())
        }.toSortedMap()

        val sortedMonths = byMonth.keys.toList()
        val displayMonths = if (sortedMonths.size > 12) sortedMonths.takeLast(12) else sortedMonths
        return displayMonths.map { month ->
            val monthTxs = byMonth[month].orEmpty()
            CashflowTrendBucket(
                key = month.toString(),
                label = shortMonthYearFormatter.format(month),
                income = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
                expense = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount },
                startEpochMillis = month.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
            )
        }
    }

    private fun toBasisPoints(part: Long, total: Long): Int {
        if (part <= 0L || total <= 0L) return 0
        return (((part * 10_000L) + (total / 2L)) / total)
            .toInt()
            .coerceIn(0, 10_000)
    }

    companion object {
        const val UNCATEGORIZED_LABEL = "Uncategorized"
        const val UNCATEGORIZED_COLOR_HEX = 0xFF546269L
    }
}

