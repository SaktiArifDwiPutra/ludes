package com.personalfinance.placeholder.presentation.transactions

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.data.repository.AccountRepositoryImpl
import com.personalfinance.placeholder.data.repository.CategoryRepositoryImpl
import com.personalfinance.placeholder.data.repository.CategoryRuleRepositoryImpl
import com.personalfinance.placeholder.data.repository.TransactionRepositoryImpl
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TransactionsViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val jakartaZone: ZoneId = ZoneId.of("Asia/Jakarta")
    private val fixedInstant = ZonedDateTime.of(2026, 6, 15, 10, 0, 0, 0, jakartaZone).toInstant()
    private val fixedClock = Clock.fixed(fixedInstant, jakartaZone)

    private lateinit var db: AppDatabase
    private lateinit var accountRepository: AccountRepositoryImpl
    private lateinit var categoryRepository: CategoryRepositoryImpl
    private lateinit var transactionRepository: TransactionRepositoryImpl
    private lateinit var viewModel: TransactionsViewModel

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
        val categoryRuleRepository = CategoryRuleRepositoryImpl(
            database = db,
            categoryRuleDao = db.categoryRuleDao(),
            categoryDao = db.categoryDao(),
            clock = fixedClock
        )
        transactionRepository = TransactionRepositoryImpl(
            database = db,
            transactionDao = db.transactionDao(),
            accountDao = db.accountDao(),
            categoryDao = db.categoryDao(),
            clock = fixedClock
        )
        viewModel = TransactionsViewModel(
            transactionRepository = transactionRepository,
            accountRepository = accountRepository,
            categoryRepository = categoryRepository,
            categoryRuleRepository = categoryRuleRepository,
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
    fun `transactions are grouped by local date in descending order`() = runTest {
        val acc = (accountRepository.createAccount(
            name = "Cash",
            type = AccountType.CASH,
            openingBalance = 500_000L,
            openingBalanceDate = fixedInstant.toEpochMilli(),
            balanceMode = BalanceMode.CALCULATED
        ) as AppResult.Success).data

        val day1Millis = ZonedDateTime.of(2026, 6, 10, 12, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()
        val day2Millis = ZonedDateTime.of(2026, 6, 15, 9, 0, 0, 0, jakartaZone).toInstant().toEpochMilli()

        transactionRepository.createIncomeOrExpense(
            type = TransactionType.EXPENSE,
            amount = 20_000L,
            accountId = acc.id,
            categoryId = null,
            description = "Older snack",
            merchant = null,
            occurredAt = day1Millis,
            note = null
        )
        transactionRepository.createIncomeOrExpense(
            type = TransactionType.EXPENSE,
            amount = 35_000L,
            accountId = acc.id,
            categoryId = null,
            description = "Today lunch",
            merchant = null,
            occurredAt = day2Millis,
            note = null
        )

        val state = viewModel.uiState.first { !it.isLoading && it.totalMatchedCount == 2 }
        assertEquals(2, state.dayGroups.size)
        assertEquals(LocalDate.of(2026, 6, 15), state.dayGroups[0].date)
        assertEquals(LocalDate.of(2026, 6, 10), state.dayGroups[1].date)
        assertEquals("Today lunch", state.dayGroups[0].items.single().transaction.description)
    }

    @Test
    fun `saveIncomeOrExpense sets validation error on zero amount`() = runTest {
        var succeeded = false
        viewModel.saveIncomeOrExpense(
            editingId = null,
            type = TransactionType.EXPENSE,
            amountRaw = "0",
            accountId = "some-id",
            categoryId = null,
            description = "Test",
            merchant = "",
            occurredAt = Instant.now(fixedClock).toEpochMilli(),
            note = "",
            onSuccess = { succeeded = true }
        )

        val state = viewModel.uiState.first { it.formErrorMessage != null }
        assertTrue(!succeeded)
        assertNotNull(state.formErrorMessage)
    }
}

