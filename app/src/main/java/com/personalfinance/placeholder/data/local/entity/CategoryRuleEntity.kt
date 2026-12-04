package com.personalfinance.placeholder.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personalfinance.placeholder.domain.model.TransactionType

@Entity(
    tableName = "category_rules",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["targetCategoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["targetCategoryId"]),
        Index(value = ["isEnabled"]),
        Index(value = ["priority"])
    ]
)
data class CategoryRuleEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val pattern: String,
    val sourcePackage: String?,
    val transactionType: TransactionType?,
    val targetCategoryId: String,
    val priority: Int,
    val isEnabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

