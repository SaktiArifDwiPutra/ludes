package com.personalfinance.placeholder.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personalfinance.placeholder.domain.model.CategoryType

@Entity(
    tableName = "categories",
    indices = [
        Index(value = ["type"]),
        Index(value = ["isArchived"])
    ]
)
data class CategoryEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val type: CategoryType,
    val iconKey: String,
    val colorHex: Long,
    val isArchived: Boolean,
    val isDefault: Boolean,
    val sortOrder: Int
)

