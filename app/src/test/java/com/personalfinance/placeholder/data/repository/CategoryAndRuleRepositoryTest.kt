package com.personalfinance.placeholder.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DefaultCategoryRuleSeeder
import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.data.local.DefaultNotificationSourceSeeder
import com.personalfinance.placeholder.domain.categorization.CategoryRuleMatcher
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.notification.NotificationSettingsStore
import com.personalfinance.placeholder.notification.dedup.NotificationDeduplicator
import com.personalfinance.placeholder.notification.ownership.AccountOwnershipMatcher
import com.personalfinance.placeholder.notification.parser.NotificationInput
import com.personalfinance.placeholder.notification.parser.NotificationParserRegistry
import com.personalfinance.placeholder.notification.parser.parsers.BcaNotificationParser
import com.personalfinance.placeholder.notification.pipeline.NotificationProcessOutcome
import com.personalfinance.placeholder.notification.pipeline.NotificationProcessor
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
class CategoryAndRuleRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var categoryRepository: CategoryRepositoryImpl
    private lateinit var categoryRuleRepository: CategoryRuleRepositoryImpl
    private lateinit var transactionRepository: TransactionRepositoryImpl
    private lateinit var accountRepository: AccountRepositoryImpl
    private val fixedClock = Clock.fixed(Instant.ofEpochMilli(1_780_000_000_000L), ZoneOffset.UTC)

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db.categoryDao().insertAllIgnore(DefaultCategorySeeder.defaultCategories())
        db.categoryRuleDao().insertAllIgnore(DefaultCategoryRuleSeeder.defaultRules())
        db.notificationSourceDao().insertAllIgnore(DefaultNotificationSourceSeeder.defaultSources())

        categoryRepository = CategoryRepositoryImpl(db.categoryDao())
        categoryRuleRepository = CategoryRuleRepositoryImpl(
            database = db,
            categoryRuleDao = db.categoryRuleDao(),
            categoryDao = db.categoryDao(),
            clock = fixedClock
        )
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
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `category CRUD supports creating, editing, and archiving custom categories`() = runTest {
        val created = (categoryRepository.createCategory(
            name = "Subscriptions",
            type = CategoryType.EXPENSE,
            iconKey = "subscriptions",
            colorHex = 0xFF277DA1L
        ) as AppResult.Success).data

        val updated = (categoryRepository.updateCategory(
            id = created.id,
            name = "Digital Subscriptions",
            iconKey = "subscriptions",
            colorHex = 0xFF7209B7L
        ) as AppResult.Success).data
        assertEquals("Digital Subscriptions", updated.name)

        assertTrue(categoryRepository.setCategoryArchived(created.id, true) is AppResult.Success)
        val activeNames = categoryRepository.observeCategories(CategoryType.EXPENSE, includeArchived = false)
            .first().map { it.name }
        assertTrue("Digital Subscriptions" !in activeNames)
    }

    @Test
    fun `upsertRuleFromCorrection creates future rule without modifying historical transactions`() = runTest {
        val acc = (accountRepository.createAccount("BCA", AccountType.BANK, 1_000_000L, 1_000L, BalanceMode.CALCULATED) as AppResult.Success).data
        val foodCatId = DefaultCategorySeeder.stableUuid("food_drinks")
        val shoppingCatId = DefaultCategorySeeder.stableUuid("shopping")

        // Older historical transaction at "Kopi Kenangan" tagged with Shopping
        val oldTx = (transactionRepository.createIncomeOrExpense(
            type = TransactionType.EXPENSE,
            amount = 28_000L,
            accountId = acc.id,
            categoryId = shoppingCatId,
            description = "Kopi Kenangan",
            merchant = "Kopi Kenangan",
            occurredAt = 1_000_000L,
            note = null
        ) as AppResult.Success).data

        // User learns rule for "Kopi Kenangan" -> Food & Drinks
        val ruleRes = categoryRuleRepository.upsertRuleFromCorrection(
            merchantOrKeyword = "Kopi Kenangan",
            targetCategoryId = foodCatId,
            transactionType = TransactionType.EXPENSE,
            sourcePackage = null
        )
        assertTrue(ruleRes is AppResult.Success)

        // Historical transaction MUST remain untouched
        val reloadedOldTx = transactionRepository.getTransactionById(oldTx.id)
        assertEquals(shoppingCatId, reloadedOldTx?.categoryId)

        // New notification for Alfamart matches starter rule -> Shopping
        val settingsStore = NotificationSettingsStore(context).apply { setDetectionEnabled(true) }
        val processor = NotificationProcessor(
            database = db,
            settingsStore = settingsStore,
            accountDao = db.accountDao(),
            sourceDao = db.notificationSourceDao(),
            ownershipDao = db.accountOwnershipDao(),
            candidateDao = db.notificationCandidateDao(),
            dedupDao = db.notificationDedupDao(),
            categoryDao = db.categoryDao(),
            categoryRuleDao = db.categoryRuleDao(),
            parserRegistry = NotificationParserRegistry(setOf(BcaNotificationParser())),
            ownershipMatcher = AccountOwnershipMatcher(),
            categoryRuleMatcher = CategoryRuleMatcher(),
            deduplicator = NotificationDeduplicator(
                db.notificationDedupDao(),
                db.notificationCandidateDao(),
                db.transactionDao()
            ),
            transactionRepository = transactionRepository,
            clock = fixedClock
        )

        val outcome = processor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "alfa-1",
                postedAt = 2_000_000L,
                title = "myBCA",
                body = "Spent 45.000 at Alfamart"
            )
        )
        assertTrue(outcome is NotificationProcessOutcome.QueuedForReview)
        val candidate = db.notificationCandidateDao().observePending().first().single()
        assertEquals(shoppingCatId, candidate.suggestedCategoryId)
    }
}

