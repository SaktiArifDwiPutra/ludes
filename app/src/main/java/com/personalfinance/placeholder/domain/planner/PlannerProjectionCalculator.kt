package com.personalfinance.placeholder.domain.planner

import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.domain.model.FinancialPlan
import com.personalfinance.placeholder.domain.model.LivingBudgetSummary
import com.personalfinance.placeholder.domain.model.PlannedItem
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import com.personalfinance.placeholder.domain.model.PlannerCalendarEntry
import com.personalfinance.placeholder.domain.model.PlannerCalendarEntryType
import com.personalfinance.placeholder.domain.model.PlannerProjectionSummary
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure financial projection, Living Budget, and bill-calendar calculator.
 *
 * Guarantees:
 * - Planned items never mix into actual account balances or actual spending totals.
 * - Actual transactions count toward Living Budget spend strictly from actual [Transaction]s.
 * - Consumption expenses (`mandatory + needs + wants`) are tracked distinctly from `savingsAllocation`.
 * - Conservative projection excludes `UNCERTAIN` income items.
 * - Zero division-by-zero errors on `remainingDays == 0` or zero living budgets.
 */
@Singleton
class PlannerProjectionCalculator @Inject constructor() {

    fun computeProjection(
        plan: FinancialPlan,
        items: List<PlannedItem>
    ): PlannerProjectionSummary {
        var confirmedIncome = 0L
        var uncertainIncome = 0L
        var mandatory = 0L
        var needs = 0L
        var wants = 0L
        var savings = 0L

        for (item in items) {
            if (item.status == PlannedItemStatus.CANCELLED || item.status == PlannedItemStatus.SKIPPED) {
                continue
            }
            when (item.kind) {
                PlannedItemKind.INCOME -> {
                    if (item.status == PlannedItemStatus.UNCERTAIN) {
                        uncertainIncome += item.amount
                    } else {
                        confirmedIncome += item.amount
                    }
                }
                PlannedItemKind.EXPENSE -> {
                    when (item.priority) {
                        PlannedPriority.MANDATORY -> mandatory += item.amount
                        PlannedPriority.NEEDS -> needs += item.amount
                        PlannedPriority.WANTS -> wants += item.amount
                        PlannedPriority.SAVINGS -> savings += item.amount
                    }
                }
            }
        }

        val totalExpectedIncome = confirmedIncome + uncertainIncome
        val totalConsumption = mandatory + needs + wants
        val totalOutflows = totalConsumption + savings
        val projectedRemaining = plan.startingFunds + totalExpectedIncome - totalOutflows
        val conservativeProjectedRemaining = plan.startingFunds + confirmedIncome - totalOutflows
        val availableLivingPool = conservativeProjectedRemaining -
            plan.emergencyReserveAmount -
            plan.livingBudgetAmount

        return PlannerProjectionSummary(
            startingFunds = plan.startingFunds,
            totalExpectedIncome = totalExpectedIncome,
            totalConfirmedIncome = confirmedIncome,
            totalUncertainIncome = uncertainIncome,
            totalMandatoryExpenses = mandatory,
            totalNeeds = needs,
            totalWants = wants,
            totalConsumptionExpenses = totalConsumption,
            totalSavingsAllocation = savings,
            totalPlannedOutflows = totalOutflows,
            emergencyReserveExcluded = plan.emergencyReserveAmount,
            projectedRemaining = projectedRemaining,
            conservativeProjectedRemaining = conservativeProjectedRemaining,
            spendableAfterReserveAndLiving = availableLivingPool
        )
    }

    fun computeLivingBudgetSummary(
        plan: FinancialPlan,
        actualTransactions: List<Transaction>,
        referenceDate: LocalDate,
        zoneId: ZoneId
    ): LivingBudgetSummary {
        val eligibleCategories = plan.livingBudgetCategoryIds
        val actualEligibleSpending = actualTransactions
            .asSequence()
            .filter { tx ->
                tx.reviewStatus != ReviewStatus.DISMISSED &&
                    tx.type == TransactionType.EXPENSE &&
                    tx.occurredAt in plan.startDateMillis..plan.endDateMillis &&
                    (eligibleCategories.isEmpty() || (tx.categoryId != null && tx.categoryId in eligibleCategories))
            }
            .sumOf { it.amount }

        val rolloverApplied = if (plan.rolloverEnabled) plan.rolloverAmount else 0L
        val totalSpendableLivingBudget = (plan.livingBudgetAmount + rolloverApplied).coerceAtLeast(0L)
        val remainingLivingBudget = totalSpendableLivingBudget - actualEligibleSpending

        val startLocalDate = Instant.ofEpochMilli(plan.startDateMillis).atZone(zoneId).toLocalDate()
        val endLocalDate = Instant.ofEpochMilli(plan.endDateMillis).atZone(zoneId).toLocalDate()
        val totalDays = (ChronoUnit.DAYS.between(startLocalDate, endLocalDate) + 1L).coerceAtLeast(1L)
        val remainingDays = when {
            referenceDate.isBefore(startLocalDate) -> totalDays
            referenceDate.isAfter(endLocalDate) -> 0L
            else -> (ChronoUnit.DAYS.between(referenceDate, endLocalDate) + 1L).coerceAtLeast(1L)
        }

        val dailyAllowance = if (remainingDays > 0L && remainingLivingBudget > 0L) {
            remainingLivingBudget / remainingDays
        } else {
            0L
        }
        val weeklyAllowance = if (remainingDays > 0L && remainingLivingBudget > 0L) {
            val windowDays = minOf(7L, remainingDays)
            (remainingLivingBudget * windowDays) / remainingDays
        } else {
            0L
        }

        val usageBasisPoints = if (totalSpendableLivingBudget > 0L && actualEligibleSpending > 0L) {
            (((actualEligibleSpending * 10_000L) + (totalSpendableLivingBudget / 2L)) / totalSpendableLivingBudget)
                .toInt()
                .coerceAtLeast(0)
        } else if (totalSpendableLivingBudget == 0L && actualEligibleSpending > 0L) {
            10_000
        } else {
            0
        }

        return LivingBudgetSummary(
            baseLivingBudget = plan.livingBudgetAmount,
            rolloverApplied = rolloverApplied,
            totalSpendableLivingBudget = totalSpendableLivingBudget,
            emergencyReserveExcluded = plan.emergencyReserveAmount,
            actualEligibleSpending = actualEligibleSpending,
            remainingLivingBudget = remainingLivingBudget,
            remainingDays = remainingDays,
            totalPeriodDays = totalDays,
            dailyAllowance = dailyAllowance,
            weeklyAllowance = weeklyAllowance,
            isOverspent = remainingLivingBudget < 0L,
            usageBasisPoints = usageBasisPoints
        )
    }

    fun buildCalendarEntries(
        plan: FinancialPlan,
        plannedItems: List<PlannedItem>,
        actualTransactions: List<Transaction>,
        referenceDate: LocalDate,
        zoneId: ZoneId,
        includeActualTransactions: Boolean = true
    ): List<PlannerCalendarEntry> {
        val entries = mutableListOf<PlannerCalendarEntry>()

        for (item in plannedItems) {
            if (item.status == PlannedItemStatus.CANCELLED || item.status == PlannedItemStatus.SKIPPED) {
                continue
            }
            val itemDate = Instant.ofEpochMilli(item.dueDateMillis).atZone(zoneId).toLocalDate()
            val isPendingStatus = item.status == PlannedItemStatus.EXPECTED ||
                item.status == PlannedItemStatus.PLANNED ||
                item.status == PlannedItemStatus.UNCERTAIN
            val isOverdue = isPendingStatus && itemDate.isBefore(referenceDate)

            val entryType = when {
                isOverdue -> PlannerCalendarEntryType.OVERDUE_ITEM
                item.kind == PlannedItemKind.INCOME -> PlannerCalendarEntryType.PLANNED_INCOME
                else -> PlannerCalendarEntryType.PLANNED_EXPENSE
            }

            val priorityOrKindNote = when {
                item.kind == PlannedItemKind.INCOME -> "Planned income • ${item.status.name.lowercase()}"
                item.priority == PlannedPriority.SAVINGS -> "Savings allocation • ${item.status.name.lowercase()}"
                else -> "${item.priority.name.lowercase().replaceFirstChar { it.uppercase() }} • ${item.status.name.lowercase()}"
            }

            entries.add(
                PlannerCalendarEntry(
                    id = "planned:${item.id}",
                    entryType = entryType,
                    title = item.name,
                    subtitle = item.sourceOrPayee?.takeIf { it.isNotBlank() }?.let { "$it • $priorityOrKindNote" }
                        ?: priorityOrKindNote,
                    amount = item.amount,
                    dateMillis = item.dueDateMillis,
                    formattedDate = DateFormatter.formatDate(itemDate),
                    isIncome = item.kind == PlannedItemKind.INCOME,
                    isSavings = item.kind == PlannedItemKind.EXPENSE && item.priority == PlannedPriority.SAVINGS
                )
            )
        }

        if (includeActualTransactions) {
            for (tx in actualTransactions) {
                if (tx.reviewStatus == ReviewStatus.DISMISSED || tx.type == TransactionType.TRANSFER) continue
                if (tx.occurredAt !in plan.startDateMillis..plan.endDateMillis) continue
                val txDate = Instant.ofEpochMilli(tx.occurredAt).atZone(zoneId).toLocalDate()
                entries.add(
                    PlannerCalendarEntry(
                        id = "actual:${tx.id}",
                        entryType = PlannerCalendarEntryType.ACTUAL_TRANSACTION,
                        title = tx.merchant?.takeIf { it.isNotBlank() } ?: tx.description,
                        subtitle = "Actual transaction (${tx.type.name.lowercase()})",
                        amount = tx.amount,
                        dateMillis = tx.occurredAt,
                        formattedDate = DateFormatter.formatDate(txDate),
                        isIncome = tx.type == TransactionType.INCOME,
                        isSavings = false
                    )
                )
            }
        }

        return entries.sortedWith(
            compareBy<PlannerCalendarEntry> { it.dateMillis }
                .thenBy { it.entryType }
                .thenBy { it.title }
        )
    }
}
