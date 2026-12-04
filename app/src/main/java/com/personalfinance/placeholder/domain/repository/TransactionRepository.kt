package com.personalfinance.placeholder.domain.repository

import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionFilter
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow

interface TransactionRepository {
    fun observeAllTransactions(): Flow<List<Transaction>>
    fun observeFilteredTransactions(filter: TransactionFilter): Flow<List<Transaction>>
    fun observeTransactionsByAccount(accountId: String): Flow<List<Transaction>>
    suspend fun getTransactionById(id: String): Transaction?
    suspend fun getTransactionsByTransferGroup(transferGroupId: String): List<Transaction>

    suspend fun createIncomeOrExpense(
        type: TransactionType,
        amount: Long,
        accountId: String,
        categoryId: String?,
        description: String,
        merchant: String?,
        occurredAt: Long,
        note: String?,
        source: TransactionSource = TransactionSource.MANUAL,
        sourcePackage: String? = null,
        sourceFingerprint: String? = null
    ): AppResult<Transaction>

    suspend fun updateIncomeOrExpense(
        id: String,
        type: TransactionType,
        amount: Long,
        accountId: String,
        categoryId: String?,
        description: String,
        merchant: String?,
        occurredAt: Long,
        note: String?
    ): AppResult<Transaction>

    suspend fun createTransfer(
        fromAccountId: String,
        toAccountId: String,
        amount: Long,
        feeAmount: Long,
        feeCategoryId: String?,
        description: String,
        occurredAt: Long,
        note: String?,
        source: TransactionSource = TransactionSource.MANUAL,
        sourcePackage: String? = null,
        sourceFingerprint: String? = null
    ): AppResult<String>

    suspend fun updateTransfer(
        transferGroupId: String,
        fromAccountId: String,
        toAccountId: String,
        amount: Long,
        feeAmount: Long,
        feeCategoryId: String?,
        description: String,
        occurredAt: Long,
        note: String?
    ): AppResult<Unit>

    suspend fun setReviewStatus(id: String, reviewStatus: ReviewStatus): AppResult<Unit>

    suspend fun deleteTransaction(id: String): AppResult<Unit>
}
