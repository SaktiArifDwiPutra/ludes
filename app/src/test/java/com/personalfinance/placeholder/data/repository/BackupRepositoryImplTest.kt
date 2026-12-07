package com.personalfinance.placeholder.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.dao.CalculationSheetDao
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
import com.personalfinance.placeholder.domain.backup.BackupAccountRecord
import com.personalfinance.placeholder.domain.backup.BackupCalculationBlockRecord
import com.personalfinance.placeholder.domain.backup.BackupCalculationLineRecord
import com.personalfinance.placeholder.domain.backup.BackupCalculationSheetRecord
import com.personalfinance.placeholder.domain.backup.BackupCategoryRecord
import com.personalfinance.placeholder.domain.backup.BackupJsonCodec
import com.personalfinance.placeholder.domain.backup.BackupPayload
import com.personalfinance.placeholder.domain.backup.BackupRestoreMode
import com.personalfinance.placeholder.domain.backup.BackupSettingsRecord
import com.personalfinance.placeholder.domain.backup.BackupTransactionRecord
import com.personalfinance.placeholder.domain.backup.BackupValidationSummary
import com.personalfinance.placeholder.domain.backup.TransactionCsvExporter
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
import com.personalfinance.placeholder.notification.NotificationSettingsStore
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class BackupRepositoryImplTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var settingsStore: NotificationSettingsStore
    private lateinit var repository: BackupRepositoryImpl
    private val fixedClock = Clock.fixed(Instant.ofEpochMilli(1_780_000_000_000L), ZoneOffset.UTC)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        settingsStore = NotificationSettingsStore(context)
        settingsStore.setDetectionEnabled(true)
        repository = createRepository(db.calculationSheetDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun createRepository(sheetDao: CalculationSheetDao): BackupRepositoryImpl =
        BackupRepositoryImpl(
            database = db,
            accountDao = db.accountDao(),
            categoryDao = db.categoryDao(),
            categoryRuleDao = db.categoryRuleDao(),
            transactionDao = db.transactionDao(),
            balanceAdjustmentDao = db.balanceAdjustmentDao(),
            notificationSourceDao = db.notificationSourceDao(),
            accountOwnershipDao = db.accountOwnershipDao(),
            notificationCandidateDao = db.notificationCandidateDao(),
            notificationDedupDao = db.notificationDedupDao(),
            financialPlanDao = db.financialPlanDao(),
            plannedItemDao = db.plannedItemDao(),
            calculationSheetDao = sheetDao,
            settingsStore = settingsStore,
            codec = BackupJsonCodec(),
            csvExporter = TransactionCsvExporter(),
            clock = fixedClock,
            zoneId = ZoneOffset.UTC
        )

    @Test
    fun `export json wipe db and full replace restores all 14 tables and settings`() = runTest {
        seedFullDataset()
        settingsStore.setDetectionEnabled(false)

        val out = ByteArrayOutputStream()
        val exportResult = repository.exportJsonBackup(out)
        assertTrue(exportResult is AppResult.Success)
        val jsonBytes = out.toByteArray()
        assertTrue(jsonBytes.isNotEmpty())

        // Mutate and wipe database completely to confirm Full Replace brings back backup state.
        db.clearAllTables()
        settingsStore.setDetectionEnabled(true)
        assertEquals(0, db.accountDao().getAll().size)

        val validated = repository.validateBackupJson(ByteArrayInputStream(jsonBytes))
        assertTrue(validated is AppResult.Success)
        val summary = (validated as AppResult.Success).data

        val restoreResult = repository.restoreBackup(summary, BackupRestoreMode.FULL_REPLACE)
        assertTrue("Expected Success restore but got $restoreResult", restoreResult is AppResult.Success)
        val counts = (restoreResult as AppResult.Success).data

        assertEquals(2, counts.accountsImported)
        assertEquals(3, counts.transactionsImported)
        assertEquals(1, counts.calculationSheetsImported)
        assertEquals(1, counts.plansImported)
        assertEquals(2, db.accountDao().getAll().size)
        assertEquals(1, db.categoryDao().getAll().size)
        assertEquals(1, db.categoryRuleDao().getAll().size)
        assertEquals(3, db.transactionDao().getAll().size)
        assertEquals(1, db.balanceAdjustmentDao().getAll().size)
        assertEquals(1, db.notificationSourceDao().getAll().size)
        assertEquals(1, db.accountOwnershipDao().getAll().size)
        assertEquals(1, db.notificationCandidateDao().getAll().size)
        assertEquals(1, db.notificationDedupDao().getAll().size)
        assertEquals(1, db.financialPlanDao().getAll().size)
        assertEquals(1, db.plannedItemDao().getAll().size)
        assertEquals(1, db.calculationSheetDao().getAllSheets().size)
        assertEquals(1, db.calculationSheetDao().getAllBlocks().size)
        assertEquals(1, db.calculationSheetDao().getAllLines().size)
        assertFalse(settingsStore.isEnabledSync())
    }

    @Test
    fun `merge mode keeps existing records skips duplicates and partial transfers and adds new entries`() = runTest {
        seedFullDataset()

        val incomingPayload = BackupPayload(
            createdAtIso = "2026-12-08T10:00:00Z",
            databaseVersion = AppDatabase.DATABASE_VERSION,
            accounts = listOf(
                BackupAccountRecord(
                    id = "acc-bca",
                    name = "OVERWRITE SHOULD NOT HAPPEN",
                    type = AccountType.CASH,
                    openingBalance = 999L,
                    openingBalanceDate = 1_780_000_000_000L,
                    currency = "IDR",
                    isArchived = false,
                    balanceMode = BalanceMode.CALCULATED,
                    manualBalance = null,
                    lastConfirmedAt = null,
                    createdAt = 1_780_000_000_000L,
                    updatedAt = 1_780_000_000_000L
                ),
                BackupAccountRecord(
                    id = "acc-cash",
                    name = "Cash",
                    type = AccountType.CASH,
                    openingBalance = 100_000L,
                    openingBalanceDate = 1_780_000_000_000L,
                    currency = "IDR",
                    isArchived = false,
                    balanceMode = BalanceMode.CALCULATED,
                    manualBalance = null,
                    lastConfirmedAt = null,
                    createdAt = 1_780_000_000_000L,
                    updatedAt = 1_780_000_000_000L
                ),
                BackupAccountRecord(
                    id = "acc-gopay",
                    name = "GoPay",
                    type = AccountType.EWALLET,
                    openingBalance = 250_000L,
                    openingBalanceDate = 1_780_100_000_000L,
                    currency = "IDR",
                    isArchived = false,
                    balanceMode = BalanceMode.CALCULATED,
                    manualBalance = null,
                    lastConfirmedAt = null,
                    createdAt = 1_780_100_000_000L,
                    updatedAt = 1_780_100_000_000L
                )
            ),
            categories = listOf(
                BackupCategoryRecord(
                    id = "cat-food",
                    name = "Food",
                    type = CategoryType.EXPENSE,
                    iconKey = "restaurant",
                    colorHex = 0xFFAA00L,
                    isArchived = false,
                    isDefault = true,
                    sortOrder = 0
                ),
                BackupCategoryRecord(
                    id = "cat-transport",
                    name = "Transport",
                    type = CategoryType.EXPENSE,
                    iconKey = "directions_car",
                    colorHex = 0xFF1E88E5L,
                    isArchived = false,
                    isDefault = false,
                    sortOrder = 2
                )
            ),
            transactions = listOf(
                // Duplicate by sourceFingerprint (new UUID) -> must be skipped
                BackupTransactionRecord(
                    id = "tx-dup-fp",
                    type = TransactionType.EXPENSE,
                    amount = 35_000L,
                    description = "Lunch",
                    merchant = "Warung",
                    occurredAt = 1_780_005_000_000L,
                    accountId = "acc-bca",
                    categoryId = "cat-food",
                    source = TransactionSource.NOTIFICATION,
                    sourcePackage = "com.bca",
                    sourceFingerprint = "fp-lunch",
                    note = null,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = 1_780_005_000_000L,
                    updatedAt = 1_780_005_000_000L,
                    transferGroupId = null,
                    transferDirection = null,
                    linkedPlannedItemId = null
                ),
                // Duplicate transfer group (one leg matches existing transfer signature) -> whole group skipped
                BackupTransactionRecord(
                    id = "tx-dup-t-out",
                    type = TransactionType.TRANSFER,
                    amount = 200_000L,
                    description = "BCA to Cash",
                    merchant = null,
                    occurredAt = 1_780_006_000_000L,
                    accountId = "acc-bca",
                    categoryId = null,
                    source = TransactionSource.MANUAL,
                    sourcePackage = null,
                    sourceFingerprint = null,
                    note = null,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = 1_780_006_000_000L,
                    updatedAt = 1_780_006_000_000L,
                    transferGroupId = "tg-reimported",
                    transferDirection = TransferDirection.OUTGOING,
                    linkedPlannedItemId = null
                ),
                BackupTransactionRecord(
                    id = "tx-dup-t-in",
                    type = TransactionType.TRANSFER,
                    amount = 200_000L,
                    description = "BCA to Cash",
                    merchant = null,
                    occurredAt = 1_780_006_000_000L,
                    accountId = "acc-cash",
                    categoryId = null,
                    source = TransactionSource.MANUAL,
                    sourcePackage = null,
                    sourceFingerprint = null,
                    note = null,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = 1_780_006_000_000L,
                    updatedAt = 1_780_006_000_000L,
                    transferGroupId = "tg-reimported",
                    transferDirection = TransferDirection.INCOMING,
                    linkedPlannedItemId = null
                ),
                // Brand new transaction targeting newly merged GoPay account & Transport category
                BackupTransactionRecord(
                    id = "tx-new-gojek",
                    type = TransactionType.EXPENSE,
                    amount = 18_000L,
                    description = "GoRide",
                    merchant = "Gojek",
                    occurredAt = 1_780_110_000_000L,
                    accountId = "acc-gopay",
                    categoryId = "cat-transport",
                    source = TransactionSource.MANUAL,
                    sourcePackage = null,
                    sourceFingerprint = null,
                    note = null,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = 1_780_110_000_000L,
                    updatedAt = 1_780_110_000_000L,
                    transferGroupId = null,
                    transferDirection = null,
                    linkedPlannedItemId = null
                )
            ),
            calculationSheets = listOf(
                BackupCalculationSheetRecord(
                    id = "sheet-2",
                    title = "Travel Sheet",
                    description = null,
                    linkedPlanId = null,
                    createdAt = 1_780_120_000_000L,
                    updatedAt = 1_780_120_000_000L
                )
            ),
            calculationBlocks = listOf(
                BackupCalculationBlockRecord(
                    id = "block-2",
                    sheetId = "sheet-2",
                    sortOrder = 0,
                    title = "Flights",
                    description = null,
                    sourceBlockId = null,
                    scheduledStartDateMillis = null,
                    scheduledEndDateMillis = null,
                    reminderEnabled = false,
                    createdAt = 1_780_120_000_000L,
                    updatedAt = 1_780_120_000_000L
                )
            ),
            calculationLines = listOf(
                BackupCalculationLineRecord(
                    id = "line-2",
                    blockId = "block-2",
                    sortOrder = 0,
                    rawText = "1500000",
                    explicitMinAmount = null,
                    explicitMaxAmount = null,
                    scheduledStartDateMillis = null,
                    scheduledEndDateMillis = null,
                    reminderEnabled = false,
                    createdAt = 1_780_120_000_000L,
                    updatedAt = 1_780_120_000_000L
                )
            ),
            settings = BackupSettingsRecord(notificationDetectionEnabled = false)
        )

        val validated = repository.validateBackupJson(
            ByteArrayInputStream(BackupJsonCodec().encode(incomingPayload).toByteArray())
        )
        assertTrue("Expected valid backup but got $validated", validated is AppResult.Success)
        val summary = (validated as AppResult.Success).data

        val result = repository.restoreBackup(summary, BackupRestoreMode.MERGE)
        assertTrue(result is AppResult.Success)
        val mergeStats = (result as AppResult.Success).data

        assertEquals(1, mergeStats.accountsImported)
        assertEquals(1, mergeStats.categoriesImported)
        assertEquals(1, mergeStats.transactionsImported)
        assertEquals(3, mergeStats.transactionsSkippedDuplicateOrExisting)
        assertEquals(1, mergeStats.calculationSheetsImported)

        // Existing BCA account preserved intact
        assertEquals("BCA", db.accountDao().getById("acc-bca")?.name)
        assertEquals(3, db.accountDao().getAll().size)
        assertEquals(4, db.transactionDao().getAll().size)
        assertEquals(2, db.calculationSheetDao().getAllSheets().size)
        // Local detection setting remains unchanged during merge
        assertTrue(settingsStore.isEnabledSync())
    }

    @Test
    fun `mid-transaction failure rolls back full replace atomically leaving existing data untouched`() = runTest {
        seedFullDataset()
        settingsStore.setDetectionEnabled(true)

        val realSheetDao = db.calculationSheetDao()
        val failingSheetDao = object : CalculationSheetDao by realSheetDao {
            override suspend fun insertLinesIgnore(lines: List<CalculationLineEntity>) {
                throw IllegalStateException("Simulated SQLite write failure")
            }
        }
        val failingRepo = createRepository(failingSheetDao)

        val newSummary = BackupValidationSummary(
            app = BackupPayload.APP_IDENTIFIER,
            backupFormatVersion = 1,
            createdAtIso = "2026-12-09T00:00:00Z",
            databaseVersion = AppDatabase.DATABASE_VERSION,
            accountCount = 1,
            categoryCount = 0,
            categoryRuleCount = 0,
            transactionCount = 0,
            balanceAdjustmentCount = 0,
            planCount = 0,
            plannedItemCount = 0,
            calculationSheetCount = 1,
            calculationBlockCount = 1,
            calculationLineCount = 1,
            notificationSourceCount = 0,
            ownershipIdentifierCount = 0,
            reviewCandidateCount = 0,
            payload = BackupPayload(
                createdAtIso = "2026-12-09T00:00:00Z",
                databaseVersion = AppDatabase.DATABASE_VERSION,
                accounts = listOf(
                    BackupAccountRecord(
                        id = "acc-replacement",
                        name = "Replacement",
                        type = AccountType.CASH,
                        openingBalance = 1L,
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
                calculationSheets = listOf(
                    BackupCalculationSheetRecord(
                        id = "s-new",
                        title = "New",
                        description = null,
                        linkedPlanId = null,
                        createdAt = 1_780_000_000_000L,
                        updatedAt = 1_780_000_000_000L
                    )
                ),
                calculationBlocks = listOf(
                    BackupCalculationBlockRecord(
                        id = "b-new",
                        sheetId = "s-new",
                        sortOrder = 0,
                        title = "New",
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
                        id = "l-new",
                        blockId = "b-new",
                        sortOrder = 0,
                        rawText = "1000",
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
        )

        val result = failingRepo.restoreBackup(newSummary, BackupRestoreMode.FULL_REPLACE)
        assertTrue(result is AppResult.Error)

        // All original data + local setting must remain intact due to Room transaction rollback
        assertEquals(2, db.accountDao().getAll().size)
        assertEquals("BCA", db.accountDao().getById("acc-bca")?.name)
        assertEquals(3, db.transactionDao().getAll().size)
        assertEquals(1, db.calculationSheetDao().getAllLines().size)
        assertEquals("line-1", db.calculationSheetDao().getAllLines().first().id)
        assertTrue(settingsStore.isEnabledSync())
    }

    @Test
    fun `export returns error if stream write fails and exports valid csv rows when healthy`() = runTest {
        seedFullDataset()

        val failingStream = object : OutputStream() {
            override fun write(b: Int) {
                throw IOException("Disk full")
            }

            override fun write(b: ByteArray, off: Int, len: Int) {
                throw IOException("Disk full")
            }
        }
        val failedExport = repository.exportJsonBackup(failingStream)
        assertTrue(failedExport is AppResult.Error)

        val csvOut = ByteArrayOutputStream()
        val csvResult = repository.exportTransactionsCsv(csvOut)
        assertTrue(csvResult is AppResult.Success)
        val csvSummary = (csvResult as AppResult.Success).data
        assertEquals(3, csvSummary.rowCount)
        assertTrue(csvSummary.byteCount > 0L)
        val csvText = csvOut.toString(Charsets.UTF_8.name())
        assertTrue(csvText.contains("Lunch"))
        assertTrue(csvText.contains("BCA to Cash"))
    }

    private suspend fun seedFullDataset() {
        db.accountDao().insertAll(
            listOf(
                AccountEntity(
                    id = "acc-bca",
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
                ),
                AccountEntity(
                    id = "acc-cash",
                    name = "Cash",
                    type = AccountType.CASH,
                    openingBalance = 100_000L,
                    openingBalanceDate = 1_780_000_000_000L,
                    currency = "IDR",
                    isArchived = false,
                    balanceMode = BalanceMode.CALCULATED,
                    manualBalance = null,
                    lastConfirmedAt = null,
                    createdAt = 1_780_000_000_000L,
                    updatedAt = 1_780_000_000_000L
                )
            )
        )
        db.categoryDao().insertAllIgnore(
            listOf(
                CategoryEntity(
                    id = "cat-food",
                    name = "Food",
                    type = CategoryType.EXPENSE,
                    iconKey = "restaurant",
                    colorHex = 0xFFAA00L,
                    isArchived = false,
                    isDefault = true,
                    sortOrder = 0
                )
            )
        )
        db.categoryRuleDao().insertAllIgnore(
            listOf(
                CategoryRuleEntity(
                    id = "rule-food",
                    name = "Warung",
                    pattern = "warung",
                    sourcePackage = null,
                    transactionType = TransactionType.EXPENSE,
                    targetCategoryId = "cat-food",
                    priority = 1,
                    isEnabled = true,
                    createdAt = 1_780_000_000_000L,
                    updatedAt = 1_780_000_000_000L
                )
            )
        )
        db.financialPlanDao().insertAllIgnore(
            listOf(
                FinancialPlanEntity(
                    id = "plan-1",
                    name = "Dec Plan",
                    periodYear = 2026,
                    periodMonth = 12,
                    startDateMillis = 1_780_000_000_000L,
                    endDateMillis = 1_782_500_000_000L,
                    startingFunds = 1_100_000L,
                    status = PlanStatus.ACTIVE,
                    isPrimary = true,
                    parentPlanId = null,
                    livingBudgetAmount = 400_000L,
                    emergencyReserveAmount = 200_000L,
                    rolloverEnabled = false,
                    rolloverAmount = 0L,
                    livingBudgetCategoryIdsCsv = "cat-food",
                    note = null,
                    createdAt = 1_780_000_000_000L,
                    updatedAt = 1_780_000_000_000L
                )
            )
        )
        db.plannedItemDao().insertAll(
            listOf(
                PlannedItemEntity(
                    id = "pi-1",
                    planId = "plan-1",
                    kind = PlannedItemKind.EXPENSE,
                    name = "Internet",
                    amount = 300_000L,
                    dueDateMillis = 1_780_200_000_000L,
                    categoryId = "cat-food",
                    sourceOrPayee = "ISP",
                    priority = PlannedPriority.NEEDS,
                    status = PlannedItemStatus.PLANNED,
                    linkedTransactionId = null,
                    note = null,
                    createdAt = 1_780_000_000_000L,
                    updatedAt = 1_780_000_000_000L
                )
            )
        )
        db.transactionDao().insertAll(
            listOf(
                TransactionEntity(
                    id = "tx-1",
                    type = TransactionType.EXPENSE,
                    amount = 35_000L,
                    description = "Lunch",
                    merchant = "Warung",
                    occurredAt = 1_780_005_000_000L,
                    accountId = "acc-bca",
                    categoryId = "cat-food",
                    source = TransactionSource.NOTIFICATION,
                    sourcePackage = "com.bca",
                    sourceFingerprint = "fp-lunch",
                    note = null,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = 1_780_005_000_000L,
                    updatedAt = 1_780_005_000_000L,
                    transferGroupId = null,
                    transferDirection = null,
                    linkedPlannedItemId = null
                ),
                TransactionEntity(
                    id = "tx-t1",
                    type = TransactionType.TRANSFER,
                    amount = 200_000L,
                    description = "BCA to Cash",
                    merchant = null,
                    occurredAt = 1_780_006_000_000L,
                    accountId = "acc-bca",
                    categoryId = null,
                    source = TransactionSource.MANUAL,
                    sourcePackage = null,
                    sourceFingerprint = null,
                    note = null,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = 1_780_006_000_000L,
                    updatedAt = 1_780_006_000_000L,
                    transferGroupId = "tg-1",
                    transferDirection = TransferDirection.OUTGOING,
                    linkedPlannedItemId = null
                ),
                TransactionEntity(
                    id = "tx-t2",
                    type = TransactionType.TRANSFER,
                    amount = 200_000L,
                    description = "BCA to Cash",
                    merchant = null,
                    occurredAt = 1_780_006_000_000L,
                    accountId = "acc-cash",
                    categoryId = null,
                    source = TransactionSource.MANUAL,
                    sourcePackage = null,
                    sourceFingerprint = null,
                    note = null,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = 1_780_006_000_000L,
                    updatedAt = 1_780_006_000_000L,
                    transferGroupId = "tg-1",
                    transferDirection = TransferDirection.INCOMING,
                    linkedPlannedItemId = null
                )
            )
        )
        db.balanceAdjustmentDao().insertAllIgnore(
            listOf(
                BalanceAdjustmentEntity(
                    id = "adj-1",
                    accountId = "acc-cash",
                    deltaAmount = 1_000L,
                    note = "rounding",
                    adjustedAt = 1_780_007_000_000L,
                    createdAt = 1_780_007_000_000L
                )
            )
        )
        db.notificationSourceDao().insertAllIgnore(
            listOf(
                NotificationSourceEntity(
                    packageName = "com.bca",
                    displayName = "myBCA",
                    institutionName = "BCA",
                    isEnabled = true,
                    isFormatVerified = true,
                    defaultAccountId = "acc-bca",
                    updatedAt = 1_780_000_000_000L
                )
            )
        )
        db.accountOwnershipDao().insertAllIgnore(
            listOf(
                AccountOwnershipEntity(
                    id = "own-1",
                    accountId = "acc-bca",
                    institutionName = "BCA",
                    packageName = "com.bca",
                    ownerName = "SAKTI",
                    accountIdentifier = null,
                    maskedIdentifier = "**9999",
                    alias = "Main",
                    isVerified = true,
                    createdAt = 1_780_000_000_000L,
                    updatedAt = 1_780_000_000_000L
                )
            )
        )
        db.notificationCandidateDao().insertAllIgnore(
            listOf(
                NotificationCandidateEntity(
                    id = "cand-1",
                    sourcePackage = "com.bca",
                    sourceAppLabel = "myBCA",
                    classification = NotificationClassification.SUCCESSFUL,
                    proposedType = TransactionType.EXPENSE,
                    amount = 35_000L,
                    currency = "IDR",
                    merchant = "Warung",
                    description = "Lunch",
                    senderLabel = null,
                    recipientName = "Warung",
                    destinationInstitution = null,
                    destinationIdentifier = null,
                    referenceNumber = "R1",
                    suggestedSourceAccountId = "acc-bca",
                    suggestedDestinationAccountId = null,
                    suggestedCategoryId = "cat-food",
                    ownershipConfidence = OwnershipConfidence.HIGH,
                    ownershipReason = "Alias",
                    notificationPostedAt = 1_780_005_000_000L,
                    extractedOccurredAt = 1_780_005_000_000L,
                    dedupFingerprint = "fp-lunch",
                    androidNotificationKey = "k-1",
                    status = CandidateStatus.CONFIRMED,
                    linkedTransactionId = "tx-1",
                    linkedTransferGroupId = null,
                    reviewReason = "OK",
                    createdAt = 1_780_005_000_000L,
                    updatedAt = 1_780_005_000_000L
                )
            )
        )
        db.notificationDedupDao().insertAllIgnore(
            listOf(
                NotificationDedupEntity(
                    fingerprint = "fp-lunch",
                    sourcePackage = "com.bca",
                    androidNotificationKey = "k-1",
                    referenceNumber = "R1",
                    amount = 35_000L,
                    transactionOccurredAt = 1_780_005_000_000L,
                    transferPairKey = null,
                    createdAt = 1_780_005_000_000L
                )
            )
        )
        db.calculationSheetDao().insertSheetsIgnore(
            listOf(
                CalculationSheetEntity(
                    id = "sheet-1",
                    title = "Main Sheet",
                    description = null,
                    linkedPlanId = "plan-1",
                    createdAt = 1_780_000_000_000L,
                    updatedAt = 1_780_000_000_000L
                )
            )
        )
        db.calculationSheetDao().insertBlocksIgnore(
            listOf(
                CalculationBlockEntity(
                    id = "block-1",
                    sheetId = "sheet-1",
                    sortOrder = 0,
                    title = "Salary",
                    description = null,
                    sourceBlockId = null,
                    scheduledStartDateMillis = null,
                    scheduledEndDateMillis = null,
                    reminderEnabled = false,
                    createdAt = 1_780_000_000_000L,
                    updatedAt = 1_780_000_000_000L
                )
            )
        )
        db.calculationSheetDao().insertLinesIgnore(
            listOf(
                CalculationLineEntity(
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
            )
        )
    }
}
