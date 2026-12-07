package com.personalfinance.placeholder.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.personalfinance.placeholder.data.local.entity.NotificationSourceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationSourceDao {

    @Query("SELECT * FROM notification_sources ORDER BY displayName ASC")
    fun observeAll(): Flow<List<NotificationSourceEntity>>

    @Query("SELECT * FROM notification_sources ORDER BY displayName ASC")
    suspend fun getAll(): List<NotificationSourceEntity>

    @Query("SELECT * FROM notification_sources WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): NotificationSourceEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(sources: List<NotificationSourceEntity>)

    @Query("UPDATE notification_sources SET isEnabled = :enabled, updatedAt = :updatedAt WHERE packageName = :packageName")
    suspend fun setEnabled(packageName: String, enabled: Boolean, updatedAt: Long)

    @Query("UPDATE notification_sources SET defaultAccountId = :accountId, updatedAt = :updatedAt WHERE packageName = :packageName")
    suspend fun setDefaultAccount(packageName: String, accountId: String?, updatedAt: Long)

    @Query("DELETE FROM notification_sources")
    suspend fun deleteAll()
}

