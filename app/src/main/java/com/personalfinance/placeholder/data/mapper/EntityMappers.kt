package com.personalfinance.placeholder.data.mapper

import com.personalfinance.placeholder.data.local.dao.AccountWithComputedBalanceRow
import com.personalfinance.placeholder.data.local.entity.AccountEntity
import com.personalfinance.placeholder.data.local.entity.AccountOwnershipEntity
import com.personalfinance.placeholder.data.local.entity.BalanceAdjustmentEntity
import com.personalfinance.placeholder.data.local.entity.CategoryEntity
import com.personalfinance.placeholder.data.local.entity.CategoryRuleEntity
import com.personalfinance.placeholder.data.local.entity.NotificationCandidateEntity
import com.personalfinance.placeholder.data.local.entity.NotificationSourceEntity
import com.personalfinance.placeholder.data.local.entity.TransactionEntity
import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.AccountOwnershipIdentifier
import com.personalfinance.placeholder.domain.model.AccountWithBalance
import com.personalfinance.placeholder.domain.model.BalanceAdjustment
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.CategoryRule
import com.personalfinance.placeholder.domain.model.NotificationReviewCandidate
import com.personalfinance.placeholder.domain.model.NotificationSourceConfig
import com.personalfinance.placeholder.domain.model.Transaction

fun AccountEntity.toDomain(): Account = Account(
    id = id,
    name = name,
    type = type,
    openingBalance = openingBalance,
    openingBalanceDate = openingBalanceDate,
    currency = currency,
    isArchived = isArchived,
    balanceMode = balanceMode,
    manualBalance = manualBalance,
    lastConfirmedAt = lastConfirmedAt,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun AccountWithComputedBalanceRow.toDomain(): AccountWithBalance = AccountWithBalance(
    account = account.toDomain(),
    computedBalance = computedBalance
)

fun BalanceAdjustmentEntity.toDomain(): BalanceAdjustment = BalanceAdjustment(
    id = id,
    accountId = accountId,
    deltaAmount = deltaAmount,
    note = note,
    adjustedAt = adjustedAt,
    createdAt = createdAt
)

fun CategoryEntity.toDomain(): Category = Category(
    id = id,
    name = name,
    type = type,
    iconKey = iconKey,
    colorHex = colorHex,
    isArchived = isArchived,
    isDefault = isDefault,
    sortOrder = sortOrder
)

fun TransactionEntity.toDomain(): Transaction = Transaction(
    id = id,
    type = type,
    amount = amount,
    description = description,
    merchant = merchant,
    occurredAt = occurredAt,
    accountId = accountId,
    categoryId = categoryId,
    source = source,
    sourcePackage = sourcePackage,
    sourceFingerprint = sourceFingerprint,
    note = note,
    reviewStatus = reviewStatus,
    createdAt = createdAt,
    updatedAt = updatedAt,
    transferGroupId = transferGroupId,
    transferDirection = transferDirection,
    linkedPlannedItemId = linkedPlannedItemId
)

fun NotificationSourceEntity.toDomain(): NotificationSourceConfig = NotificationSourceConfig(
    packageName = packageName,
    displayName = displayName,
    institutionName = institutionName,
    isEnabled = isEnabled,
    isFormatVerified = isFormatVerified,
    defaultAccountId = defaultAccountId,
    updatedAt = updatedAt
)

fun AccountOwnershipEntity.toDomain(): AccountOwnershipIdentifier = AccountOwnershipIdentifier(
    id = id,
    accountId = accountId,
    institutionName = institutionName,
    packageName = packageName,
    ownerName = ownerName,
    accountIdentifier = accountIdentifier,
    maskedIdentifier = maskedIdentifier,
    alias = alias,
    isVerified = isVerified,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun NotificationCandidateEntity.toDomain(): NotificationReviewCandidate = NotificationReviewCandidate(
    id = id,
    sourcePackage = sourcePackage,
    sourceAppLabel = sourceAppLabel,
    classification = classification,
    proposedType = proposedType,
    amount = amount,
    currency = currency,
    merchant = merchant,
    description = description,
    senderLabel = senderLabel,
    recipientName = recipientName,
    destinationInstitution = destinationInstitution,
    destinationIdentifier = destinationIdentifier,
    referenceNumber = referenceNumber,
    suggestedSourceAccountId = suggestedSourceAccountId,
    suggestedDestinationAccountId = suggestedDestinationAccountId,
    suggestedCategoryId = suggestedCategoryId,
    ownershipConfidence = ownershipConfidence,
    ownershipReason = ownershipReason,
    notificationPostedAt = notificationPostedAt,
    extractedOccurredAt = extractedOccurredAt,
    dedupFingerprint = dedupFingerprint,
    androidNotificationKey = androidNotificationKey,
    status = status,
    linkedTransactionId = linkedTransactionId,
    linkedTransferGroupId = linkedTransferGroupId,
    reviewReason = reviewReason,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun CategoryRuleEntity.toDomain(): CategoryRule = CategoryRule(
    id = id,
    name = name,
    pattern = pattern,
    sourcePackage = sourcePackage,
    transactionType = transactionType,
    targetCategoryId = targetCategoryId,
    priority = priority,
    isEnabled = isEnabled,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun Transaction.toEntity(): TransactionEntity = TransactionEntity(
    id = id,
    type = type,
    amount = amount,
    description = description,
    merchant = merchant,
    occurredAt = occurredAt,
    accountId = accountId,
    categoryId = categoryId,
    source = source,
    sourcePackage = sourcePackage,
    sourceFingerprint = sourceFingerprint,
    note = note,
    reviewStatus = reviewStatus,
    createdAt = createdAt,
    updatedAt = updatedAt,
    transferGroupId = transferGroupId,
    transferDirection = transferDirection,
    linkedPlannedItemId = linkedPlannedItemId
)

