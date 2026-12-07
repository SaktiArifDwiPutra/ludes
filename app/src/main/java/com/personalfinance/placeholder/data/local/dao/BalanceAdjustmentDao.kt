package com.personalfinance.placeholder.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.personalfinance.placeholder.data.local.entity.BalanceAdjustmentEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BalanceAdjustmentDao {

    @Query("SELECT * FROM balance_adjustments WHERE accountId = :accountId ORDER BY adjustedAt DESC")
    fun observeByAccount(accountId: String): Flow<List<BalanceAdjustmentEntity>>

    @Query("SELECT * FROM balance_adjustments ORDER BY adjustedAt ASC, createdAt ASC")
    suspend fun getAll(): List<BalanceAdjustmentEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(adjustment: BalanceAdjustmentEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(adjustments: List<BalanceAdjustmentEntity>)

    @Query("DELETE FROM balance_adjustments")
    suspend fun deleteAll()
}

