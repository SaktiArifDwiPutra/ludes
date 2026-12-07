package com.personalfinance.placeholder.data.repository

import androidx.room.withTransaction
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.dao.CategoryDao
import com.personalfinance.placeholder.data.local.dao.FinancialPlanDao
import com.personalfinance.placeholder.data.local.dao.PlannedItemDao
import com.personalfinance.placeholder.data.local.entity.FinancialPlanEntity
import com.personalfinance.placeholder.data.local.entity.PlannedItemEntity
import com.personalfinance.placeholder.data.mapper.encodeCsvCategoryIds
import com.personalfinance.placeholder.data.mapper.toDomain
import com.personalfinance.placeholder.domain.model.FinancialPlan
import com.personalfinance.placeholder.domain.model.PlanStatus
import com.personalfinance.placeholder.domain.model.PlannedItem
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.planner.ScenarioPreset
import com.personalfinance.placeholder.domain.repository.PlannerRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlannerRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val planDao: FinancialPlanDao,
    private val itemDao: PlannedItemDao,
    private val categoryDao: CategoryDao,
    private val clock: Clock
) : PlannerRepository {

    override fun observePrimaryPlans(): Flow<List<FinancialPlan>> =
        planDao.observePrimaryPlans().map { list -> list.map { it.toDomain() } }

    override fun observeScenarios(parentPlanId: String): Flow<List<FinancialPlan>> =
        planDao.observeScenariosForPlan(parentPlanId).map { list -> list.map { it.toDomain() } }

    override fun observePlan(planId: String): Flow<FinancialPlan?> =
        planDao.observeById(planId).map { it?.toDomain() }

    override fun observePlannedItems(planId: String): Flow<List<PlannedItem>> =
        itemDao.observeByPlan(planId).map { list -> list.map { it.toDomain() } }

    override suspend fun createPlan(
        name: String,
        periodYear: Int,
        periodMonth: Int,
        startDateMillis: Long,
        endDateMillis: Long,
        startingFunds: Long,
        livingBudgetAmount: Long,
        emergencyReserveAmount: Long,
        rolloverEnabled: Boolean,
        rolloverAmount: Long,
        livingBudgetCategoryIds: Set<String>,
        note: String?
    ): AppResult<FinancialPlan> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return AppResult.Error("Plan name cannot be empty.")
        if (periodMonth !in 1..12) return AppResult.Error("Plan month must be between 1 and 12.")
        if (endDateMillis < startDateMillis) return AppResult.Error("End date must not be before start date.")
        if (startingFunds < 0L) return AppResult.Error("Starting funds cannot be negative.")
        if (livingBudgetAmount < 0L) return AppResult.Error("Living budget cannot be negative.")
        if (emergencyReserveAmount < 0L) return AppResult.Error("Emergency reserve cannot be negative.")

        val now = clock.millis()
        val entity = FinancialPlanEntity(
            id = UUID.randomUUID().toString(),
            name = trimmedName,
            periodYear = periodYear,
            periodMonth = periodMonth,
            startDateMillis = startDateMillis,
            endDateMillis = endDateMillis,
            startingFunds = startingFunds,
            status = PlanStatus.ACTIVE,
            isPrimary = true,
            parentPlanId = null,
            livingBudgetAmount = livingBudgetAmount,
            emergencyReserveAmount = emergencyReserveAmount,
            rolloverEnabled = rolloverEnabled,
            rolloverAmount = rolloverAmount,
            livingBudgetCategoryIdsCsv = encodeCsvCategoryIds(livingBudgetCategoryIds),
            note = note?.trim()?.takeIf { it.isNotEmpty() },
            createdAt = now,
            updatedAt = now
        )
        planDao.insert(entity)
        return AppResult.Success(entity.toDomain())
    }

    override suspend fun updatePlan(
        planId: String,
        name: String,
        startDateMillis: Long,
        endDateMillis: Long,
        startingFunds: Long,
        status: PlanStatus,
        note: String?
    ): AppResult<FinancialPlan> {
        val existing = planDao.getById(planId) ?: return AppResult.Error("Monthly plan not found.")
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return AppResult.Error("Plan name cannot be empty.")
        if (endDateMillis < startDateMillis) return AppResult.Error("End date must not be before start date.")
        if (startingFunds < 0L) return AppResult.Error("Starting funds cannot be negative.")

        val updated = existing.copy(
            name = trimmedName,
            startDateMillis = startDateMillis,
            endDateMillis = endDateMillis,
            startingFunds = startingFunds,
            status = status,
            note = note?.trim()?.takeIf { it.isNotEmpty() },
            updatedAt = clock.millis()
        )
        planDao.update(updated)
        return AppResult.Success(updated.toDomain())
    }

    override suspend fun updateLivingBudgetConfig(
        planId: String,
        livingBudgetAmount: Long,
        emergencyReserveAmount: Long,
        rolloverEnabled: Boolean,
        rolloverAmount: Long,
        livingBudgetCategoryIds: Set<String>
    ): AppResult<Unit> {
        planDao.getById(planId) ?: return AppResult.Error("Monthly plan not found.")
        if (livingBudgetAmount < 0L) return AppResult.Error("Living budget cannot be negative.")
        if (emergencyReserveAmount < 0L) return AppResult.Error("Emergency reserve cannot be negative.")

        planDao.updateLivingBudgetConfig(
            planId = planId,
            livingBudgetAmount = livingBudgetAmount,
            emergencyReserveAmount = emergencyReserveAmount,
            rolloverEnabled = rolloverEnabled,
            rolloverAmount = rolloverAmount,
            livingBudgetCategoryIdsCsv = encodeCsvCategoryIds(livingBudgetCategoryIds),
            updatedAt = clock.millis()
        )
        return AppResult.Success(Unit)
    }

    override suspend fun deletePlan(planId: String): AppResult<Unit> {
        return database.withTransaction {
            val existing = planDao.getById(planId)
                ?: return@withTransaction AppResult.Error("Monthly plan not found.")
            val txDao = database.transactionDao()
            val now = clock.millis()

            // Clear any transaction->plannedItem backlinks for items in this plan (and child scenarios if primary)
            val planIdsToClean = mutableListOf(planId)
            if (existing.isPrimary) {
                planDao.getScenariosForPlan(planId).forEach { planIdsToClean += it.id }
            }
            for (targetPlanId in planIdsToClean) {
                itemDao.getByPlan(targetPlanId).forEach { item ->
                    val linkedTxId = item.linkedTransactionId
                    if (linkedTxId != null) {
                        txDao.updateLinkedPlannedItem(linkedTxId, null, now)
                    }
                }
            }

            if (existing.isPrimary) {
                planDao.deleteScenariosByParentPlanId(planId)
            }
            planDao.deleteById(planId)
            AppResult.Success(Unit)
        }
    }

    override suspend fun upsertPlannedItem(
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
    ): AppResult<PlannedItem> {
        planDao.getById(planId) ?: return AppResult.Error("Monthly plan not found.")
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return AppResult.Error("Item name cannot be empty.")
        if (amount <= 0L) return AppResult.Error("Amount must be greater than Rp0.")
        if (status !in PlannedItemStatus.validFor(kind)) {
            return AppResult.Error("Invalid status $status for planned item type $kind.")
        }
        val cleanCategoryId = categoryId?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanCategoryId != null && categoryDao.getById(cleanCategoryId) == null) {
            return AppResult.Error("Selected category does not exist.")
        }

        val now = clock.millis()
        return database.withTransaction {
            val existing = id?.let { itemDao.getById(it) }
            val resolvedPriority = if (kind == PlannedItemKind.INCOME) PlannedPriority.NEEDS else priority
            if (existing == null) {
                val created = PlannedItemEntity(
                    id = id ?: UUID.randomUUID().toString(),
                    planId = planId,
                    kind = kind,
                    name = trimmedName,
                    amount = amount,
                    dueDateMillis = dueDateMillis,
                    categoryId = cleanCategoryId,
                    sourceOrPayee = sourceOrPayee?.trim()?.takeIf { it.isNotEmpty() },
                    priority = resolvedPriority,
                    status = status,
                    linkedTransactionId = null,
                    note = note?.trim()?.takeIf { it.isNotEmpty() },
                    createdAt = now,
                    updatedAt = now
                )
                itemDao.insert(created)
                AppResult.Success(created.toDomain())
            } else {
                val updated = existing.copy(
                    kind = kind,
                    name = trimmedName,
                    amount = amount,
                    dueDateMillis = dueDateMillis,
                    categoryId = cleanCategoryId,
                    sourceOrPayee = sourceOrPayee?.trim()?.takeIf { it.isNotEmpty() },
                    priority = resolvedPriority,
                    status = status,
                    note = note?.trim()?.takeIf { it.isNotEmpty() },
                    updatedAt = now
                )
                itemDao.update(updated)
                AppResult.Success(updated.toDomain())
            }
        }
    }

    override suspend fun updatePlannedItemStatus(
        itemId: String,
        status: PlannedItemStatus
    ): AppResult<Unit> {
        val existing = itemDao.getById(itemId) ?: return AppResult.Error("Planned item not found.")
        if (status !in PlannedItemStatus.validFor(existing.kind)) {
            return AppResult.Error("Status $status is invalid for ${existing.kind}.")
        }
        itemDao.updateStatus(itemId, status, clock.millis())
        return AppResult.Success(Unit)
    }

    override suspend fun deletePlannedItem(itemId: String): AppResult<Unit> {
        return database.withTransaction {
            val existing = itemDao.getById(itemId)
                ?: return@withTransaction AppResult.Error("Planned item not found.")
            val linkedTxId = existing.linkedTransactionId
            if (linkedTxId != null) {
                database.transactionDao().updateLinkedPlannedItem(linkedTxId, null, clock.millis())
            }
            itemDao.deleteById(itemId)
            AppResult.Success(Unit)
        }
    }

    override suspend fun clonePlanAsScenario(
        sourcePlanId: String,
        scenarioName: String,
        preset: ScenarioPreset,
        note: String?
    ): AppResult<FinancialPlan> {
        val trimmedName = scenarioName.trim()
        if (trimmedName.isEmpty()) {
            return AppResult.Error("Scenario name cannot be empty.")
        }

        return database.withTransaction {
            val source = planDao.getById(sourcePlanId)
                ?: return@withTransaction AppResult.Error("Primary plan not found.")
            val targetParentId = if (source.isPrimary) source.id else (source.parentPlanId ?: source.id)
            val now = clock.millis()
            val scenarioId = UUID.randomUUID().toString()

            val scenarioEntity = source.copy(
                id = scenarioId,
                name = trimmedName,
                status = PlanStatus.DRAFT,
                isPrimary = false,
                parentPlanId = targetParentId,
                note = note?.trim()?.takeIf { it.isNotEmpty() } ?: source.note,
                createdAt = now,
                updatedAt = now
            )
            planDao.insert(scenarioEntity)

            val sourceItems = itemDao.getByPlan(sourcePlanId)
            val clonedItems = sourceItems.map { item ->
                val adjustedStatus = when {
                    preset == ScenarioPreset.DROP_UNCERTAIN_INCOME &&
                        item.kind == PlannedItemKind.INCOME &&
                        item.status == PlannedItemStatus.UNCERTAIN -> PlannedItemStatus.CANCELLED
                    item.kind == PlannedItemKind.INCOME && item.status == PlannedItemStatus.RECEIVED -> PlannedItemStatus.EXPECTED
                    item.kind == PlannedItemKind.EXPENSE && item.status == PlannedItemStatus.PAID -> PlannedItemStatus.PLANNED
                    else -> item.status
                }
                item.copy(
                    id = UUID.randomUUID().toString(),
                    planId = scenarioId,
                    status = adjustedStatus,
                    linkedTransactionId = null, // Scenarios must stay strictly isolated from real transactions
                    createdAt = now,
                    updatedAt = now
                )
            }
            if (clonedItems.isNotEmpty()) {
                itemDao.insertAll(clonedItems)
            }

            AppResult.Success(scenarioEntity.toDomain())
        }
    }

    override suspend fun applyScenarioToPrimaryPlan(scenarioPlanId: String): AppResult<FinancialPlan> {
        return database.withTransaction {
            val scenario = planDao.getById(scenarioPlanId)
                ?: return@withTransaction AppResult.Error("Scenario not found.")
            if (scenario.isPrimary || scenario.parentPlanId == null) {
                return@withTransaction AppResult.Error("Only an isolated scenario can be applied to a primary plan.")
            }
            val primary = planDao.getById(scenario.parentPlanId)
                ?: return@withTransaction AppResult.Error("Parent primary plan no longer exists.")

            val now = clock.millis()
            val txDao = database.transactionDao()

            // Clear old primary planned item links on actual transactions without deleting any actual transactions
            val oldPrimaryItems = itemDao.getByPlan(primary.id)
            oldPrimaryItems.forEach { oldItem ->
                val linkedTxId = oldItem.linkedTransactionId
                if (linkedTxId != null) {
                    txDao.updateLinkedPlannedItem(linkedTxId, null, now)
                }
            }
            itemDao.deleteByPlan(primary.id)

            val updatedPrimary = primary.copy(
                startingFunds = scenario.startingFunds,
                livingBudgetAmount = scenario.livingBudgetAmount,
                emergencyReserveAmount = scenario.emergencyReserveAmount,
                rolloverEnabled = scenario.rolloverEnabled,
                rolloverAmount = scenario.rolloverAmount,
                livingBudgetCategoryIdsCsv = scenario.livingBudgetCategoryIdsCsv,
                note = scenario.note,
                updatedAt = now
            )
            planDao.update(updatedPrimary)

            val scenarioItems = itemDao.getByPlan(scenario.id)
            val promotedItems = scenarioItems.map { item ->
                item.copy(
                    id = UUID.randomUUID().toString(),
                    planId = primary.id,
                    linkedTransactionId = null,
                    createdAt = now,
                    updatedAt = now
                )
            }
            if (promotedItems.isNotEmpty()) {
                itemDao.insertAll(promotedItems)
            }

            AppResult.Success(updatedPrimary.toDomain())
        }
    }

    override suspend fun linkTransactionToPlannedItem(
        plannedItemId: String,
        transactionId: String,
        markCompleted: Boolean
    ): AppResult<Unit> {
        return database.withTransaction {
            val item = itemDao.getById(plannedItemId)
                ?: return@withTransaction AppResult.Error("Planned item not found.")
            val plan = planDao.getById(item.planId)
                ?: return@withTransaction AppResult.Error("Parent plan not found.")
            if (!plan.isPrimary) {
                return@withTransaction AppResult.Error("Actual transactions can only be reconciled with primary plans, not scenarios.")
            }

            val txDao = database.transactionDao()
            val tx = txDao.getById(transactionId)
                ?: return@withTransaction AppResult.Error("Transaction not found.")
            if (tx.reviewStatus == ReviewStatus.DISMISSED) {
                return@withTransaction AppResult.Error("Dismissed transactions cannot be reconciled.")
            }
            if (tx.type == TransactionType.TRANSFER) {
                return@withTransaction AppResult.Error("Internal transfers cannot be reconciled against income/expense plan items.")
            }
            val expectedType = if (item.kind == PlannedItemKind.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
            if (tx.type != expectedType) {
                return@withTransaction AppResult.Error("Transaction type (${tx.type.name}) does not match planned item (${item.kind.name}).")
            }

            // Enforce strict 1-to-1 invariant so one transaction cannot be counted twice
            val existingOwnerItemId = tx.linkedPlannedItemId
            if (existingOwnerItemId != null && existingOwnerItemId != plannedItemId) {
                val otherItem = itemDao.getById(existingOwnerItemId)
                if (otherItem != null) {
                    return@withTransaction AppResult.Error("This transaction is already linked to \"${otherItem.name}\". Unlink it first.")
                }
            }

            val now = clock.millis()
            // Clear any previous transaction linked to this planned item before replacing
            val previousTxId = item.linkedTransactionId
            if (previousTxId != null && previousTxId != transactionId) {
                txDao.updateLinkedPlannedItem(previousTxId, null, now)
            }

            val nextStatus = if (markCompleted) {
                if (item.kind == PlannedItemKind.INCOME) PlannedItemStatus.RECEIVED else PlannedItemStatus.PAID
            } else {
                item.status
            }

            itemDao.update(
                item.copy(
                    linkedTransactionId = transactionId,
                    status = nextStatus,
                    updatedAt = now
                )
            )
            txDao.updateLinkedPlannedItem(transactionId, plannedItemId, now)
            AppResult.Success(Unit)
        }
    }

    override suspend fun unlinkTransactionFromPlannedItem(
        plannedItemId: String,
        revertStatus: Boolean
    ): AppResult<Unit> {
        return database.withTransaction {
            val item = itemDao.getById(plannedItemId)
                ?: return@withTransaction AppResult.Error("Planned item not found.")
            val txDao = database.transactionDao()
            val now = clock.millis()
            val linkedTxId = item.linkedTransactionId
            if (linkedTxId != null) {
                txDao.updateLinkedPlannedItem(linkedTxId, null, now)
            }

            val nextStatus = if (revertStatus) {
                when {
                    item.kind == PlannedItemKind.INCOME && item.status == PlannedItemStatus.RECEIVED -> PlannedItemStatus.EXPECTED
                    item.kind == PlannedItemKind.EXPENSE && item.status == PlannedItemStatus.PAID -> PlannedItemStatus.PLANNED
                    else -> item.status
                }
            } else {
                item.status
            }

            itemDao.update(
                item.copy(
                    linkedTransactionId = null,
                    status = nextStatus,
                    updatedAt = now
                )
            )
            AppResult.Success(Unit)
        }
    }
}

