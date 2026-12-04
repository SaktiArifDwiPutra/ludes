package com.personalfinance.placeholder.domain.planner

import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.domain.model.FinancialPlan
import com.personalfinance.placeholder.domain.model.PlanStatus
import com.personalfinance.placeholder.domain.model.PlannedItem
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import com.personalfinance.placeholder.domain.model.PlannerCalendarEntryType
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class PlannerProjectionCalculatorTest {

    private val calculator = PlannerProjectionCalculator()
    private val jakartaZone = ZoneId.of("Asia/Jakarta")

    private val decStart = LocalDate.of(2026, 12, 1).atStartOfDay(jakartaZone).toInstant().toEpochMilli()
    private val decEnd = LocalDate.of(2027, 1, 1).atStartOfDay(jakartaZone).toInstant().toEpochMilli() - 1L

    private fun epochOn(day: Int): Long =
        ZonedDateTime.of(2026, 12, day, 12, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()

    @Test
    fun `projection separates confirmed vs uncertain income and consumption vs savings`() {
        val plan = FinancialPlan(
            id = "plan-1",
            name = "Desember 2026",
            periodYear = 2026,
            periodMonth = 12,
            startDateMillis = decStart,
            endDateMillis = decEnd,
            startingFunds = 1_000_000L,
            status = PlanStatus.ACTIVE,
            livingBudgetAmount = 2_000_000L,
            emergencyReserveAmount = 500_000L,
            createdAt = 1L,
            updatedAt = 1L
        )

        val items = listOf(
            PlannedItem(
                id = "inc-salary",
                planId = "plan-1",
                kind = PlannedItemKind.INCOME,
                name = "Monthly Salary",
                amount = 8_000_000L,
                dueDateMillis = epochOn(1),
                status = PlannedItemStatus.RECEIVED,
                createdAt = 1L,
                updatedAt = 1L
            ),
            PlannedItem(
                id = "inc-freelance",
                planId = "plan-1",
                kind = PlannedItemKind.INCOME,
                name = "Potential Freelance Bonus",
                amount = 2_000_000L,
                dueDateMillis = epochOn(20),
                status = PlannedItemStatus.UNCERTAIN,
                createdAt = 2L,
                updatedAt = 2L
            ),
            PlannedItem(
                id = "inc-cancelled",
                planId = "plan-1",
                kind = PlannedItemKind.INCOME,
                name = "Cancelled Gig",
                amount = 500_000L,
                dueDateMillis = epochOn(15),
                status = PlannedItemStatus.CANCELLED,
                createdAt = 3L,
                updatedAt = 3L
            ),
            PlannedItem(
                id = "exp-rent",
                planId = "plan-1",
                kind = PlannedItemKind.EXPENSE,
                name = "Rent & Internet",
                amount = 2_500_000L,
                dueDateMillis = epochOn(5),
                priority = PlannedPriority.MANDATORY,
                status = PlannedItemStatus.PAID,
                createdAt = 4L,
                updatedAt = 4L
            ),
            PlannedItem(
                id = "exp-transport",
                planId = "plan-1",
                kind = PlannedItemKind.EXPENSE,
                name = "Commute Budget",
                amount = 600_000L,
                dueDateMillis = epochOn(12),
                priority = PlannedPriority.NEEDS,
                status = PlannedItemStatus.PLANNED,
                createdAt = 5L,
                updatedAt = 5L
            ),
            PlannedItem(
                id = "exp-hobby",
                planId = "plan-1",
                kind = PlannedItemKind.EXPENSE,
                name = "Gaming Purchase",
                amount = 400_000L,
                dueDateMillis = epochOn(18),
                priority = PlannedPriority.WANTS,
                status = PlannedItemStatus.PLANNED,
                createdAt = 6L,
                updatedAt = 6L
            ),
            PlannedItem(
                id = "exp-skipped",
                planId = "plan-1",
                kind = PlannedItemKind.EXPENSE,
                name = "Skipped Subscription",
                amount = 150_000L,
                dueDateMillis = epochOn(8),
                priority = PlannedPriority.WANTS,
                status = PlannedItemStatus.SKIPPED,
                createdAt = 7L,
                updatedAt = 7L
            ),
            PlannedItem(
                id = "sav-1",
                planId = "plan-1",
                kind = PlannedItemKind.EXPENSE,
                name = "Investment Allocation",
                amount = 1_500_000L,
                dueDateMillis = epochOn(2),
                priority = PlannedPriority.SAVINGS,
                status = PlannedItemStatus.PLANNED,
                createdAt = 8L,
                updatedAt = 8L
            )
        )

        val summary = calculator.computeProjection(plan, items)
        assertEquals(1_000_000L, summary.startingFunds)
        assertEquals(8_000_000L, summary.totalConfirmedIncome)
        assertEquals(2_000_000L, summary.totalUncertainIncome)
        assertEquals(10_000_000L, summary.totalExpectedIncome)

        assertEquals(2_500_000L, summary.totalMandatoryExpenses)
        assertEquals(600_000L, summary.totalNeeds)
        assertEquals(400_000L, summary.totalWants)
        assertEquals(3_500_000L, summary.totalConsumptionExpenses)
        assertEquals(1_500_000L, summary.totalSavingsAllocation)
        assertEquals(5_000_000L, summary.totalPlannedOutflows)

        // Projected Remaining = 1M + 10M - 5M = 6M
        assertEquals(6_000_000L, summary.projectedRemaining)
        // Conservative Remaining = 1M + 8M - 5M = 4M (excludes 2M uncertain income)
        assertEquals(4_000_000L, summary.conservativeProjectedRemaining)
        // Unallocated = 4M - 500K emergency reserve - 2M living budget = 1.5M
        assertEquals(1_500_000L, summary.spendableAfterReserveAndLiving)
    }

    @Test
    fun `living budget calculates eligible actual spending, rollover, allowances, and handles period end without div-by-zero`() {
        val foodCat = DefaultCategorySeeder.stableUuid("food_drinks")
        val shoppingCat = DefaultCategorySeeder.stableUuid("shopping")

        val plan = FinancialPlan(
            id = "plan-lb",
            name = "Desember 2026",
            periodYear = 2026,
            periodMonth = 12,
            startDateMillis = decStart,
            endDateMillis = decEnd,
            startingFunds = 5_000_000L,
            livingBudgetAmount = 2_800_000L,
            emergencyReserveAmount = 500_000L,
            rolloverEnabled = true,
            rolloverAmount = 200_000L,
            livingBudgetCategoryIds = setOf(foodCat),
            createdAt = 1L,
            updatedAt = 1L
        )

        val actualTxs = listOf(
            // Eligible: EXPENSE in foodCat within Dec
            Transaction(
                id = "tx-food",
                type = TransactionType.EXPENSE,
                amount = 900_000L,
                description = "Groceries",
                occurredAt = epochOn(10),
                accountId = "acc-1",
                categoryId = foodCat,
                createdAt = 1L,
                updatedAt = 1L
            ),
            // Ineligible category (shoppingCat not in livingBudgetCategoryIds)
            Transaction(
                id = "tx-shop",
                type = TransactionType.EXPENSE,
                amount = 1_500_000L,
                description = "Jacket",
                occurredAt = epochOn(11),
                accountId = "acc-1",
                categoryId = shoppingCat,
                createdAt = 2L,
                updatedAt = 2L
            ),
            // Transfer must be excluded
            Transaction(
                id = "tx-tr",
                type = TransactionType.TRANSFER,
                amount = 2_000_000L,
                description = "Move funds",
                occurredAt = epochOn(12),
                accountId = "acc-1",
                transferGroupId = "grp-1",
                transferDirection = TransferDirection.OUTGOING,
                createdAt = 3L,
                updatedAt = 3L
            ),
            // Dismissed must be excluded
            Transaction(
                id = "tx-dismissed",
                type = TransactionType.EXPENSE,
                amount = 500_000L,
                description = "Dismissed",
                occurredAt = epochOn(13),
                accountId = "acc-1",
                categoryId = foodCat,
                reviewStatus = ReviewStatus.DISMISSED,
                createdAt = 4L,
                updatedAt = 4L
            )
        )

        // Mid-month reference date Dec 18 -> 14 days remaining inclusive (Dec 18..31)
        val midMonth = calculator.computeLivingBudgetSummary(
            plan = plan,
            actualTransactions = actualTxs,
            referenceDate = LocalDate.of(2026, 12, 18),
            zoneId = jakartaZone
        )
        assertEquals(2_800_000L, midMonth.baseLivingBudget)
        assertEquals(200_000L, midMonth.rolloverApplied)
        assertEquals(3_000_000L, midMonth.totalSpendableLivingBudget)
        assertEquals(900_000L, midMonth.actualEligibleSpending)
        assertEquals(2_100_000L, midMonth.remainingLivingBudget)
        assertEquals(14L, midMonth.remainingDays)
        assertEquals(150_000L, midMonth.dailyAllowance)
        assertEquals(1_050_000L, midMonth.weeklyAllowance)
        assertFalse(midMonth.isOverspent)
        assertEquals(3_000, midMonth.usageBasisPoints)

        // After plan end date (Jan 2 2027) -> 0 remaining days -> safe zero allowance without div-by-zero
        val afterEnd = calculator.computeLivingBudgetSummary(
            plan = plan,
            actualTransactions = actualTxs,
            referenceDate = LocalDate.of(2027, 1, 2),
            zoneId = jakartaZone
        )
        assertEquals(0L, afterEnd.remainingDays)
        assertEquals(0L, afterEnd.dailyAllowance)
        assertEquals(0L, afterEnd.weeklyAllowance)
    }

    @Test
    fun `calendar distinguishes planned income, planned expense, overdue items, and actual transactions`() {
        val plan = FinancialPlan(
            id = "plan-cal",
            name = "Desember 2026",
            periodYear = 2026,
            periodMonth = 12,
            startDateMillis = decStart,
            endDateMillis = decEnd,
            createdAt = 1L,
            updatedAt = 1L
        )
        val items = listOf(
            PlannedItem("p-overdue", "plan-cal", PlannedItemKind.EXPENSE, "Electric Bill", 350_000L, epochOn(5), priority = PlannedPriority.MANDATORY, status = PlannedItemStatus.PLANNED, createdAt = 1L, updatedAt = 1L),
            PlannedItem("p-paid", "plan-cal", PlannedItemKind.EXPENSE, "Water Bill", 100_000L, epochOn(6), priority = PlannedPriority.MANDATORY, status = PlannedItemStatus.PAID, createdAt = 2L, updatedAt = 2L),
            PlannedItem("p-inc", "plan-cal", PlannedItemKind.INCOME, "Side Income", 500_000L, epochOn(20), status = PlannedItemStatus.EXPECTED, createdAt = 3L, updatedAt = 3L)
        )
        val txs = listOf(
            Transaction("tx-1", TransactionType.EXPENSE, 45_000L, "Coffee", occurredAt = epochOn(10), accountId = "acc-1", createdAt = 1L, updatedAt = 1L)
        )

        val entries = calculator.buildCalendarEntries(
            plan = plan,
            plannedItems = items,
            actualTransactions = txs,
            referenceDate = LocalDate.of(2026, 12, 12),
            zoneId = jakartaZone,
            includeActualTransactions = true
        )

        assertEquals(4, entries.size)
        assertEquals(PlannerCalendarEntryType.OVERDUE_ITEM, entries[0].entryType)
        assertEquals(PlannerCalendarEntryType.PLANNED_EXPENSE, entries[1].entryType)
        assertEquals(PlannerCalendarEntryType.ACTUAL_TRANSACTION, entries[2].entryType)
        assertEquals(PlannerCalendarEntryType.PLANNED_INCOME, entries[3].entryType)

        val plannedOnly = calculator.buildCalendarEntries(
            plan = plan,
            plannedItems = items,
            actualTransactions = txs,
            referenceDate = LocalDate.of(2026, 12, 12),
            zoneId = jakartaZone,
            includeActualTransactions = false
        )
        assertTrue(plannedOnly.none { it.entryType == PlannerCalendarEntryType.ACTUAL_TRANSACTION })
    }
}

