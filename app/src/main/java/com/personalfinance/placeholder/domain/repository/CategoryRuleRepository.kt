package com.personalfinance.placeholder.domain.repository

import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.CategoryRule
import com.personalfinance.placeholder.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow

interface CategoryRuleRepository {
    fun observeRules(): Flow<List<CategoryRule>>
    suspend fun getEnabledRules(): List<CategoryRule>
    suspend fun ensureDefaultRulesSeeded()

    suspend fun createOrUpdateRule(
        id: String? = null,
        name: String,
        pattern: String,
        sourcePackage: String?,
        transactionType: TransactionType?,
        targetCategoryId: String,
        priority: Int,
        isEnabled: Boolean
    ): AppResult<CategoryRule>

    /**
     * Learns or updates a merchant/keyword rule from an explicit user category correction.
     * Never alters historical transactions.
     */
    suspend fun upsertRuleFromCorrection(
        merchantOrKeyword: String,
        targetCategoryId: String,
        transactionType: TransactionType?,
        sourcePackage: String?
    ): AppResult<CategoryRule>

    suspend fun setRuleEnabled(id: String, enabled: Boolean): AppResult<Unit>
    suspend fun deleteRule(id: String): AppResult<Unit>
}

