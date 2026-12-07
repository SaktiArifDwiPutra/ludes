package com.personalfinance.placeholder.presentation

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DefaultCategoryRuleSeeder
import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.data.local.DefaultNotificationSourceSeeder
import com.personalfinance.placeholder.data.repository.BackupRepositoryImpl
import com.personalfinance.placeholder.domain.backup.BackupAccountRecord
import com.personalfinance.placeholder.domain.backup.BackupCategoryRecord
import com.personalfinance.placeholder.domain.backup.BackupJsonCodec
import com.personalfinance.placeholder.domain.backup.BackupPayload
import com.personalfinance.placeholder.domain.backup.BackupTransactionRecord
import com.personalfinance.placeholder.domain.backup.TransactionCsvExporter
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.notification.NotificationSettingsStore
import com.personalfinance.placeholder.presentation.components.SectionPlaceholderState
import com.personalfinance.placeholder.presentation.home.HomeUiState
import com.personalfinance.placeholder.presentation.screens.HomeDashboardContent
import com.personalfinance.placeholder.presentation.screens.SettingsScreen
import com.personalfinance.placeholder.presentation.settings.BackupViewModel
import com.personalfinance.placeholder.presentation.theme.PersonalFinanceTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EndToEndUiSmokeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()
    private val fixedClock = Clock.fixed(Instant.ofEpochMilli(1_780_000_000_000L), ZoneOffset.UTC)

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var backupRepository: BackupRepositoryImpl
    private lateinit var tempBackupFile: File

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        backupRepository = BackupRepositoryImpl(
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
            settingsStore = NotificationSettingsStore(context),
            codec = BackupJsonCodec(),
            csvExporter = TransactionCsvExporter(),
            clock = fixedClock,
            zoneId = ZoneOffset.UTC
        )
        tempBackupFile = File.createTempFile("ludes-ui-smoke-", ".json", context.cacheDir)
        tempBackupFile.writeText(BackupJsonCodec().encode(sampleBackupPayload()))
    }

    @After
    fun tearDown() {
        tempBackupFile.delete()
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `dark theme provides distinct high contrast surfaces and renders home empty state cleanly`() {
        var lightBg = 0L
        var darkBg = 0L
        composeTestRule.setContent {
            PersonalFinanceTheme(darkTheme = false) {
                lightBg = MaterialTheme.colorScheme.background.value.toLong()
            }
            PersonalFinanceTheme(darkTheme = true) {
                darkBg = MaterialTheme.colorScheme.background.value.toLong()
                Surface(modifier = Modifier.fillMaxSize()) {
                    HomeDashboardContent(
                        uiState = HomeUiState(
                            isLoading = false,
                            activeAccountCount = 0,
                            currentMonthLabel = "Desember 2026"
                        ),
                        snackbarHostState = SnackbarHostState(),
                        onQuickAddClick = {},
                        onOpenTransactions = {},
                        onOpenAnalytics = {},
                        onOpenAccounts = {},
                        onOpenNotificationCenter = {}
                    )
                }
            }
        }

        assertNotEquals(lightBg, darkBg)
        composeTestRule.onNodeWithText("Total Balance (0 active accounts)").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_lazy_column").performScrollToNode(
            hasText("No accounts yet. Open Accounts to create your BCA, SeaBank, e-wallet, or Cash ledger.")
        )
        composeTestRule.onNodeWithText(
            "No accounts yet. Open Accounts to create your BCA, SeaBank, e-wallet, or Cash ledger."
        ).assertIsDisplayed()
    }

    @Test
    fun `empty placeholder exposes heading semantics even under large accessibility font scale`() {
        composeTestRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 1f, fontScale = 1.5f)) {
                PersonalFinanceTheme(darkTheme = true) {
                    SectionPlaceholderState(
                        icon = Icons.Outlined.BarChart,
                        title = "No analytics yet",
                        description = "Record income or expenses in your accounts.",
                        nextStepHint = "Create an account in Accounts"
                    )
                }
            }
        }

        composeTestRule
            .onNodeWithText("No analytics yet")
            .assertIsDisplayed()
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Heading))
    }

    @Test
    fun `settings screen shows backup controls and restore preview confirmation flow in dark mode`() {
        kotlinx.coroutines.runBlocking {
            db.categoryDao().insertAllIgnore(DefaultCategorySeeder.defaultCategories())
            db.categoryRuleDao().insertAllIgnore(DefaultCategoryRuleSeeder.defaultRules(0L))
            db.notificationSourceDao().insertAllIgnore(DefaultNotificationSourceSeeder.defaultSources(0L))
        }
        val backupViewModel = BackupViewModel(context, backupRepository, fixedClock, ZoneOffset.UTC)

        composeTestRule.setContent {
            PersonalFinanceTheme(darkTheme = true) {
                SettingsScreen(backupViewModel = backupViewModel)
            }
        }

        composeTestRule.onNodeWithText("Backup & Restore").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Export full JSON backup").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Restore from JSON backup").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Export transactions to CSV").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("1.0.0 (LUDES Offline-First)").performScrollTo().assertIsDisplayed()

        backupViewModel.inspectBackupUri(Uri.fromFile(tempBackupFile))
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            backupViewModel.uiState.value.pendingPreview != null
        }

        composeTestRule.onNodeWithText("Backup Preview").assertIsDisplayed()
        composeTestRule.onNodeWithText("Full Replace (Recommended for empty database)").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Replace All Data").assertIsNotEnabled()

        composeTestRule.onNodeWithText("I understand this will overwrite all local data").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Replace All Data").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            backupViewModel.uiState.value.statusMessage != null
        }
        composeTestRule.onNodeWithText("Dismiss").performScrollTo().assertIsDisplayed()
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
                amount = 25_000L,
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
        )
    )
}
