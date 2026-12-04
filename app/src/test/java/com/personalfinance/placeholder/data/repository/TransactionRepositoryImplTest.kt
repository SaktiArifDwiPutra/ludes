package com.personalfinance.placeholder.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.TransactionFilter
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class TransactionRepositoryImplTest {

    private lateinit var db: AppDatabase
    private lateinit var accountRepository: AccountRepositoryImpl
    private lateinit var transactionRepository: TransactionRepositoryImpl
    private val fixedClock = Clock.fixed(Instant.ofEpochMilli(1_780_000_000_000L), ZoneOffset.UTC)

    private lateinit var bcaId: String
    private lateinit var danaId: String
    private lateinit var foodCategoryId: String
    private lateinit var billsCategoryId: String
    private lateinit var salaryCategoryId: String

    @Before
    fun setUp() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val defaults = DefaultCategorySeeder.defaultCategories()
        db.categoryDao().insertAllIgnore(defaults)

        foodCategoryId = defaults.first { it.name == "Food & Drinks" }.id
        billsCategoryId = defaults.first { it.name == "Bills" }.id
        salaryCategoryId = defaults.first { it.name == "Salary" }.id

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

        bcaId = (accountRepository.createAccount(
            name = "BCA",
            type = AccountType.BANK,
            openingBalance = 1_000_000L,
            openingBalanceDate = 1_780_000_000_000L,
            balanceMode = BalanceMode.CALCULATED
        ) as AppResult.Success).data.id

        danaId = (accountRepository.createAccount(
            name = "DANA",
            type = AccountType.EWALLET,
            openingBalance = 50_000L,
            openingBalanceDate = 1_780_000_000_000L,
            balanceMode = BalanceMode.CALCULATED
        ) as AppResult.Success).data.id
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `income and expense CRUD updates account balances accurately`() = runTest {
        val incomeRes = transactionRepository.createIncomeOrExpense(
            type = TransactionType.INCOME,
            amount = 5_000_000L,
            accountId = bcaId,
            categoryId = salaryCategoryId,
            description = "Monthly salary",
            merchant = "Employer",
            occurredAt = 1_780_000_100_000L,
            note = "May payroll"
        ) as AppResult.Success

        val expenseRes = transactionRepository.createIncomeOrExpense(
            type = TransactionType.EXPENSE,
            amount = 75_000L,
            accountId = bcaId,
            categoryId = foodCategoryId,
            description = "Lunch",
            merchant = "Sate Khas",
            occurredAt = 1_780_000_200_000L,
            note = null
        ) as AppResult.Success

        assertEquals(1_000_000L + 5_000_000L - 75_000L, balanceOf(bcaId))

        // Edit expense amount from 75.000 to 125.000
        val editRes = transactionRepository.updateIncomeOrExpense(
            id = expenseRes.data.id,
            type = TransactionType.EXPENSE,
            amount = 125_000L,
            accountId = bcaId,
            categoryId = foodCategoryId,
            description = "Team lunch",
            merchant = "Sate Khas",
            occurredAt = 1_780_000_200_000L,
            note = "Updated"
        )
        assertTrue(editRes is AppResult.Success)
        assertEquals(1_000_000L + 5_000_000L - 125_000L, balanceOf(bcaId))

        // Delete income entry
        assertTrue(transactionRepository.deleteTransaction(incomeRes.data.id) is AppResult.Success)
        assertEquals(1_000_000L - 125_000L, balanceOf(bcaId))
    }

    @Test
    fun `transfer with fee updates both accounts and excludes transfer from income or expense`() = runTest {
        val groupId = (transactionRepository.createTransfer(
            fromAccountId = bcaId,
            toAccountId = danaId,
            amount = 100_000L,
            feeAmount = 2_500L,
            feeCategoryId = billsCategoryId,
            description = "Top up DANA",
            occurredAt = 1_780_000_300_000L,
            note = "BI-FAST"
        ) as AppResult.Success).data

        // BCA: 1_000_000 - 100_000 - 2_500 = 897_500
        // DANA: 50_000 + 100_000 = 150_000
        assertEquals(897_500L, balanceOf(bcaId))
        assertEquals(150_000L, balanceOf(danaId))

        val all = transactionRepository.observeAllTransactions().first()
        val totalIncome = all.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val totalExpense = all.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val transferRows = all.filter { it.type == TransactionType.TRANSFER }

        assertEquals(0L, totalIncome)
        assertEquals(2_500L, totalExpense)
        assertEquals(2, transferRows.size)
        assertTrue(transferRows.any { it.transferDirection == TransferDirection.OUTGOING && it.accountId == bcaId })
        assertTrue(transferRows.any { it.transferDirection == TransferDirection.INCOMING && it.accountId == danaId })

        // Edit transfer: remove fee and change amount to 200_000
        val updateResult = transactionRepository.updateTransfer(
            transferGroupId = groupId,
            fromAccountId = bcaId,
            toAccountId = danaId,
            amount = 200_000L,
            feeAmount = 0L,
            feeCategoryId = null,
            description = "Top up DANA updated",
            occurredAt = 1_780_000_300_000L,
            note = null
        )
        assertTrue(updateResult is AppResult.Success)
        assertEquals(800_000L, balanceOf(bcaId))
        assertEquals(250_000L, balanceOf(danaId))
        assertEquals(2, transactionRepository.getTransactionsByTransferGroup(groupId).size)

        // Delete transfer by incoming leg id -> removes entire group
        val incomingLeg = transactionRepository.getTransactionsByTransferGroup(groupId)
            .first { it.transferDirection == TransferDirection.INCOMING }
        assertTrue(transactionRepository.deleteTransaction(incomingLeg.id) is AppResult.Success)
        assertEquals(1_000_000L, balanceOf(bcaId))
        assertEquals(50_000L, balanceOf(danaId))
        assertTrue(transactionRepository.observeAllTransactions().first().isEmpty())
    }

    @Test
    fun `filtering and search match merchant, description, type, account, category, date, and review status`() = runTest {
        val tx1 = (transactionRepository.createIncomeOrExpense(
            type = TransactionType.EXPENSE,
            amount = 45_000L,
            accountId = bcaId,
            categoryId = foodCategoryId,
            description = "Coffee",
            merchant = "Kopi Kenangan",
            occurredAt = 1_000_000L,
            note = "Morning latte"
        ) as AppResult.Success).data

        transactionRepository.createIncomeOrExpense(
            type = TransactionType.EXPENSE,
            amount = 150_000L,
            accountId = danaId,
            categoryId = billsCategoryId,
            description = "PLN Token",
            merchant = "PLN",
            occurredAt = 2_000_000L,
            note = null
        )

        transactionRepository.setReviewStatus(tx1.id, ReviewStatus.NEEDS_REVIEW)

        val byMerchant = transactionRepository.observeFilteredTransactions(
            TransactionFilter(searchQuery = "Kenangan")
        ).first()
        assertEquals(listOf(tx1.id), byMerchant.map { it.id })

        val byAccountAndDate = transactionRepository.observeFilteredTransactions(
            TransactionFilter(
                accountId = danaId,
                startEpochMillis = 1_500_000L,
                endEpochMillis = 2_500_000L
            )
        ).first()
        assertEquals(1, byAccountAndDate.size)
        assertEquals("PLN Token", byAccountAndDate.single().description)

        val byReview = transactionRepository.observeFilteredTransactions(
            TransactionFilter(onlyNeedsReview = true, source = TransactionSource.MANUAL)
        ).first()
        assertEquals(listOf(tx1.id), byReview.map { it.id })
    }

    @Test
    fun `validation blocks zero or negative amounts, blank descriptions, and invalid transfers`() = runTest {
        assertTrue(
            transactionRepository.createIncomeOrExpense(
                type = TransactionType.EXPENSE,
                amount = 0L,
                accountId = bcaId,
                categoryId = foodCategoryId,
                description = "Zero",
                merchant = null,
                occurredAt = 1_000L,
                note = null
            ) is AppResult.Error
        )
        assertTrue(
            transactionRepository.createIncomeOrExpense(
                type = TransactionType.EXPENSE,
                amount = 10_000L,
                accountId = bcaId,
                categoryId = foodCategoryId,
                description = "   ",
                merchant = null,
                occurredAt = 1_000L,
                note = null
            ) is AppResult.Error
        )
        assertTrue(
            transactionRepository.createTransfer(
                fromAccountId = bcaId,
                toAccountId = bcaId,
                amount = 50_000L,
                feeAmount = 0L,
                feeCategoryId = null,
                description = "Same account",
                occurredAt = 1_000L,
                note = null
            ) is AppResult.Error
        )
        assertTrue(
            transactionRepository.createTransfer(
                fromAccountId = bcaId,
                toAccountId = danaId,
                amount = 50_000L,
                feeAmount = -100L,
                feeCategoryId = null,
                description = "Negative fee",
                occurredAt = 1_000L,
                note = null
            ) is AppResult.Error
        )
    }

    private suspend fun balanceOf(accountId: String): Long =
        accountRepository.observeAccountBalances(includeArchived = true)
            .first()
            .first { it.account.id == accountId }
            .computedBalance
}

