package com.personalfinance.placeholder.domain.analytics

import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class FinanceAnalyticsCalculatorTest {

    private val calculator = FinanceAnalyticsCalculator()
    private val jakartaZone = ZoneId.of("Asia/Jakarta")
    private val referenceDate = LocalDate.of(2026, 6, 15)
    private val categories = DefaultCategorySeeder.defaultCategories()
        .map {
            com.personalfinance.placeholder.domain.model.Category(
                id = it.id,
                name = it.name,
                type = it.type,
                iconKey = it.iconKey,
                colorHex = it.colorHex,
                isArchived = it.isArchived,
                isDefault = it.isDefault,
                sortOrder = it.sortOrder
            )
        }
        .associateBy { it.id }

    private fun epochAt(year: Int, month: Int, day: Int, hour: Int = 12): Long =
        ZonedDateTime.of(year, month, day, hour, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()

    @Test
    fun `excludes transfers and dismissed rows from income expense net breakdown and merchant totals`() {
        val txs = listOf(
            Transaction(
                id = "inc-1",
                type = TransactionType.INCOME,
                amount = 8_000_000L,
                description = "Monthly Salary",
                merchant = "PT Nusantara",
                occurredAt = epochAt(2026, 6, 5),
                accountId = "acc-bca",
                categoryId = DefaultCategorySeeder.stableUuid("salary"),
                createdAt = 1L,
                updatedAt = 1L
            ),
            Transaction(
                id = "exp-1",
                type = TransactionType.EXPENSE,
                amount = 150_000L,
                description = "Alfamart groceries",
                merchant = "Alfamart",
                occurredAt = epochAt(2026, 6, 10),
                accountId = "acc-bca",
                categoryId = DefaultCategorySeeder.stableUuid("shopping"),
                createdAt = 2L,
                updatedAt = 2L
            ),
            Transaction(
                id = "exp-2",
                type = TransactionType.EXPENSE,
                amount = 50_000L,
                description = "Alfamart snacks",
                merchant = "alfamart",
                occurredAt = epochAt(2026, 6, 12),
                accountId = "acc-gopay",
                categoryId = DefaultCategorySeeder.stableUuid("food_drinks"),
                createdAt = 3L,
                updatedAt = 3L
            ),
            // Linked transfer pair MUST be excluded from income, expense, category breakdown, and merchants
            Transaction(
                id = "tr-out",
                type = TransactionType.TRANSFER,
                amount = 2_000_000L,
                description = "Top up GoPay",
                occurredAt = epochAt(2026, 6, 11),
                accountId = "acc-bca",
                categoryId = null,
                transferGroupId = "grp-1",
                transferDirection = TransferDirection.OUTGOING,
                createdAt = 4L,
                updatedAt = 4L
            ),
            Transaction(
                id = "tr-in",
                type = TransactionType.TRANSFER,
                amount = 2_000_000L,
                description = "Top up GoPay",
                occurredAt = epochAt(2026, 6, 11),
                accountId = "acc-gopay",
                categoryId = null,
                transferGroupId = "grp-1",
                transferDirection = TransferDirection.INCOMING,
                createdAt = 4L,
                updatedAt = 4L
            ),
            // Separate transfer fee stored as EXPENSE MUST be counted as an expense
            Transaction(
                id = "tr-fee",
                type = TransactionType.EXPENSE,
                amount = 2_500L,
                description = "Transfer fee",
                merchant = "BI-FAST Fee",
                occurredAt = epochAt(2026, 6, 11),
                accountId = "acc-bca",
                categoryId = null,
                transferGroupId = "grp-1",
                createdAt = 4L,
                updatedAt = 4L
            ),
            // Dismissed record must never enter totals
            Transaction(
                id = "dismissed-1",
                type = TransactionType.EXPENSE,
                amount = 999_000L,
                description = "False positive",
                occurredAt = epochAt(2026, 6, 14),
                accountId = "acc-bca",
                reviewStatus = ReviewStatus.DISMISSED,
                createdAt = 5L,
                updatedAt = 5L
            )
        )

        val bounds = calculator.resolvePeriodBounds(AnalyticsPeriod.THIS_MONTH, referenceDate, jakartaZone)
        val scoped = calculator.filterTransactions(txs, bounds)
        val summary = calculator.computePeriodSummary(scoped)

        assertEquals(8_000_000L, summary.totalIncome)
        assertEquals(202_500L, summary.totalExpense)
        assertEquals(7_797_500L, summary.netCashflow)
        assertEquals(1, summary.incomeCount)
        assertEquals(3, summary.expenseCount)
        assertEquals(1, summary.excludedTransferCount)

        val expenseBreakdown = calculator.computeCategoryBreakdown(scoped, categories, TransactionType.EXPENSE)
        assertEquals(3, expenseBreakdown.size)
        assertEquals("Shopping", expenseBreakdown[0].categoryName)
        assertEquals(150_000L, expenseBreakdown[0].amount)
        assertEquals("Food & Drinks", expenseBreakdown[1].categoryName)
        assertEquals(50_000L, expenseBreakdown[1].amount)
        assertEquals(FinanceAnalyticsCalculator.UNCATEGORIZED_LABEL, expenseBreakdown[2].categoryName)
        assertEquals(2_500L, expenseBreakdown[2].amount)

        val merchants = calculator.computeMerchantSummary(scoped)
        assertEquals(2, merchants.size)
        assertEquals("alfamart", merchants[0].normalizedKey)
        assertEquals(200_000L, merchants[0].totalSpent)
        assertEquals(2, merchants[0].transactionCount)
        assertEquals(100_000L, merchants[0].averageAmount)
        assertEquals("BI-FAST Fee", merchants[1].displayName)
        assertEquals(2_500L, merchants[1].totalSpent)

        val trend = calculator.computeCashflowTrend(scoped, AnalyticsPeriod.THIS_MONTH, referenceDate, jakartaZone)
        assertEquals(summary.totalIncome, trend.sumOf { it.income })
        assertEquals(summary.totalExpense, trend.sumOf { it.expense })
    }

    @Test
    fun `handles empty periods, zero totals, and all-time period filters without division by zero`() {
        val mayTx = Transaction(
            id = "may-exp",
            type = TransactionType.EXPENSE,
            amount = 75_000L,
            description = "Kopi Kenangan",
            merchant = null,
            occurredAt = epochAt(2026, 5, 20),
            accountId = "acc-1",
            categoryId = DefaultCategorySeeder.stableUuid("food_drinks"),
            source = TransactionSource.MANUAL,
            createdAt = 1L,
            updatedAt = 1L
        )
        val juneTx = Transaction(
            id = "june-exp",
            type = TransactionType.EXPENSE,
            amount = 120_000L,
            description = "PLN Token",
            merchant = "PLN",
            occurredAt = epochAt(2026, 6, 15),
            accountId = "acc-2",
            categoryId = DefaultCategorySeeder.stableUuid("bills"),
            createdAt = 2L,
            updatedAt = 2L
        )
        val all = listOf(mayTx, juneTx)

        // Last 7 days around 2026-06-15 includes only juneTx
        val last7Bounds = calculator.resolvePeriodBounds(AnalyticsPeriod.LAST_7_DAYS, referenceDate, jakartaZone)
        val scoped7 = calculator.filterTransactions(all, last7Bounds)
        assertEquals(120_000L, calculator.computePeriodSummary(scoped7).totalExpense)
        val dailyBuckets = calculator.computeCashflowTrend(scoped7, AnalyticsPeriod.LAST_7_DAYS, referenceDate, jakartaZone)
        assertEquals(7, dailyBuckets.size)
        assertEquals(120_000L, dailyBuckets.sumOf { it.expense })

        // Last month includes only mayTx (with description fallback in MerchantSummary)
        val lastMonthBounds = calculator.resolvePeriodBounds(AnalyticsPeriod.LAST_MONTH, referenceDate, jakartaZone)
        val scopedMay = calculator.filterTransactions(all, lastMonthBounds)
        assertEquals(75_000L, calculator.computePeriodSummary(scopedMay).totalExpense)
        val mayMerchants = calculator.computeMerchantSummary(scopedMay)
        assertEquals("Kopi Kenangan", mayMerchants.single().displayName)

        // All time scoped by account acc-2 includes only juneTx
        val allTimeBounds = calculator.resolvePeriodBounds(AnalyticsPeriod.ALL_TIME, referenceDate, jakartaZone)
        val scopedAcc2 = calculator.filterTransactions(all, allTimeBounds, accountId = "acc-2")
        assertEquals(120_000L, calculator.computePeriodSummary(scopedAcc2).totalExpense)

        // Completely empty dataset has zero errors
        val emptySummary = calculator.computePeriodSummary(emptyList())
        assertEquals(0L, emptySummary.totalIncome)
        assertEquals(0L, emptySummary.totalExpense)
        assertEquals(0L, emptySummary.netCashflow)
        assertTrue(calculator.computeCategoryBreakdown(emptyList(), categories, TransactionType.EXPENSE).isEmpty())
        assertTrue(calculator.computeMerchantSummary(emptyList()).isEmpty())
    }
}

