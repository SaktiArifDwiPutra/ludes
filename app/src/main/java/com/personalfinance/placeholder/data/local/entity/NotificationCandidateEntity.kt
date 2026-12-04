package com.personalfinance.placeholder.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.personalfinance.placeholder.domain.model.CandidateStatus
import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.OwnershipConfidence
import com.personalfinance.placeholder.domain.model.TransactionType

@Entity(
    tableName = "notification_review_candidates",
    indices = [
        Index(value = ["status"]),
        Index(value = ["sourcePackage"]),
        Index(value = ["dedupFingerprint"]),
        Index(value = ["notificationPostedAt"])
    ]
)
data class NotificationCandidateEntity(
    @PrimaryKey
    val id: String,
    val sourcePackage: String,
    val sourceAppLabel: String,
    val classification: NotificationClassification,
    val proposedType: TransactionType?,
    val amount: Long?,
    val currency: String,
    val merchant: String?,
    val description: String,
    val senderLabel: String?,
    val recipientName: String?,
    val destinationInstitution: String?,
    val destinationIdentifier: String?,
    val referenceNumber: String?,
    val suggestedSourceAccountId: String?,
    val suggestedDestinationAccountId: String?,
    val suggestedCategoryId: String?,
    val ownershipConfidence: OwnershipConfidence,
    val ownershipReason: String?,
    val notificationPostedAt: Long,
    val extractedOccurredAt: Long?,
    val dedupFingerprint: String,
    val androidNotificationKey: String?,
    val status: CandidateStatus,
    val linkedTransactionId: String?,
    val linkedTransferGroupId: String?,
    val reviewReason: String,
    val createdAt: Long,
    val updatedAt: Long
)

