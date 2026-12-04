package com.personalfinance.placeholder.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(
    tableName = "calculation_sheets",
    foreignKeys = [
        ForeignKey(
            entity = FinancialPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["linkedPlanId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["linkedPlanId"]),
        Index(value = ["updatedAt"])
    ]
)
data class CalculationSheetEntity(
    @PrimaryKey
    val id: String,
    val title: String,
    val description: String?,
    val linkedPlanId: String?,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "calculation_blocks",
    foreignKeys = [
        ForeignKey(
            entity = CalculationSheetEntity::class,
            parentColumns = ["id"],
            childColumns = ["sheetId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["sheetId", "sortOrder"]),
        Index(value = ["sourceBlockId"]),
        Index(value = ["scheduledStartDateMillis"])
    ]
)
data class CalculationBlockEntity(
    @PrimaryKey
    val id: String,
    val sheetId: String,
    val sortOrder: Int,
    val title: String,
    val description: String?,
    val sourceBlockId: String?,
    val scheduledStartDateMillis: Long?,
    val scheduledEndDateMillis: Long?,
    val reminderEnabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(
    tableName = "calculation_lines",
    foreignKeys = [
        ForeignKey(
            entity = CalculationBlockEntity::class,
            parentColumns = ["id"],
            childColumns = ["blockId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["blockId", "sortOrder"]),
        Index(value = ["scheduledStartDateMillis"])
    ]
)
data class CalculationLineEntity(
    @PrimaryKey
    val id: String,
    val blockId: String,
    val sortOrder: Int,
    val rawText: String,
    val explicitMinAmount: Long?,
    val explicitMaxAmount: Long?,
    val scheduledStartDateMillis: Long?,
    val scheduledEndDateMillis: Long?,
    val reminderEnabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class CalculationBlockWithLines(
    @Embedded val block: CalculationBlockEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "blockId"
    )
    val lines: List<CalculationLineEntity>
)

data class CalculationSheetWithBlocks(
    @Embedded val sheet: CalculationSheetEntity,
    @Relation(
        entity = CalculationBlockEntity::class,
        parentColumn = "id",
        entityColumn = "sheetId"
    )
    val blocks: List<CalculationBlockWithLines>
)

