package com.personalfinance.placeholder.domain.repository

import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.AccountWithBalance
import com.personalfinance.placeholder.domain.model.BalanceMode
import kotlinx.coroutines.flow.Flow

interface AccountRepository {
    fun observeAccountBalances(includeArchived: Boolean = false): Flow<List<AccountWithBalance>>
    suspend fun getAccountById(id: String): Account?
    suspend fun createAccount(
        name: String,
        type: AccountType,
        openingBalance: Long,
        openingBalanceDate: Long,
        balanceMode: BalanceMode,
        currency: String = "IDR"
    ): AppResult<Account>

    suspend fun updateAccount(
        id: String,
        name: String,
        type: AccountType,
        balanceMode: BalanceMode
    ): AppResult<Account>

    suspend fun setAccountArchived(id: String, archived: Boolean): AppResult<Unit>

    suspend fun updateManualBalance(
        accountId: String,
        confirmedBalance: Long,
        confirmedAt: Long
    ): AppResult<Unit>

    suspend fun recordBalanceAdjustment(
        accountId: String,
        targetBalance: Long,
        note: String?,
        adjustedAt: Long
    ): AppResult<Unit>

    suspend fun deleteAccountIfUnused(id: String): AppResult<Unit>
}

