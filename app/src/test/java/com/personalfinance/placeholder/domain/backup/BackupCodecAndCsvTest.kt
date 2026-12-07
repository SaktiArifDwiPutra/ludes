package com.personalfinance.placeholder.domain.backup

import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.CandidateStatus
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.OwnershipConfidence
import com.personalfinance.placeholder.domain.model.PlanStatus
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneOffset

class BackupCodecAndCsvTest {

    private val codec = BackupJsonCodec()
    private val csvExporter = TransactionCsvExporter()

    @Test
    fun `encode and decodeAndValidate round-trips all 14 tables and settings`() {
        val payload = samplePayload()
        val encoded = codec.encode(payload)

        val decoded = codec.decodeAndValidate(encoded)
        assertTrue("Expected Success but got $decoded", decoded is AppResult.Success)
        val summary = (decoded as AppResult.Success).data

        assertEquals(BackupPayload.APP_IDENTIFIER, summary.app)
        assertEquals(BackupPayload.CURRENT_FORMAT_VERSION, summary.backupFormatVersion)
        assertEquals(7, summary.databaseVersion)
        assertEquals(1, summary.accountCount)
        assertEquals(1, summary.categoryCount)
        assertEquals(1, summary.categoryRuleCount)
        assertEquals(2, summary.transactionCount)
        assertEquals(1, summary.balanceAdjustmentCount)
        assertEquals(1, summary.notificationSourceCount)
        assertEquals(1, summary.ownershipIdentifierCount)
        assertEquals(1, summary.reviewCandidateCount)
        assertEquals(1, summary.planCount)
        assertEquals(1, summary.plannedItemCount)
        assertEquals(1, summary.calculationSheetCount)
        assertEquals(1, summary.calculationBlockCount)
        assertEquals(1, summary.calculationLineCount)
        assertEquals(payload, summary.payload)
    }

    @Test
    fun `decodeAndValidate rejects unsupported format version invalid timestamp and string amounts`() {
        val validJson = codec.encode(samplePayload())

        val badVersion = codec.decodeAndValidate(validJson.replace("\"backupFormatVersion\": 1", "\"backupFormatVersion\": 99"))
        assertTrue(badVersion is AppResult.Error)

        val badTimestamp = codec.decodeAndValidate(validJson.replace("2026-12-07T10:00:00Z", "not-a-timestamp"))
        assertTrue(badTimestamp is AppResult.Error)

        val stringAmount = codec.decodeAndValidate(validJson.replace("\"amount\": 50000", "\"amount\": \"50000\""))
        assertTrue(stringAmount is AppResult.Error)

        val malformedJson = codec.decodeAndValidate("{broken")
        assertTrue(malformedJson is AppResult.Error)
    }

    @Test
    fun `decodeAndValidate rejects duplicate IDs negative transaction amount and broken foreign keys`() {
        val base = samplePayload()

        val dupAccount = base.copy(accounts = listOf(base.accounts.first(), base.accounts.first()))
        assertTrue(codec.decodeAndValidate(codec.encode(dupAccount)) is AppResult.Error)

        val nonPositiveTx = base.copy(
            transactions = listOf(base.transactions.first().copy(amount = 0L))
        )
        assertTrue(codec.decodeAndValidate(codec.encode(nonPositiveTx)) is AppResult.Error)

        val brokenAccountFk = base.copy(
            transactions = listOf(base.transactions.first().copy(accountId = "missing-account"))
        )
        assertTrue(codec.decodeAndValidate(codec.encode(brokenAccountFk)) is AppResult.Error)

        val brokenSheetFk = base.copy(
            calculationBlocks = listOf(base.calculationBlocks.first().copy(sheetId = "missing-sheet"))
        )
        assertTrue(codec.decodeAndValidate(codec.encode(brokenSheetFk)) is AppResult.Error)
    }

    @Test
    fun `csv exporter quotes fields preserves Long amounts sanitizes formulas and skips dismissed`() {
        val account = Account(
            id = "acc-1",
            name = "=BCA, Main",
            type = AccountType.BANK,
            openingBalance = 1_000_000L,
            openingBalanceDate = 1_780_000_000_000L,
            currency = "IDR",
            isArchived = false,
            balanceMode = BalanceMode.CALCULATED,
            manualBalance = null,
            lastConfirmedAt = null,
            createdAt = 1_780_000_000_000L,
            updatedAt = 1_780_000_000_000L
        )
        val category = Category(
            id = "cat-1",
            name = "Food & Drinks",
            type = CategoryType.EXPENSE,
            iconKey = "restaurant",
            colorHex = 0xFF0000L,
            isArchived = false,
            isDefault = true,
            sortOrder = 1
        )
        val activeTx = Transaction(
            id = "tx-1",
            type = TransactionType.EXPENSE,
            amount = 1_250_000L,
            description = "+cmd(\"calc\"), dinner",
            merchant = "@Merchant",
            occurredAt = 1_780_000_000_000L,
            accountId = account.id,
            categoryId = category.id,
            source = TransactionSource.MANUAL,
            sourcePackage = null,
            sourceFingerprint = null,
            note = "Line1\nLine2",
            reviewStatus = ReviewStatus.VERIFIED,
            createdAt = 1_780_000_000_000L,
            updatedAt = 1_780_000_000_000L
        )
        val dismissedTx = activeTx.copy(
            id = "tx-dismissed",
            reviewStatus = ReviewStatus.DISMISSED
        )

        val (csv, count) = csvExporter.export(
            transactions = listOf(activeTx, dismissedTx),
            accountsById = mapOf(account.id to account),
            categoriesById = mapOf(category.id to category),
            zoneId = ZoneOffset.UTC,
            includeDismissed = false
        )

        assertEquals(1, count)
        assertFalse(csv.contains("tx-dismissed"))
        assertTrue(csv.contains("1250000"))
        assertTrue(csv.contains("\"'=BCA, Main\""))
        assertTrue(csv.contains("\"'+cmd(\"\"calc\"\"), dinner\""))
        assertTrue(csv.contains("'@Merchant"))
        assertTrue(csv.contains("\"Line1\nLine2\""))
    }

    private fun samplePayload(): BackupPayload = BackupPayload(
        createdAtIso = "2026-12-07T10:00:00Z",
        databaseVersion = 7,
        accounts = listOf(
            BackupAccountRecord(
                id = "acc-1",
                name = "BCA",
                type = AccountType.BANK,
                openingBalance = 1_000_000L,
                openingBalanceDate = 1_780_000_000_000L,
                currency = "IDR",
                isArchived = false,
                balanceMode = BalanceMode.CALCULATED,
                manualBalance = null,
                lastConfirmedAt = null,
                createdAt = 1_780_000_000_000L,
                updatedAt = 1_780_000_000_000L
            )
        ),
        categories = listOf(
            BackupCategoryRecord(
                id = "cat-1",
                name = "Food",
                type = CategoryType.EXPENSE,
                iconKey = "restaurant",
                colorHex = 0xFFAA00L,
                isArchived = false,
                isDefault = true,
                sortOrder = 0
            )
        ),
        categoryRules = listOf(
            BackupCategoryRuleRecord(
                id = "rule-1",
                name = "Kopi rule",
                pattern = "kopi",
                sourcePackage = "com.bca",
                transactionType = TransactionType.EXPENSE,
                targetCategoryId = "cat-1",
                priority = 10,
                isEnabled = true,
                createdAt = 1_780_000_000_000L,
                updatedAt = 1_780_000_000_000L
            )
        ),
        transactions = listOf(
            BackupTransactionRecord(
                id = "tx-1",
                type = TransactionType.EXPENSE,
                amount = 50_000L,
                description = "Kopi Kenangan",
                merchant = "Kopi Kenangan",
                occurredAt = 1_780_001_000_000L,
                accountId = "acc-1",
                categoryId = "cat-1",
                source = TransactionSource.NOTIFICATION,
                sourcePackage = "com.bca",
                sourceFingerprint = "fp-1",
                note = null,
                reviewStatus = ReviewStatus.VERIFIED,
                createdAt = 1_780_001_000_000L,
                updatedAt = 1_780_001_000_000L,
                transferGroupId = null,
                transferDirection = null,
                linkedPlannedItemId = "pi-1"
            ),
            BackupTransactionRecord(
                id = "tx-2",
                type = TransactionType.TRANSFER,
                amount = 100_000L,
                description = "Top up",
                merchant = null,
                occurredAt = 1_780_002_000_000L,
                accountId = "acc-1",
                categoryId = null,
                source = TransactionSource.MANUAL,
                sourcePackage = null,
                sourceFingerprint = null,
                note = "self",
                reviewStatus = ReviewStatus.VERIFIED,
                createdAt = 1_780_002_000_000L,
                updatedAt = 1_780_002_000_000L,
                transferGroupId = "tg-1",
                transferDirection = TransferDirection.OUTGOING,
                linkedPlannedItemId = null
            )
        ),
        balanceAdjustments = listOf(
            BackupBalanceAdjustmentRecord(
                id = "adj-1",
                accountId = "acc-1",
                deltaAmount = 5_000L,
                note = "reconcile",
                adjustedAt = 1_780_003_000_000L,
                createdAt = 1_780_003_000_000L
            )
        ),
        notificationSources = listOf(
            BackupNotificationSourceRecord(
                packageName = "com.bca",
                displayName = "myBCA",
                institutionName = "BCA",
                isEnabled = true,
                isFormatVerified = true,
                defaultAccountId = "acc-1",
                updatedAt = 1_780_000_000_000L
            )
        ),
        accountOwnershipIdentifiers = listOf(
            BackupAccountOwnershipRecord(
                id = "own-1",
                accountId = "acc-1",
                institutionName = "BCA",
                packageName = "com.bca",
                ownerName = "SAKTI",
                accountIdentifier = null,
                maskedIdentifier = "**1234",
                alias = "Main",
                isVerified = true,
                createdAt = 1_780_000_000_000L,
                updatedAt = 1_780_000_000_000L
            )
        ),
        notificationReviewCandidates = listOf(
            BackupNotificationCandidateRecord(
                id = "cand-1",
                sourcePackage = "com.bca",
                sourceAppLabel = "myBCA",
                classification = NotificationClassification.SUCCESSFUL,
                proposedType = TransactionType.EXPENSE,
                amount = 25_000L,
                currency = "IDR",
                merchant = "QRIS",
                description = "QRIS Coffee",
                senderLabel = null,
                recipientName = "QRIS",
                destinationInstitution = null,
                destinationIdentifier = null,
                referenceNumber = "REF1",
                suggestedSourceAccountId = "acc-1",
                suggestedDestinationAccountId = null,
                suggestedCategoryId = "cat-1",
                ownershipConfidence = OwnershipConfidence.HIGH,
                ownershipReason = "Matched alias",
                notificationPostedAt = 1_780_004_000_000L,
                extractedOccurredAt = 1_780_004_000_000L,
                dedupFingerprint = "dfp-1",
                androidNotificationKey = "key-1",
                status = CandidateStatus.PENDING_REVIEW,
                linkedTransactionId = null,
                linkedTransferGroupId = null,
                reviewReason = "Review required",
                createdAt = 1_780_004_000_000L,
                updatedAt = 1_780_004_000_000L
            )
        ),
        notificationDedupRecords = listOf(
            BackupNotificationDedupRecord(
                fingerprint = "dfp-1",
                sourcePackage = "com.bca",
                androidNotificationKey = "key-1",
                referenceNumber = "REF1",
                amount = 25_000L,
                transactionOccurredAt = 1_780_004_000_000L,
                transferPairKey = null,
                createdAt = 1_780_004_000_000L
            )
        ),
        financialPlans = listOf(
            BackupFinancialPlanRecord(
                id = "plan-1",
                name = "Dec Plan",
                periodYear = 2026,
                periodMonth = 12,
                startDateMillis = 1_780_000_000_000L,
                endDateMillis = 1_782_600_000_000L,
                startingFunds = 1_000_000L,
                status = PlanStatus.ACTIVE,
                isPrimary = true,
                parentPlanId = null,
                livingBudgetAmount = 500_000L,
                emergencyReserveAmount = 200_000L,
                rolloverEnabled = false,
                rolloverAmount = 0L,
                livingBudgetCategoryIdsCsv = "cat-1",
                note = null,
                createdAt = 1_780_000_000_000L,
                updatedAt = 1_780_000_000_000L
            )
        ),
        plannedItems = listOf(
            BackupPlannedItemRecord(
                id = "pi-1",
                planId = "plan-1",
                kind = PlannedItemKind.EXPENSE,
                name = "Bills",
                amount = 100_000L,
                dueDateMillis = 1_780_500_000_000L,
                categoryId = "cat-1",
                sourceOrPayee = "PLN",
                priority = PlannedPriority.NEEDS,
                status = PlannedItemStatus.PAID,
                linkedTransactionId = "tx-1",
                note = null,
                createdAt = 1_780_000_000_000L,
                updatedAt = 1_780_000_000_000L
            )
        ),
        calculationSheets = listOf(
            BackupCalculationSheetRecord(
                id = "sheet-1",
                title = "Monthly Sheet",
                description = null,
                linkedPlanId = "plan-1",
                createdAt = 1_780_000_000_000L,
                updatedAt = 1_780_000_000_000L
            )
        ),
        calculationBlocks = listOf(
            BackupCalculationBlockRecord(
                id = "block-1",
                sheetId = "sheet-1",
                sortOrder = 0,
                title = "Main Block",
                description = null,
                sourceBlockId = null,
                scheduledStartDateMillis = null,
                scheduledEndDateMillis = null,
                reminderEnabled = false,
                createdAt = 1_780_000_000_000L,
                updatedAt = 1_780_000_000_000L
            )
        ),
        calculationLines = listOf(
            BackupCalculationLineRecord(
                id = "line-1",
                blockId = "block-1",
                sortOrder = 0,
                rawText = "700000",
                explicitMinAmount = null,
                explicitMaxAmount = null,
                scheduledStartDateMillis = null,
                scheduledEndDateMillis = null,
                reminderEnabled = false,
                createdAt = 1_780_000_000_000L,
                updatedAt = 1_780_000_000_000L
            )
        ),
        settings = BackupSettingsRecord(notificationDetectionEnabled = false)
    )
}
