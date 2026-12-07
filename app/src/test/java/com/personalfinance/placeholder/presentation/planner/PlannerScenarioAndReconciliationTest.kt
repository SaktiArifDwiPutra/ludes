package com.personalfinance.placeholder.presentation.planner

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.data.repository.AccountRepositoryImpl
import com.personalfinance.placeholder.data.repository.CategoryRepositoryImpl
import com.personalfinance.placeholder.data.repository.NotificationRepositoryImpl
import com.personalfinance.placeholder.data.repository.PlannerRepositoryImpl
import com.personalfinance.placeholder.data.repository.TransactionRepositoryImpl
import com.personalfinance.placeholder.domain.analytics.FinanceAnalyticsCalculator
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.planner.PlanReconciliationCalculator
import com.personalfinance.placeholder.domain.planner.PlannerProjectionCalculator
import com.personalfinance.placeholder.domain.planner.ScenarioPreset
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
import org.junit.Assert.assertNull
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
class PlannerScenarioAndReconciliationTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val jakartaZone = ZoneId.of("Asia/Jakarta")
    private val fixedInstant = ZonedDateTime.of(2026, 12, 10, 12, 0, 0, 0, jakartaZone).toInstant()
    private val fixedClock = Clock.fixed(fixedInstant, jakartaZone)

    private lateinit var db: AppDatabase
    private lateinit var accountRepository: AccountRepositoryImpl
    private lateinit var categoryRepository: CategoryRepositoryImpl
    private lateinit var transactionRepository: TransactionRepositoryImpl
    private lateinit var plannerRepository: PlannerRepositoryImpl
    private lateinit var plannerViewModel: PlannerViewModel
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

        accountRepository = AccountRepositoryImpl(db, db.accountDao(), db.balanceAdjustmentDao(), fixedClock)
        categoryRepository = CategoryRepositoryImpl(db.categoryDao())
        transactionRepository = TransactionRepositoryImpl(db, db.transactionDao(), db.accountDao(), db.categoryDao(), fixedClock)
        plannerRepository = PlannerRepositoryImpl(db, db.financialPlanDao(), db.plannedItemDao(), db.categoryDao(), fixedClock)

        val notificationRepo = NotificationRepositoryImpl(
            database = db,
            sourceDao = db.notificationSourceDao(),
            ownershipDao = db.accountOwnershipDao(),
            candidateDao = db.notificationCandidateDao(),
            dedupDao = db.notificationDedupDao(),
            accountDao = db.accountDao(),
            transactionRepository = transactionRepository,
            clock = fixedClock
        )
        plannerViewModel = PlannerViewModel(
            plannerRepository = plannerRepository,
            transactionRepository = transactionRepository,
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            projectionCalculator = PlannerProjectionCalculator(),
            reconciliationCalculator = PlanReconciliationCalculator(),
            clock = fixedClock,
            zoneId = jakartaZone
        )
        homeViewModel = HomeViewModel(
            accountRepository = accountRepository,
            transactionRepository = transactionRepository,
            categoryRepository = categoryRepository,
            notificationRepository = notificationRepo,
            analyticsCalculator = FinanceAnalyticsCalculator(),
            clock = fixedClock,
            zoneId = jakartaZone
        )
        analyticsViewModel = AnalyticsViewModel(
            transactionRepository = transactionRepository,
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            analyticsCalculator = FinanceAnalyticsCalculator(),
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
    fun `cloning, modifying, and applying scenarios preserve isolation and actual ledger totals`() = runTest {
        val acc = (accountRepository.createAccount("BCA", AccountType.BANK, 2_000_000L, 1L, BalanceMode.CALCULATED) as AppResult.Success).data
        val start = ZonedDateTime.of(2026, 12, 1, 0, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val end = ZonedDateTime.of(2026, 12, 31, 23, 59, 59, 0, jakartaZone).toInstant().toEpochMilli()

        val plan = (plannerRepository.createPlan(
            name = "Desember 2026",
            periodYear = 2026,
            periodMonth = 12,
            startDateMillis = start,
            endDateMillis = end,
            startingFunds = 1_000_000L,
            livingBudgetAmount = 1_200_000L,
            emergencyReserveAmount = 300_000L
        ) as AppResult.Success).data

        plannerRepository.upsertPlannedItem(
            id = null, planId = plan.id, kind = PlannedItemKind.INCOME, name = "Salary",
            amount = 5_000_000L, dueDateMillis = start + 1_000L, categoryId = null,
            sourceOrPayee = "Work", priority = PlannedPriority.NEEDS, status = PlannedItemStatus.EXPECTED, note = null
        )
        plannerRepository.upsertPlannedItem(
            id = null, planId = plan.id, kind = PlannedItemKind.INCOME, name = "Side Project",
            amount = 1_500_000L, dueDateMillis = start + 2_000L, categoryId = null,
            sourceOrPayee = "Client", priority = PlannedPriority.NEEDS, status = PlannedItemStatus.UNCERTAIN, note = null
        )

        val scenario = (plannerRepository.clonePlanAsScenario(
            sourcePlanId = plan.id,
            scenarioName = "No Uncertain Income",
            preset = ScenarioPreset.DROP_UNCERTAIN_INCOME
        ) as AppResult.Success).data

        assertFalse(scenario.isPrimary)
        assertEquals(plan.id, scenario.parentPlanId)

        // Primary plans flow and Home/Analytics stay strictly isolated from scenario clones
        assertEquals(1, plannerRepository.observePrimaryPlans().first().size)
        val primaryItemsBefore = plannerRepository.observePlannedItems(plan.id).first()
        assertEquals(PlannedItemStatus.UNCERTAIN, primaryItemsBefore.first { it.name == "Side Project" }.status)

        // Add simulated expense to scenario
        plannerRepository.upsertPlannedItem(
            id = null, planId = scenario.id, kind = PlannedItemKind.EXPENSE, name = "New Phone",
            amount = 2_000_000L, dueDateMillis = start + 3_000L, categoryId = null,
            sourceOrPayee = "Store", priority = PlannedPriority.WANTS, status = PlannedItemStatus.PLANNED, note = null
        )
        assertEquals(2, plannerRepository.observePlannedItems(plan.id).first().size)
        assertEquals(3, plannerRepository.observePlannedItems(scenario.id).first().size)

        val homeState = homeViewModel.uiState.first { !it.isLoading }
        val analyticsState = analyticsViewModel.uiState.first { !it.isLoading }
        assertEquals(acc.openingBalance, homeState.totalNetWorth)
        assertEquals(0L, analyticsState.periodSummary.totalExpense)

        val vmStateWithScenario = plannerViewModel.uiState.first { !it.isLoading && it.selectedScenario != null }
        assertEquals(-3_500_000L, vmStateWithScenario.scenarioComparison?.projectedRemainingDelta)

        // Explicit apply replaces primary plan items atomically without touching actual ledger
        assertTrue(plannerRepository.applyScenarioToPrimaryPlan(scenario.id) is AppResult.Success)
        val primaryItemsAfter = plannerRepository.observePlannedItems(plan.id).first()
        assertEquals(3, primaryItemsAfter.size)
        assertEquals(PlannedItemStatus.CANCELLED, primaryItemsAfter.first { it.name == "Side Project" }.status)
        assertEquals(0L, analyticsViewModel.uiState.first { !it.isLoading }.periodSummary.totalExpense)
    }

    @Test
    fun `linking and unlinking actual transaction enforce 1-to-1 integrity without creating duplicates`() = runTest {
        val acc = (accountRepository.createAccount("SeaBank", AccountType.BANK, 3_000_000L, 1L, BalanceMode.CALCULATED) as AppResult.Success).data
        val billsCat = DefaultCategorySeeder.stableUuid("bills")
        val start = ZonedDateTime.of(2026, 12, 1, 0, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val end = ZonedDateTime.of(2026, 12, 31, 23, 59, 59, 0, jakartaZone).toInstant().toEpochMilli()

        val plan = (plannerRepository.createPlan("Desember", 2026, 12, start, end, 1_000_000L) as AppResult.Success).data
        val plnItem = (plannerRepository.upsertPlannedItem(
            id = null, planId = plan.id, kind = PlannedItemKind.EXPENSE, name = "Listrik PLN",
            amount = 500_000L, dueDateMillis = start + 86_400_000L, categoryId = billsCat,
            sourceOrPayee = "PLN", priority = PlannedPriority.MANDATORY, status = PlannedItemStatus.PLANNED, note = null
        ) as AppResult.Success).data
        val waterItem = (plannerRepository.upsertPlannedItem(
            id = null, planId = plan.id, kind = PlannedItemKind.EXPENSE, name = "Air PDAM",
            amount = 150_000L, dueDateMillis = start + 172_800_000L, categoryId = billsCat,
            sourceOrPayee = "PDAM", priority = PlannedPriority.MANDATORY, status = PlannedItemStatus.PLANNED, note = null
        ) as AppResult.Success).data

        val actualTx = (transactionRepository.createIncomeOrExpense(
            type = TransactionType.EXPENSE,
            amount = 525_000L, // Differs from 500,000 planned
            accountId = acc.id,
            categoryId = billsCat,
            description = "Bayar PLN Desember",
            merchant = "PLN",
            occurredAt = start + 90_000_000L,
            note = null
        ) as AppResult.Success).data

        // Link actualTx -> plnItem
        assertTrue(plannerRepository.linkTransactionToPlannedItem(plnItem.id, actualTx.id) is AppResult.Success)
        val allTx = transactionRepository.observeAllTransactions().first()
        assertEquals(1, allTx.size) // Never creates a second transaction
        assertEquals(525_000L, allTx.single().amount) // Never changes actual transaction amount
        assertEquals(plnItem.id, allTx.single().linkedPlannedItemId)

        val updatedPln = plannerRepository.observePlannedItems(plan.id).first().first { it.id == plnItem.id }
        assertEquals(actualTx.id, updatedPln.linkedTransactionId)
        assertEquals(PlannedItemStatus.PAID, updatedPln.status)

        val vmReconciliation = plannerViewModel.uiState.first { !it.isLoading && it.reconciliation.linkedCount == 1 }.reconciliation
        assertEquals(25_000L, vmReconciliation.rows.first { it.plannedItem.id == plnItem.id }.varianceAmount)

        // Reject double-linking the same transaction to a second item
        val doubleLinkAttempt = plannerRepository.linkTransactionToPlannedItem(waterItem.id, actualTx.id)
        assertTrue(doubleLinkAttempt is AppResult.Error)

        // Deleting the actual transaction cleanly clears planned item's linkedTransactionId
        assertTrue(transactionRepository.deleteTransaction(actualTx.id) is AppResult.Success)
        val afterDelete = plannerRepository.observePlannedItems(plan.id).first().first { it.id == plnItem.id }
        assertNull(afterDelete.linkedTransactionId)
    }
}
