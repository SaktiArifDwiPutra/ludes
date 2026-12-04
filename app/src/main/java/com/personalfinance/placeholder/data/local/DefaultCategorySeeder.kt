package com.personalfinance.placeholder.data.local

import com.personalfinance.placeholder.data.local.entity.CategoryEntity
import com.personalfinance.placeholder.domain.model.CategoryType
import java.util.UUID

/**
 * Provides the starter categories defined in PROJECT_BRIEF_EN.md Section 5.1.
 * IDs use deterministic UUIDv3 strings so seeding is idempotent across installs and backups.
 */
object DefaultCategorySeeder {

    private fun stableUuid(key: String): String =
        UUID.nameUUIDFromBytes("pfm_default_category:$key".toByteArray(Charsets.UTF_8)).toString()

    fun defaultCategories(): List<CategoryEntity> = listOf(
        // Expenses (15)
        expense("food_drinks", "Food & Drinks", "restaurant", 0xFFE07A5F, 1),
        expense("snacks", "Snacks", "bakery_dining", 0xFFF2CC8F, 2),
        expense("shopping", "Shopping", "shopping_bag", 0xFF81B29A, 3),
        expense("transportation", "Transportation", "directions_car", 0xFF3D405B, 4),
        expense("fuel", "Fuel", "local_gas_station", 0xFF577590, 5),
        expense("internet_mobile", "Internet & Mobile", "wifi", 0xFF277DA1, 6),
        expense("bills", "Bills", "receipt", 0xFF4D908E, 7),
        expense("health", "Health", "medical_services", 0xFFD62828, 8),
        expense("entertainment", "Entertainment", "movie", 0xFF7209B7, 9),
        expense("education", "Education", "school", 0xFF3A86FF, 10),
        expense("vehicle", "Vehicle", "two_wheeler", 0xFF6D597A, 11),
        expense("family", "Family", "family_restroom", 0xFFB56576, 12),
        expense("cigarettes", "Cigarettes", "smoking_rooms", 0xFF8D99AE, 13),
        expense("savings", "Savings", "savings", 0xFF2D6A4F, 14),
        expense("other_expense", "Other", "category", 0xFF6C757D, 15),

        // Income (6)
        income("salary", "Salary", "payments", 0xFF157F4D, 101),
        income("freelance", "Freelance", "work", 0xFF2A9D8F, 102),
        income("bonus", "Bonus", "card_giftcard", 0xFF0F4C5C, 103),
        income("gift", "Gift", "redeem", 0xFF43AA8B, 104),
        income("sales", "Sales", "storefront", 0xFF52B788, 105),
        income("other_income", "Other Income", "attach_money", 0xFF74C69D, 106)
    )

    private fun expense(
        key: String,
        name: String,
        iconKey: String,
        colorHex: Long,
        sortOrder: Int
    ): CategoryEntity = CategoryEntity(
        id = stableUuid(key),
        name = name,
        type = CategoryType.EXPENSE,
        iconKey = iconKey,
        colorHex = colorHex,
        isArchived = false,
        isDefault = true,
        sortOrder = sortOrder
    )

    private fun income(
        key: String,
        name: String,
        iconKey: String,
        colorHex: Long,
        sortOrder: Int
    ): CategoryEntity = CategoryEntity(
        id = stableUuid(key),
        name = name,
        type = CategoryType.INCOME,
        iconKey = iconKey,
        colorHex = colorHex,
        isArchived = false,
        isDefault = true,
        sortOrder = sortOrder
    )
}

