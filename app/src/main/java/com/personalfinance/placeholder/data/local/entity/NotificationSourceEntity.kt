package com.personalfinance.placeholder.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "notification_sources",
    foreignKeys = [
        ForeignKey(
            entity = AccountEntity::class,
            parentColumns = ["id"],
            childColumns = ["defaultAccountId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["isEnabled"]),
        Index(value = ["defaultAccountId"])
    ]
)
data class NotificationSourceEntity(
    @PrimaryKey
    val packageName: String,
    val displayName: String,
    val institutionName: String,
    val isEnabled: Boolean,
    val isFormatVerified: Boolean,
    val defaultAccountId: String?,
    val updatedAt: Long
)

