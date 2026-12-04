package com.personalfinance.placeholder.domain.model

enum class CategoryType {
    INCOME,
    EXPENSE
}

data class Category(
    val id: String,
    val name: String,
    val type: CategoryType,
    val iconKey: String,
    val colorHex: Long,
    val isArchived: Boolean = false,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0
)

