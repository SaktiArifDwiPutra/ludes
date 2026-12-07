package com.personalfinance.placeholder.domain.backup

import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.CandidateStatus
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.OwnershipConfidence
import com.personalfinance.placeholder.domain.model.PlanStatus
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection

enum class BackupRestoreMode {
    FULL_REPLACE,
    MERGE
}

data class BackupAccountRecord(
    val id: String,
    val name: String,
    val type: AccountType,
    val openingBalance: Long,
    val openingBalanceDate: Long,
    val currency: String,
    val isArchived: Boolean,
    val balanceMode: BalanceMode,
    val manualBalance: Long?,
    val lastConfirmedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long
)

data class BackupCategoryRecord(
    val id: String,
    val name: String,
    val type: CategoryType,
    val iconKey: String,
    val colorHex: Long,
    val isArchived: Boolean,
    val isDefault: Boolean,
    val sortOrder: Int
)

data class BackupCategoryRuleRecord(
    val id: String,
    val name: String,
    val pattern: String,
    val sourcePackage: String?,
    val transactionType: TransactionType?,
    val targetCategoryId: String,
    val priority: Int,
    val isEnabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class BackupTransactionRecord(
    val id: String,
    val type: TransactionType,
    val amount: Long,
    val description: String,
    val merchant: String?,
    val occurredAt: Long,
    val accountId: String,
    val categoryId: String?,
    val source: TransactionSource,
    val sourcePackage: String?,
    val sourceFingerprint: String?,
    val note: String?,
    val reviewStatus: ReviewStatus,
    val createdAt: Long,
    val updatedAt: Long,
    val transferGroupId: String?,
    val transferDirection: TransferDirection?,
    val linkedPlannedItemId: String?
)

data class BackupBalanceAdjustmentRecord(
    val id: String,
    val accountId: String,
    val deltaAmount: Long,
    val note: String?,
    val adjustedAt: Long,
    val createdAt: Long
)

data class BackupNotificationSourceRecord(
    val packageName: String,
    val displayName: String,
    val institutionName: String,
    val isEnabled: Boolean,
    val isFormatVerified: Boolean,
    val defaultAccountId: String?,
    val updatedAt: Long
)

data class BackupAccountOwnershipRecord(
    val id: String,
    val accountId: String,
    val institutionName: String,
    val packageName: String?,
    val ownerName: String?,
    val accountIdentifier: String?,
    val maskedIdentifier: String?,
    val alias: String?,
    val isVerified: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class BackupNotificationCandidateRecord(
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

data class BackupNotificationDedupRecord(
    val fingerprint: String,
    val sourcePackage: String,
    val androidNotificationKey: String?,
    val referenceNumber: String?,
    val amount: Long?,
    val transactionOccurredAt: Long,
    val transferPairKey: String?,
    val createdAt: Long
)

data class BackupFinancialPlanRecord(
    val id: String,
    val name: String,
    val periodYear: Int,
    val periodMonth: Int,
    val startDateMillis: Long,
    val endDateMillis: Long,
    val startingFunds: Long,
    val status: PlanStatus,
    val isPrimary: Boolean,
    val parentPlanId: String?,
    val livingBudgetAmount: Long,
    val emergencyReserveAmount: Long,
    val rolloverEnabled: Boolean,
    val rolloverAmount: Long,
    val livingBudgetCategoryIdsCsv: String,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long
)

data class BackupPlannedItemRecord(
    val id: String,
    val planId: String,
    val kind: PlannedItemKind,
    val name: String,
    val amount: Long,
    val dueDateMillis: Long,
    val categoryId: String?,
    val sourceOrPayee: String?,
    val priority: PlannedPriority,
    val status: PlannedItemStatus,
    val linkedTransactionId: String?,
    val note: String?,
    val createdAt: Long,
    val updatedAt: Long
)

data class BackupCalculationSheetRecord(
    val id: String,
    val title: String,
    val description: String?,
    val linkedPlanId: String?,
    val createdAt: Long,
    val updatedAt: Long
)

data class BackupCalculationBlockRecord(
    val id: String,
    val sheetId: String,
    val sortOrder: Int,
    val title: String,
    val description: String?,
    val sourceBlockId: String?,
    val scheduledStartDateMillis: Long?,
    val scheduledEndDateMillis: Long?,
    val reminderEnabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class BackupCalculationLineRecord(
    val id: String,
    val blockId: String,
    val sortOrder: Int,
    val rawText: String,
    val explicitMinAmount: Long?,
    val explicitMaxAmount: Long?,
    val scheduledStartDateMillis: Long?,
    val scheduledEndDateMillis: Long?,
    val reminderEnabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long
)

data class BackupSettingsRecord(
    val notificationDetectionEnabled: Boolean = true
)

data class BackupPayload(
    val app: String = APP_IDENTIFIER,
    val backupFormatVersion: Int = CURRENT_FORMAT_VERSION,
    val createdAtIso: String,
    val databaseVersion: Int,
    val accounts: List<BackupAccountRecord> = emptyList(),
    val categories: List<BackupCategoryRecord> = emptyList(),
    val categoryRules: List<BackupCategoryRuleRecord> = emptyList(),
    val transactions: List<BackupTransactionRecord> = emptyList(),
    val balanceAdjustments: List<BackupBalanceAdjustmentRecord> = emptyList(),
    val notificationSources: List<BackupNotificationSourceRecord> = emptyList(),
    val accountOwnershipIdentifiers: List<BackupAccountOwnershipRecord> = emptyList(),
    val notificationReviewCandidates: List<BackupNotificationCandidateRecord> = emptyList(),
    val notificationDedupRecords: List<BackupNotificationDedupRecord> = emptyList(),
    val financialPlans: List<BackupFinancialPlanRecord> = emptyList(),
    val plannedItems: List<BackupPlannedItemRecord> = emptyList(),
    val calculationSheets: List<BackupCalculationSheetRecord> = emptyList(),
    val calculationBlocks: List<BackupCalculationBlockRecord> = emptyList(),
    val calculationLines: List<BackupCalculationLineRecord> = emptyList(),
    val settings: BackupSettingsRecord = BackupSettingsRecord()
) {
    companion object {
        const val APP_IDENTIFIER = "PersonalFinanceManager"
        const val CURRENT_FORMAT_VERSION = 1
    }
}

data class BackupValidationSummary(
    val app: String,
    val backupFormatVersion: Int,
    val createdAtIso: String,
    val databaseVersion: Int,
    val accountCount: Int,
    val categoryCount: Int,
    val categoryRuleCount: Int,
    val transactionCount: Int,
    val balanceAdjustmentCount: Int,
    val planCount: Int,
    val plannedItemCount: Int,
    val calculationSheetCount: Int,
    val calculationBlockCount: Int,
    val calculationLineCount: Int,
    val notificationSourceCount: Int,
    val ownershipIdentifierCount: Int,
    val reviewCandidateCount: Int,
    val payload: BackupPayload
)

data class BackupRestoreResult(
    val mode: BackupRestoreMode,
    val accountsImported: Int,
    val categoriesImported: Int,
    val transactionsImported: Int,
    val transactionsSkippedDuplicateOrExisting: Int,
    val plansImported: Int,
    val plannedItemsImported: Int,
    val calculationSheetsImported: Int,
    val categoryRulesImported: Int
)

data class CsvExportResult(
    val rowCount: Int,
    val byteCount: Long
)
