package com.personalfinance.placeholder.data.repository

import androidx.room.withTransaction
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.dao.AccountDao
import com.personalfinance.placeholder.data.local.dao.AccountOwnershipDao
import com.personalfinance.placeholder.data.local.dao.BalanceAdjustmentDao
import com.personalfinance.placeholder.data.local.dao.CalculationSheetDao
import com.personalfinance.placeholder.data.local.dao.CategoryDao
import com.personalfinance.placeholder.data.local.dao.CategoryRuleDao
import com.personalfinance.placeholder.data.local.dao.FinancialPlanDao
import com.personalfinance.placeholder.data.local.dao.NotificationCandidateDao
import com.personalfinance.placeholder.data.local.dao.NotificationDedupDao
import com.personalfinance.placeholder.data.local.dao.NotificationSourceDao
import com.personalfinance.placeholder.data.local.dao.PlannedItemDao
import com.personalfinance.placeholder.data.local.dao.TransactionDao
import com.personalfinance.placeholder.data.local.entity.AccountEntity
import com.personalfinance.placeholder.data.local.entity.AccountOwnershipEntity
import com.personalfinance.placeholder.data.local.entity.BalanceAdjustmentEntity
import com.personalfinance.placeholder.data.local.entity.CalculationBlockEntity
import com.personalfinance.placeholder.data.local.entity.CalculationLineEntity
import com.personalfinance.placeholder.data.local.entity.CalculationSheetEntity
import com.personalfinance.placeholder.data.local.entity.CategoryEntity
import com.personalfinance.placeholder.data.local.entity.CategoryRuleEntity
import com.personalfinance.placeholder.data.local.entity.FinancialPlanEntity
import com.personalfinance.placeholder.data.local.entity.NotificationCandidateEntity
import com.personalfinance.placeholder.data.local.entity.NotificationDedupEntity
import com.personalfinance.placeholder.data.local.entity.NotificationSourceEntity
import com.personalfinance.placeholder.data.local.entity.PlannedItemEntity
import com.personalfinance.placeholder.data.local.entity.TransactionEntity
import com.personalfinance.placeholder.data.mapper.toDomain
import com.personalfinance.placeholder.domain.backup.BackupAccountOwnershipRecord
import com.personalfinance.placeholder.domain.backup.BackupAccountRecord
import com.personalfinance.placeholder.domain.backup.BackupBalanceAdjustmentRecord
import com.personalfinance.placeholder.domain.backup.BackupCalculationBlockRecord
import com.personalfinance.placeholder.domain.backup.BackupCalculationLineRecord
import com.personalfinance.placeholder.domain.backup.BackupCalculationSheetRecord
import com.personalfinance.placeholder.domain.backup.BackupCategoryRecord
import com.personalfinance.placeholder.domain.backup.BackupCategoryRuleRecord
import com.personalfinance.placeholder.domain.backup.BackupFinancialPlanRecord
import com.personalfinance.placeholder.domain.backup.BackupJsonCodec
import com.personalfinance.placeholder.domain.backup.BackupNotificationCandidateRecord
import com.personalfinance.placeholder.domain.backup.BackupNotificationDedupRecord
import com.personalfinance.placeholder.domain.backup.BackupNotificationSourceRecord
import com.personalfinance.placeholder.domain.backup.BackupPayload
import com.personalfinance.placeholder.domain.backup.BackupPlannedItemRecord
import com.personalfinance.placeholder.domain.backup.BackupRestoreMode
import com.personalfinance.placeholder.domain.backup.BackupRestoreResult
import com.personalfinance.placeholder.domain.backup.BackupSettingsRecord
import com.personalfinance.placeholder.domain.backup.BackupTransactionRecord
import com.personalfinance.placeholder.domain.backup.BackupValidationSummary
import com.personalfinance.placeholder.domain.backup.CsvExportResult
import com.personalfinance.placeholder.domain.backup.TransactionCsvExporter
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection
import com.personalfinance.placeholder.domain.repository.BackupRepository
import com.personalfinance.placeholder.notification.NotificationSettingsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackupRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val categoryRuleDao: CategoryRuleDao,
    private val transactionDao: TransactionDao,
    private val balanceAdjustmentDao: BalanceAdjustmentDao,
    private val notificationSourceDao: NotificationSourceDao,
    private val accountOwnershipDao: AccountOwnershipDao,
    private val notificationCandidateDao: NotificationCandidateDao,
    private val notificationDedupDao: NotificationDedupDao,
    private val financialPlanDao: FinancialPlanDao,
    private val plannedItemDao: PlannedItemDao,
    private val calculationSheetDao: CalculationSheetDao,
    private val settingsStore: NotificationSettingsStore,
    private val codec: BackupJsonCodec,
    private val csvExporter: TransactionCsvExporter,
    private val clock: Clock,
    private val zoneId: ZoneId
) : BackupRepository {

    override suspend fun buildBackupSummary(): BackupValidationSummary = withContext(Dispatchers.IO) {
        val payload = database.withTransaction {
            BackupPayload(
                app = BackupPayload.APP_IDENTIFIER,
                backupFormatVersion = BackupPayload.CURRENT_FORMAT_VERSION,
                createdAtIso = Instant.ofEpochMilli(clock.millis()).toString(),
                databaseVersion = AppDatabase.DATABASE_VERSION,
                accounts = accountDao.getAll().map { it.toBackupRecord() },
                categories = categoryDao.getAll().map { it.toBackupRecord() },
                categoryRules = categoryRuleDao.getAll().map { it.toBackupRecord() },
                transactions = transactionDao.getAll().map { it.toBackupRecord() },
                balanceAdjustments = balanceAdjustmentDao.getAll().map { it.toBackupRecord() },
                notificationSources = notificationSourceDao.getAll().map { it.toBackupRecord() },
                accountOwnershipIdentifiers = accountOwnershipDao.getAll().map { it.toBackupRecord() },
                notificationReviewCandidates = notificationCandidateDao.getAll().map { it.toBackupRecord() },
                notificationDedupRecords = notificationDedupDao.getAll().map { it.toBackupRecord() },
                financialPlans = financialPlanDao.getAll().map { it.toBackupRecord() },
                plannedItems = plannedItemDao.getAll().map { it.toBackupRecord() },
                calculationSheets = calculationSheetDao.getAllSheets().map { it.toBackupRecord() },
                calculationBlocks = calculationSheetDao.getAllBlocks().map { it.toBackupRecord() },
                calculationLines = calculationSheetDao.getAllLines().map { it.toBackupRecord() },
                settings = BackupSettingsRecord(
                    notificationDetectionEnabled = settingsStore.isEnabledSync()
                )
            )
        }
        BackupValidationSummary(
            app = payload.app,
            backupFormatVersion = payload.backupFormatVersion,
            createdAtIso = payload.createdAtIso,
            databaseVersion = payload.databaseVersion,
            accountCount = payload.accounts.size,
            categoryCount = payload.categories.size,
            categoryRuleCount = payload.categoryRules.size,
            transactionCount = payload.transactions.size,
            balanceAdjustmentCount = payload.balanceAdjustments.size,
            planCount = payload.financialPlans.size,
            plannedItemCount = payload.plannedItems.size,
            calculationSheetCount = payload.calculationSheets.size,
            calculationBlockCount = payload.calculationBlocks.size,
            calculationLineCount = payload.calculationLines.size,
            notificationSourceCount = payload.notificationSources.size,
            ownershipIdentifierCount = payload.accountOwnershipIdentifiers.size,
            reviewCandidateCount = payload.notificationReviewCandidates.size,
            payload = payload
        )
    }

    override suspend fun exportJsonBackup(outputStream: OutputStream): AppResult<BackupValidationSummary> =
        withContext(Dispatchers.IO) {
            try {
                val summary = buildBackupSummary()
                val encodedBytes = codec.encode(summary.payload).toByteArray(Charsets.UTF_8)
                check(encodedBytes.isNotEmpty()) { "Encoded JSON backup is empty." }
                outputStream.write(encodedBytes)
                outputStream.flush()
                AppResult.Success(summary)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppResult.Error("Failed to export JSON backup: ${t.message ?: "I/O error"}", t)
            }
        }

    override suspend fun exportTransactionsCsv(outputStream: OutputStream): AppResult<CsvExportResult> =
        withContext(Dispatchers.IO) {
            try {
                val (csvContent, rowCount) = database.withTransaction {
                    val transactions = transactionDao.getAll().map { it.toDomain() }
                    val accountsById = accountDao.getAll().map { it.toDomain() }.associateBy { it.id }
                    val categoriesById = categoryDao.getAll().map { it.toDomain() }.associateBy { it.id }
                    csvExporter.export(
                        transactions = transactions,
                        accountsById = accountsById,
                        categoriesById = categoriesById,
                        zoneId = zoneId,
                        includeDismissed = false
                    )
                }
                val bytes = csvContent.toByteArray(Charsets.UTF_8)
                check(bytes.isNotEmpty()) { "Encoded CSV export is empty." }
                outputStream.write(bytes)
                outputStream.flush()
                AppResult.Success(
                    CsvExportResult(
                        rowCount = rowCount,
                        byteCount = bytes.size.toLong()
                    )
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppResult.Error("Failed to export CSV transactions: ${t.message ?: "I/O error"}", t)
            }
        }

    override suspend fun validateBackupJson(inputStream: InputStream): AppResult<BackupValidationSummary> =
        withContext(Dispatchers.IO) {
            try {
                val rawJson = inputStream.bufferedReader(Charsets.UTF_8).readText()
                codec.decodeAndValidate(rawJson)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                AppResult.Error("Could not read backup file: ${t.message ?: "I/O error"}", t)
            }
        }

    override suspend fun restoreBackup(
        summary: BackupValidationSummary,
        mode: BackupRestoreMode
    ): AppResult<BackupRestoreResult> = withContext(Dispatchers.IO) {
        val payload = summary.payload
        if (payload.backupFormatVersion <= 0 || payload.backupFormatVersion > BackupPayload.CURRENT_FORMAT_VERSION) {
            return@withContext AppResult.Error(
                "Unsupported backup format version ${payload.backupFormatVersion}."
            )
        }
        if (payload.databaseVersion <= 0 || payload.databaseVersion > AppDatabase.DATABASE_VERSION) {
            return@withContext AppResult.Error(
                "Backup database version ${payload.databaseVersion} is newer than this app supports (${AppDatabase.DATABASE_VERSION})."
            )
        }

        // Re-run full encode/decode or structural referential check defensively before touching DB.
        when (val rechecked = codec.decodeAndValidate(codec.encode(payload))) {
            is AppResult.Error -> return@withContext rechecked
            is AppResult.Success -> Unit
        }

        try {
            val result = database.withTransaction {
                when (mode) {
                    BackupRestoreMode.FULL_REPLACE -> restoreFullReplace(payload)
                    BackupRestoreMode.MERGE -> restoreMerge(payload)
                }
            }
            if (mode == BackupRestoreMode.FULL_REPLACE) {
                settingsStore.setDetectionEnabled(payload.settings.notificationDetectionEnabled)
            }
            AppResult.Success(result)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            AppResult.Error("Restore failed and was rolled back: ${t.message ?: "Database error"}", t)
        }
    }

    private suspend fun restoreFullReplace(payload: BackupPayload): BackupRestoreResult {
        // Delete children before parents to honor RESTRICT and CASCADE foreign keys cleanly.
        calculationSheetDao.deleteAllLines()
        calculationSheetDao.deleteAllBlocks()
        calculationSheetDao.deleteAllSheets()
        plannedItemDao.deleteAll()
        financialPlanDao.deleteAll()
        notificationDedupDao.deleteAll()
        notificationCandidateDao.deleteAll()
        accountOwnershipDao.deleteAll()
        notificationSourceDao.deleteAll()
        balanceAdjustmentDao.deleteAll()
        transactionDao.deleteAll()
        categoryRuleDao.deleteAll()
        categoryDao.deleteAll()
        accountDao.deleteAll()

        // Insert parents before children.
        accountDao.insertAll(payload.accounts.map { it.toEntity() })
        categoryDao.insertAllIgnore(payload.categories.map { it.toEntity() })
        categoryRuleDao.insertAllIgnore(payload.categoryRules.map { it.toEntity() })
        financialPlanDao.insertAllIgnore(payload.financialPlans.map { it.toEntity() })
        plannedItemDao.insertAll(payload.plannedItems.map { it.toEntity() })
        transactionDao.insertAll(payload.transactions.map { it.toEntity() })
        balanceAdjustmentDao.insertAllIgnore(payload.balanceAdjustments.map { it.toEntity() })
        notificationSourceDao.insertAllIgnore(payload.notificationSources.map { it.toEntity() })
        accountOwnershipDao.insertAllIgnore(payload.accountOwnershipIdentifiers.map { it.toEntity() })
        notificationCandidateDao.insertAllIgnore(payload.notificationReviewCandidates.map { it.toEntity() })
        notificationDedupDao.insertAllIgnore(payload.notificationDedupRecords.map { it.toEntity() })
        calculationSheetDao.insertSheetsIgnore(payload.calculationSheets.map { it.toEntity() })
        calculationSheetDao.insertBlocksIgnore(payload.calculationBlocks.map { it.toEntity() })
        calculationSheetDao.insertLinesIgnore(payload.calculationLines.map { it.toEntity() })

        return BackupRestoreResult(
            mode = BackupRestoreMode.FULL_REPLACE,
            accountsImported = payload.accounts.size,
            categoriesImported = payload.categories.size,
            transactionsImported = payload.transactions.size,
            transactionsSkippedDuplicateOrExisting = 0,
            plansImported = payload.financialPlans.size,
            plannedItemsImported = payload.plannedItems.size,
            calculationSheetsImported = payload.calculationSheets.size,
            categoryRulesImported = payload.categoryRules.size
        )
    }

    private suspend fun restoreMerge(payload: BackupPayload): BackupRestoreResult {
        val existingAccounts = accountDao.getAll()
        val existingAccountIds = existingAccounts.map { it.id }.toHashSet()
        val accountsToInsert = payload.accounts.filter { it.id !in existingAccountIds }
        val validAccountIds = existingAccountIds + accountsToInsert.map { it.id }

        val existingCategories = categoryDao.getAll()
        val existingCategoryIds = existingCategories.map { it.id }.toHashSet()
        val categoriesToInsert = payload.categories.filter { it.id !in existingCategoryIds }
        val validCategoryIds = existingCategoryIds + categoriesToInsert.map { it.id }

        val existingRuleIds = categoryRuleDao.getAll().map { it.id }.toHashSet()
        val rulesToInsert = payload.categoryRules.filter {
            it.id !in existingRuleIds && it.targetCategoryId in validCategoryIds
        }

        val existingPlanIds = financialPlanDao.getAll().map { it.id }.toHashSet()
        val hasExistingPrimaryPlan = financialPlanDao.getAll().any { it.isPrimary }
        var assignedNewPrimary = false
        val plansToInsert = payload.financialPlans
            .filter { it.id !in existingPlanIds }
            .map { plan ->
                val keepPrimary = if (hasExistingPrimaryPlan || assignedNewPrimary) {
                    false
                } else {
                    if (plan.isPrimary) assignedNewPrimary = true
                    plan.isPrimary
                }
                plan.copy(isPrimary = keepPrimary)
            }
        val validPlanIds = existingPlanIds + plansToInsert.map { it.id }

        val existingPlannedItemIds = plannedItemDao.getAll().map { it.id }.toHashSet()
        val plannedItemsToInsert = payload.plannedItems
            .filter { it.id !in existingPlannedItemIds && it.planId in validPlanIds }
            .map { item ->
                if (item.categoryId != null && item.categoryId !in validCategoryIds) {
                    item.copy(categoryId = null)
                } else {
                    item
                }
            }

        val validPlannedItemIds = existingPlannedItemIds + plannedItemsToInsert.map { it.id }

        val existingTransactions = transactionDao.getAll()
        val existingTxIds = existingTransactions.map { it.id }.toHashSet()
        val existingFingerprints = existingTransactions
            .mapNotNull { it.sourceFingerprint?.takeIf(String::isNotBlank) }
            .toHashSet()
        val existingTransferGroups = existingTransactions
            .mapNotNull { it.transferGroupId?.takeIf(String::isNotBlank) }
            .toHashSet()
        val existingMergeKeys = existingTransactions.mapTo(HashSet()) { it.toMergeKey() }

        // Only compare against transactions that already existed BEFORE this restore began,
        // so sibling rows in the same backup (e.g., OUTGOING + INCOMING + fee EXPENSE sharing
        // transferGroupId and/or sourceFingerprint) are never treated as intra-batch duplicates.
        fun conflictsWithExistingDb(tx: BackupTransactionRecord): Boolean {
            if (tx.id in existingTxIds) return true
            if (tx.accountId !in validAccountIds) return true
            val fp = tx.sourceFingerprint?.takeIf(String::isNotBlank)
            if (fp != null && fp in existingFingerprints) return true
            if (tx.transferGroupId != null && tx.transferGroupId in existingTransferGroups) return true
            return tx.toMergeKey() in existingMergeKeys
        }

        val blockedTransferGroups = payload.transactions
            .filter { !it.transferGroupId.isNullOrBlank() && conflictsWithExistingDb(it) }
            .mapNotNull { it.transferGroupId?.takeIf(String::isNotBlank) }
            .toHashSet()

        val acceptedTxIds = HashSet<String>()
        val transactionsToInsert = mutableListOf<BackupTransactionRecord>()
        var skippedTxCount = 0
        for (tx in payload.transactions) {
            val groupId = tx.transferGroupId?.takeIf(String::isNotBlank)
            val isBlockedGroup = groupId != null && groupId in blockedTransferGroups
            if (isBlockedGroup || tx.id in acceptedTxIds || conflictsWithExistingDb(tx)) {
                skippedTxCount++
                continue
            }
            val safeCategoryId = tx.categoryId?.takeIf { it in validCategoryIds }
            val safePlannedItemId = tx.linkedPlannedItemId?.takeIf { it in validPlannedItemIds }
            val adjusted = if (safeCategoryId != tx.categoryId || safePlannedItemId != tx.linkedPlannedItemId) {
                tx.copy(
                    categoryId = safeCategoryId,
                    linkedPlannedItemId = safePlannedItemId
                )
            } else {
                tx
            }
            transactionsToInsert.add(adjusted)
            acceptedTxIds.add(adjusted.id)
        }

        val existingAdjustmentIds = balanceAdjustmentDao.getAll().map { it.id }.toHashSet()
        val adjustmentsToInsert = payload.balanceAdjustments.filter {
            it.id !in existingAdjustmentIds && it.accountId in validAccountIds
        }

        val existingSourcePkgs = notificationSourceDao.getAll().map { it.packageName }.toHashSet()
        val sourcesToInsert = payload.notificationSources
            .filter { it.packageName !in existingSourcePkgs }
            .map { source ->
                if (source.defaultAccountId != null && source.defaultAccountId !in validAccountIds) {
                    source.copy(defaultAccountId = null)
                } else {
                    source
                }
            }

        val existingOwnershipIds = accountOwnershipDao.getAll().map { it.id }.toHashSet()
        val ownershipsToInsert = payload.accountOwnershipIdentifiers.filter {
            it.id !in existingOwnershipIds && it.accountId in validAccountIds
        }

        val existingCandidateIds = notificationCandidateDao.getAll().map { it.id }.toHashSet()
        val candidatesToInsert = payload.notificationReviewCandidates.filter {
            it.id !in existingCandidateIds
        }

        val existingDedupFingerprints = notificationDedupDao.getAll().map { it.fingerprint }.toHashSet()
        val dedupsToInsert = payload.notificationDedupRecords.filter {
            it.fingerprint !in existingDedupFingerprints
        }

        val existingSheetIds = calculationSheetDao.getAllSheets().map { it.id }.toHashSet()
        val sheetsToInsert = payload.calculationSheets
            .filter { it.id !in existingSheetIds }
            .map { sheet ->
                if (sheet.linkedPlanId != null && sheet.linkedPlanId !in validPlanIds) {
                    sheet.copy(linkedPlanId = null)
                } else {
                    sheet
                }
            }
        val validSheetIds = existingSheetIds + sheetsToInsert.map { it.id }

        val existingBlockIds = calculationSheetDao.getAllBlocks().map { it.id }.toHashSet()
        val blocksToInsert = payload.calculationBlocks.filter {
            it.id !in existingBlockIds && it.sheetId in validSheetIds
        }
        val validBlockIds = existingBlockIds + blocksToInsert.map { it.id }

        val existingLineIds = calculationSheetDao.getAllLines().map { it.id }.toHashSet()
        val linesToInsert = payload.calculationLines.filter {
            it.id !in existingLineIds && it.blockId in validBlockIds
        }

        if (accountsToInsert.isNotEmpty()) accountDao.insertAllIgnore(accountsToInsert.map { it.toEntity() })
        if (categoriesToInsert.isNotEmpty()) categoryDao.insertAllIgnore(categoriesToInsert.map { it.toEntity() })
        if (rulesToInsert.isNotEmpty()) categoryRuleDao.insertAllIgnore(rulesToInsert.map { it.toEntity() })
        if (plansToInsert.isNotEmpty()) financialPlanDao.insertAllIgnore(plansToInsert.map { it.toEntity() })
        if (plannedItemsToInsert.isNotEmpty()) plannedItemDao.insertAllIgnore(plannedItemsToInsert.map { it.toEntity() })
        if (transactionsToInsert.isNotEmpty()) transactionDao.insertAllIgnore(transactionsToInsert.map { it.toEntity() })
        if (adjustmentsToInsert.isNotEmpty()) balanceAdjustmentDao.insertAllIgnore(adjustmentsToInsert.map { it.toEntity() })
        if (sourcesToInsert.isNotEmpty()) notificationSourceDao.insertAllIgnore(sourcesToInsert.map { it.toEntity() })
        if (ownershipsToInsert.isNotEmpty()) accountOwnershipDao.insertAllIgnore(ownershipsToInsert.map { it.toEntity() })
        if (candidatesToInsert.isNotEmpty()) notificationCandidateDao.insertAllIgnore(candidatesToInsert.map { it.toEntity() })
        if (dedupsToInsert.isNotEmpty()) notificationDedupDao.insertAllIgnore(dedupsToInsert.map { it.toEntity() })
        if (sheetsToInsert.isNotEmpty()) calculationSheetDao.insertSheetsIgnore(sheetsToInsert.map { it.toEntity() })
        if (blocksToInsert.isNotEmpty()) calculationSheetDao.insertBlocksIgnore(blocksToInsert.map { it.toEntity() })
        if (linesToInsert.isNotEmpty()) calculationSheetDao.insertLinesIgnore(linesToInsert.map { it.toEntity() })

        return BackupRestoreResult(
            mode = BackupRestoreMode.MERGE,
            accountsImported = accountsToInsert.size,
            categoriesImported = categoriesToInsert.size,
            transactionsImported = transactionsToInsert.size,
            transactionsSkippedDuplicateOrExisting = skippedTxCount,
            plansImported = plansToInsert.size,
            plannedItemsImported = plannedItemsToInsert.size,
            calculationSheetsImported = sheetsToInsert.size,
            categoryRulesImported = rulesToInsert.size
        )
    }

    private data class TxMergeKey(
        val type: TransactionType,
        val amount: Long,
        val accountId: String,
        val occurredAt: Long,
        val normalizedDesc: String,
        val transferDirection: TransferDirection?
    )

    private fun TransactionEntity.toMergeKey() = TxMergeKey(
        type = type,
        amount = amount,
        accountId = accountId,
        occurredAt = occurredAt,
        normalizedDesc = description.trim().lowercase(),
        transferDirection = transferDirection
    )

    private fun BackupTransactionRecord.toMergeKey() = TxMergeKey(
        type = type,
        amount = amount,
        accountId = accountId,
        occurredAt = occurredAt,
        normalizedDesc = description.trim().lowercase(),
        transferDirection = transferDirection
    )
}

private fun AccountEntity.toBackupRecord() = BackupAccountRecord(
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

private fun BackupAccountRecord.toEntity() = AccountEntity(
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

private fun CategoryEntity.toBackupRecord() = BackupCategoryRecord(
    id = id,
    name = name,
    type = type,
    iconKey = iconKey,
    colorHex = colorHex,
    isArchived = isArchived,
    isDefault = isDefault,
    sortOrder = sortOrder
)

private fun BackupCategoryRecord.toEntity() = CategoryEntity(
    id = id,
    name = name,
    type = type,
    iconKey = iconKey,
    colorHex = colorHex,
    isArchived = isArchived,
    isDefault = isDefault,
    sortOrder = sortOrder
)

private fun CategoryRuleEntity.toBackupRecord() = BackupCategoryRuleRecord(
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

private fun BackupCategoryRuleRecord.toEntity() = CategoryRuleEntity(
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

private fun TransactionEntity.toBackupRecord() = BackupTransactionRecord(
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

private fun BackupTransactionRecord.toEntity() = TransactionEntity(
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

private fun BalanceAdjustmentEntity.toBackupRecord() = BackupBalanceAdjustmentRecord(
    id = id,
    accountId = accountId,
    deltaAmount = deltaAmount,
    note = note,
    adjustedAt = adjustedAt,
    createdAt = createdAt
)

private fun BackupBalanceAdjustmentRecord.toEntity() = BalanceAdjustmentEntity(
    id = id,
    accountId = accountId,
    deltaAmount = deltaAmount,
    note = note,
    adjustedAt = adjustedAt,
    createdAt = createdAt
)

private fun NotificationSourceEntity.toBackupRecord() = BackupNotificationSourceRecord(
    packageName = packageName,
    displayName = displayName,
    institutionName = institutionName,
    isEnabled = isEnabled,
    isFormatVerified = isFormatVerified,
    defaultAccountId = defaultAccountId,
    updatedAt = updatedAt
)

private fun BackupNotificationSourceRecord.toEntity() = NotificationSourceEntity(
    packageName = packageName,
    displayName = displayName,
    institutionName = institutionName,
    isEnabled = isEnabled,
    isFormatVerified = isFormatVerified,
    defaultAccountId = defaultAccountId,
    updatedAt = updatedAt
)

private fun AccountOwnershipEntity.toBackupRecord() = BackupAccountOwnershipRecord(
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

private fun BackupAccountOwnershipRecord.toEntity() = AccountOwnershipEntity(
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

private fun NotificationCandidateEntity.toBackupRecord() = BackupNotificationCandidateRecord(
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

private fun BackupNotificationCandidateRecord.toEntity() = NotificationCandidateEntity(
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

private fun NotificationDedupEntity.toBackupRecord() = BackupNotificationDedupRecord(
    fingerprint = fingerprint,
    sourcePackage = sourcePackage,
    androidNotificationKey = androidNotificationKey,
    referenceNumber = referenceNumber,
    amount = amount,
    transactionOccurredAt = transactionOccurredAt,
    transferPairKey = transferPairKey,
    createdAt = createdAt
)

private fun BackupNotificationDedupRecord.toEntity() = NotificationDedupEntity(
    fingerprint = fingerprint,
    sourcePackage = sourcePackage,
    androidNotificationKey = androidNotificationKey,
    referenceNumber = referenceNumber,
    amount = amount,
    transactionOccurredAt = transactionOccurredAt,
    transferPairKey = transferPairKey,
    createdAt = createdAt
)

private fun FinancialPlanEntity.toBackupRecord() = BackupFinancialPlanRecord(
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
    livingBudgetCategoryIdsCsv = livingBudgetCategoryIdsCsv,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun BackupFinancialPlanRecord.toEntity() = FinancialPlanEntity(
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
    livingBudgetCategoryIdsCsv = livingBudgetCategoryIdsCsv,
    note = note,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun PlannedItemEntity.toBackupRecord() = BackupPlannedItemRecord(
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

private fun BackupPlannedItemRecord.toEntity() = PlannedItemEntity(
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

private fun CalculationSheetEntity.toBackupRecord() = BackupCalculationSheetRecord(
    id = id,
    title = title,
    description = description,
    linkedPlanId = linkedPlanId,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun BackupCalculationSheetRecord.toEntity() = CalculationSheetEntity(
    id = id,
    title = title,
    description = description,
    linkedPlanId = linkedPlanId,
    createdAt = createdAt,
    updatedAt = updatedAt
)

private fun CalculationBlockEntity.toBackupRecord() = BackupCalculationBlockRecord(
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
    updatedAt = updatedAt
)

private fun BackupCalculationBlockRecord.toEntity() = CalculationBlockEntity(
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
    updatedAt = updatedAt
)

private fun CalculationLineEntity.toBackupRecord() = BackupCalculationLineRecord(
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

private fun BackupCalculationLineRecord.toEntity() = CalculationLineEntity(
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
