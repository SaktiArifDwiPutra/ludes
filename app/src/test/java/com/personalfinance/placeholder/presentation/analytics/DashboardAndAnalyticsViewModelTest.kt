package com.personalfinance.placeholder.presentation.analytics

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.data.local.entity.NotificationCandidateEntity
import com.personalfinance.placeholder.data.repository.AccountRepositoryImpl
import com.personalfinance.placeholder.data.repository.CategoryRepositoryImpl
import com.personalfinance.placeholder.data.repository.NotificationRepositoryImpl
import com.personalfinance.placeholder.data.repository.TransactionRepositoryImpl
import com.personalfinance.placeholder.domain.analytics.AnalyticsPeriod
import com.personalfinance.placeholder.domain.analytics.FinanceAnalyticsCalculator
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.CandidateStatus
import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.OwnershipConfidence
import com.personalfinance.placeholder.domain.model.TransactionType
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
class DashboardAndAnalyticsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val jakartaZone = ZoneId.of("Asia/Jakarta")
    private val fixedInstant = ZonedDateTime.of(2026, 6, 15, 14, 0, 0, 0, jakartaZone).toInstant()
    private val fixedClock = Clock.fixed(fixedInstant, jakartaZone)

    private lateinit var db: AppDatabase
    private lateinit var accountRepository: AccountRepositoryImpl
    private lateinit var categoryRepository: CategoryRepositoryImpl
    private lateinit var transactionRepository: TransactionRepositoryImpl
    private lateinit var notificationRepository: NotificationRepositoryImpl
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
        categoryRepository = CategoryRepositoryImpl(db.categoryDao())
        transactionRepository = TransactionRepositoryImpl(
            database = db,
            transactionDao = db.transactionDao(),
            accountDao = db.accountDao(),
            categoryDao = db.categoryDao(),
            clock = fixedClock
        )
        notificationRepository = NotificationRepositoryImpl(
            database = db,
            sourceDao = db.notificationSourceDao(),
            ownershipDao = db.accountOwnershipDao(),
            candidateDao = db.notificationCandidateDao(),
            dedupDao = db.notificationDedupDao(),
            accountDao = db.accountDao(),
            transactionRepository = transactionRepository,
            clock = fixedClock
        )

        val calculator = FinanceAnalyticsCalculator()
        homeViewModel = HomeViewModel(
            accountRepository = accountRepository,
            transactionRepository = transactionRepository,
            categoryRepository = categoryRepository,
            notificationRepository = notificationRepository,
            analyticsCalculator = calculator,
            clock = fixedClock,
            zoneId = jakartaZone
        )
        analyticsViewModel = AnalyticsViewModel(
            transactionRepository = transactionRepository,
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            analyticsCalculator = calculator,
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
    fun `HomeViewModel and AnalyticsViewModel compute figures from real DB records and exclude transfers`() = runTest {
        val bca = (accountRepository.createAccount("BCA", AccountType.BANK, 2_000_000L, 1L, BalanceMode.CALCULATED) as AppResult.Success).data
        val gopay = (accountRepository.createAccount("GoPay", AccountType.EWALLET, 500_000L, 1L, BalanceMode.CALCULATED) as AppResult.Success).data

        val juneSalaryTime = ZonedDateTime.of(2026, 6, 1, 9, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val juneCoffeeTime = ZonedDateTime.of(2026, 6, 10, 15, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val mayDinnerTime = ZonedDateTime.of(2026, 5, 20, 19, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()

        assertTrue(
            transactionRepository.createIncomeOrExpense(
                type = TransactionType.INCOME,
                amount = 5_000_000L,
                accountId = bca.id,
                categoryId = DefaultCategorySeeder.stableUuid("salary"),
                description = "June Salary",
                merchant = "Company",
                occurredAt = juneSalaryTime,
                note = null
            ) is AppResult.Success
        )
        assertTrue(
            transactionRepository.createIncomeOrExpense(
                type = TransactionType.EXPENSE,
                amount = 45_000L,
                accountId = gopay.id,
                categoryId = DefaultCategorySeeder.stableUuid("food_drinks"),
                description = "Morning Coffee",
                merchant = "Kopi Kenangan",
                occurredAt = juneCoffeeTime,
                note = null
            ) is AppResult.Success
        )
        assertTrue(
            transactionRepository.createIncomeOrExpense(
                type = TransactionType.EXPENSE,
                amount = 120_000L,
                accountId = bca.id,
                categoryId = DefaultCategorySeeder.stableUuid("food_drinks"),
                description = "May Dinner",
                merchant = "Sate Khas",
                occurredAt = mayDinnerTime,
                note = null
            ) is AppResult.Success
        )
        // Internal transfer with Rp 2.500 fee: principal 1.000.000 must be excluded from cashflow; fee counts as expense
        assertTrue(
            transactionRepository.createTransfer(
                fromAccountId = bca.id,
                toAccountId = gopay.id,
                amount = 1_000_000L,
                feeAmount = 2_500L,
                feeCategoryId = DefaultCategorySeeder.stableUuid("other_expense"),
                description = "Top Up GoPay",
                occurredAt = juneCoffeeTime + 1_000L,
                note = null
            ) is AppResult.Success
        )

        db.notificationCandidateDao().upsert(
            NotificationCandidateEntity(
                id = "cand-1",
                sourcePackage = "com.bca.mybca.omni.android",
                sourceAppLabel = "myBCA",
                classification = NotificationClassification.SUCCESSFUL,
                proposedType = TransactionType.EXPENSE,
                amount = 10_000L,
                currency = "IDR",
                merchant = "shoping",
                description = "Spent 10.000 at shoping",
                senderLabel = null,
                recipientName = null,
                destinationInstitution = null,
                destinationIdentifier = null,
                referenceNumber = null,
                suggestedSourceAccountId = bca.id,
                suggestedDestinationAccountId = null,
                ownershipConfidence = OwnershipConfidence.LOW,
                ownershipReason = "Unverified format",
                notificationPostedAt = juneCoffeeTime,
                extractedOccurredAt = juneCoffeeTime,
                dedupFingerprint = "fp-1",
                androidNotificationKey = "k-1",
                status = CandidateStatus.PENDING_REVIEW,
                linkedTransactionId = null,
                linkedTransferGroupId = null,
                suggestedCategoryId = null,
                reviewReason = "Format not yet verified",
                createdAt = juneCoffeeTime,
                updatedAt = juneCoffeeTime
            )
        )

        val homeState = homeViewModel.uiState.first {
            !it.isLoading && it.pendingReviewCount == 1 && it.recentTransactions.size == 5
        }
        assertFalse(homeState.isLoading)
        // Total net worth = (2.000.000 + 5.000.000 - 120.000 - 1.000.000 - 2.500) + (500.000 - 45.000 + 1.000.000) = 7.332.500
        assertEquals(7_332_500L, homeState.totalNetWorth)
        assertEquals(5_000_000L, homeState.currentMonthSummary.totalIncome)
        assertEquals(47_500L, homeState.currentMonthSummary.totalExpense)
        assertEquals(4_952_500L, homeState.currentMonthSummary.netCashflow)
        assertEquals(1, homeState.currentMonthSummary.excludedTransferCount)
        assertEquals(1, homeState.pendingReviewCount)
        assertEquals(5, homeState.recentTransactions.size)

        // Quick Add from Home updates balances & monthly summary live
        var quickAddSuccess = false
        homeViewModel.saveQuickIncomeOrExpense(
            type = TransactionType.EXPENSE,
            amountRaw = "25.000",
            accountId = gopay.id,
            categoryId = DefaultCategorySeeder.stableUuid("transportation"),
            description = "Grab Ride",
            merchant = "Grab",
            occurredAt = juneCoffeeTime + 2_000L,
            note = "",
            onSuccess = { quickAddSuccess = true }
        )
        val updatedHome = homeViewModel.uiState.first { it.currentMonthSummary.totalExpense == 72_500L }
        assertEquals(true, quickAddSuccess)
        assertEquals(7_307_500L, updatedHome.totalNetWorth)

        // Analytics THIS_MONTH reflects live DB including Quick Add
        val analyticsJune = analyticsViewModel.uiState.first { !it.isLoading && it.periodSummary.totalExpense == 72_500L }
        assertEquals(5_000_000L, analyticsJune.periodSummary.totalIncome)
        assertEquals(1, analyticsJune.periodSummary.excludedTransferCount)
        assertEquals("Food & Drinks", analyticsJune.categoryBreakdown.first().categoryName)
        assertEquals(45_000L, analyticsJune.categoryBreakdown.first().amount)
        assertEquals("Kopi Kenangan", analyticsJune.merchantSummary.first().displayName)

        // Switch Analytics to LAST_MONTH
        analyticsViewModel.selectPeriod(AnalyticsPeriod.LAST_MONTH)
        val analyticsMay = analyticsViewModel.uiState.first { it.selectedPeriod == AnalyticsPeriod.LAST_MONTH }
        assertEquals(0L, analyticsMay.periodSummary.totalIncome)
        assertEquals(120_000L, analyticsMay.periodSummary.totalExpense)
        assertEquals("Sate Khas", analyticsMay.merchantSummary.single().displayName)

        // Switch Analytics to ALL_TIME filtered by GoPay account (excludes BCA income & May Dinner)
        analyticsViewModel.selectPeriod(AnalyticsPeriod.ALL_TIME)
        analyticsViewModel.selectAccount(gopay.id)
        val gopayAllTime = analyticsViewModel.uiState.first {
            it.selectedPeriod == AnalyticsPeriod.ALL_TIME && it.selectedAccountId == gopay.id
        }
        assertEquals(0L, gopayAllTime.periodSummary.totalIncome)
        assertEquals(70_000L, gopayAllTime.periodSummary.totalExpense)
        assertEquals(1, gopayAllTime.periodSummary.excludedTransferCount)
    }
}

