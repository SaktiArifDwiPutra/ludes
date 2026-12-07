package com.personalfinance.placeholder.domain.planner

import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.domain.model.FinancialPlan
import com.personalfinance.placeholder.domain.model.PlanStatus
import com.personalfinance.placeholder.domain.model.PlannedItem
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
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

class PlanReconciliationCalculatorTest {

    private val calculator = PlanReconciliationCalculator(PlannerProjectionCalculator())
    private val jakartaZone = ZoneId.of("Asia/Jakarta")
    private val decStart = LocalDate.of(2026, 12, 1).atStartOfDay(jakartaZone).toInstant().toEpochMilli()
    private val decEnd = LocalDate.of(2027, 1, 1).atStartOfDay(jakartaZone).toInstant().toEpochMilli() - 1L

    private fun epochOn(day: Int): Long =
        ZonedDateTime.of(2026, 12, day, 10, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()

    @Test
    fun `compareScenario computes integer deltas without mutating baseline`() {
        val baselinePlan = FinancialPlan(
            id = "p1",
            name = "Desember",
            periodYear = 2026,
            periodMonth = 12,
            startDateMillis = decStart,
            endDateMillis = decEnd,
            startingFunds = 1_000_000L,
            status = PlanStatus.ACTIVE,
            isPrimary = true,
            livingBudgetAmount = 1_500_000L,
            emergencyReserveAmount = 500_000L,
            createdAt = 1L,
            updatedAt = 1L
        )
        val baselineItems = listOf(
            PlannedItem(
                id = "b-inc",
                planId = "p1",
                kind = PlannedItemKind.INCOME,
                name = "Gaji",
                amount = 6_000_000L,
                dueDateMillis = epochOn(1),
                status = PlannedItemStatus.EXPECTED,
                createdAt = 1L,
                updatedAt = 1L
            ),
            PlannedItem(
                id = "b-bonus",
                planId = "p1",
                kind = PlannedItemKind.INCOME,
                name = "Bonus",
                amount = 2_000_000L,
                dueDateMillis = epochOn(15),
                status = PlannedItemStatus.UNCERTAIN,
                createdAt = 2L,
                updatedAt = 2L
            ),
            PlannedItem(
                id = "b-rent",
                planId = "p1",
                kind = PlannedItemKind.EXPENSE,
                name = "Kos",
                amount = 1_500_000L,
                dueDateMillis = epochOn(5),
                priority = PlannedPriority.MANDATORY,
                status = PlannedItemStatus.PLANNED,
                createdAt = 3L,
                updatedAt = 3L
            )
        )

        val scenarioPlan = baselinePlan.copy(
            id = "sc-1",
            name = "What-If Shock",
            isPrimary = false,
            parentPlanId = "p1",
            status = PlanStatus.DRAFT
        )
        val scenarioItems = listOf(
            baselineItems[0].copy(id = "s-inc", planId = "sc-1"),
            baselineItems[1].copy(id = "s-bonus", planId = "sc-1", status = PlannedItemStatus.CANCELLED),
            baselineItems[2].copy(id = "s-rent", planId = "sc-1"),
            PlannedItem(
                id = "s-laptop",
                planId = "sc-1",
                kind = PlannedItemKind.EXPENSE,
                name = "Laptop Repair",
                amount = 800_000L,
                dueDateMillis = epochOn(18),
                priority = PlannedPriority.WANTS,
                status = PlannedItemStatus.PLANNED,
                createdAt = 4L,
                updatedAt = 4L
            ),
            PlannedItem(
                id = "s-save",
                planId = "sc-1",
                kind = PlannedItemKind.EXPENSE,
                name = "Extra Savings",
                amount = 500_000L,
                dueDateMillis = epochOn(20),
                priority = PlannedPriority.SAVINGS,
                status = PlannedItemStatus.PLANNED,
                createdAt = 5L,
                updatedAt = 5L
            )
        )

        val comparison = calculator.compareScenario(baselinePlan, baselineItems, scenarioPlan, scenarioItems)
        assertEquals(-2_000_000L, comparison.expectedIncomeDelta)
        assertEquals(800_000L, comparison.consumptionExpensesDelta)
        assertEquals(500_000L, comparison.savingsAllocationDelta)
        assertEquals(-3_300_000L, comparison.projectedRemainingDelta)
        assertEquals(-1_300_000L, comparison.conservativeRemainingDelta)
    }

    @Test
    fun `reconciliation excludes transfers and dismissed records, ranks matches, and preserves 1-to-1 links`() {
        val billsCat = DefaultCategorySeeder.stableUuid("bills")
        val plan = FinancialPlan(
            id = "p1",
            name = "Desember",
            periodYear = 2026,
            periodMonth = 12,
            startDateMillis = decStart,
            endDateMillis = decEnd,
            startingFunds = 1_000_000L,
            createdAt = 1L,
            updatedAt = 1L
        )

        val internetItem = PlannedItem(
            id = "item-net",
            planId = "p1",
            kind = PlannedItemKind.EXPENSE,
            name = "Internet Biznet",
            amount = 350_000L,
            dueDateMillis = epochOn(10),
            categoryId = billsCat,
            sourceOrPayee = "Biznet",
            priority = PlannedPriority.MANDATORY,
            status = PlannedItemStatus.PLANNED,
            linkedTransactionId = null,
            createdAt = 1L,
            updatedAt = 1L
        )
        val plnItem = PlannedItem(
            id = "item-pln",
            planId = "p1",
            kind = PlannedItemKind.EXPENSE,
            name = "Listrik PLN",
            amount = 500_000L,
            dueDateMillis = epochOn(5),
            categoryId = billsCat,
            priority = PlannedPriority.MANDATORY,
            status = PlannedItemStatus.PAID,
            linkedTransactionId = "tx-pln",
            createdAt = 2L,
            updatedAt = 2L
        )

        val transactions = listOf(
            Transaction(
                id = "tx-pln",
                type = TransactionType.EXPENSE,
                amount = 525_000L,
                description = "Token PLN Desember",
                merchant = "PLN",
                occurredAt = epochOn(5),
                accountId = "acc-1",
                categoryId = billsCat,
                source = TransactionSource.MANUAL,
                reviewStatus = ReviewStatus.VERIFIED,
                linkedPlannedItemId = "item-pln",
                createdAt = 1L,
                updatedAt = 1L
            ),
            Transaction(
                id = "tx-biznet",
                type = TransactionType.EXPENSE,
                amount = 350_000L,
                description = "Tagihan Biznet Home",
                merchant = "Biznet",
                occurredAt = epochOn(11),
                accountId = "acc-1",
                categoryId = billsCat,
                source = TransactionSource.NOTIFICATION,
                reviewStatus = ReviewStatus.VERIFIED,
                createdAt = 2L,
                updatedAt = 2L
            ),
            Transaction(
                id = "tx-transfer",
                type = TransactionType.TRANSFER,
                amount = 350_000L,
                description = "BCA to SeaBank",
                occurredAt = epochOn(10),
                accountId = "acc-1",
                transferGroupId = "tg-1",
                transferDirection = TransferDirection.OUTGOING,
                reviewStatus = ReviewStatus.VERIFIED,
                createdAt = 3L,
                updatedAt = 3L
            ),
            Transaction(
                id = "tx-dismissed",
                type = TransactionType.EXPENSE,
                amount = 350_000L,
                description = "Biznet duplicate",
                occurredAt = epochOn(10),
                accountId = "acc-1",
                categoryId = billsCat,
                reviewStatus = ReviewStatus.DISMISSED,
                createdAt = 4L,
                updatedAt = 4L
            )
        )

        val summary = calculator.computeReconciliation(
            plan = plan,
            plannedItems = listOf(internetItem, plnItem),
            allTransactions = transactions,
            zoneId = jakartaZone
        )

        assertEquals(1, summary.linkedCount)
        assertEquals(1, summary.unlinkedPendingCount)
        assertEquals(875_000L, summary.periodActualExpenses) // Excludes transfer & dismissed
        assertEquals(25_000L, summary.outflowVariance) // 875k - 850k planned

        val plnRow = summary.rows.first { it.plannedItem.id == "item-pln" }
        assertEquals(PlannedReconciliationState.LINKED, plnRow.state)
        assertEquals(25_000L, plnRow.varianceAmount)

        val netRow = summary.rows.first { it.plannedItem.id == "item-net" }
        assertEquals(PlannedReconciliationState.PENDING_UNLINKED, netRow.state)
        assertEquals(1, netRow.suggestedMatches.size)
        assertEquals("tx-biznet", netRow.suggestedMatches.single().transaction.id)
        assertEquals(ReconciliationMatchConfidence.HIGH, netRow.suggestedMatches.single().confidence)
        assertTrue(summary.unlinkedActualTransactions.none { it.id == "tx-pln" })
        assertTrue(summary.unlinkedActualTransactions.none { it.type == TransactionType.TRANSFER })
    }
}
