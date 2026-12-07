package com.personalfinance.placeholder.data.local.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.personalfinance.placeholder.data.local.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

data class AccountWithComputedBalanceRow(
    @Embedded val account: AccountEntity,
    val computedBalance: Long
)

@Dao
interface AccountDao {

    @Query(
        """
        SELECT a.*,
            (
                a.openingBalance +
                COALESCE((
                    SELECT SUM(
                        CASE
                            WHEN t.type = 'INCOME' THEN t.amount
                            WHEN t.type = 'EXPENSE' THEN -t.amount
                            WHEN t.type = 'TRANSFER' AND t.transferDirection = 'INCOMING' THEN t.amount
                            WHEN t.type = 'TRANSFER' AND t.transferDirection = 'OUTGOING' THEN -t.amount
                            ELSE 0
                        END
                    )
                    FROM transactions t
                    WHERE t.accountId = a.id AND t.reviewStatus != 'DISMISSED'
                ), 0) +
                COALESCE((
                    SELECT SUM(b.deltaAmount)
                    FROM balance_adjustments b
                    WHERE b.accountId = a.id
                ), 0)
            ) AS computedBalance
        FROM accounts a
        WHERE (:includeArchived = 1 OR a.isArchived = 0)
        ORDER BY a.isArchived ASC, a.createdAt ASC
        """
    )
    fun observeAccountBalances(includeArchived: Boolean): Flow<List<AccountWithComputedBalanceRow>>

    @Query("SELECT * FROM accounts ORDER BY createdAt ASC")
    suspend fun getAll(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AccountEntity?

    @Query("SELECT id FROM accounts WHERE isArchived = 0")
    suspend fun getAllActiveAccountIds(): List<String>

    @Query(
        """
        SELECT
            a.openingBalance +
            COALESCE((
                SELECT SUM(
                    CASE
                        WHEN t.type = 'INCOME' THEN t.amount
                        WHEN t.type = 'EXPENSE' THEN -t.amount
                        WHEN t.type = 'TRANSFER' AND t.transferDirection = 'INCOMING' THEN t.amount
                        WHEN t.type = 'TRANSFER' AND t.transferDirection = 'OUTGOING' THEN -t.amount
                        ELSE 0
                    END
                )
                FROM transactions t
                WHERE t.accountId = a.id AND t.reviewStatus != 'DISMISSED'
            ), 0) +
            COALESCE((
                SELECT SUM(b.deltaAmount)
                FROM balance_adjustments b
                WHERE b.accountId = a.id
            ), 0)
        FROM accounts a
        WHERE a.id = :accountId
        """
    )
    suspend fun getComputedBalance(accountId: String): Long?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(account: AccountEntity)

    @Update
    suspend fun update(account: AccountEntity)

    @Query("UPDATE accounts SET isArchived = :archived, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean, updatedAt: Long)

    @Query(
        """
        UPDATE accounts
        SET manualBalance = :manualBalance, lastConfirmedAt = :confirmedAt, updatedAt = :updatedAt
        WHERE id = :accountId
        """
    )
    suspend fun updateManualBalance(
        accountId: String,
        manualBalance: Long,
        confirmedAt: Long,
        updatedAt: Long
    )

    @Query("UPDATE accounts SET lastConfirmedAt = :confirmedAt, updatedAt = :updatedAt WHERE id = :accountId")
    suspend fun updateLastConfirmedAt(accountId: String, confirmedAt: Long, updatedAt: Long)

    @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :accountId")
    suspend fun countTransactionsForAccount(accountId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(accounts: List<AccountEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(accounts: List<AccountEntity>)

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteById(id: String)
}

