package com.personalfinance.placeholder.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.personalfinance.placeholder.data.local.entity.PlannedItemEntity
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface PlannedItemDao {

    @Query("SELECT * FROM planned_items WHERE planId = :planId ORDER BY dueDateMillis ASC, createdAt ASC")
    fun observeByPlan(planId: String): Flow<List<PlannedItemEntity>>

    @Query("SELECT * FROM planned_items ORDER BY createdAt ASC")
    suspend fun getAll(): List<PlannedItemEntity>

    @Query("SELECT * FROM planned_items WHERE planId = :planId ORDER BY dueDateMillis ASC, createdAt ASC")
    suspend fun getByPlan(planId: String): List<PlannedItemEntity>

    @Query("SELECT * FROM planned_items WHERE id = :itemId LIMIT 1")
    suspend fun getById(itemId: String): PlannedItemEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: PlannedItemEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(entities: List<PlannedItemEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<PlannedItemEntity>)

    @Update
    suspend fun update(entity: PlannedItemEntity)

    @Query("UPDATE planned_items SET status = :status, updatedAt = :updatedAt WHERE id = :itemId")
    suspend fun updateStatus(itemId: String, status: PlannedItemStatus, updatedAt: Long)

    @Query("UPDATE planned_items SET linkedTransactionId = NULL, updatedAt = :updatedAt WHERE linkedTransactionId = :transactionId")
    suspend fun clearLinkedTransaction(transactionId: String, updatedAt: Long)

    @Query("DELETE FROM planned_items WHERE id = :itemId")
    suspend fun deleteById(itemId: String)

    @Query("DELETE FROM planned_items WHERE planId = :planId")
    suspend fun deleteByPlan(planId: String)

    @Query("DELETE FROM planned_items")
    suspend fun deleteAll()
}

