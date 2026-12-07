package com.personalfinance.placeholder.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.personalfinance.placeholder.data.local.entity.AccountOwnershipEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountOwnershipDao {

    @Query(
        """
        SELECT * FROM account_ownership_identifiers
        WHERE (:accountId IS NULL OR accountId = :accountId)
        ORDER BY isVerified DESC, institutionName ASC, createdAt ASC
        """
    )
    fun observeByAccount(accountId: String?): Flow<List<AccountOwnershipEntity>>

    @Query("SELECT * FROM account_ownership_identifiers ORDER BY isVerified DESC, createdAt ASC")
    suspend fun getAll(): List<AccountOwnershipEntity>

    @Query("SELECT * FROM account_ownership_identifiers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AccountOwnershipEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: AccountOwnershipEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(entities: List<AccountOwnershipEntity>)

    @Update
    suspend fun update(entity: AccountOwnershipEntity)

    @Query("UPDATE account_ownership_identifiers SET isVerified = :verified, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setVerified(id: String, verified: Boolean, updatedAt: Long)

    @Query("DELETE FROM account_ownership_identifiers WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM account_ownership_identifiers")
    suspend fun deleteAll()
}

