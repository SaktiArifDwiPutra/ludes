package com.personalfinance.placeholder.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode

@Entity(
    tableName = "accounts",
    indices = [
        Index(value = ["type"]),
        Index(value = ["isArchived"])
    ]
)
data class AccountEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val type: AccountType,
    val openingBalance: Long,
    val openingBalanceDate: Long,
    val currency: String,
    val isArchived: Boolean,
    val balanceMode: BalanceMode,
    val manualBalance: Long?,
    val lastConfirmedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long
)

