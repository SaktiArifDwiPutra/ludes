package com.personalfinance.placeholder.presentation.planner

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.data.repository.AccountRepositoryImpl
import com.personalfinance.placeholder.data.repository.CategoryRepositoryImpl
import com.personalfinance.placeholder.data.repository.PlannerRepositoryImpl
import com.personalfinance.placeholder.data.repository.TransactionRepositoryImpl
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.PlanStatus
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.planner.PlanReconciliationCalculator
import com.personalfinance.placeholder.domain.planner.PlannerProjectionCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PlannerRepositoryAndViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val jakartaZone = ZoneId.of("Asia/Jakarta")
    private val fixedInstant = ZonedDateTime.of(2026, 12, 10, 12, 0, 0, 0, jakartaZone).toInstant()
    private val fixedClock = Clock.fixed(fixedInstant, jakartaZone)

    private lateinit var db: AppDatabase
    private lateinit var accountRepository: AccountRepositoryImpl
    private lateinit var categoryRepository: CategoryRepositoryImpl
    private lateinit var transactionRepository: TransactionRepositoryImpl
    private lateinit var plannerRepository: PlannerRepositoryImpl
    private lateinit var viewModel: PlannerViewModel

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
        categoryRepository = CategoryRepositoryImpl(db.categoryDao())
        transactionRepository = TransactionRepositoryImpl(
            database = db,
            transactionDao = db.transactionDao(),
            accountDao = db.accountDao(),
            categoryDao = db.categoryDao(),
            clock = fixedClock
        )
        plannerRepository = PlannerRepositoryImpl(
            database = db,
            planDao = db.financialPlanDao(),
            itemDao = db.plannedItemDao(),
            categoryDao = db.categoryDao(),
            clock = fixedClock
        )
        viewModel = PlannerViewModel(
            plannerRepository = plannerRepository,
            transactionRepository = transactionRepository,
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            projectionCalculator = PlannerProjectionCalculator(),
            reconciliationCalculator = PlanReconciliationCalculator(),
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
    fun `creating plans, updating items, and recording actual transactions stay strictly isolated and update projections reactively`() = runTest {
        val bca = (accountRepository.createAccount("BCA", AccountType.BANK, 2_000_000L, 1L, BalanceMode.CALCULATED) as AppResult.Success).data
        val foodCat = DefaultCategorySeeder.stableUuid("food_drinks")
        val billsCat = DefaultCategorySeeder.stableUuid("bills")

        val (startMillis, endMillis) = viewModel.defaultNewPlanDates()
        var planSaved = false
        viewModel.savePlan(
            editingPlanId = null,
            name = "Desember 2026",
            startDateMillis = startMillis,
            endDateMillis = endMillis,
            startingFundsRaw = "1000000",
            status = PlanStatus.ACTIVE,
            note = "Year-end plan",
            onSuccess = { planSaved = true }
        )

        val stateWithPlan = viewModel.uiState.first { !it.isLoading && it.selectedPlan != null }
        assertTrue(planSaved)
        val plan = stateWithPlan.selectedPlan!!
        assertEquals(2_000_000L, stateWithPlan.currentNetWorthSuggestion)

        // Add planned income + bill + savings allocation
        assertTrue(
            plannerRepository.upsertPlannedItem(
                id = null,
                planId = plan.id,
                kind = PlannedItemKind.INCOME,
                name = "December Salary",
                amount = 6_000_000L,
                dueDateMillis = startMillis + 1000L,
                categoryId = DefaultCategorySeeder.stableUuid("salary"),
                sourceOrPayee = "Employer",
                priority = PlannedPriority.NEEDS,
                status = PlannedItemStatus.EXPECTED,
                note = null
            ) is AppResult.Success
        )
        assertTrue(
            plannerRepository.upsertPlannedItem(
                id = null,
                planId = plan.id,
                kind = PlannedItemKind.EXPENSE,
                name = "Electricity Bill",
                amount = 500_000L,
                dueDateMillis = LocalDate.of(2026, 12, 5).atStartOfDay(jakartaZone).toInstant().toEpochMilli(),
                categoryId = billsCat,
                sourceOrPayee = "PLN",
                priority = PlannedPriority.MANDATORY,
                status = PlannedItemStatus.PLANNED,
                note = null
            ) is AppResult.Success
        )
        assertTrue(
            plannerRepository.upsertPlannedItem(
                id = null,
                planId = plan.id,
                kind = PlannedItemKind.EXPENSE,
                name = "Emergency Savings",
                amount = 1_000_000L,
                dueDateMillis = startMillis + 2000L,
                categoryId = null,
                sourceOrPayee = null,
                priority = PlannedPriority.SAVINGS,
                status = PlannedItemStatus.PLANNED,
                note = null
            ) is AppResult.Success
        )

        val stateWithItems = viewModel.uiState.first { it.items.size == 3 }
        assertEquals(6_000_000L, stateWithItems.projection.totalExpectedIncome)
        assertEquals(500_000L, stateWithItems.projection.totalConsumptionExpenses)
        assertEquals(1_000_000L, stateWithItems.projection.totalSavingsAllocation)
        assertEquals(5_500_000L, stateWithItems.projection.projectedRemaining)

        // Planned items MUST NOT modify actual account balance or actual transactions
        val actualBalanceBefore = accountRepository.observeAccountBalances(false).first().single().computedBalance
        assertEquals(2_000_000L, actualBalanceBefore)
        assertTrue(transactionRepository.observeAllTransactions().first().isEmpty())

        // Configure Living Budget (Rp2.200.000, Food only) and record a real Food expense of Rp220.000
        assertTrue(
            plannerRepository.updateLivingBudgetConfig(
                planId = plan.id,
                livingBudgetAmount = 2_200_000L,
                emergencyReserveAmount = 300_000L,
                rolloverEnabled = false,
                rolloverAmount = 0L,
                livingBudgetCategoryIds = setOf(foodCat)
            ) is AppResult.Success
        )
        assertTrue(
            transactionRepository.createIncomeOrExpense(
                type = TransactionType.EXPENSE,
                amount = 220_000L,
                accountId = bca.id,
                categoryId = foodCat,
                description = "Lunch",
                merchant = "Warung",
                occurredAt = fixedInstant.toEpochMilli(),
                note = null
            ) is AppResult.Success
        )

        // Remaining = 2.200.000 - 220.000 = 1.980.000; Dec 10..31 = 22 days left -> daily = 90.000
        val updatedState = viewModel.uiState.first {
            it.livingBudget.totalSpendableLivingBudget == 2_200_000L &&
                it.livingBudget.actualEligibleSpending == 220_000L
        }
        assertEquals(1_980_000L, updatedState.livingBudget.remainingLivingBudget)
        assertEquals(22L, updatedState.livingBudget.remainingDays)
        assertEquals(90_000L, updatedState.livingBudget.dailyAllowance)
        // Actual account balance only reflects the real Rp220.000 expense, never planned bills/savings
        assertEquals(1_780_000L, updatedState.currentNetWorthSuggestion)
    }

    @Test
    fun `rejects invalid plan and item inputs and cascades deletion cleanly`() = runTest {
        val badPlan = plannerRepository.createPlan(" ", 2026, 12, 100L, 200L, 0L)
        assertTrue(badPlan is AppResult.Error)

        val validPlan = (
            plannerRepository.createPlan("Test", 2026, 12, 100L, 200L, 0L) as AppResult.Success
            ).data

        val badItem = plannerRepository.upsertPlannedItem(
            id = null,
            planId = validPlan.id,
            kind = PlannedItemKind.INCOME,
            name = "Salary",
            amount = 0L,
            dueDateMillis = 150L,
            categoryId = null,
            sourceOrPayee = null,
            priority = PlannedPriority.NEEDS,
            status = PlannedItemStatus.EXPECTED,
            note = null
        )
        assertTrue(badItem is AppResult.Error)

        assertTrue(
            plannerRepository.upsertPlannedItem(
                id = null,
                planId = validPlan.id,
                kind = PlannedItemKind.INCOME,
                name = "Salary",
                amount = 1_000_000L,
                dueDateMillis = 150L,
                categoryId = null,
                sourceOrPayee = null,
                priority = PlannedPriority.NEEDS,
                status = PlannedItemStatus.EXPECTED,
                note = null
            ) is AppResult.Success
        )

        assertTrue(plannerRepository.deletePlan(validPlan.id) is AppResult.Success)
        assertTrue(plannerRepository.observePlannedItems(validPlan.id).first().isEmpty())
    }
}

