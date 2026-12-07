package com.personalfinance.placeholder.notification.pipeline

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DefaultCategoryRuleSeeder
import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.data.local.DefaultNotificationSourceSeeder
import com.personalfinance.placeholder.data.repository.AccountRepositoryImpl
import com.personalfinance.placeholder.data.repository.NotificationRepositoryImpl
import com.personalfinance.placeholder.data.repository.TransactionRepositoryImpl
import com.personalfinance.placeholder.domain.categorization.CategoryRuleMatcher
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.notification.NotificationSettingsStore
import com.personalfinance.placeholder.notification.dedup.NotificationDeduplicator
import com.personalfinance.placeholder.notification.ownership.AccountOwnershipMatcher
import com.personalfinance.placeholder.notification.parser.NotificationInput
import com.personalfinance.placeholder.notification.parser.NotificationParser
import com.personalfinance.placeholder.notification.parser.NotificationParserRegistry
import com.personalfinance.placeholder.notification.parser.ParsedNotificationResult
import com.personalfinance.placeholder.notification.parser.parsers.BcaNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.BriNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.DanaNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.GoPayNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.MandiriNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.OvoNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.SeaBankNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.ShopeePayNotificationParser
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
class NotificationPipelineAndDedupTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var settingsStore: NotificationSettingsStore
    private lateinit var accountRepository: AccountRepositoryImpl
    private lateinit var transactionRepository: TransactionRepositoryImpl
    private lateinit var notificationRepository: NotificationRepositoryImpl

    private val fixedClock = Clock.fixed(Instant.ofEpochMilli(1_780_000_000_000L), ZoneOffset.UTC)

    private lateinit var bcaAccountId: String
    private lateinit var seaBankAccountId: String
    private lateinit var bcaSavingsAccountId: String

    @Before
    fun setUp() = runTest {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db.categoryDao().insertAllIgnore(DefaultCategorySeeder.defaultCategories())
        db.notificationSourceDao().insertAllIgnore(DefaultNotificationSourceSeeder.defaultSources())

        settingsStore = NotificationSettingsStore(context).apply {
            setDetectionEnabled(true)
        }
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

        bcaAccountId = (accountRepository.createAccount("myBCA", AccountType.BANK, 2_000_000L, 1_000L, BalanceMode.CALCULATED) as AppResult.Success).data.id
        seaBankAccountId = (accountRepository.createAccount("SeaBank", AccountType.BANK, 500_000L, 1_000L, BalanceMode.CALCULATED) as AppResult.Success).data.id
        bcaSavingsAccountId = (accountRepository.createAccount("BCA Tabungan", AccountType.BANK, 1_000_000L, 1_000L, BalanceMode.CALCULATED) as AppResult.Success).data.id

        notificationRepository.setSourceEnabled("com.bca.mybca.omni.android", true)
        notificationRepository.setSourceDefaultAccount("com.bca.mybca.omni.android", bcaAccountId)
        notificationRepository.setSourceEnabled("id.co.bankbkemobile.digitalbank", true)
        notificationRepository.setSourceDefaultAccount("id.co.bankbkemobile.digitalbank", seaBankAccountId)

        notificationRepository.upsertOwnershipIdentifier(
            id = null,
            accountId = seaBankAccountId,
            institutionName = "SeaBank",
            packageName = "id.co.bankbkemobile.digitalbank",
            ownerName = "Budi Santoso",
            accountIdentifier = "901234567890",
            maskedIdentifier = "****7890",
            alias = "SeaBank Utama",
            isVerified = true
        )
        notificationRepository.upsertOwnershipIdentifier(
            id = null,
            accountId = bcaSavingsAccountId,
            institutionName = "BCA",
            packageName = "com.bca.mybca.omni.android",
            ownerName = "Budi Santoso",
            accountIdentifier = "5432109876",
            maskedIdentifier = "****9876",
            alias = "BCA Kedua",
            isVerified = true
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    private fun buildProcessor(verifiedTestParsers: Boolean = false): NotificationProcessor {
        val baseParsers: Set<NotificationParser> = setOf(
            BcaNotificationParser(),
            SeaBankNotificationParser(),
            MandiriNotificationParser(),
            BriNotificationParser(),
            GoPayNotificationParser(),
            DanaNotificationParser(),
            OvoNotificationParser(),
            ShopeePayNotificationParser()
        )
        val parsers: Set<NotificationParser> = if (verifiedTestParsers) {
            baseParsers.map { VerifiedWrapperParser(it) }.toSet()
        } else {
            baseParsers
        }
        return NotificationProcessor(
            database = db,
            settingsStore = settingsStore,
            accountDao = db.accountDao(),
            sourceDao = db.notificationSourceDao(),
            ownershipDao = db.accountOwnershipDao(),
            candidateDao = db.notificationCandidateDao(),
            dedupDao = db.notificationDedupDao(),
            categoryDao = db.categoryDao(),
            categoryRuleDao = db.categoryRuleDao(),
            parserRegistry = NotificationParserRegistry(parsers),
            ownershipMatcher = AccountOwnershipMatcher(),
            categoryRuleMatcher = CategoryRuleMatcher(),
            deduplicator = NotificationDeduplicator(
                dedupDao = db.notificationDedupDao(),
                candidateDao = db.notificationCandidateDao(),
                transactionDao = db.transactionDao()
            ),
            transactionRepository = transactionRepository,
            clock = fixedClock
        )
    }

    @Test
    fun `disabled source and global toggle ignore notifications safely`() = runTest {
        val processor = buildProcessor(verifiedTestParsers = true)
        notificationRepository.setSourceEnabled("id.dana", false)

        val disabledSourceOutcome = processor.process(
            NotificationInput("id.dana", "k1", 1_000L, "Top up berhasil", "Top up Rp 50.000 berhasil")
        )
        assertEquals(NotificationProcessOutcome.SourceNotMonitored, disabledSourceOutcome)

        settingsStore.setDetectionEnabled(false)
        val disabledGlobalOutcome = processor.process(
            NotificationInput("com.bca.mybca.omni.android", "k2", 1_000L, "Transfer Berhasil", "Transfer Rp 50.000 ke SeaBank ****7890 berhasil")
        )
        assertEquals(NotificationProcessOutcome.DetectionDisabled, disabledGlobalOutcome)
    }

    @Test
    fun `real-world unverified myBCA Spent notification routes to review queue as expense`() = runTest {
        val unverifiedProcessor = buildProcessor(verifiedTestParsers = false)

        val outcome = unverifiedProcessor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "mybca-spent-real",
                postedAt = 1_780_000_090_000L,
                title = "myBCA",
                body = "Spent 10.000 at shoping"
            )
        )
        assertTrue(outcome is NotificationProcessOutcome.QueuedForReview)

        val pending = notificationRepository.observePendingReviewCandidates().first()
        assertEquals(1, pending.size)
        val candidate = pending.single()
        assertEquals(NotificationClassification.SUCCESSFUL, candidate.classification)
        assertEquals(TransactionType.EXPENSE, candidate.proposedType)
        assertEquals(10_000L, candidate.amount)
        assertEquals("shoping", candidate.merchant)
        // Must not mutate account balance before user confirmation
        assertEquals(
            2_000_000L,
            accountRepository.observeAccountBalances(false).first().first { it.account.id == bcaAccountId }.computedBalance
        )
    }

    @Test
    fun `unknown non-OTP notification from enabled source still reaches review queue`() = runTest {
        val unverifiedProcessor = buildProcessor(verifiedTestParsers = false)

        val outcome = unverifiedProcessor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "mybca-unk-1",
                postedAt = 1_780_000_095_000L,
                title = "myBCA Alert",
                body = "Ada aktivitas baru pada kartu debit Anda"
            )
        )
        assertTrue(outcome is NotificationProcessOutcome.QueuedForReview)
    }

    @Test
    fun `internal transfer from BCA to owned SeaBank creates linked pair and deduplicates incoming notification`() = runTest {
        val processor = buildProcessor(verifiedTestParsers = true)

        val bcaOutcome = processor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "bca-key-1",
                postedAt = 1_780_000_010_000L,
                title = "Transfer Berhasil",
                body = "Transfer BI-FAST Rp 300.000 ke SeaBank ****7890 Budi Santoso berhasil. Ref: BIF100"
            )
        )
        assertTrue(bcaOutcome is NotificationProcessOutcome.AutoConfirmedTransfer)

        // Counterparty SeaBank notification arrives 10 seconds later for the same Rp300.000
        val seaBankOutcome = processor.process(
            NotificationInput(
                packageName = "id.co.bankbkemobile.digitalbank",
                notificationKey = "sea-key-1",
                postedAt = 1_780_000_020_000L,
                title = "Transfer Masuk",
                body = "Dana masuk Rp 300.000 dari BCA berhasil. Ref: SB900"
            )
        )
        assertTrue(seaBankOutcome is NotificationProcessOutcome.DuplicateSkipped)

        val balances = accountRepository.observeAccountBalances(includeArchived = false).first()
        assertEquals(1_700_000L, balances.first { it.account.id == bcaAccountId }.computedBalance)
        assertEquals(800_000L, balances.first { it.account.id == seaBankAccountId }.computedBalance)

        val allTx = transactionRepository.observeAllTransactions().first()
        assertEquals(2, allTx.size)
        assertTrue(allTx.all { it.type == TransactionType.TRANSFER })
    }

    @Test
    fun `transfer to another person at SeaBank or same bank is routed to review queue and never auto-transferred`() = runTest {
        val processor = buildProcessor(verifiedTestParsers = true)

        val otherSeaBank = processor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "bca-ext-1",
                postedAt = 1_780_000_030_000L,
                title = "Transfer Berhasil",
                body = "Transfer BI-FAST Rp 120.000 ke SeaBank ****1111 Andi Wijaya berhasil. Ref: EXT01"
            )
        )
        assertTrue(otherSeaBank is NotificationProcessOutcome.QueuedForReview)

        val sameBankOtherPerson = processor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "bca-ext-2",
                postedAt = 1_780_000_040_000L,
                title = "Transfer Berhasil",
                body = "Transfer ke BCA ****2222 Siti Rahma sebesar Rp 80.000 berhasil. Ref: EXT02"
            )
        )
        assertTrue(sameBankOtherPerson is NotificationProcessOutcome.QueuedForReview)

        // Balances must remain untouched while in review
        val balances = accountRepository.observeAccountBalances(includeArchived = false).first()
        assertEquals(2_000_000L, balances.first { it.account.id == bcaAccountId }.computedBalance)
        assertTrue(transactionRepository.observeAllTransactions().first().isEmpty())
    }

    @Test
    fun `same-bank transfer to user own verified second BCA account creates internal transfer`() = runTest {
        val processor = buildProcessor(verifiedTestParsers = true)

        val outcome = processor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "bca-self-1",
                postedAt = 1_780_000_050_000L,
                title = "Transfer Berhasil",
                body = "Transfer ke BCA ****9876 sebesar Rp 250.000 berhasil. Ref: SELF01"
            )
        )
        assertTrue(outcome is NotificationProcessOutcome.AutoConfirmedTransfer)

        val balances = accountRepository.observeAccountBalances(includeArchived = false).first()
        assertEquals(1_750_000L, balances.first { it.account.id == bcaAccountId }.computedBalance)
        assertEquals(1_250_000L, balances.first { it.account.id == bcaSavingsAccountId }.computedBalance)
    }

    @Test
    fun `duplicate detection blocks repeated, updated, and duplicate reference notifications`() = runTest {
        val processor = buildProcessor(verifiedTestParsers = true)

        val first = processor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "notif-key-dup",
                postedAt = 1_780_000_060_000L,
                title = "Pembayaran QRIS berhasil",
                body = "Pembayaran QRIS di Warung Makan Rp 45.000 berhasil. Ref: QR555"
            )
        )
        assertTrue(first is NotificationProcessOutcome.AutoConfirmedTransaction)

        // Exact repeat
        val repeat = processor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "notif-key-dup",
                postedAt = 1_780_000_060_000L,
                title = "Pembayaran QRIS berhasil",
                body = "Pembayaran QRIS di Warung Makan Rp 45.000 berhasil. Ref: QR555"
            )
        )
        assertTrue(repeat is NotificationProcessOutcome.DuplicateSkipped)

        // Updated notification with same android key (even if ref omitted in update)
        val keyUpdate = processor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "notif-key-dup",
                postedAt = 1_780_000_065_000L,
                title = "Pembayaran QRIS berhasil",
                body = "Pembayaran QRIS di Warung Makan Rp 45.000 berhasil"
            )
        )
        assertTrue(keyUpdate is NotificationProcessOutcome.DuplicateSkipped)

        // New notification ID with same transaction reference number
        val refDup = processor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "different-notif-key",
                postedAt = 1_780_000_120_000L,
                title = "Pembayaran QRIS berhasil",
                body = "Pembayaran QRIS di Warung Makan Rp 45.000 berhasil. Ref: QR555"
            )
        )
        assertTrue(refDup is NotificationProcessOutcome.DuplicateSkipped)
        assertEquals(1, transactionRepository.observeAllTransactions().first().size)
    }

    @Test
    fun `unverified parser routes to review queue and user confirmation saves transaction or ignores safely`() = runTest {
        val unverifiedProcessor = buildProcessor(verifiedTestParsers = false)

        val queued = unverifiedProcessor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "unv-1",
                postedAt = 1_780_000_070_000L,
                title = "Transfer Berhasil",
                body = "Transfer Rp 75.000 ke DANA 0812345678 berhasil. Ref: UNV1"
            )
        ) as NotificationProcessOutcome.QueuedForReview

        val pending = notificationRepository.observePendingReviewCandidates().first()
        assertEquals(1, pending.size)
        assertEquals(NotificationClassification.SUCCESSFUL, pending.single().classification)
        assertTrue(transactionRepository.observeAllTransactions().first().isEmpty())

        // User confirms as expense
        val confirmRes = notificationRepository.confirmCandidateAsIncomeOrExpense(
            candidateId = queued.candidateId,
            type = TransactionType.EXPENSE,
            amount = 75_000L,
            accountId = bcaAccountId,
            categoryId = null,
            description = "Top up DANA teman",
            merchant = "DANA",
            occurredAt = 1_780_000_070_000L,
            note = null
        )
        assertTrue(confirmRes is AppResult.Success)
        assertTrue(notificationRepository.observePendingReviewCandidates().first().isEmpty())
        assertEquals(1_925_000L, accountRepository.observeAccountBalances(false).first().first { it.account.id == bcaAccountId }.computedBalance)
    }

    @Test
    fun `external wallet to bank transfer never becomes internal transfer even with verified parser flag`() = runTest {
        val goPayAccountId = (
            accountRepository.createAccount("GoPay", AccountType.EWALLET, 600_000L, 1_000L, BalanceMode.CALCULATED)
                as AppResult.Success
            ).data.id
        notificationRepository.setSourceEnabled("com.gojek.gopay", true)
        notificationRepository.setSourceDefaultAccount("com.gojek.gopay", goPayAccountId)

        val processor = buildProcessor(verifiedTestParsers = true)
        val outcome = processor.process(
            NotificationInput(
                packageName = "com.gojek.gopay",
                notificationKey = "gopay-ext-bri",
                postedAt = 1_780_000_080_000L,
                title = "Transfer Berhasil",
                body = "Transfer GoPay ke BRI ****9911 a.n. Orang Lain sebesar Rp 150.000 berhasil"
            )
        )

        // Because user does NOT own any BRI identifier, ownership confidence stays LOW -> queued safely, no auto-transfer
        assertTrue(outcome is NotificationProcessOutcome.QueuedForReview)
        assertTrue(transactionRepository.observeAllTransactions().first().isEmpty())
        val goPayBalance = accountRepository.observeAccountBalances(false).first()
            .first { it.account.id == goPayAccountId }.computedBalance
        assertEquals(600_000L, goPayBalance)
    }

    @Test
    fun `Livin by Mandiri and BRImo notifications route safely to review queue and deduplicate`() = runTest {
        val processor = buildProcessor(verifiedTestParsers = false)

        val mandiriOutcome = processor.process(
            NotificationInput(
                packageName = "id.bmri.livin",
                notificationKey = "livin-1",
                postedAt = 1_780_000_090_000L,
                title = "Pembayaran Berhasil",
                body = "Pembayaran QRIS di Alfamart Rp 55.000 berhasil. Ref: LIV123"
            )
        )
        assertTrue(mandiriOutcome is NotificationProcessOutcome.QueuedForReview)

        val brimoOutcome = processor.process(
            NotificationInput(
                packageName = "id.co.bri.brimo",
                notificationKey = "brimo-1",
                postedAt = 1_780_000_091_000L,
                title = "Uang Masuk",
                body = "Uang masuk sebesar Rp 250.000 dari Andi berhasil. Ref: BRI777"
            )
        )
        assertTrue(brimoOutcome is NotificationProcessOutcome.QueuedForReview)

        val duplicateBrimo = processor.process(
            NotificationInput(
                packageName = "id.co.bri.brimo",
                notificationKey = "brimo-1",
                postedAt = 1_780_000_092_000L,
                title = "Uang Masuk",
                body = "Uang masuk sebesar Rp 250.000 dari Andi berhasil. Ref: BRI777"
            )
        )
        assertTrue(duplicateBrimo is NotificationProcessOutcome.DuplicateSkipped)
        assertEquals(2, notificationRepository.observePendingReviewCandidates().first().size)
    }

    @Test
    fun `reused Android notification key allows distinct amounts, distinct times, and resolved future transactions`() = runTest {
        val processor = buildProcessor(verifiedTestParsers = false)
        val sharedKey = "0|com.bca.mybca.omni.android|1001|null|10416"

        // 1. First myBCA notification enters review queue
        val tx1 = processor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = sharedKey,
                postedAt = 1_780_000_000_000L,
                title = "myBCA",
                body = "Spent 10.000 at shoping"
            )
        )
        assertTrue(tx1 is NotificationProcessOutcome.QueuedForReview)

        // 2. Different amount sharing the exact same notificationKey 5 seconds later must NOT be dropped
        val tx2 = processor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = sharedKey,
                postedAt = 1_780_000_005_000L,
                title = "myBCA",
                body = "Spent 25.000 at cafe"
            )
        )
        assertTrue(tx2 is NotificationProcessOutcome.QueuedForReview)

        // 3. Same amount with different merchant/summary after the 2-minute key update window must succeed
        val tx3 = processor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = sharedKey,
                postedAt = 1_780_000_300_000L, // +5 minutes
                title = "myBCA",
                body = "Spent 10.000 at warung"
            )
        )
        assertTrue(tx3 is NotificationProcessOutcome.QueuedForReview)
        assertEquals(3, notificationRepository.observePendingReviewCandidates().first().size)

        // 4. Confirming/ignoring a candidate must NOT permanently block future transactions on the same sbn.key
        val candidate1Id = (tx1 as NotificationProcessOutcome.QueuedForReview).candidateId
        assertTrue(notificationRepository.ignoreCandidate(candidate1Id) is AppResult.Success)
        assertEquals(2, notificationRepository.observePendingReviewCount().first())

        val tx4AfterIgnore = processor.process(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = sharedKey,
                postedAt = 1_780_000_600_000L, // +10 minutes
                title = "myBCA",
                body = "Spent 10.000 at bakery"
            )
        )
        assertTrue(tx4AfterIgnore is NotificationProcessOutcome.QueuedForReview)
        assertEquals(3, notificationRepository.observePendingReviewCount().first())
    }

    private class VerifiedWrapperParser(
        private val delegate: NotificationParser
    ) : NotificationParser by delegate {
        override val isFormatVerified: Boolean = true
        override fun parse(input: NotificationInput): ParsedNotificationResult =
            delegate.parse(input).copy(isFormatVerified = true)
    }
}

