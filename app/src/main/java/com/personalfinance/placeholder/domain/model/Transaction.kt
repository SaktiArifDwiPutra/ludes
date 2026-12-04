package com.personalfinance.placeholder.domain.model

enum class TransactionType {
    INCOME,
    EXPENSE,
    TRANSFER
}

enum class TransferDirection {
    OUTGOING,
    INCOMING
}

enum class TransactionSource {
    MANUAL,
    NOTIFICATION,
    IMPORT
}

enum class ReviewStatus {
    VERIFIED,
    NEEDS_REVIEW,
    DISMISSED
}

/**
 * Core actual transaction domain model.
 * Monetary [amount] is always strictly positive whole IDR minor units ([Long]).
 */
data class Transaction(
    val id: String,
    val type: TransactionType,
    val amount: Long,
    val description: String,
    val merchant: String? = null,
    val occurredAt: Long,
    val accountId: String,
    val categoryId: String? = null,
    val source: TransactionSource = TransactionSource.MANUAL,
    val sourcePackage: String? = null,
    val sourceFingerprint: String? = null,
    val note: String? = null,
    val reviewStatus: ReviewStatus = ReviewStatus.VERIFIED,
    val createdAt: Long,
    val updatedAt: Long,
    val transferGroupId: String? = null,
    val transferDirection: TransferDirection? = null,
    val linkedPlannedItemId: String? = null
) {
    init {
        require(amount > 0L) { "Transaction amount must be positive, got $amount" }
        if (type == TransactionType.TRANSFER) {
            require(transferGroupId != null && transferDirection != null) {
                "Transfer transactions require transferGroupId and transferDirection"
            }
        } else {
            require(transferDirection == null) {
                "Non-transfer transactions must not set transferDirection"
            }
        }
    }
}

