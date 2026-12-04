package com.personalfinance.placeholder.data.local

import com.personalfinance.placeholder.data.local.entity.CategoryRuleEntity
import com.personalfinance.placeholder.domain.model.TransactionType
import java.util.UUID

/**
 * Starter local auto-categorization rules from PROJECT_BRIEF_EN.md Section 5.2.
 * Uses deterministic UUIDs so seeding is idempotent.
 */
object DefaultCategoryRuleSeeder {

    private fun ruleUuid(key: String): String =
        UUID.nameUUIDFromBytes("pfm_default_rule:$key".toByteArray(Charsets.UTF_8)).toString()

    fun defaultRules(timestampMillis: Long = 0L): List<CategoryRuleEntity> = listOf(
        CategoryRuleEntity(
            id = ruleUuid("ioh"),
            name = "IOH Mobile/Internet",
            pattern = "IOH",
            sourcePackage = null,
            transactionType = TransactionType.EXPENSE,
            targetCategoryId = DefaultCategorySeeder.stableUuid("internet_mobile"),
            priority = 100,
            isEnabled = true,
            createdAt = timestampMillis,
            updatedAt = timestampMillis
        ),
        CategoryRuleEntity(
            id = ruleUuid("pln"),
            name = "PLN Electricity",
            pattern = "PLN",
            sourcePackage = null,
            transactionType = TransactionType.EXPENSE,
            targetCategoryId = DefaultCategorySeeder.stableUuid("bills"),
            priority = 100,
            isEnabled = true,
            createdAt = timestampMillis,
            updatedAt = timestampMillis
        ),
        CategoryRuleEntity(
            id = ruleUuid("alfamart"),
            name = "Alfamart",
            pattern = "Alfamart",
            sourcePackage = null,
            transactionType = TransactionType.EXPENSE,
            targetCategoryId = DefaultCategorySeeder.stableUuid("shopping"),
            priority = 100,
            isEnabled = true,
            createdAt = timestampMillis,
            updatedAt = timestampMillis
        ),
        CategoryRuleEntity(
            id = ruleUuid("grab"),
            name = "Grab",
            pattern = "Grab",
            sourcePackage = null,
            transactionType = TransactionType.EXPENSE,
            targetCategoryId = DefaultCategorySeeder.stableUuid("transportation"),
            priority = 100,
            isEnabled = true,
            createdAt = timestampMillis,
            updatedAt = timestampMillis
        )
    )
}

