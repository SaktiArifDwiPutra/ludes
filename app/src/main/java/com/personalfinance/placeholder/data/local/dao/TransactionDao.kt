package com.personalfinance.placeholder.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.personalfinance.placeholder.data.local.entity.TransactionEntity
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    @Query("SELECT * FROM transactions ORDER BY occurredAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY occurredAt ASC, createdAt ASC")
    suspend fun getAll(): List<TransactionEntity>

    @Query(
        """
        SELECT * FROM transactions
        WHERE (:type IS NULL OR type = :type)
          AND (:accountId IS NULL OR accountId = :accountId)
          AND (:categoryId IS NULL OR categoryId = :categoryId)
          AND (:source IS NULL OR source = :source)
          AND (:startMillis IS NULL OR occurredAt >= :startMillis)
          AND (:endMillis IS NULL OR occurredAt <= :endMillis)
          AND (:onlyNeedsReview = 0 OR reviewStatus = 'NEEDS_REVIEW')
          AND (
              :searchPattern IS NULL OR
              description LIKE :searchPattern OR
              COALESCE(merchant, '') LIKE :searchPattern OR
              COALESCE(note, '') LIKE :searchPattern
          )
        ORDER BY occurredAt DESC, createdAt DESC
        """
    )
    fun observeFiltered(
        searchPattern: String?,
        type: TransactionType?,
        accountId: String?,
        categoryId: String?,
        source: TransactionSource?,
        startMillis: Long?,
        endMillis: Long?,
        onlyNeedsReview: Boolean
    ): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE accountId = :accountId ORDER BY occurredAt DESC, createdAt DESC")
    fun observeByAccount(accountId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE transferGroupId = :transferGroupId ORDER BY createdAt ASC")
    suspend fun getByTransferGroupId(transferGroupId: String): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(transaction: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(transactions: List<TransactionEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("UPDATE transactions SET reviewStatus = :reviewStatus, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateReviewStatus(id: String, reviewStatus: ReviewStatus, updatedAt: Long)

    @Query("UPDATE transactions SET linkedPlannedItemId = :linkedPlannedItemId, updatedAt = :updatedAt WHERE id = :transactionId")
    suspend fun updateLinkedPlannedItem(transactionId: String, linkedPlannedItemId: String?, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM transactions WHERE sourceFingerprint = :fingerprint")
    suspend fun countBySourceFingerprint(fingerprint: String): Int

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM transactions WHERE transferGroupId = :transferGroupId")
    suspend fun deleteByTransferGroupId(transferGroupId: String)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}
