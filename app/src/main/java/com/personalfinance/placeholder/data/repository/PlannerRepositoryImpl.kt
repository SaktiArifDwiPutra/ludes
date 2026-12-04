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
        planDao.getById(planId) ?: return AppResult.Error("Monthly plan not found.")
        planDao.deleteById(planId)
        return AppResult.Success(Unit)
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
        itemDao.getById(itemId) ?: return AppResult.Error("Planned item not found.")
        itemDao.deleteById(itemId)
        return AppResult.Success(Unit)
    }
}

