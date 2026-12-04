package com.personalfinance.placeholder.presentation.transactions

import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.repository.TransactionRepository
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Shared validation and persistence helper for [TransactionFormDialog] flows on both
 * [TransactionsViewModel] and [com.personalfinance.placeholder.presentation.home.HomeViewModel].
 */
@Singleton
class TransactionFormSaver @Inject constructor(
    private val transactionRepository: TransactionRepository
) {

    suspend fun saveIncomeOrExpense(
        editingId: String?,
        type: TransactionType,
        amountRaw: String,
        accountId: String?,
        categoryId: String?,
        description: String,
        merchant: String,
        occurredAt: Long,
        note: String
    ): AppResult<Transaction> {
        val amount = IdrFormatter.parseWholeRupiah(amountRaw)
        if (amount == null || amount <= 0L) {
            return AppResult.Error("Enter a valid positive amount in IDR.")
        }
        if (accountId.isNullOrBlank()) {
            return AppResult.Error("Please select an account.")
        }
        if (description.isBlank()) {
            return AppResult.Error("Please enter a description.")
        }

        return if (editingId == null) {
            transactionRepository.createIncomeOrExpense(
                type = type,
                amount = amount,
                accountId = accountId,
                categoryId = categoryId,
                description = description,
                merchant = merchant,
                occurredAt = occurredAt,
                note = note
            )
        } else {
            transactionRepository.updateIncomeOrExpense(
                id = editingId,
                type = type,
                amount = amount,
                accountId = accountId,
                categoryId = categoryId,
                description = description,
                merchant = merchant,
                occurredAt = occurredAt,
                note = note
            )
        }
    }

    suspend fun saveTransfer(
        editingTransferGroupId: String?,
        fromAccountId: String?,
        toAccountId: String?,
        amountRaw: String,
        feeRaw: String,
        feeCategoryId: String?,
        description: String,
        occurredAt: Long,
        note: String
    ): AppResult<Unit> {
        val amount = IdrFormatter.parseWholeRupiah(amountRaw)
        if (amount == null || amount <= 0L) {
            return AppResult.Error("Enter a valid positive transfer amount.")
        }
        val fee = if (feeRaw.isBlank()) 0L else IdrFormatter.parseWholeRupiah(feeRaw)
        if (fee == null || fee < 0L) {
            return AppResult.Error("Enter a valid non-negative transfer fee.")
        }
        if (fromAccountId.isNullOrBlank() || toAccountId.isNullOrBlank()) {
            return AppResult.Error("Select both source and destination accounts.")
        }
        if (fromAccountId == toAccountId) {
            return AppResult.Error("Source and destination accounts must be different.")
        }

        val resolvedFeeCategoryId = if (fee > 0L) feeCategoryId else null
        return if (editingTransferGroupId == null) {
            when (
                val createResult = transactionRepository.createTransfer(
                    fromAccountId = fromAccountId,
                    toAccountId = toAccountId,
                    amount = amount,
                    feeAmount = fee,
                    feeCategoryId = resolvedFeeCategoryId,
                    description = description,
                    occurredAt = occurredAt,
                    note = note
                )
            ) {
                is AppResult.Success -> AppResult.Success(Unit)
                is AppResult.Error -> createResult
            }
        } else {
            transactionRepository.updateTransfer(
                transferGroupId = editingTransferGroupId,
                fromAccountId = fromAccountId,
                toAccountId = toAccountId,
                amount = amount,
                feeAmount = fee,
                feeCategoryId = resolvedFeeCategoryId,
                description = description,
                occurredAt = occurredAt,
                note = note
            )
        }
    }
}

