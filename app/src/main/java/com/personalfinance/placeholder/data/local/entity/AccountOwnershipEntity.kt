package com.personalfinance.placeholder.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "account_ownership_identifiers",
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
        Index(value = ["institutionName"]),
        Index(value = ["packageName"])
    ]
)
data class AccountOwnershipEntity(
    @PrimaryKey
    val id: String,
    val accountId: String,
    val institutionName: String,
    val packageName: String?,
    val ownerName: String?,
    val accountIdentifier: String?,
    val maskedIdentifier: String?,
    val alias: String?,
    val isVerified: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

