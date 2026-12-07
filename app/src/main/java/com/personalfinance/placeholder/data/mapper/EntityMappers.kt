package com.personalfinance.placeholder.data.mapper

import com.personalfinance.placeholder.data.local.dao.AccountWithComputedBalanceRow
import com.personalfinance.placeholder.data.local.entity.AccountEntity
import com.personalfinance.placeholder.data.local.entity.AccountOwnershipEntity
import com.personalfinance.placeholder.data.local.entity.BalanceAdjustmentEntity
import com.personalfinance.placeholder.data.local.entity.CalculationBlockEntity
import com.personalfinance.placeholder.data.local.entity.CalculationBlockWithLines
import com.personalfinance.placeholder.data.local.entity.CalculationLineEntity
import com.personalfinance.placeholder.data.local.entity.CalculationSheetEntity
import com.personalfinance.placeholder.data.local.entity.CalculationSheetWithBlocks
import com.personalfinance.placeholder.data.local.entity.CategoryEntity
import com.personalfinance.placeholder.data.local.entity.CategoryRuleEntity
import com.personalfinance.placeholder.data.local.entity.FinancialPlanEntity
import com.personalfinance.placeholder.data.local.entity.NotificationCandidateEntity
import com.personalfinance.placeholder.data.local.entity.NotificationSourceEntity
import com.personalfinance.placeholder.data.local.entity.PlannedItemEntity
import com.personalfinance.placeholder.data.local.entity.TransactionEntity
import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.AccountOwnershipIdentifier
import com.personalfinance.placeholder.domain.model.AccountWithBalance
import com.personalfinance.placeholder.domain.model.BalanceAdjustment
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.CategoryRule
import com.personalfinance.placeholder.domain.model.FinancialPlan
import com.personalfinance.placeholder.domain.model.NotificationReviewCandidate
import com.personalfinance.placeholder.domain.model.NotificationSourceConfig
import com.personalfinance.placeholder.domain.model.PlannedItem
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.sheet.CalculationBlock
import com.personalfinance.placeholder.domain.sheet.CalculationLine
import com.personalfinance.placeholder.domain.sheet.CalculationSheet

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

fun encodeCsvCategoryIds(categoryIds: Set<String>): String =
    categoryIds.asSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
        .sorted()
        .joinToString(",")

fun decodeCsvCategoryIds(csv: String): Set<String> =
    if (csv.isBlank()) {
        emptySet()
    } else {
        csv.split(",")
            .asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
    }

fun FinancialPlanEntity.toDomain(): FinancialPlan = FinancialPlan(
    id = id,
    name = name,
    periodYear = periodYear,
    periodMonth = periodMonth,
    startDateMillis = startDateMillis,
    endDateMillis = endDateMillis,
    startingFunds = startingFunds,
    status = status,
    isPrimary = isPrimary,
    parentPlanId = parentPlanId,
    livingBudgetAmount = livingBudgetAmount,
    emergencyReserveAmount = emergencyReserveAmount,
    rolloverEnabled = rolloverEnabled,
    rolloverAmount = rolloverAmount,
    livingBudgetCategoryIds = decodeCsvCategoryIds(livingBudgetCategoryIdsCsv),
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun PlannedItemEntity.toDomain(): PlannedItem = PlannedItem(
    id = id,
    planId = planId,
    kind = kind,
    name = name,
    amount = amount,
    dueDateMillis = dueDateMillis,
    categoryId = categoryId,
    sourceOrPayee = sourceOrPayee,
    priority = priority,
    status = status,
    linkedTransactionId = linkedTransactionId,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun CalculationLineEntity.toDomain(): CalculationLine = CalculationLine(
    id = id,
    blockId = blockId,
    sortOrder = sortOrder,
    rawText = rawText,
    explicitMinAmount = explicitMinAmount,
    explicitMaxAmount = explicitMaxAmount,
    scheduledStartDateMillis = scheduledStartDateMillis,
    scheduledEndDateMillis = scheduledEndDateMillis,
    reminderEnabled = reminderEnabled,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun CalculationLine.toEntity(): CalculationLineEntity = CalculationLineEntity(
    id = id,
    blockId = blockId,
    sortOrder = sortOrder,
    rawText = rawText,
    explicitMinAmount = explicitMinAmount,
    explicitMaxAmount = explicitMaxAmount,
    scheduledStartDateMillis = scheduledStartDateMillis,
    scheduledEndDateMillis = scheduledEndDateMillis,
    reminderEnabled = reminderEnabled,
    createdAt = createdAt,
    updatedAt = updatedAt
)

fun CalculationBlockEntity.toDomain(lines: List<CalculationLine>): CalculationBlock = CalculationBlock(
    id = id,
    sheetId = sheetId,
    sortOrder = sortOrder,
    title = title,
    description = description,
    sourceBlockId = sourceBlockId,
    scheduledStartDateMillis = scheduledStartDateMillis,
    scheduledEndDateMillis = scheduledEndDateMillis,
    reminderEnabled = reminderEnabled,
    createdAt = createdAt,
    updatedAt = updatedAt,
    lines = lines.sortedWith(compareBy<CalculationLine> { it.sortOrder }.thenBy { it.createdAt })
)

fun CalculationBlockWithLines.toDomain(): CalculationBlock =
    block.toDomain(lines.map { it.toDomain() })

fun CalculationSheetWithBlocks.toDomain(): CalculationSheet = CalculationSheet(
    id = sheet.id,
    title = sheet.title,
    description = sheet.description,
    linkedPlanId = sheet.linkedPlanId,
    createdAt = sheet.createdAt,
    updatedAt = sheet.updatedAt,
    blocks = blocks
        .map { it.toDomain() }
        .sortedWith(compareBy<CalculationBlock> { it.sortOrder }.thenBy { it.createdAt })
)

