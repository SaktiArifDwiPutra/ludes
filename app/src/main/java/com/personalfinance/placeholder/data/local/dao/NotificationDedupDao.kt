package com.personalfinance.placeholder.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.personalfinance.placeholder.data.local.entity.NotificationDedupEntity

@Dao
interface NotificationDedupDao {

    @Query("SELECT * FROM notification_dedup_records ORDER BY createdAt ASC")
    suspend fun getAll(): List<NotificationDedupEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM notification_dedup_records WHERE fingerprint = :fingerprint)")
    suspend fun existsByFingerprint(fingerprint: String): Boolean

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM notification_dedup_records
            WHERE sourcePackage = :sourcePackage
              AND referenceNumber = :referenceNumber
              AND (:amount IS NULL OR amount = :amount)
        )
        """
    )
    suspend fun existsByReference(
        sourcePackage: String,
        referenceNumber: String,
        amount: Long?
    ): Boolean

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM notification_dedup_records
            WHERE androidNotificationKey = :notificationKey
              AND sourcePackage = :sourcePackage
              AND ABS(transactionOccurredAt - :occurredAt) <= :windowMillis
              AND (
                  (:amount IS NOT NULL AND amount = :amount)
                  OR (:amount IS NULL AND amount IS NULL)
              )
        )
        """
    )
    suspend fun existsRecentByNotificationKey(
        notificationKey: String,
        sourcePackage: String,
        amount: Long?,
        occurredAt: Long,
        windowMillis: Long
    ): Boolean

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM notification_dedup_records
            WHERE transferPairKey = :transferPairKey
              AND transactionOccurredAt BETWEEN :minTimeMillis AND :maxTimeMillis
        )
        """
    )
    suspend fun existsTransferPairInWindow(
        transferPairKey: String,
        minTimeMillis: Long,
        maxTimeMillis: Long
    ): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: NotificationDedupEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<NotificationDedupEntity>)

    @Query("DELETE FROM notification_dedup_records")
    suspend fun deleteAll()
}

