package com.personalfinance.placeholder.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.entity.TransactionEntity
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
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
class AccountRepositoryImplTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: AccountRepositoryImpl
    private val fixedClock = Clock.fixed(Instant.ofEpochMilli(1_780_000_000_000L), ZoneOffset.UTC)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = AccountRepositoryImpl(
            database = db,
            accountDao = db.accountDao(),
            balanceAdjustmentDao = db.balanceAdjustmentDao(),
            clock = fixedClock
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `createAccount validates name and non-negative opening balance`() = runTest {
        val blankResult = repository.createAccount("   ", AccountType.CASH, 0L, 1_000L, BalanceMode.CALCULATED)
        val negativeResult = repository.createAccount("Cash", AccountType.CASH, -1L, 1_000L, BalanceMode.CALCULATED)

        assertTrue(blankResult is AppResult.Error)
        assertTrue(negativeResult is AppResult.Error)
    }

    @Test
    fun `hybrid account balance adjustment records delta without mutating transactions`() = runTest {
        val created = repository.createAccount(
            name = "BCA",
            type = AccountType.BANK,
            openingBalance = 1_000_000L,
            openingBalanceDate = 1_780_000_000_000L,
            balanceMode = BalanceMode.HYBRID
        ) as AppResult.Success

        val adjustResult = repository.recordBalanceAdjustment(
            accountId = created.data.id,
            targetBalance = 950_000L,
            note = "Missed ATM fee",
            adjustedAt = 1_780_000_001_000L
        )
        assertTrue(adjustResult is AppResult.Success)

        val balances = repository.observeAccountBalances(includeArchived = false).first()
        assertEquals(950_000L, balances.single().computedBalance)

        val adjustments = db.balanceAdjustmentDao().observeByAccount(created.data.id).first()
        assertEquals(1, adjustments.size)
        assertEquals(-50_000L, adjustments.single().deltaAmount)
    }

    @Test
    fun `deleteAccountIfUnused blocks deletion when transactions exist`() = runTest {
        val created = repository.createAccount(
            name = "GoPay",
            type = AccountType.EWALLET,
            openingBalance = 200_000L,
            openingBalanceDate = 1_780_000_000_000L,
            balanceMode = BalanceMode.CALCULATED
        ) as AppResult.Success

        db.transactionDao().insert(
            TransactionEntity(
                id = "tx-gp-1",
                type = TransactionType.EXPENSE,
                amount = 25_000L,
                description = "GoRide",
                merchant = "Gojek",
                occurredAt = 1_780_000_000_000L,
                accountId = created.data.id,
                categoryId = null,
                source = TransactionSource.MANUAL,
                sourcePackage = null,
                sourceFingerprint = null,
                note = null,
                reviewStatus = ReviewStatus.VERIFIED,
                createdAt = 1_780_000_000_000L,
                updatedAt = 1_780_000_000_000L,
                transferGroupId = null,
                transferDirection = null,
                linkedPlannedItemId = null
            )
        )

        val deleteResult = repository.deleteAccountIfUnused(created.data.id)
        assertTrue(deleteResult is AppResult.Error)
    }
}

