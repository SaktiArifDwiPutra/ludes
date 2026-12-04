package com.personalfinance.placeholder.domain.model

enum class NotificationClassification {
    SUCCESSFUL,
    FAILED,
    PENDING,
    BALANCE,
    PROMOTION,
    UNKNOWN
}

enum class OwnershipConfidence {
    HIGH,
    MEDIUM,
    LOW
}

enum class CandidateStatus {
    PENDING_REVIEW,
    CONFIRMED,
    IGNORED,
    DUPLICATE_SKIPPED
}

data class NotificationSourceConfig(
    val packageName: String,
    val displayName: String,
    val institutionName: String,
    val isEnabled: Boolean,
    val isFormatVerified: Boolean,
    val defaultAccountId: String?,
    val updatedAt: Long
)

data class AccountOwnershipIdentifier(
    val id: String,
    val accountId: String,
    val institutionName: String,
    val packageName: String? = null,
    val ownerName: String? = null,
    val accountIdentifier: String? = null,
    val maskedIdentifier: String? = null,
    val alias: String? = null,
    val isVerified: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
)

data class OwnershipMatchResult(
    val confidence: OwnershipConfidence,
    val matchedAccountId: String? = null,
    val matchedIdentifierId: String? = null,
    val reason: String
)

data class NotificationReviewCandidate(
    val id: String,
    val sourcePackage: String,
    val sourceAppLabel: String,
    val classification: NotificationClassification,
    val proposedType: TransactionType?,
    val amount: Long?,
    val currency: String = "IDR",
    val merchant: String?,
    val description: String,
    val senderLabel: String?,
    val recipientName: String?,
    val destinationInstitution: String?,
    val destinationIdentifier: String?,
    val referenceNumber: String?,
    val suggestedSourceAccountId: String?,
    val suggestedDestinationAccountId: String?,
    val suggestedCategoryId: String? = null,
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

