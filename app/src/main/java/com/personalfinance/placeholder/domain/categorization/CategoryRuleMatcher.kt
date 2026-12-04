package com.personalfinance.placeholder.domain.categorization

import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.CategoryRule
import com.personalfinance.placeholder.domain.model.CategoryRuleMatch
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure-Kotlin local rule engine that evaluates [CategoryRule] priority and specificity
 * without mutating historical transactions.
 */
@Singleton
class CategoryRuleMatcher @Inject constructor() {

    fun match(
        merchant: String?,
        description: String?,
        sourcePackage: String?,
        transactionType: TransactionType?,
        rules: List<CategoryRule>,
        activeCategories: List<Category>
    ): CategoryRuleMatch? {
        if (transactionType == TransactionType.TRANSFER) return null

        val activeCategoryMap = activeCategories
            .filter { !it.isArchived }
            .associateBy { it.id }

        val haystack = listOfNotNull(
            merchant?.trim()?.takeIf { it.isNotEmpty() },
            description?.trim()?.takeIf { it.isNotEmpty() }
        ).joinToString(" ").lowercase()

        if (haystack.isEmpty()) return null

        val matchingRules = rules.filter { rule ->
            if (!rule.isEnabled) return@filter false
            val targetCategory = activeCategoryMap[rule.targetCategoryId] ?: return@filter false

            // Ensure category type aligns when transactionType is known
            if (transactionType == TransactionType.INCOME && targetCategory.type != CategoryType.INCOME) {
                return@filter false
            }
            if (transactionType == TransactionType.EXPENSE && targetCategory.type != CategoryType.EXPENSE) {
                return@filter false
            }

            if (rule.transactionType != null && transactionType != null && rule.transactionType != transactionType) {
                return@filter false
            }
            if (!rule.sourcePackage.isNullOrBlank() &&
                !rule.sourcePackage.equals(sourcePackage, ignoreCase = true)
            ) {
                return@filter false
            }

            val normalizedPattern = rule.pattern.trim().lowercase()
            normalizedPattern.isNotEmpty() && haystack.contains(normalizedPattern)
        }

        val winner = matchingRules.maxWithOrNull(
            compareBy<CategoryRule>(
                { it.priority },
                { specificityScore(it) },
                { it.pattern.trim().length },
                { -it.createdAt }
            )
        ) ?: return null

        return CategoryRuleMatch(
            ruleId = winner.id,
            ruleName = winner.name,
            targetCategoryId = winner.targetCategoryId,
            priority = winner.priority
        )
    }

    private fun specificityScore(rule: CategoryRule): Int {
        var score = 0
        if (!rule.sourcePackage.isNullOrBlank()) score += 2
        if (rule.transactionType != null) score += 1
        return score
    }
}

