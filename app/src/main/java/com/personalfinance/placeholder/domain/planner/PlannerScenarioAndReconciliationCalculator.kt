package com.personalfinance.placeholder.domain.planner

import com.personalfinance.placeholder.domain.model.FinancialPlan
import com.personalfinance.placeholder.domain.model.PlannedItem
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannerProjectionSummary
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionType
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

enum class ScenarioPreset(val label: String, val description: String) {
    BLANK_CLONE(
        label = "Copy Primary Plan",
        description = "Exact isolated duplicate you can edit freely."
    ),
    DROP_UNCERTAIN_INCOME(
        label = "Conservative (No Uncertain Income)",
        description = "Marks uncertain income as cancelled to stress-test cashflow."
    ),
    BOOST_SAVINGS(
        label = "Boost Savings",
        description = "Clone to test adding or increasing planned savings allocations."
    ),
    UNEXPECTED_EXPENSE(
        label = "Shock / Purchase Simulation",
        description = "Clone to simulate a one-off purchase or unexpected bill."
    )
}

data class ScenarioComparison(
    val baselinePlan: FinancialPlan,
    val baselineProjection: PlannerProjectionSummary,
    val scenarioPlan: FinancialPlan,
    val scenarioProjection: PlannerProjectionSummary,
    val expectedIncomeDelta: Long,
    val consumptionExpensesDelta: Long,
    val savingsAllocationDelta: Long,
    val projectedRemainingDelta: Long,
    val conservativeRemainingDelta: Long,
    val spendableDelta: Long
)

enum class ReconciliationMatchConfidence {
    HIGH,
    MEDIUM,
    LOW
}

data class ReconciliationCandidateMatch(
    val plannedItemId: String,
    val transaction: Transaction,
    val confidence: ReconciliationMatchConfidence,
    val score: Int,
    val amountDifference: Long,
    val dayDifference: Long,
    val reason: String
)

enum class PlannedReconciliationState {
    LINKED,
    PENDING_UNLINKED,
    CANCELLED_OR_SKIPPED
}

data class PlannedItemReconciliationRow(
    val plannedItem: PlannedItem,
    val state: PlannedReconciliationState,
    val linkedTransaction: Transaction?,
    val varianceAmount: Long?,
    val suggestedMatches: List<ReconciliationCandidateMatch>
)

data class PlanReconciliationSummary(
    val totalPlannedIncome: Long = 0L,
    val actualLinkedIncome: Long = 0L,
    val periodActualIncome: Long = 0L,
    val incomeVariance: Long = 0L,
    val totalPlannedOutflows: Long = 0L,
    val actualLinkedOutflows: Long = 0L,
    val periodActualExpenses: Long = 0L,
    val outflowVariance: Long = 0L,
    val linkedCount: Int = 0,
    val unlinkedPendingCount: Int = 0,
    val excludedCount: Int = 0,
    val unlinkedActualTransactions: List<Transaction> = emptyList(),
    val rows: List<PlannedItemReconciliationRow> = emptyList()
)

/**
 * Pure M7 domain calculator for scenario comparisons and Plan-vs-Actual reconciliation.
 *
 * Guarantees:
 * - Strict integer [Long] currency arithmetic (`Float`/`Double` are never used).
 * - Excludes `DISMISSED` and internal `TRANSFER` rows from reconciliation matching and period totals.
 * - Never counts one linked [Transaction] twice or alters actual transaction amounts.
 */
@Singleton
class PlanReconciliationCalculator @Inject constructor(
    private val projectionCalculator: PlannerProjectionCalculator
) {
    constructor() : this(PlannerProjectionCalculator())

    fun compareScenario(
        baselinePlan: FinancialPlan,
        baselineItems: List<PlannedItem>,
        scenarioPlan: FinancialPlan,
        scenarioItems: List<PlannedItem>
    ): ScenarioComparison {
        val baselineProjection = projectionCalculator.computeProjection(baselinePlan, baselineItems)
        val scenarioProjection = projectionCalculator.computeProjection(scenarioPlan, scenarioItems)

        return ScenarioComparison(
            baselinePlan = baselinePlan,
            baselineProjection = baselineProjection,
            scenarioPlan = scenarioPlan,
            scenarioProjection = scenarioProjection,
            expectedIncomeDelta = scenarioProjection.totalExpectedIncome - baselineProjection.totalExpectedIncome,
            consumptionExpensesDelta = scenarioProjection.totalConsumptionExpenses - baselineProjection.totalConsumptionExpenses,
            savingsAllocationDelta = scenarioProjection.totalSavingsAllocation - baselineProjection.totalSavingsAllocation,
            projectedRemainingDelta = scenarioProjection.projectedRemaining - baselineProjection.projectedRemaining,
            conservativeRemainingDelta = scenarioProjection.conservativeProjectedRemaining - baselineProjection.conservativeProjectedRemaining,
            spendableDelta = scenarioProjection.spendableAfterReserveAndLiving - baselineProjection.spendableAfterReserveAndLiving
        )
    }

    fun computeReconciliation(
        plan: FinancialPlan,
        plannedItems: List<PlannedItem>,
        allTransactions: List<Transaction>,
        zoneId: ZoneId
    ): PlanReconciliationSummary {
        val validActuals = allTransactions.filter { tx ->
            tx.reviewStatus != ReviewStatus.DISMISSED && tx.type != TransactionType.TRANSFER
        }
        val transactionsById = validActuals.associateBy { it.id }

        // Enforce 1-to-1 protection in-memory as well as in DB: if a tx appears linked once, reserve it.
        val reservedTxIds = HashSet<String>()
        plannedItems.forEach { item ->
            val linkedId = item.linkedTransactionId
            if (linkedId != null && linkedId in transactionsById) {
                reservedTxIds.add(linkedId)
            }
        }
        validActuals.forEach { tx ->
            if (tx.linkedPlannedItemId != null) {
                reservedTxIds.add(tx.id)
            }
        }

        val unlinkedEligible = validActuals.filter { it.id !in reservedTxIds }

        val rows = plannedItems.map { item ->
            val isExcluded = item.status == PlannedItemStatus.CANCELLED ||
                item.status == PlannedItemStatus.SKIPPED
            val linkedTx = item.linkedTransactionId?.let { transactionsById[it] }

            val state = when {
                linkedTx != null -> PlannedReconciliationState.LINKED
                isExcluded -> PlannedReconciliationState.CANCELLED_OR_SKIPPED
                else -> PlannedReconciliationState.PENDING_UNLINKED
            }

            // Variance is positive when actual > planned (more income received or more expense spent than planned).
            val varianceAmount = linkedTx?.let { it.amount - item.amount }

            val suggestions = if (state == PlannedReconciliationState.PENDING_UNLINKED) {
                findSuggestedMatches(item, unlinkedEligible, zoneId)
            } else {
                emptyList()
            }

            PlannedItemReconciliationRow(
                plannedItem = item,
                state = state,
                linkedTransaction = linkedTx,
                varianceAmount = varianceAmount,
                suggestedMatches = suggestions
            )
        }

        var plannedIncome = 0L
        var actualLinkedIncome = 0L
        var plannedOutflows = 0L
        var actualLinkedOutflows = 0L

        for (row in rows) {
            if (row.state == PlannedReconciliationState.CANCELLED_OR_SKIPPED) continue
            when (row.plannedItem.kind) {
                PlannedItemKind.INCOME -> {
                    plannedIncome += row.plannedItem.amount
                    actualLinkedIncome += row.linkedTransaction?.amount ?: 0L
                }
                PlannedItemKind.EXPENSE -> {
                    plannedOutflows += row.plannedItem.amount
                    actualLinkedOutflows += row.linkedTransaction?.amount ?: 0L
                }
            }
        }

        val periodActuals = validActuals.filter { it.occurredAt in plan.startDateMillis..plan.endDateMillis }
        val periodActualIncome = periodActuals
            .filter { it.type == TransactionType.INCOME }
            .sumOf { it.amount }
        val periodActualExpenses = periodActuals
            .filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amount }

        val unlinkedPeriodActuals = periodActuals.filter { it.id !in reservedTxIds }

        return PlanReconciliationSummary(
            totalPlannedIncome = plannedIncome,
            actualLinkedIncome = actualLinkedIncome,
            periodActualIncome = periodActualIncome,
            incomeVariance = periodActualIncome - plannedIncome,
            totalPlannedOutflows = plannedOutflows,
            actualLinkedOutflows = actualLinkedOutflows,
            periodActualExpenses = periodActualExpenses,
            outflowVariance = periodActualExpenses - plannedOutflows,
            linkedCount = rows.count { it.state == PlannedReconciliationState.LINKED },
            unlinkedPendingCount = rows.count { it.state == PlannedReconciliationState.PENDING_UNLINKED },
            excludedCount = rows.count { it.state == PlannedReconciliationState.CANCELLED_OR_SKIPPED },
            unlinkedActualTransactions = unlinkedPeriodActuals,
            rows = rows
        )
    }

    fun findSuggestedMatches(
        item: PlannedItem,
        unlinkedTransactions: List<Transaction>,
        zoneId: ZoneId,
        maxResults: Int = 3
    ): List<ReconciliationCandidateMatch> {
        val expectedTxType = when (item.kind) {
            PlannedItemKind.INCOME -> TransactionType.INCOME
            PlannedItemKind.EXPENSE -> TransactionType.EXPENSE
        }
        val itemTokens = tokenize(item.name, item.sourceOrPayee, item.note)
        val itemDate = Instant.ofEpochMilli(item.dueDateMillis).atZone(zoneId).toLocalDate()

        return unlinkedTransactions
            .asSequence()
            .filter { it.type == expectedTxType }
            .mapNotNull { tx ->
                var score = 0
                val reasons = mutableListOf<String>()

                val amountDiff = abs(tx.amount - item.amount)
                if (amountDiff == 0L) {
                    score += 50
                    reasons += "Exact amount"
                } else if (item.amount > 0L && amountDiff * 100L <= item.amount * 15L) {
                    score += 25
                    reasons += "Close amount"
                }

                if (item.categoryId != null && tx.categoryId == item.categoryId) {
                    score += 20
                    reasons += "Same category"
                }

                val txTokens = tokenize(tx.description, tx.merchant, tx.note)
                val overlapCount = itemTokens.count { it in txTokens }
                if (overlapCount > 0) {
                    score += minOf(30, overlapCount * 15)
                    reasons += "Matching name"
                }

                val txDate = Instant.ofEpochMilli(tx.occurredAt).atZone(zoneId).toLocalDate()
                val dayDiff = abs(ChronoUnit.DAYS.between(itemDate, txDate))
                when {
                    dayDiff <= 3L -> {
                        score += 20
                        reasons += "Within 3 days"
                    }
                    dayDiff <= 10L -> {
                        score += 10
                        reasons += "Within 10 days"
                    }
                    dayDiff > 35L -> {
                        score -= 15
                    }
                }

                if (score < 25) return@mapNotNull null

                val confidence = when {
                    score >= 70 -> ReconciliationMatchConfidence.HIGH
                    score >= 45 -> ReconciliationMatchConfidence.MEDIUM
                    else -> ReconciliationMatchConfidence.LOW
                }

                ReconciliationCandidateMatch(
                    plannedItemId = item.id,
                    transaction = tx,
                    confidence = confidence,
                    score = score,
                    amountDifference = tx.amount - item.amount,
                    dayDifference = dayDiff,
                    reason = reasons.joinToString(" • ").ifEmpty { "Possible match" }
                )
            }
            .sortedWith(
                compareByDescending<ReconciliationCandidateMatch> { it.score }
                    .thenBy { abs(it.amountDifference) }
                    .thenBy { it.dayDifference }
            )
            .take(maxResults)
            .toList()
    }

    private fun tokenize(vararg inputs: String?): Set<String> =
        inputs.asSequence()
            .filterNotNull()
            .flatMap { text ->
                text.lowercase()
                    .split(TOKEN_SPLIT_REGEX)
                    .asSequence()
                    .filter { it.length >= 2 }
            }
            .toSet()

    private companion object {
        val TOKEN_SPLIT_REGEX = Regex("""[^a-z0-9]+""")
    }
}
