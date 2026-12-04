package com.personalfinance.placeholder.data.repository

import androidx.room.withTransaction
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.dao.AccountDao
import com.personalfinance.placeholder.data.local.dao.BalanceAdjustmentDao
import com.personalfinance.placeholder.data.local.entity.AccountEntity
import com.personalfinance.placeholder.data.local.entity.BalanceAdjustmentEntity
import com.personalfinance.placeholder.data.mapper.toDomain
import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.AccountWithBalance
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.repository.AccountRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccountRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val accountDao: AccountDao,
    private val balanceAdjustmentDao: BalanceAdjustmentDao,
    private val clock: Clock
) : AccountRepository {

    override fun observeAccountBalances(includeArchived: Boolean): Flow<List<AccountWithBalance>> =
        accountDao.observeAccountBalances(includeArchived).map { rows ->
            rows.map { it.toDomain() }
        }

    override suspend fun getAccountById(id: String): Account? =
        accountDao.getById(id)?.toDomain()

    override suspend fun createAccount(
        name: String,
        type: AccountType,
        openingBalance: Long,
        openingBalanceDate: Long,
        balanceMode: BalanceMode,
        currency: String
    ): AppResult<Account> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            return AppResult.Error("Account name cannot be empty.")
        }
        if (openingBalance < 0L) {
            return AppResult.Error("Opening balance cannot be negative.")
        }

        val now = clock.millis()
        val entity = AccountEntity(
            id = UUID.randomUUID().toString(),
            name = trimmedName,
            type = type,
            openingBalance = openingBalance,
            openingBalanceDate = openingBalanceDate,
            currency = currency.trim().ifEmpty { "IDR" },
            isArchived = false,
            balanceMode = balanceMode,
            manualBalance = if (balanceMode == BalanceMode.MANUAL) openingBalance else null,
            lastConfirmedAt = now,
            createdAt = now,
            updatedAt = now
        )
        accountDao.insert(entity)
        return AppResult.Success(entity.toDomain())
    }

    override suspend fun updateAccount(
        id: String,
        name: String,
        type: AccountType,
        balanceMode: BalanceMode
    ): AppResult<Account> {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            return AppResult.Error("Account name cannot be empty.")
        }
        return database.withTransaction {
            val existing = accountDao.getById(id)
                ?: return@withTransaction AppResult.Error("Account not found.")

            val now = clock.millis()
            val manualBalance = when {
                balanceMode == BalanceMode.MANUAL && existing.manualBalance == null ->
                    accountDao.getComputedBalance(id) ?: existing.openingBalance
                balanceMode != BalanceMode.MANUAL -> null
                else -> existing.manualBalance
            }

            val updated = existing.copy(
                name = trimmedName,
                type = type,
                balanceMode = balanceMode,
                manualBalance = manualBalance,
                updatedAt = now
            )
            accountDao.update(updated)
            AppResult.Success(updated.toDomain())
        }
    }

    override suspend fun setAccountArchived(id: String, archived: Boolean): AppResult<Unit> {
        accountDao.getById(id) ?: return AppResult.Error("Account not found.")
        accountDao.setArchived(id = id, archived = archived, updatedAt = clock.millis())
        return AppResult.Success(Unit)
    }

    override suspend fun updateManualBalance(
        accountId: String,
        confirmedBalance: Long,
        confirmedAt: Long
    ): AppResult<Unit> {
        if (confirmedBalance < 0L) {
            return AppResult.Error("Balance cannot be negative.")
        }
        val existing = accountDao.getById(accountId)
            ?: return AppResult.Error("Account not found.")
        if (existing.balanceMode != BalanceMode.MANUAL) {
            return AppResult.Error("Manual balance updates apply only to Manual mode accounts.")
        }
        accountDao.updateManualBalance(
            accountId = accountId,
            manualBalance = confirmedBalance,
            confirmedAt = confirmedAt,
            updatedAt = clock.millis()
        )
        return AppResult.Success(Unit)
    }

    override suspend fun recordBalanceAdjustment(
        accountId: String,
        targetBalance: Long,
        note: String?,
        adjustedAt: Long
    ): AppResult<Unit> {
        if (targetBalance < 0L) {
            return AppResult.Error("Target balance cannot be negative.")
        }
        return database.withTransaction {
            val existing = accountDao.getById(accountId)
                ?: return@withTransaction AppResult.Error("Account not found.")
            if (existing.balanceMode != BalanceMode.HYBRID) {
                return@withTransaction AppResult.Error(
                    "Balance adjustments are supported only for Hybrid mode accounts."
                )
            }
            val currentComputed = accountDao.getComputedBalance(accountId) ?: existing.openingBalance
            val delta = targetBalance - currentComputed
            val now = clock.millis()
            if (delta != 0L) {
                balanceAdjustmentDao.insert(
                    BalanceAdjustmentEntity(
                        id = UUID.randomUUID().toString(),
                        accountId = accountId,
                        deltaAmount = delta,
                        note = note?.trim()?.takeIf { it.isNotEmpty() },
                        adjustedAt = adjustedAt,
                        createdAt = now
                    )
                )
            }
            accountDao.updateLastConfirmedAt(
                accountId = accountId,
                confirmedAt = adjustedAt,
                updatedAt = now
            )
            AppResult.Success(Unit)
        }
    }

    override suspend fun deleteAccountIfUnused(id: String): AppResult<Unit> {
        return database.withTransaction {
            accountDao.getById(id) ?: return@withTransaction AppResult.Error("Account not found.")
            val txCount = accountDao.countTransactionsForAccount(id)
            if (txCount > 0) {
                return@withTransaction AppResult.Error(
                    "Cannot delete an account with recorded transactions. Archive it instead."
                )
            }
            accountDao.deleteById(id)
            AppResult.Success(Unit)
        }
    }
}

