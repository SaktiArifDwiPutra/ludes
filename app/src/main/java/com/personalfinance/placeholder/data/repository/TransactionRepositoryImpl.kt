package com.personalfinance.placeholder.data.repository

import androidx.room.withTransaction
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.dao.AccountDao
import com.personalfinance.placeholder.data.local.dao.CategoryDao
import com.personalfinance.placeholder.data.local.dao.TransactionDao
import com.personalfinance.placeholder.data.local.entity.TransactionEntity
import com.personalfinance.placeholder.data.mapper.toDomain
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionFilter
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection
import com.personalfinance.placeholder.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val transactionDao: TransactionDao,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val clock: Clock
) : TransactionRepository {

    override fun observeAllTransactions(): Flow<List<Transaction>> =
        transactionDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeFilteredTransactions(filter: TransactionFilter): Flow<List<Transaction>> {
        val trimmedQuery = filter.searchQuery.trim()
        val searchPattern = if (trimmedQuery.isEmpty()) null else "%$trimmedQuery%"
        return transactionDao.observeFiltered(
            searchPattern = searchPattern,
            type = filter.type,
            accountId = filter.accountId,
            categoryId = filter.categoryId,
            source = filter.source,
            startMillis = filter.startEpochMillis,
            endMillis = filter.endEpochMillis,
            onlyNeedsReview = filter.onlyNeedsReview
        ).map { entities -> entities.map { it.toDomain() } }
    }

    override fun observeTransactionsByAccount(accountId: String): Flow<List<Transaction>> =
        transactionDao.observeByAccount(accountId).map { entities -> entities.map { it.toDomain() } }

    override suspend fun getTransactionById(id: String): Transaction? =
        transactionDao.getById(id)?.toDomain()

    override suspend fun getTransactionsByTransferGroup(transferGroupId: String): List<Transaction> =
        transactionDao.getByTransferGroupId(transferGroupId).map { it.toDomain() }

    override suspend fun createIncomeOrExpense(
        type: TransactionType,
        amount: Long,
        accountId: String,
        categoryId: String?,
        description: String,
        merchant: String?,
        occurredAt: Long,
        note: String?,
        source: TransactionSource,
        sourcePackage: String?,
        sourceFingerprint: String?
    ): AppResult<Transaction> {
        if (type == TransactionType.TRANSFER) {
            return AppResult.Error("Use createTransfer for account-to-account transfers.")
        }
        if (amount <= 0L) {
            return AppResult.Error("Amount must be greater than Rp0.")
        }
        val trimmedDescription = description.trim()
        if (trimmedDescription.isEmpty()) {
            return AppResult.Error("Description cannot be empty.")
        }

        return database.withTransaction {
            accountDao.getById(accountId)
                ?: return@withTransaction AppResult.Error("Selected account not found.")
            if (categoryId != null && categoryDao.getById(categoryId) == null) {
                return@withTransaction AppResult.Error("Selected category not found.")
            }

            val now = clock.millis()
            val entity = TransactionEntity(
                id = UUID.randomUUID().toString(),
                type = type,
                amount = amount,
                description = trimmedDescription,
                merchant = merchant?.trim()?.takeIf { it.isNotEmpty() },
                occurredAt = occurredAt,
                accountId = accountId,
                categoryId = categoryId,
                source = source,
                sourcePackage = sourcePackage,
                sourceFingerprint = sourceFingerprint,
                note = note?.trim()?.takeIf { it.isNotEmpty() },
                reviewStatus = ReviewStatus.VERIFIED,
                createdAt = now,
                updatedAt = now,
                transferGroupId = null,
                transferDirection = null,
                linkedPlannedItemId = null
            )
            transactionDao.insert(entity)
            AppResult.Success(entity.toDomain())
        }
    }

    override suspend fun updateIncomeOrExpense(
        id: String,
        type: TransactionType,
        amount: Long,
        accountId: String,
        categoryId: String?,
        description: String,
        merchant: String?,
        occurredAt: Long,
        note: String?
    ): AppResult<Transaction> {
        if (type == TransactionType.TRANSFER) {
            return AppResult.Error("Use updateTransfer to modify transfer entries.")
        }
        if (amount <= 0L) {
            return AppResult.Error("Amount must be greater than Rp0.")
        }
        val trimmedDescription = description.trim()
        if (trimmedDescription.isEmpty()) {
            return AppResult.Error("Description cannot be empty.")
        }

        return database.withTransaction {
            val existing = transactionDao.getById(id)
                ?: return@withTransaction AppResult.Error("Transaction not found.")
            if (existing.type == TransactionType.TRANSFER) {
                return@withTransaction AppResult.Error("Transfer entries must be edited as a transfer.")
            }
            accountDao.getById(accountId)
                ?: return@withTransaction AppResult.Error("Selected account not found.")
            if (categoryId != null && categoryDao.getById(categoryId) == null) {
                return@withTransaction AppResult.Error("Selected category not found.")
            }

            val updated = existing.copy(
                type = type,
                amount = amount,
                accountId = accountId,
                categoryId = categoryId,
                description = trimmedDescription,
                merchant = merchant?.trim()?.takeIf { it.isNotEmpty() },
                occurredAt = occurredAt,
                note = note?.trim()?.takeIf { it.isNotEmpty() },
                updatedAt = clock.millis()
            )
            transactionDao.update(updated)
            AppResult.Success(updated.toDomain())
        }
    }

    override suspend fun createTransfer(
        fromAccountId: String,
        toAccountId: String,
        amount: Long,
        feeAmount: Long,
        feeCategoryId: String?,
        description: String,
        occurredAt: Long,
        note: String?,
        source: TransactionSource,
        sourcePackage: String?,
        sourceFingerprint: String?
    ): AppResult<String> {
        if (amount <= 0L) {
            return AppResult.Error("Transfer amount must be greater than Rp0.")
        }
        if (feeAmount < 0L) {
            return AppResult.Error("Transfer fee cannot be negative.")
        }
        if (fromAccountId == toAccountId) {
            return AppResult.Error("Source and destination accounts must be different.")
        }

        return database.withTransaction {
            val fromAccount = accountDao.getById(fromAccountId)
                ?: return@withTransaction AppResult.Error("Source account not found.")
            val toAccount = accountDao.getById(toAccountId)
                ?: return@withTransaction AppResult.Error("Destination account not found.")
            if (feeAmount > 0L && feeCategoryId != null && categoryDao.getById(feeCategoryId) == null) {
                return@withTransaction AppResult.Error("Selected fee category not found.")
            }

            val now = clock.millis()
            val groupId = UUID.randomUUID().toString()
            val transferLabel = description.trim().ifEmpty {
                "${fromAccount.name} → ${toAccount.name}"
            }
            val cleanedNote = note?.trim()?.takeIf { it.isNotEmpty() }

            val entries = mutableListOf(
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    type = TransactionType.TRANSFER,
                    amount = amount,
                    description = transferLabel,
                    merchant = toAccount.name,
                    occurredAt = occurredAt,
                    accountId = fromAccountId,
                    categoryId = null,
                    source = source,
                    sourcePackage = sourcePackage,
                    sourceFingerprint = sourceFingerprint,
                    note = cleanedNote,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = now,
                    updatedAt = now,
                    transferGroupId = groupId,
                    transferDirection = TransferDirection.OUTGOING,
                    linkedPlannedItemId = null
                ),
                TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    type = TransactionType.TRANSFER,
                    amount = amount,
                    description = transferLabel,
                    merchant = fromAccount.name,
                    occurredAt = occurredAt,
                    accountId = toAccountId,
                    categoryId = null,
                    source = source,
                    sourcePackage = sourcePackage,
                    sourceFingerprint = sourceFingerprint,
                    note = cleanedNote,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = now + 1,
                    updatedAt = now + 1,
                    transferGroupId = groupId,
                    transferDirection = TransferDirection.INCOMING,
                    linkedPlannedItemId = null
                )
            )

            if (feeAmount > 0L) {
                entries += TransactionEntity(
                    id = UUID.randomUUID().toString(),
                    type = TransactionType.EXPENSE,
                    amount = feeAmount,
                    description = "Transfer fee ($transferLabel)",
                    merchant = fromAccount.name,
                    occurredAt = occurredAt,
                    accountId = fromAccountId,
                    categoryId = feeCategoryId,
                    source = source,
                    sourcePackage = sourcePackage,
                    sourceFingerprint = sourceFingerprint,
                    note = cleanedNote,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = now + 2,
                    updatedAt = now + 2,
                    transferGroupId = groupId,
                    transferDirection = null,
                    linkedPlannedItemId = null
                )
            }

            transactionDao.insertAll(entries)
            AppResult.Success(groupId)
        }
    }

    override suspend fun updateTransfer(
        transferGroupId: String,
        fromAccountId: String,
        toAccountId: String,
        amount: Long,
        feeAmount: Long,
        feeCategoryId: String?,
        description: String,
        occurredAt: Long,
        note: String?
    ): AppResult<Unit> {
        if (amount <= 0L) {
            return AppResult.Error("Transfer amount must be greater than Rp0.")
        }
        if (feeAmount < 0L) {
            return AppResult.Error("Transfer fee cannot be negative.")
        }
        if (fromAccountId == toAccountId) {
            return AppResult.Error("Source and destination accounts must be different.")
        }

        return database.withTransaction {
            val groupRows = transactionDao.getByTransferGroupId(transferGroupId)
            val outgoing = groupRows.firstOrNull {
                it.type == TransactionType.TRANSFER && it.transferDirection == TransferDirection.OUTGOING
            }
            val incoming = groupRows.firstOrNull {
                it.type == TransactionType.TRANSFER && it.transferDirection == TransferDirection.INCOMING
            }
            if (outgoing == null || incoming == null) {
                return@withTransaction AppResult.Error("Transfer record is incomplete or not found.")
            }

            val fromAccount = accountDao.getById(fromAccountId)
                ?: return@withTransaction AppResult.Error("Source account not found.")
            val toAccount = accountDao.getById(toAccountId)
                ?: return@withTransaction AppResult.Error("Destination account not found.")
            if (feeAmount > 0L && feeCategoryId != null && categoryDao.getById(feeCategoryId) == null) {
                return@withTransaction AppResult.Error("Selected fee category not found.")
            }

            val now = clock.millis()
            val transferLabel = description.trim().ifEmpty {
                "${fromAccount.name} → ${toAccount.name}"
            }
            val cleanedNote = note?.trim()?.takeIf { it.isNotEmpty() }

            transactionDao.update(
                outgoing.copy(
                    amount = amount,
                    accountId = fromAccountId,
                    description = transferLabel,
                    merchant = toAccount.name,
                    occurredAt = occurredAt,
                    note = cleanedNote,
                    updatedAt = now
                )
            )
            transactionDao.update(
                incoming.copy(
                    amount = amount,
                    accountId = toAccountId,
                    description = transferLabel,
                    merchant = fromAccount.name,
                    occurredAt = occurredAt,
                    note = cleanedNote,
                    updatedAt = now
                )
            )

            val existingFee = groupRows.firstOrNull { it.type == TransactionType.EXPENSE }
            when {
                feeAmount > 0L && existingFee != null -> {
                    transactionDao.update(
                        existingFee.copy(
                            amount = feeAmount,
                            accountId = fromAccountId,
                            categoryId = feeCategoryId,
                            description = "Transfer fee ($transferLabel)",
                            merchant = fromAccount.name,
                            occurredAt = occurredAt,
                            note = cleanedNote,
                            updatedAt = now
                        )
                    )
                }
                feeAmount > 0L && existingFee == null -> {
                    transactionDao.insert(
                        TransactionEntity(
                            id = UUID.randomUUID().toString(),
                            type = TransactionType.EXPENSE,
                            amount = feeAmount,
                            description = "Transfer fee ($transferLabel)",
                            merchant = fromAccount.name,
                            occurredAt = occurredAt,
                            accountId = fromAccountId,
                            categoryId = feeCategoryId,
                            source = TransactionSource.MANUAL,
                            sourcePackage = null,
                            sourceFingerprint = null,
                            note = cleanedNote,
                            reviewStatus = ReviewStatus.VERIFIED,
                            createdAt = now,
                            updatedAt = now,
                            transferGroupId = transferGroupId,
                            transferDirection = null,
                            linkedPlannedItemId = null
                        )
                    )
                }
                feeAmount == 0L && existingFee != null -> {
                    transactionDao.deleteById(existingFee.id)
                }
            }

            AppResult.Success(Unit)
        }
    }

    override suspend fun setReviewStatus(id: String, reviewStatus: ReviewStatus): AppResult<Unit> {
        transactionDao.getById(id) ?: return AppResult.Error("Transaction not found.")
        transactionDao.updateReviewStatus(
            id = id,
            reviewStatus = reviewStatus,
            updatedAt = clock.millis()
        )
        return AppResult.Success(Unit)
    }

    override suspend fun deleteTransaction(id: String): AppResult<Unit> {
        return database.withTransaction {
            val existing = transactionDao.getById(id)
                ?: return@withTransaction AppResult.Error("Transaction not found.")
            val plannedItemDao = database.plannedItemDao()
            val now = clock.millis()
            val groupId = existing.transferGroupId
            if (groupId != null) {
                transactionDao.getByTransferGroupId(groupId).forEach { member ->
                    if (member.linkedPlannedItemId != null) {
                        plannedItemDao.clearLinkedTransaction(member.id, now)
                    }
                }
                transactionDao.deleteByTransferGroupId(groupId)
            } else {
                if (existing.linkedPlannedItemId != null) {
                    plannedItemDao.clearLinkedTransaction(existing.id, now)
                }
                transactionDao.deleteById(id)
            }
            AppResult.Success(Unit)
        }
    }
}
