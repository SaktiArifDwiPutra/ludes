package com.personalfinance.placeholder.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "balance_adjustments",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["accountId"]),
        Index(value = ["adjustedAt"])
    ]
)
data class BalanceAdjustmentEntity(
    @PrimaryKey
    val id: String,
    val accountId: String,
    val deltaAmount: Long,
    val note: String?,
    val adjustedAt: Long,
    val createdAt: Long
)

