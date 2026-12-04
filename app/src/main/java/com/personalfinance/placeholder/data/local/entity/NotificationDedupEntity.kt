package com.personalfinance.placeholder.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "notification_dedup_records",
    indices = [
        Index(value = ["androidNotificationKey"]),
        Index(value = ["sourcePackage", "referenceNumber"]),
        Index(value = ["transferPairKey"]),
        Index(value = ["transactionOccurredAt"])
    ]
)
data class NotificationDedupEntity(
    @PrimaryKey
    val fingerprint: String,
    val sourcePackage: String,
    val androidNotificationKey: String?,
    val referenceNumber: String?,
    val amount: Long?,
    val transactionOccurredAt: Long,
    val transferPairKey: String?,
    val createdAt: Long
)

