package com.personalfinance.placeholder.presentation.settings

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DefaultCategoryRuleSeeder
import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.data.local.DefaultNotificationSourceSeeder
import com.personalfinance.placeholder.data.local.entity.AccountEntity
import com.personalfinance.placeholder.data.repository.BackupRepositoryImpl
import com.personalfinance.placeholder.domain.backup.BackupAccountRecord
import com.personalfinance.placeholder.domain.backup.BackupCategoryRecord
import com.personalfinance.placeholder.domain.backup.BackupJsonCodec
import com.personalfinance.placeholder.domain.backup.BackupPayload
import com.personalfinance.placeholder.domain.backup.BackupRestoreMode
import com.personalfinance.placeholder.domain.backup.BackupSettingsRecord
import com.personalfinance.placeholder.domain.backup.BackupTransactionRecord
import com.personalfinance.placeholder.domain.backup.TransactionCsvExporter
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.notification.NotificationSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class BackupViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val fixedClock = Clock.fixed(Instant.ofEpochMilli(1_780_000_000_000L), ZoneOffset.UTC)

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var settingsStore: NotificationSettingsStore
    private lateinit var repository: BackupRepositoryImpl
    private lateinit var tempBackupFile: File

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        // Seed default categories, rules, and notification sources like AppDatabase onCreate.
        db.categoryDao().insertAllIgnore(DefaultCategorySeeder.defaultCategories())
        db.categoryRuleDao().insertAllIgnore(DefaultCategoryRuleSeeder.defaultRules(0L))
        db.notificationSourceDao().insertAllIgnore(DefaultNotificationSourceSeeder.defaultSources(0L))

        settingsStore = NotificationSettingsStore(context)
        repository = BackupRepositoryImpl(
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
            calculationSheetDao = db.calculationSheetDao(),
            settingsStore = settingsStore,
            codec = BackupJsonCodec(),
            csvExporter = TransactionCsvExporter(),
            clock = fixedClock,
            zoneId = ZoneOffset.UTC
        )

        tempBackupFile = File.createTempFile("ludes-vm-test-", ".json", context.cacheDir)
        tempBackupFile.writeText(BackupJsonCodec().encode(sampleBackupPayload()))
    }

    @After
    fun tearDown() {
        tempBackupFile.delete()
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `regression F - empty db with seeded defaults recommends FULL_REPLACE without bypassing confirmation`() = runTest {
        val viewModel = BackupViewModel(context, repository, fixedClock, ZoneOffset.UTC)
        viewModel.uiState.first { it.localSummary != null }

        viewModel.inspectBackupUri(Uri.fromFile(tempBackupFile))
        val state = viewModel.uiState.first { !it.isBusy && it.pendingPreview != null }

        assertNotNull(state.pendingPreview)
        assertEquals(BackupRestoreMode.FULL_REPLACE, state.recommendedRestoreMode)
        assertEquals(BackupRestoreMode.FULL_REPLACE, state.selectedRestoreMode)
        assertFalse(state.fullReplaceAcknowledged)

        // Confirm requires explicit acknowledgement checkbox first
        viewModel.confirmRestore()
        assertEquals(0, db.accountDao().getAll().size)

        viewModel.setFullReplaceAcknowledged(true)
        viewModel.confirmRestore()
        val completed = viewModel.uiState.first { !it.isBusy && it.statusMessage != null }
        assertEquals(1, db.accountDao().getAll().size)
        assertEquals(1, db.transactionDao().getAll().size)
        assertTrue(completed.statusMessage?.contains("Full restore complete") == true)
    }

    @Test
    fun `regression F - populated db recommends MERGE by default`() = runTest {
        db.accountDao().insertAll(
            listOf(
                AccountEntity(
                    id = "acc-existing",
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

        val viewModel = BackupViewModel(context, repository, fixedClock, ZoneOffset.UTC)
        viewModel.uiState.first { it.localSummary?.accountCount == 1 }

        viewModel.inspectBackupUri(Uri.fromFile(tempBackupFile))
        val state = viewModel.uiState.first { !it.isBusy && it.pendingPreview != null }

        assertNotNull(state.pendingPreview)
        assertEquals(BackupRestoreMode.MERGE, state.recommendedRestoreMode)
        assertEquals(BackupRestoreMode.MERGE, state.selectedRestoreMode)
        assertFalse(state.fullReplaceAcknowledged)
    }

    private fun sampleBackupPayload(): BackupPayload = BackupPayload(
        createdAtIso = "2026-12-08T12:00:00Z",
        databaseVersion = AppDatabase.DATABASE_VERSION,
        accounts = listOf(
            BackupAccountRecord(
                id = "acc-1",
                name = "BCA",
                type = AccountType.BANK,
                openingBalance = 500_000L,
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
                colorHex = 0xFFE07A5FL,
                isArchived = false,
                isDefault = true,
                sortOrder = 1
            )
        ),
        transactions = listOf(
            BackupTransactionRecord(
                id = "tx-1",
                type = TransactionType.EXPENSE,
                amount = 20_000L,
                description = "Lunch",
                merchant = null,
                occurredAt = 1_780_010_000_000L,
                accountId = "acc-1",
                categoryId = "cat-1",
                source = TransactionSource.MANUAL,
                sourcePackage = null,
                sourceFingerprint = null,
                note = null,
                reviewStatus = ReviewStatus.VERIFIED,
                createdAt = 1_780_010_000_000L,
                updatedAt = 1_780_010_000_000L,
                transferGroupId = null,
                transferDirection = null,
                linkedPlannedItemId = null
            )
        ),
        settings = BackupSettingsRecord(notificationDetectionEnabled = false)
    )
}
