package com.personalfinance.placeholder.domain.model

data class CategoryRule(
    val id: String,
    val name: String,
    val pattern: String,
    val sourcePackage: String? = null,
    val transactionType: TransactionType? = null,
    val targetCategoryId: String,
    val priority: Int = 100,
    val isEnabled: Boolean = true,
    val createdAt: Long,
    val updatedAt: Long
)

data class CategoryRuleMatch(
    val ruleId: String,
    val ruleName: String,
    val targetCategoryId: String,
    val priority: Int
)

