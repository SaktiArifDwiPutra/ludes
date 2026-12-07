package com.personalfinance.placeholder.domain.model

enum class PlanStatus {
    DRAFT,
    ACTIVE,
    CLOSED
}

enum class PlannedItemKind {
    INCOME,
    EXPENSE
}

enum class PlannedPriority {
    MANDATORY,
    NEEDS,
    WANTS,
    SAVINGS
}

enum class PlannedItemStatus {
    // Income statuses
    EXPECTED,
    RECEIVED,
    UNCERTAIN,

    // Outflow / Savings statuses
    PLANNED,
    PAID,
    SKIPPED,

    // Shared terminal status
    CANCELLED;

    companion object {
        fun validFor(kind: PlannedItemKind): List<PlannedItemStatus> = when (kind) {
            PlannedItemKind.INCOME -> listOf(EXPECTED, RECEIVED, UNCERTAIN, CANCELLED)
            PlannedItemKind.EXPENSE -> listOf(PLANNED, PAID, SKIPPED, CANCELLED)
        }
    }
}

/**
 * Monthly financial plan isolated strictly from the actual ledger (`transactions`).
 */
data class FinancialPlan(
    val id: String,
    val name: String,
    val periodYear: Int,
    val periodMonth: Int,
    val startDateMillis: Long,
    val endDateMillis: Long,
    val startingFunds: Long = 0L,
    val status: PlanStatus = PlanStatus.ACTIVE,
    val isPrimary: Boolean = true,
    val parentPlanId: String? = null,
    val livingBudgetAmount: Long = 0L,
    val emergencyReserveAmount: Long = 0L,
    val rolloverEnabled: Boolean = false,
    val rolloverAmount: Long = 0L,
    val livingBudgetCategoryIds: Set<String> = emptySet(),
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long
) {
    init {
        require(name.isNotBlank()) { "Plan name must not be blank." }
        require(periodMonth in 1..12) { "Plan month must be 1..12, got $periodMonth" }
        require(endDateMillis >= startDateMillis) { "Plan end date must not precede start date." }
        require(startingFunds >= 0L) { "Starting funds cannot be negative." }
        require(livingBudgetAmount >= 0L) { "Living budget cannot be negative." }
        require(emergencyReserveAmount >= 0L) { "Emergency reserve cannot be negative." }
    }
}

/**
 * Planned future income, consumption expense, or savings allocation belonging to a [FinancialPlan].
 */
data class PlannedItem(
    val id: String,
    val planId: String,
    val kind: PlannedItemKind,
    val name: String,
    val amount: Long,
    val dueDateMillis: Long,
    val categoryId: String? = null,
    val sourceOrPayee: String? = null,
    val priority: PlannedPriority = PlannedPriority.NEEDS,
    val status: PlannedItemStatus = if (kind == PlannedItemKind.INCOME) {
        PlannedItemStatus.EXPECTED
    } else {
        PlannedItemStatus.PLANNED
    },
    val linkedTransactionId: String? = null,
    val note: String? = null,
    val createdAt: Long,
    val updatedAt: Long
) {
    init {
        require(name.isNotBlank()) { "Planned item name must not be blank." }
        require(amount > 0L) { "Planned item amount must be positive, got $amount" }
        require(status in PlannedItemStatus.validFor(kind)) {
            "Status $status is not valid for planned kind $kind"
        }
    }
}

/**
 * Projection totals strictly computed from a [FinancialPlan] and its [PlannedItem]s.
 * Distinguishes consumption expenses (`mandatory + needs + wants`) from `savingsAllocation`.
 */
data class PlannerProjectionSummary(
    val startingFunds: Long = 0L,
    val totalExpectedIncome: Long = 0L,
    val totalConfirmedIncome: Long = 0L,
    val totalUncertainIncome: Long = 0L,
    val totalMandatoryExpenses: Long = 0L,
    val totalNeeds: Long = 0L,
    val totalWants: Long = 0L,
    val totalConsumptionExpenses: Long = 0L,
    val totalSavingsAllocation: Long = 0L,
    val totalPlannedOutflows: Long = 0L,
    val emergencyReserveExcluded: Long = 0L,
    val projectedRemaining: Long = 0L,
    val conservativeProjectedRemaining: Long = 0L,
    val spendableAfterReserveAndLiving: Long = 0L
)

/**
 * Living budget pacing computed from configured Living Budget pool vs. actual eligible [Transaction]s.
 */
data class LivingBudgetSummary(
    val baseLivingBudget: Long = 0L,
    val rolloverApplied: Long = 0L,
    val totalSpendableLivingBudget: Long = 0L,
    val emergencyReserveExcluded: Long = 0L,
    val actualEligibleSpending: Long = 0L,
    val remainingLivingBudget: Long = 0L,
    val remainingDays: Long = 0L,
    val totalPeriodDays: Long = 0L,
    val dailyAllowance: Long = 0L,
    val weeklyAllowance: Long = 0L,
    val isOverspent: Boolean = false,
    val usageBasisPoints: Int = 0
) {
    val usageFraction: Float get() = (usageBasisPoints / 10_000f).coerceIn(0f, 1f)
    val formattedUsagePercent: String
        get() = "${usageBasisPoints / 100}.${(usageBasisPoints % 100) / 10}%"
}

enum class PlannerCalendarEntryType {
    PLANNED_INCOME,
    PLANNED_EXPENSE,
    ACTUAL_TRANSACTION,
    OVERDUE_ITEM
}

data class PlannerCalendarEntry(
    val id: String,
    val entryType: PlannerCalendarEntryType,
    val title: String,
    val subtitle: String,
    val amount: Long,
    val dateMillis: Long,
    val formattedDate: String,
    val isIncome: Boolean,
    val isSavings: Boolean = false
)

