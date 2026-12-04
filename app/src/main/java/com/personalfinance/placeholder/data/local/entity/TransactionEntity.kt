package com.personalfinance.placeholder.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["occurredAt"]),
        Index(value = ["accountId"]),
        Index(value = ["categoryId"]),
        Index(value = ["type"]),
        Index(value = ["reviewStatus"]),
        Index(value = ["transferGroupId"]),
        Index(value = ["sourceFingerprint"])
    ]
)
data class TransactionEntity(
    @PrimaryKey
    val id: String,
    val type: TransactionType,
    val amount: Long,
    val description: String,
    val merchant: String?,
    val occurredAt: Long,
    val accountId: String,
    val categoryId: String?,
    val source: TransactionSource,
    val sourcePackage: String?,
    val sourceFingerprint: String?,
    val note: String?,
    val reviewStatus: ReviewStatus,
    val createdAt: Long,
    val updatedAt: Long,
    val transferGroupId: String?,
    val transferDirection: TransferDirection?,
    val linkedPlannedItemId: String?
)

