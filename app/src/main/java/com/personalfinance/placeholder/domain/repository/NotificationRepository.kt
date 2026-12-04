package com.personalfinance.placeholder.domain.repository

import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.AccountOwnershipIdentifier
import com.personalfinance.placeholder.domain.model.NotificationReviewCandidate
import com.personalfinance.placeholder.domain.model.NotificationSourceConfig
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow

interface NotificationRepository {
    fun observeSources(): Flow<List<NotificationSourceConfig>>
    suspend fun ensureDefaultSourcesSeeded()
    suspend fun setSourceEnabled(packageName: String, enabled: Boolean): AppResult<Unit>
    suspend fun setSourceDefaultAccount(packageName: String, accountId: String?): AppResult<Unit>

    fun observeOwnershipIdentifiers(accountId: String? = null): Flow<List<AccountOwnershipIdentifier>>
    suspend fun getAllOwnershipIdentifiers(): List<AccountOwnershipIdentifier>
    suspend fun upsertOwnershipIdentifier(
        id: String?,
        accountId: String,
        institutionName: String,
        packageName: String?,
        ownerName: String?,
        accountIdentifier: String?,
        maskedIdentifier: String?,
        alias: String?,
        isVerified: Boolean
    ): AppResult<AccountOwnershipIdentifier>
    suspend fun setOwnershipVerified(id: String, verified: Boolean): AppResult<Unit>
    suspend fun deleteOwnershipIdentifier(id: String): AppResult<Unit>

    fun observePendingReviewCandidates(): Flow<List<NotificationReviewCandidate>>
    fun observePendingReviewCount(): Flow<Int>

    suspend fun confirmCandidateAsIncomeOrExpense(
        candidateId: String,
        type: TransactionType,
        amount: Long,
        accountId: String,
        categoryId: String?,
        description: String,
        merchant: String?,
        occurredAt: Long,
        note: String?
    ): AppResult<Transaction>

    suspend fun confirmCandidateAsTransfer(
        candidateId: String,
        fromAccountId: String,
        toAccountId: String,
        amount: Long,
        feeAmount: Long,
        feeCategoryId: String?,
        description: String,
        occurredAt: Long,
        note: String?
    ): AppResult<String>

    suspend fun ignoreCandidate(candidateId: String): AppResult<Unit>
}

