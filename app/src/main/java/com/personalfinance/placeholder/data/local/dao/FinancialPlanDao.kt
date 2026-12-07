package com.personalfinance.placeholder.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.personalfinance.placeholder.data.local.entity.FinancialPlanEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FinancialPlanDao {

    @Query(
        """
        SELECT * FROM financial_plans
        WHERE isPrimary = 1
        ORDER BY periodYear DESC, periodMonth DESC, createdAt DESC
        """
    )
    fun observePrimaryPlans(): Flow<List<FinancialPlanEntity>>

    @Query(
        """
        SELECT * FROM financial_plans
        WHERE isPrimary = 0 AND parentPlanId = :parentPlanId
        ORDER BY updatedAt DESC, createdAt DESC
        """
    )
    fun observeScenariosForPlan(parentPlanId: String): Flow<List<FinancialPlanEntity>>

    @Query("SELECT * FROM financial_plans ORDER BY createdAt ASC")
    suspend fun getAll(): List<FinancialPlanEntity>

    @Query("SELECT * FROM financial_plans WHERE isPrimary = 0 AND parentPlanId = :parentPlanId")
    suspend fun getScenariosForPlan(parentPlanId: String): List<FinancialPlanEntity>

    @Query("SELECT * FROM financial_plans WHERE id = :planId LIMIT 1")
    fun observeById(planId: String): Flow<FinancialPlanEntity?>

    @Query("SELECT * FROM financial_plans WHERE id = :planId LIMIT 1")
    suspend fun getById(planId: String): FinancialPlanEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: FinancialPlanEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<FinancialPlanEntity>)

    @Update
    suspend fun update(entity: FinancialPlanEntity)

    @Query(
        """
        UPDATE financial_plans
        SET livingBudgetAmount = :livingBudgetAmount,
            emergencyReserveAmount = :emergencyReserveAmount,
            rolloverEnabled = :rolloverEnabled,
            rolloverAmount = :rolloverAmount,
            livingBudgetCategoryIdsCsv = :livingBudgetCategoryIdsCsv,
            updatedAt = :updatedAt
        WHERE id = :planId
        """
    )
    suspend fun updateLivingBudgetConfig(
        planId: String,
        livingBudgetAmount: Long,
        emergencyReserveAmount: Long,
        rolloverEnabled: Boolean,
        rolloverAmount: Long,
        livingBudgetCategoryIdsCsv: String,
        updatedAt: Long
    )

    @Query("DELETE FROM financial_plans WHERE id = :planId")
    suspend fun deleteById(planId: String)

    @Query("DELETE FROM financial_plans WHERE isPrimary = 0 AND parentPlanId = :parentPlanId")
    suspend fun deleteScenariosByParentPlanId(parentPlanId: String)

    @Query("DELETE FROM financial_plans")
    suspend fun deleteAll()
}

