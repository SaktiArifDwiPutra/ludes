package com.personalfinance.placeholder.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.personalfinance.placeholder.data.local.entity.NotificationCandidateEntity
import com.personalfinance.placeholder.domain.model.CandidateStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationCandidateDao {

    @Query(
        """
        SELECT * FROM notification_review_candidates
        WHERE status = 'PENDING_REVIEW'
        ORDER BY notificationPostedAt DESC, createdAt DESC
        """
    )
    fun observePending(): Flow<List<NotificationCandidateEntity>>

    @Query("SELECT COUNT(*) FROM notification_review_candidates WHERE status = 'PENDING_REVIEW'")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM notification_review_candidates ORDER BY notificationPostedAt ASC, createdAt ASC")
    suspend fun getAll(): List<NotificationCandidateEntity>

    @Query("SELECT * FROM notification_review_candidates WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): NotificationCandidateEntity?

    @Query(
        """
        SELECT * FROM notification_review_candidates
        WHERE dedupFingerprint = :fingerprint AND status = 'PENDING_REVIEW'
        LIMIT 1
        """
    )
    suspend fun findPendingByFingerprint(fingerprint: String): NotificationCandidateEntity?

    @Query(
        """
        SELECT * FROM notification_review_candidates
        WHERE androidNotificationKey = :notificationKey
          AND sourcePackage = :sourcePackage
          AND status = 'PENDING_REVIEW'
          AND ABS(COALESCE(extractedOccurredAt, notificationPostedAt) - :occurredAt) <= :windowMillis
          AND (
              (:amount IS NOT NULL AND amount = :amount)
              OR (:amount IS NULL AND amount IS NULL AND description = :safeSummary)
          )
        LIMIT 1
        """
    )
    suspend fun findRecentPendingByNotificationKey(
        notificationKey: String,
        sourcePackage: String,
        amount: Long?,
        occurredAt: Long,
        windowMillis: Long,
        safeSummary: String
    ): NotificationCandidateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NotificationCandidateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<NotificationCandidateEntity>)

    @Query("DELETE FROM notification_review_candidates")
    suspend fun deleteAll()

    @Query(
        """
        UPDATE notification_review_candidates
        SET status = :status,
            linkedTransactionId = :linkedTransactionId,
            linkedTransferGroupId = :linkedTransferGroupId,
            updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateResolution(
        id: String,
        status: CandidateStatus,
        linkedTransactionId: String?,
        linkedTransferGroupId: String?,
        updatedAt: Long
    )
}

