package com.personalfinance.placeholder.data.repository

import androidx.room.withTransaction
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DefaultNotificationSourceSeeder
import com.personalfinance.placeholder.data.local.dao.AccountDao
import com.personalfinance.placeholder.data.local.dao.AccountOwnershipDao
import com.personalfinance.placeholder.data.local.dao.NotificationCandidateDao
import com.personalfinance.placeholder.data.local.dao.NotificationDedupDao
import com.personalfinance.placeholder.data.local.dao.NotificationSourceDao
import com.personalfinance.placeholder.data.local.entity.AccountOwnershipEntity
import com.personalfinance.placeholder.data.local.entity.NotificationDedupEntity
import com.personalfinance.placeholder.data.mapper.toDomain
import com.personalfinance.placeholder.domain.model.AccountOwnershipIdentifier
import com.personalfinance.placeholder.domain.model.CandidateStatus
import com.personalfinance.placeholder.domain.model.NotificationReviewCandidate
import com.personalfinance.placeholder.domain.model.NotificationSourceConfig
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.repository.NotificationRepository
import com.personalfinance.placeholder.domain.repository.TransactionRepository
import com.personalfinance.placeholder.notification.dedup.NotificationDeduplicator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val sourceDao: NotificationSourceDao,
    private val ownershipDao: AccountOwnershipDao,
    private val candidateDao: NotificationCandidateDao,
    private val dedupDao: NotificationDedupDao,
    private val accountDao: AccountDao,
    private val transactionRepository: TransactionRepository,
    private val clock: Clock
) : NotificationRepository {

    override fun observeSources(): Flow<List<NotificationSourceConfig>> =
        sourceDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun ensureDefaultSourcesSeeded() {
        sourceDao.insertAllIgnore(DefaultNotificationSourceSeeder.defaultSources(clock.millis()))
    }

    override suspend fun setSourceEnabled(packageName: String, enabled: Boolean): AppResult<Unit> {
        sourceDao.getByPackage(packageName) ?: return AppResult.Error("Notification source not found.")
        sourceDao.setEnabled(packageName, enabled, clock.millis())
        return AppResult.Success(Unit)
    }

    override suspend fun setSourceDefaultAccount(packageName: String, accountId: String?): AppResult<Unit> {
        sourceDao.getByPackage(packageName) ?: return AppResult.Error("Notification source not found.")
        if (accountId != null && accountDao.getById(accountId) == null) {
            return AppResult.Error("Selected account not found.")
        }
        sourceDao.setDefaultAccount(packageName, accountId, clock.millis())
        return AppResult.Success(Unit)
    }

    override fun observeOwnershipIdentifiers(accountId: String?): Flow<List<AccountOwnershipIdentifier>> =
        ownershipDao.observeByAccount(accountId).map { list -> list.map { it.toDomain() } }

    override suspend fun getAllOwnershipIdentifiers(): List<AccountOwnershipIdentifier> =
        ownershipDao.getAll().map { it.toDomain() }

    override suspend fun upsertOwnershipIdentifier(
        id: String?,
        accountId: String,
        institutionName: String,
        packageName: String?,
        ownerName: String?,
        accountIdentifier: String?,
        maskedIdentifier: String?,
        alias: String?,
        isVerified: Boolean
    ): AppResult<AccountOwnershipIdentifier> {
        val trimmedInstitution = institutionName.trim()
        if (trimmedInstitution.isEmpty()) {
            return AppResult.Error("Institution or app name cannot be empty.")
        }
        val cleanOwner = ownerName?.trim()?.takeIf { it.isNotEmpty() }
        val cleanAccountId = accountIdentifier?.trim()?.takeIf { it.isNotEmpty() }
        val cleanMasked = maskedIdentifier?.trim()?.takeIf { it.isNotEmpty() }
        val cleanAlias = alias?.trim()?.takeIf { it.isNotEmpty() }

        if (cleanOwner == null && cleanAccountId == null && cleanMasked == null && cleanAlias == null) {
            return AppResult.Error("Provide at least one identifier (account number, masked ID, owner name, or alias).")
        }

        return database.withTransaction {
            accountDao.getById(accountId)
                ?: return@withTransaction AppResult.Error("Account not found.")

            val now = clock.millis()
            val entity = if (id == null) {
                AccountOwnershipEntity(
                    id = UUID.randomUUID().toString(),
                    accountId = accountId,
                    institutionName = trimmedInstitution,
                    packageName = packageName?.trim()?.takeIf { it.isNotEmpty() },
                    ownerName = cleanOwner,
                    accountIdentifier = cleanAccountId,
                    maskedIdentifier = cleanMasked,
                    alias = cleanAlias,
                    isVerified = isVerified,
                    createdAt = now,
                    updatedAt = now
                ).also { ownershipDao.insert(it) }
            } else {
                val existing = ownershipDao.getById(id)
                    ?: return@withTransaction AppResult.Error("Ownership identifier not found.")
                existing.copy(
                    accountId = accountId,
                    institutionName = trimmedInstitution,
                    packageName = packageName?.trim()?.takeIf { it.isNotEmpty() },
                    ownerName = cleanOwner,
                    accountIdentifier = cleanAccountId,
                    maskedIdentifier = cleanMasked,
                    alias = cleanAlias,
                    isVerified = isVerified,
                    updatedAt = now
                ).also { ownershipDao.update(it) }
            }
            AppResult.Success(entity.toDomain())
        }
    }

    override suspend fun setOwnershipVerified(id: String, verified: Boolean): AppResult<Unit> {
        ownershipDao.getById(id) ?: return AppResult.Error("Ownership identifier not found.")
        ownershipDao.setVerified(id, verified, clock.millis())
        return AppResult.Success(Unit)
    }

    override suspend fun deleteOwnershipIdentifier(id: String): AppResult<Unit> {
        ownershipDao.getById(id) ?: return AppResult.Error("Ownership identifier not found.")
        ownershipDao.deleteById(id)
        return AppResult.Success(Unit)
    }

    override fun observePendingReviewCandidates(): Flow<List<NotificationReviewCandidate>> =
        candidateDao.observePending().map { list -> list.map { it.toDomain() } }

    override fun observePendingReviewCount(): Flow<Int> = candidateDao.observePendingCount()

    override suspend fun confirmCandidateAsIncomeOrExpense(
        candidateId: String,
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
            return AppResult.Error("Use confirmCandidateAsTransfer for internal transfers.")
        }
        return database.withTransaction {
            val candidate = candidateDao.getById(candidateId)
                ?: return@withTransaction AppResult.Error("Review item not found.")
            if (candidate.status != CandidateStatus.PENDING_REVIEW) {
                return@withTransaction AppResult.Error("Review item has already been resolved.")
            }

            val txResult = transactionRepository.createIncomeOrExpense(
                type = type,
                amount = amount,
                accountId = accountId,
                categoryId = categoryId,
                description = description,
                merchant = merchant,
                occurredAt = occurredAt,
                note = note,
                source = TransactionSource.NOTIFICATION,
                sourcePackage = candidate.sourcePackage,
                sourceFingerprint = candidate.dedupFingerprint
            )

            when (txResult) {
                is AppResult.Error -> txResult
                is AppResult.Success -> {
                    val now = clock.millis()
                    candidateDao.updateResolution(
                        id = candidateId,
                        status = CandidateStatus.CONFIRMED,
                        linkedTransactionId = txResult.data.id,
                        linkedTransferGroupId = null,
                        updatedAt = now
                    )
                    dedupDao.insertIgnore(
                        NotificationDedupEntity(
                            fingerprint = candidate.dedupFingerprint,
                            sourcePackage = candidate.sourcePackage,
                            androidNotificationKey = candidate.androidNotificationKey,
                            referenceNumber = candidate.referenceNumber,
                            amount = amount,
                            transactionOccurredAt = occurredAt,
                            transferPairKey = null,
                            createdAt = now
                        )
                    )
                    txResult
                }
            }
        }
    }

    override suspend fun confirmCandidateAsTransfer(
        candidateId: String,
        fromAccountId: String,
        toAccountId: String,
        amount: Long,
        feeAmount: Long,
        feeCategoryId: String?,
        description: String,
        occurredAt: Long,
        note: String?
    ): AppResult<String> {
        return database.withTransaction {
            val candidate = candidateDao.getById(candidateId)
                ?: return@withTransaction AppResult.Error("Review item not found.")
            if (candidate.status != CandidateStatus.PENDING_REVIEW) {
                return@withTransaction AppResult.Error("Review item has already been resolved.")
            }

            val transferResult = transactionRepository.createTransfer(
                fromAccountId = fromAccountId,
                toAccountId = toAccountId,
                amount = amount,
                feeAmount = feeAmount,
                feeCategoryId = feeCategoryId,
                description = description,
                occurredAt = occurredAt,
                note = note,
                source = TransactionSource.NOTIFICATION,
                sourcePackage = candidate.sourcePackage,
                sourceFingerprint = candidate.dedupFingerprint
            )

            when (transferResult) {
                is AppResult.Error -> transferResult
                is AppResult.Success -> {
                    val now = clock.millis()
                    candidateDao.updateResolution(
                        id = candidateId,
                        status = CandidateStatus.CONFIRMED,
                        linkedTransactionId = null,
                        linkedTransferGroupId = transferResult.data,
                        updatedAt = now
                    )
                    dedupDao.insertIgnore(
                        NotificationDedupEntity(
                            fingerprint = candidate.dedupFingerprint,
                            sourcePackage = candidate.sourcePackage,
                            androidNotificationKey = candidate.androidNotificationKey,
                            referenceNumber = candidate.referenceNumber,
                            amount = amount,
                            transactionOccurredAt = occurredAt,
                            transferPairKey = NotificationDeduplicator.buildTransferPairKey(
                                accountIdA = fromAccountId,
                                accountIdB = toAccountId,
                                amount = amount
                            ),
                            createdAt = now
                        )
                    )
                    transferResult
                }
            }
        }
    }

    override suspend fun ignoreCandidate(candidateId: String): AppResult<Unit> {
        return database.withTransaction {
            val candidate = candidateDao.getById(candidateId)
                ?: return@withTransaction AppResult.Error("Review item not found.")
            if (candidate.status != CandidateStatus.PENDING_REVIEW) {
                return@withTransaction AppResult.Error("Review item has already been resolved.")
            }
            val now = clock.millis()
            candidateDao.updateResolution(
                id = candidateId,
                status = CandidateStatus.IGNORED,
                linkedTransactionId = null,
                linkedTransferGroupId = null,
                updatedAt = now
            )
            dedupDao.insertIgnore(
                NotificationDedupEntity(
                    fingerprint = candidate.dedupFingerprint,
                    sourcePackage = candidate.sourcePackage,
                    androidNotificationKey = candidate.androidNotificationKey,
                    referenceNumber = candidate.referenceNumber,
                    amount = candidate.amount,
                    transactionOccurredAt = candidate.extractedOccurredAt ?: candidate.notificationPostedAt,
                    transferPairKey = null,
                    createdAt = now
                )
            )
            AppResult.Success(Unit)
        }
    }
}

