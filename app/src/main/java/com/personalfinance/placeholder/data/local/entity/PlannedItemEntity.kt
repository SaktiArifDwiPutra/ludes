package com.personalfinance.placeholder.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority

@Entity(
    tableName = "planned_items",
    foreignKeys = [
        ForeignKey(
            entity = FinancialPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["planId"]),
        Index(value = ["dueDateMillis"]),
        Index(value = ["kind"]),
        Index(value = ["categoryId"])
    ]
)
data class PlannedItemEntity(
    @PrimaryKey
    val id: String,
    val planId: String,
    val kind: PlannedItemKind,
    val name: String,
    val amount: Long,
    val dueDateMillis: Long,
    val categoryId: String?,
    val sourceOrPayee: String?,
    val priority: PlannedPriority,
    val status: PlannedItemStatus,
    val linkedTransactionId: String?,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long
)

