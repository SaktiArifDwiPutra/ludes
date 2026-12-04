package com.personalfinance.placeholder.data.mapper

import com.personalfinance.placeholder.data.local.dao.AccountWithComputedBalanceRow
import com.personalfinance.placeholder.data.local.entity.AccountEntity
import com.personalfinance.placeholder.data.local.entity.BalanceAdjustmentEntity
import com.personalfinance.placeholder.data.local.entity.CategoryEntity
import com.personalfinance.placeholder.data.local.entity.TransactionEntity
import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.AccountWithBalance
import com.personalfinance.placeholder.domain.model.BalanceAdjustment
import com.personalfinance.placeholder.domain.model.Category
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

