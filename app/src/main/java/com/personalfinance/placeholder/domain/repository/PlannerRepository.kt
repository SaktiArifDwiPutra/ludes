package com.personalfinance.placeholder.domain.repository

import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.FinancialPlan
import com.personalfinance.placeholder.domain.model.PlanStatus
import com.personalfinance.placeholder.domain.model.PlannedItem
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import com.personalfinance.placeholder.domain.planner.ScenarioPreset
import kotlinx.coroutines.flow.Flow

interface PlannerRepository {
    fun observePrimaryPlans(): Flow<List<FinancialPlan>>
    fun observeScenarios(parentPlanId: String): Flow<List<FinancialPlan>>
    fun observePlan(planId: String): Flow<FinancialPlan?>
    fun observePlannedItems(planId: String): Flow<List<PlannedItem>>

    suspend fun createPlan(
        name: String,
        periodYear: Int,
        periodMonth: Int,
        startDateMillis: Long,
        endDateMillis: Long,
        startingFunds: Long,
        livingBudgetAmount: Long = 0L,
        emergencyReserveAmount: Long = 0L,
        rolloverEnabled: Boolean = false,
        rolloverAmount: Long = 0L,
        livingBudgetCategoryIds: Set<String> = emptySet(),
        note: String? = null
    ): AppResult<FinancialPlan>

    suspend fun updatePlan(
        planId: String,
        name: String,
        startDateMillis: Long,
        endDateMillis: Long,
        startingFunds: Long,
        status: PlanStatus,
        note: String?
    ): AppResult<FinancialPlan>

    suspend fun updateLivingBudgetConfig(
        planId: String,
        livingBudgetAmount: Long,
        emergencyReserveAmount: Long,
        rolloverEnabled: Boolean,
        rolloverAmount: Long,
        livingBudgetCategoryIds: Set<String>
    ): AppResult<Unit>

    suspend fun deletePlan(planId: String): AppResult<Unit>

    suspend fun upsertPlannedItem(
        id: String?,
        planId: String,
        kind: PlannedItemKind,
        name: String,
        amount: Long,
        dueDateMillis: Long,
        categoryId: String?,
        sourceOrPayee: String?,
        priority: PlannedPriority,
        status: PlannedItemStatus,
        note: String?
    ): AppResult<PlannedItem>

    suspend fun updatePlannedItemStatus(
        itemId: String,
        status: PlannedItemStatus
    ): AppResult<Unit>

    suspend fun deletePlannedItem(itemId: String): AppResult<Unit>

    suspend fun clonePlanAsScenario(
        sourcePlanId: String,
        scenarioName: String,
        preset: ScenarioPreset = ScenarioPreset.BLANK_CLONE,
        note: String? = null
    ): AppResult<FinancialPlan>

    suspend fun applyScenarioToPrimaryPlan(scenarioPlanId: String): AppResult<FinancialPlan>

    suspend fun linkTransactionToPlannedItem(
        plannedItemId: String,
        transactionId: String,
        markCompleted: Boolean = true
    ): AppResult<Unit>

    suspend fun unlinkTransactionFromPlannedItem(
        plannedItemId: String,
        revertStatus: Boolean = true
    ): AppResult<Unit>
}

