package com.personalfinance.placeholder.presentation.planner

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.data.repository.AccountRepositoryImpl
import com.personalfinance.placeholder.data.repository.CalculationSheetRepositoryImpl
import com.personalfinance.placeholder.data.repository.CategoryRepositoryImpl
import com.personalfinance.placeholder.data.repository.NotificationRepositoryImpl
import com.personalfinance.placeholder.data.repository.TransactionRepositoryImpl
import com.personalfinance.placeholder.domain.analytics.FinanceAnalyticsCalculator
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.sheet.CalculationSheetEngine
import com.personalfinance.placeholder.domain.sheet.CalculationSheetParser
import com.personalfinance.placeholder.domain.sheet.MoneyRange
import com.personalfinance.placeholder.presentation.analytics.AnalyticsViewModel
import com.personalfinance.placeholder.presentation.home.HomeViewModel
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CalculationSheetRepositoryAndRegressionTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val jakartaZone = ZoneId.of("Asia/Jakarta")
    private val fixedInstant = ZonedDateTime.of(2026, 12, 10, 10, 0, 0, 0, jakartaZone).toInstant()
    private val fixedClock = Clock.fixed(fixedInstant, jakartaZone)

    private lateinit var db: AppDatabase
    private lateinit var accountRepository: AccountRepositoryImpl
    private lateinit var transactionRepository: TransactionRepositoryImpl
    private lateinit var sheetRepository: CalculationSheetRepositoryImpl
    private lateinit var sheetViewModel: CalculationSheetViewModel
    private lateinit var homeViewModel: HomeViewModel
    private lateinit var analyticsViewModel: AnalyticsViewModel

    @Before
    fun setUp() = runTest {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db.categoryDao().insertAllIgnore(DefaultCategorySeeder.defaultCategories())

        accountRepository = AccountRepositoryImpl(
            database = db,
            accountDao = db.accountDao(),
            balanceAdjustmentDao = db.balanceAdjustmentDao(),
            clock = fixedClock
        )
        transactionRepository = TransactionRepositoryImpl(
            database = db,
            transactionDao = db.transactionDao(),
            accountDao = db.accountDao(),
            categoryDao = db.categoryDao(),
            clock = fixedClock
        )
        sheetRepository = CalculationSheetRepositoryImpl(
            database = db,
            dao = db.calculationSheetDao(),
            clock = fixedClock
        )
        val engine = CalculationSheetEngine(CalculationSheetParser())
        sheetViewModel = CalculationSheetViewModel(
            sheetRepository = sheetRepository,
            engine = engine,
            clock = fixedClock,
            zoneId = jakartaZone
        )

        val categoryRepository = CategoryRepositoryImpl(db.categoryDao())
        val notificationRepository = NotificationRepositoryImpl(
            database = db,
            sourceDao = db.notificationSourceDao(),
            ownershipDao = db.accountOwnershipDao(),
            candidateDao = db.notificationCandidateDao(),
            dedupDao = db.notificationDedupDao(),
            accountDao = db.accountDao(),
            transactionRepository = transactionRepository,
            clock = fixedClock
        )
        val analyticsCalc = FinanceAnalyticsCalculator()
        homeViewModel = HomeViewModel(
            accountRepository = accountRepository,
            transactionRepository = transactionRepository,
            categoryRepository = categoryRepository,
            notificationRepository = notificationRepository,
            analyticsCalculator = analyticsCalc,
            clock = fixedClock,
            zoneId = jakartaZone
        )
        analyticsViewModel = AnalyticsViewModel(
            transactionRepository = transactionRepository,
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            analyticsCalculator = analyticsCalc,
            clock = fixedClock,
            zoneId = jakartaZone
        )
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    @Test
    fun `persists multiline notebook, quick calc, reorder, date links, and undo redo without altering real balances`() = runTest {
        // Setup real ledger account & transaction BEFORE sheet operations
        val bca = (accountRepository.createAccount("BCA", AccountType.BANK, 2_000_000L, 1L, BalanceMode.CALCULATED) as AppResult.Success).data
        assertTrue(
            transactionRepository.createIncomeOrExpense(
                type = TransactionType.EXPENSE,
                amount = 50_000L,
                accountId = bca.id,
                categoryId = DefaultCategorySeeder.stableUuid("food_drinks"),
                description = "Real Lunch",
                merchant = "Warung",
                occurredAt = fixedInstant.toEpochMilli(),
                note = null
            ) is AppResult.Success
        )

        var created = false
        sheetViewModel.createSheet(
            title = "Perencanaan Desember",
            description = "Notebook harian",
            starterText = "700000\n-250000 (Abang)\n-100000 (Irl)\n-280000 (SPYL)\n-38000 (TPYL)",
            onSuccess = { created = true }
        )
        val initialState = sheetViewModel.uiState.first {
            !it.isLoading && it.selectedSheet?.evaluatedBlocks?.firstOrNull()?.evaluatedLines?.size == 5
        }
        assertTrue(created)
        val evalSheet = initialState.selectedSheet!!
        val firstBlock = evalSheet.evaluatedBlocks.single().block
        assertEquals(MoneyRange.exact(32_000L), evalSheet.finalProjectedBalance)

        // Quick calc append (-12000 Jajan) -> ending balance becomes 20.000
        sheetViewModel.quickAppendOperation(evalSheet.sheet.id, firstBlock, "-12000 (Jajan)")
        val afterQuick = sheetViewModel.uiState.first {
            it.selectedSheet?.finalProjectedBalance == MoneyRange.exact(20_000L)
        }
        assertTrue(afterQuick.canUndo)

        // Undo reverts to 32.000; Redo restores 20.000
        sheetViewModel.undo(evalSheet.sheet.id)
        val afterUndo = sheetViewModel.uiState.first {
            it.selectedSheet?.finalProjectedBalance == MoneyRange.exact(32_000L)
        }
        assertTrue(afterUndo.canRedo)

        sheetViewModel.redo(evalSheet.sheet.id)
        val afterRedo = sheetViewModel.uiState.first {
            it.selectedSheet?.finalProjectedBalance == MoneyRange.exact(20_000L)
        }

        // Add linked second block with estimated range & schedule date
        val updatedFirstBlock = afterRedo.selectedSheet!!.evaluatedBlocks.single().block
        var block2Added = false
        sheetViewModel.createBlock(
            sheetId = evalSheet.sheet.id,
            title = "Simulasi Cair",
            description = "Bonus & tagihan",
            sourceBlockId = updatedFirstBlock.id,
            initialRawText = "+800000..1000000 (Bonus)\n-120000 (Admin)",
            onSuccess = { block2Added = true }
        )
        val stateWithTwoBlocks = sheetViewModel.uiState.first {
            (it.selectedSheet?.evaluatedBlocks?.size ?: 0) == 2
        }
        assertTrue(block2Added)
        // Expected terminal ending balance: [20k + 800k - 120k, 20k + 1M - 120k] = [700k, 900k]
        assertEquals(MoneyRange(700_000L, 900_000L), stateWithTwoBlocks.selectedSheet!!.finalProjectedBalance)

        // Schedule block 2 to Dec 20 and assert Calendar entry appears
        val block2 = stateWithTwoBlocks.selectedSheet!!.evaluatedBlocks[1].block
        val dec20 = ZonedDateTime.of(2026, 12, 20, 9, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()
        var schedSaved = false
        sheetViewModel.updateBlockSchedule(block2.id, dec20, null, reminderEnabled = true) {
            schedSaved = true
        }
        val stateWithCal = sheetViewModel.uiState.first { it.calendarEntries.isNotEmpty() }
        assertTrue(schedSaved)
        assertEquals("Simulasi Cair", stateWithCal.calendarEntries.single().title)
        assertEquals(MoneyRange(700_000L, 900_000L), stateWithCal.calendarEntries.single().amountRange)

        // Move a line in block 1 and verify order persists in DB reload
        val blk1Latest = stateWithCal.selectedSheet!!.evaluatedBlocks[0].block
        sheetViewModel.moveLine(evalSheet.sheet.id, blk1Latest, blk1Latest.lines[1].id, +1)
        val reordered = sheetRepository.observeSheet(evalSheet.sheet.id).first()!!
        assertEquals("-100000 (Irl)", reordered.blocks[0].lines[1].rawText)
        assertEquals("-250000 (Abang)", reordered.blocks[0].lines[2].rawText)

        // CRITICAL REGRESSION: Actual transactions, balances, and analytics remain 100% untouched!
        val actualBalance = accountRepository.observeAccountBalances(false).first().single().computedBalance
        assertEquals(1_950_000L, actualBalance)
        assertEquals(1, transactionRepository.observeAllTransactions().first().size)

        val homeState = homeViewModel.uiState.first { !it.isLoading && it.recentTransactions.size == 1 }
        assertEquals(1_950_000L, homeState.totalNetWorth)
        assertEquals(50_000L, homeState.currentMonthSummary.totalExpense)
        assertEquals(0L, homeState.currentMonthSummary.totalIncome)

        val analyticsState = analyticsViewModel.uiState.first { !it.isLoading && it.periodSummary.totalExpense == 50_000L }
        assertFalse(analyticsState.isLoading)
        assertEquals(0L, analyticsState.periodSummary.totalIncome)
        assertEquals(50_000L, analyticsState.periodSummary.totalExpense)
    }
}

