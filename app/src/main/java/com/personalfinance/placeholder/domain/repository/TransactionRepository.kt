package com.personalfinance.placeholder.domain.repository

import com.personalfinance.placeholder.domain.model.Transaction
import kotlinx.coroutines.flow.Flow

interface TransactionRepository {
    fun observeAllTransactions(): Flow<List<Transaction>>
    fun observeTransactionsByAccount(accountId: String): Flow<List<Transaction>>
    suspend fun getTransactionById(id: String): Transaction?
}

