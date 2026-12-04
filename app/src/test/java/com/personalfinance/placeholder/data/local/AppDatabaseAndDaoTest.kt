package com.personalfinance.placeholder.data.local

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.data.local.entity.AccountEntity
import com.personalfinance.placeholder.data.local.entity.BalanceAdjustmentEntity
import com.personalfinance.placeholder.data.local.entity.TransactionEntity
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class AppDatabaseAndDaoTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun defaultCategorySeederSeedsAll21CategoriesIdempotently() = runTest {
        val defaults = DefaultCategorySeeder.defaultCategories()
        db.categoryDao().insertAllIgnore(defaults)
        db.categoryDao().insertAllIgnore(defaults)

        val all = db.categoryDao().observeCategories(type = null, includeArchived = true).first()
        val expenses = db.categoryDao().observeCategories(CategoryType.EXPENSE, includeArchived = false).first()
        val income = db.categoryDao().observeCategories(CategoryType.INCOME, includeArchived = false).first()

        assertEquals(21, all.size)
        assertEquals(15, expenses.size)
        assertEquals(6, income.size)
    }

    @Test
    fun accountBalanceComputationHandlesIncomeExpenseTransfersAdjustmentsAndLargeLongs() = runTest {
        val now = 1_780_000_000_000L
        val largeOpening = 5_000_000_000_000L // Rp5 trillion

        val bca = AccountEntity(
            id = "acc-bca",
            name = "BCA",
            type = AccountType.BANK,
            openingBalance = largeOpening,
            openingBalanceDate = now,
            currency = "IDR",
            isArchived = false,
            balanceMode = BalanceMode.HYBRID,
            manualBalance = null,
            lastConfirmedAt = now,
            createdAt = now,
            updatedAt = now
        )
        val dana = AccountEntity(
            id = "acc-dana",
            name = "DANA",
            type = AccountType.EWALLET,
            openingBalance = 100_000L,
            openingBalanceDate = now,
            currency = "IDR",
            isArchived = false,
            balanceMode = BalanceMode.CALCULATED,
            manualBalance = null,
            lastConfirmedAt = now,
            createdAt = now + 1,
            updatedAt = now + 1
        )
        db.accountDao().insert(bca)
        db.accountDao().insert(dana)

        db.transactionDao().insertAll(
            listOf(
                // +250.000 income into BCA
                TransactionEntity(
                    id = "tx-1",
                    type = TransactionType.INCOME,
                    amount = 250_000L,
                    description = "Freelance",
                    merchant = null,
                    occurredAt = now,
                    accountId = "acc-bca",
                    categoryId = null,
                    source = TransactionSource.MANUAL,
                    sourcePackage = null,
                    sourceFingerprint = null,
                    note = null,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = now,
                    updatedAt = now,
                    transferGroupId = null,
                    transferDirection = null,
                    linkedPlannedItemId = null
                ),
                // -50.000 expense from BCA
                TransactionEntity(
                    id = "tx-2",
                    type = TransactionType.EXPENSE,
                    amount = 50_000L,
                    description = "Lunch",
                    merchant = "Warung",
                    occurredAt = now,
                    accountId = "acc-bca",
                    categoryId = null,
                    source = TransactionSource.MANUAL,
                    sourcePackage = null,
                    sourceFingerprint = null,
                    note = null,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = now,
                    updatedAt = now,
                    transferGroupId = null,
                    transferDirection = null,
                    linkedPlannedItemId = null
                ),
                // Transfer 100.000 BCA -> DANA
                TransactionEntity(
                    id = "tx-3-out",
                    type = TransactionType.TRANSFER,
                    amount = 100_000L,
                    description = "Top up DANA",
                    merchant = null,
                    occurredAt = now,
                    accountId = "acc-bca",
                    categoryId = null,
                    source = TransactionSource.MANUAL,
                    sourcePackage = null,
                    sourceFingerprint = null,
                    note = null,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = now,
                    updatedAt = now,
                    transferGroupId = "grp-1",
                    transferDirection = TransferDirection.OUTGOING,
                    linkedPlannedItemId = null
                ),
                TransactionEntity(
                    id = "tx-3-in",
                    type = TransactionType.TRANSFER,
                    amount = 100_000L,
                    description = "Top up DANA",
                    merchant = null,
                    occurredAt = now,
                    accountId = "acc-dana",
                    categoryId = null,
                    source = TransactionSource.MANUAL,
                    sourcePackage = null,
                    sourceFingerprint = null,
                    note = null,
                    reviewStatus = ReviewStatus.VERIFIED,
                    createdAt = now,
                    updatedAt = now,
                    transferGroupId = "grp-1",
                    transferDirection = TransferDirection.INCOMING,
                    linkedPlannedItemId = null
                ),
                // Dismissed transaction must NOT affect balance
                TransactionEntity(
                    id = "tx-4-dismissed",
                    type = TransactionType.EXPENSE,
                    amount = 999_000L,
                    description = "Promo ignored",
                    merchant = null,
                    occurredAt = now,
                    accountId = "acc-dana",
                    categoryId = null,
                    source = TransactionSource.NOTIFICATION,
                    sourcePackage = null,
                    sourceFingerprint = null,
                    note = null,
                    reviewStatus = ReviewStatus.DISMISSED,
                    createdAt = now,
                    updatedAt = now,
                    transferGroupId = null,
                    transferDirection = null,
                    linkedPlannedItemId = null
                )
            )
        )

        db.balanceAdjustmentDao().insert(
            BalanceAdjustmentEntity(
                id = "adj-1",
                accountId = "acc-bca",
                deltaAmount = -25_000L,
                note = "Unrecorded admin fee reconciliation",
                adjustedAt = now,
                createdAt = now
            )
        )

        val rows = db.accountDao().observeAccountBalances(includeArchived = false).first()
        val bcaBalance = rows.first { it.account.id == "acc-bca" }.computedBalance
        val danaBalance = rows.first { it.account.id == "acc-dana" }.computedBalance

        assertEquals(largeOpening + 250_000L - 50_000L - 100_000L - 25_000L, bcaBalance)
        assertEquals(100_000L + 100_000L, danaBalance)
    }

    @Test
    fun deletingAccountWithTransactionsFailsDueToRestrictForeignKey() = runTest {
        val now = 1_780_000_000_000L
        db.accountDao().insert(
            AccountEntity(
                id = "acc-cash",
                name = "Cash",
                type = AccountType.CASH,
                openingBalance = 50_000L,
                openingBalanceDate = now,
                currency = "IDR",
                isArchived = false,
                balanceMode = BalanceMode.CALCULATED,
                manualBalance = null,
                lastConfirmedAt = now,
                createdAt = now,
                updatedAt = now
            )
        )
        db.transactionDao().insert(
            TransactionEntity(
                id = "tx-cash-1",
                type = TransactionType.EXPENSE,
                amount = 10_000L,
                description = "Coffee",
                merchant = null,
                occurredAt = now,
                accountId = "acc-cash",
                categoryId = null,
                source = TransactionSource.MANUAL,
                sourcePackage = null,
                sourceFingerprint = null,
                note = null,
                reviewStatus = ReviewStatus.VERIFIED,
                createdAt = now,
                updatedAt = now,
                transferGroupId = null,
                transferDirection = null,
                linkedPlannedItemId = null
            )
        )

        try {
            db.accountDao().deleteById("acc-cash")
            fail("Expected SQLiteConstraintException due to RESTRICT foreign key")
        } catch (_: SQLiteConstraintException) {
            // Expected
        }
        assertNotNull(db.accountDao().getById("acc-cash"))
    }

    @Test
    fun dataPersistsAcrossClosingAndReopeningFileDatabase() = runTest {
        val dbFile = File(context.cacheDir, "persist_test_${System.nanoTime()}.db")
        val now = 1_780_000_000_000L

        try {
            val firstDb = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()

            firstDb.accountDao().insert(
                AccountEntity(
                    id = "acc-persist",
                    name = "SeaBank",
                    type = AccountType.BANK,
                    openingBalance = 2_500_000L,
                    openingBalanceDate = now,
                    currency = "IDR",
                    isArchived = false,
                    balanceMode = BalanceMode.HYBRID,
                    manualBalance = null,
                    lastConfirmedAt = now,
                    createdAt = now,
                    updatedAt = now
                )
            )
            firstDb.close()

            val reopenedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()

            val loaded = reopenedDb.accountDao().getById("acc-persist")
            reopenedDb.close()

            assertNotNull(loaded)
            assertEquals("SeaBank", loaded?.name)
            assertEquals(2_500_000L, loaded?.openingBalance)
            assertTrue(dbFile.exists())
        } finally {
            dbFile.delete()
            File(dbFile.absolutePath + "-wal").delete()
            File(dbFile.absolutePath + "-shm").delete()
            assertNull(if (dbFile.exists()) dbFile else null)
        }
    }
}

