package com.personalfinance.placeholder.data.local

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.personalfinance.placeholder.data.local.entity.CalculationBlockEntity
import com.personalfinance.placeholder.data.local.entity.CalculationLineEntity
import com.personalfinance.placeholder.data.local.entity.CalculationSheetEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class DatabaseMigrationTest {

    @Test
    fun `migration 1 to 2 preserves existing accounts and transactions and creates M3 tables`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "migration_1_2_${System.nanoTime()}.db")

        try {
            // 1. Create a real v1 SQLite database manually matching 1.json schema
            val config = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `accounts` (
                                `id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL,
                                `openingBalance` INTEGER NOT NULL, `openingBalanceDate` INTEGER NOT NULL,
                                `currency` TEXT NOT NULL, `isArchived` INTEGER NOT NULL,
                                `balanceMode` TEXT NOT NULL, `manualBalance` INTEGER,
                                `lastConfirmedAt` INTEGER, `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_type` ON `accounts` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_isArchived` ON `accounts` (`isArchived`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `categories` (
                                `id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL,
                                `iconKey` TEXT NOT NULL, `colorHex` INTEGER NOT NULL,
                                `isArchived` INTEGER NOT NULL, `isDefault` INTEGER NOT NULL,
                                `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_type` ON `categories` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_isArchived` ON `categories` (`isArchived`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `transactions` (
                                `id` TEXT NOT NULL, `type` TEXT NOT NULL, `amount` INTEGER NOT NULL,
                                `description` TEXT NOT NULL, `merchant` TEXT, `occurredAt` INTEGER NOT NULL,
                                `accountId` TEXT NOT NULL, `categoryId` TEXT, `source` TEXT NOT NULL,
                                `sourcePackage` TEXT, `sourceFingerprint` TEXT, `note` TEXT,
                                `reviewStatus` TEXT NOT NULL, `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL, `transferGroupId` TEXT,
                                `transferDirection` TEXT, `linkedPlannedItemId` TEXT,
                                PRIMARY KEY(`id`),
                                FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                                FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_occurredAt` ON `transactions` (`occurredAt`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_accountId` ON `transactions` (`accountId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_type` ON `transactions` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_reviewStatus` ON `transactions` (`reviewStatus`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transferGroupId` ON `transactions` (`transferGroupId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_sourceFingerprint` ON `transactions` (`sourceFingerprint`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `balance_adjustments` (
                                `id` TEXT NOT NULL, `accountId` TEXT NOT NULL,
                                `deltaAmount` INTEGER NOT NULL, `note` TEXT,
                                `adjustedAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL,
                                PRIMARY KEY(`id`),
                                FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_adjustments_accountId` ON `balance_adjustments` (`accountId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_adjustments_adjustedAt` ON `balance_adjustments` (`adjustedAt`)")

                        db.execSQL(
                            """
                            INSERT INTO `accounts` VALUES (
                                'v1-acc-1', 'BCA', 'BANK', 1000000, 1000, 'IDR', 0, 'CALCULATED', NULL, 1000, 1000, 1000
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `transactions` VALUES (
                                'v1-tx-1', 'EXPENSE', 25000, 'Coffee', 'Kopi', 2000, 'v1-acc-1', NULL,
                                'MANUAL', NULL, NULL, NULL, 'VERIFIED', 2000, 2000, NULL, NULL, NULL
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()

            val helper = FrameworkSQLiteOpenHelperFactory().create(config)
            helper.writableDatabase.close()
            helper.close()

            // 2. Open with Room v2 + MIGRATION_1_2 and verify schema + preserved data
            val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()

            val accounts = migratedDb.accountDao().observeAccountBalances(includeArchived = true).first()
            assertEquals(1, accounts.size)
            assertEquals("BCA", accounts.single().account.name)
            assertEquals(975_000L, accounts.single().computedBalance)

            val sources = migratedDb.notificationSourceDao().observeAll().first()
            assertTrue(sources.isNotEmpty())
            assertTrue(sources.all { it.isEnabled && !it.isFormatVerified })
            val seededPackages = sources.map { it.packageName }.toSet()
            assertTrue(
                seededPackages.containsAll(
                    setOf(
                        "com.bca.mybca.omni.android",
                        "com.bca",
                        "id.co.bankbkemobile.digitalbank",
                        "com.gojek.app",
                        "com.gojek.gopay",
                        "id.dana",
                        "ovo.id",
                        "com.shopeepay.id",
                        "com.shopee.id",
                        "id.bmri.livin",
                        "id.co.bri.brimo"
                    )
                )
            )

            val rules = migratedDb.categoryRuleDao().observeAll().first()
            assertEquals(0, rules.size) // v1 manually created DB had no seeded categories, so WHERE EXISTS skipped gracefully

            migratedDb.close()
        } finally {
            dbFile.delete()
            File(dbFile.absolutePath + "-wal").delete()
            File(dbFile.absolutePath + "-shm").delete()
        }
    }

    @Test
    fun `migration 4 to 5 preserves existing source preferences and seeds M4_1 packages`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "migration_4_5_${System.nanoTime()}.db")

        try {
            val config = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `accounts` (
                                `id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL,
                                `openingBalance` INTEGER NOT NULL, `openingBalanceDate` INTEGER NOT NULL,
                                `currency` TEXT NOT NULL, `isArchived` INTEGER NOT NULL,
                                `balanceMode` TEXT NOT NULL, `manualBalance` INTEGER,
                                `lastConfirmedAt` INTEGER, `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_type` ON `accounts` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_isArchived` ON `accounts` (`isArchived`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `categories` (
                                `id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL,
                                `iconKey` TEXT NOT NULL, `colorHex` INTEGER NOT NULL,
                                `isArchived` INTEGER NOT NULL, `isDefault` INTEGER NOT NULL,
                                `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_type` ON `categories` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_isArchived` ON `categories` (`isArchived`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `transactions` (
                                `id` TEXT NOT NULL, `type` TEXT NOT NULL, `amount` INTEGER NOT NULL,
                                `description` TEXT NOT NULL, `merchant` TEXT, `occurredAt` INTEGER NOT NULL,
                                `accountId` TEXT NOT NULL, `categoryId` TEXT, `source` TEXT NOT NULL,
                                `sourcePackage` TEXT, `sourceFingerprint` TEXT, `note` TEXT,
                                `reviewStatus` TEXT NOT NULL, `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL, `transferGroupId` TEXT,
                                `transferDirection` TEXT, `linkedPlannedItemId` TEXT,
                                PRIMARY KEY(`id`),
                                FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                                FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_occurredAt` ON `transactions` (`occurredAt`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_accountId` ON `transactions` (`accountId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_type` ON `transactions` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_reviewStatus` ON `transactions` (`reviewStatus`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transferGroupId` ON `transactions` (`transferGroupId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_sourceFingerprint` ON `transactions` (`sourceFingerprint`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `balance_adjustments` (
                                `id` TEXT NOT NULL, `accountId` TEXT NOT NULL,
                                `deltaAmount` INTEGER NOT NULL, `note` TEXT,
                                `adjustedAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL,
                                PRIMARY KEY(`id`),
                                FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_adjustments_accountId` ON `balance_adjustments` (`accountId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_adjustments_adjustedAt` ON `balance_adjustments` (`adjustedAt`)")

                        // Create M3 + M4 tables manually by re-using migrations from 1->4
                        DatabaseMigrations.MIGRATION_1_2.migrate(db)
                        DatabaseMigrations.MIGRATION_2_3.migrate(db)
                        DatabaseMigrations.MIGRATION_3_4.migrate(db)

                        // Simulate user disabling OVO before M4.1 upgrade
                        db.execSQL("UPDATE `notification_sources` SET `isEnabled` = 0, `updatedAt` = 9999 WHERE `packageName` = 'ovo.id'")
                        db.execSQL("DELETE FROM `notification_sources` WHERE `packageName` IN ('id.bmri.livin', 'id.co.bri.brimo', 'com.gojek.gopay', 'com.shopeepay.id', 'com.shopee.id')")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()

            val helper = FrameworkSQLiteOpenHelperFactory().create(config)
            helper.writableDatabase.close()
            helper.close()

            val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()

            val sources = migratedDb.notificationSourceDao().observeAll().first()
            val byPkg = sources.associateBy { it.packageName }
            assertEquals(false, byPkg["ovo.id"]?.isEnabled)
            assertEquals(true, byPkg["id.bmri.livin"]?.isEnabled)
            assertEquals(true, byPkg["id.co.bri.brimo"]?.isEnabled)
            assertEquals(true, byPkg["com.gojek.gopay"]?.isEnabled)
            assertEquals(true, byPkg["com.shopeepay.id"]?.isEnabled)
            assertEquals(true, byPkg["com.shopee.id"]?.isEnabled)
            assertTrue(migratedDb.financialPlanDao().observePrimaryPlans().first().isEmpty())

            migratedDb.close()
        } finally {
            dbFile.delete()
            File(dbFile.absolutePath + "-wal").delete()
            File(dbFile.absolutePath + "-shm").delete()
        }
    }

    @Test
    fun `migration 5 to 6 creates planner tables without touching v5 data`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "migration_5_6_${System.nanoTime()}.db")

        try {
            val config = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `accounts` (
                                `id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL,
                                `openingBalance` INTEGER NOT NULL, `openingBalanceDate` INTEGER NOT NULL,
                                `currency` TEXT NOT NULL, `isArchived` INTEGER NOT NULL,
                                `balanceMode` TEXT NOT NULL, `manualBalance` INTEGER,
                                `lastConfirmedAt` INTEGER, `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_type` ON `accounts` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_isArchived` ON `accounts` (`isArchived`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `categories` (
                                `id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL,
                                `iconKey` TEXT NOT NULL, `colorHex` INTEGER NOT NULL,
                                `isArchived` INTEGER NOT NULL, `isDefault` INTEGER NOT NULL,
                                `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_type` ON `categories` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_isArchived` ON `categories` (`isArchived`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `transactions` (
                                `id` TEXT NOT NULL, `type` TEXT NOT NULL, `amount` INTEGER NOT NULL,
                                `description` TEXT NOT NULL, `merchant` TEXT, `occurredAt` INTEGER NOT NULL,
                                `accountId` TEXT NOT NULL, `categoryId` TEXT, `source` TEXT NOT NULL,
                                `sourcePackage` TEXT, `sourceFingerprint` TEXT, `note` TEXT,
                                `reviewStatus` TEXT NOT NULL, `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL, `transferGroupId` TEXT,
                                `transferDirection` TEXT, `linkedPlannedItemId` TEXT,
                                PRIMARY KEY(`id`),
                                FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                                FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_occurredAt` ON `transactions` (`occurredAt`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_accountId` ON `transactions` (`accountId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_type` ON `transactions` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_reviewStatus` ON `transactions` (`reviewStatus`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transferGroupId` ON `transactions` (`transferGroupId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_sourceFingerprint` ON `transactions` (`sourceFingerprint`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `balance_adjustments` (
                                `id` TEXT NOT NULL, `accountId` TEXT NOT NULL,
                                `deltaAmount` INTEGER NOT NULL, `note` TEXT,
                                `adjustedAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL,
                                PRIMARY KEY(`id`),
                                FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_adjustments_accountId` ON `balance_adjustments` (`accountId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_adjustments_adjustedAt` ON `balance_adjustments` (`adjustedAt`)")

                        DatabaseMigrations.MIGRATION_1_2.migrate(db)
                        DatabaseMigrations.MIGRATION_2_3.migrate(db)
                        DatabaseMigrations.MIGRATION_3_4.migrate(db)
                        DatabaseMigrations.MIGRATION_4_5.migrate(db)

                        db.execSQL(
                            """
                            INSERT INTO `accounts` VALUES (
                                'v5-acc-1', 'SeaBank', 'BANK', 3000000, 1000, 'IDR', 0, 'CALCULATED', NULL, 1000, 1000, 1000
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()

            val helper = FrameworkSQLiteOpenHelperFactory().create(config)
            helper.writableDatabase.close()
            helper.close()

            val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()

            val accounts = migratedDb.accountDao().observeAccountBalances(includeArchived = true).first()
            assertEquals(1, accounts.size)
            assertEquals(3_000_000L, accounts.single().computedBalance)
            assertTrue(migratedDb.financialPlanDao().observePrimaryPlans().first().isEmpty())
            assertTrue(migratedDb.calculationSheetDao().observeAllSheets().first().isEmpty())

            migratedDb.close()
        } finally {
            dbFile.delete()
            File(dbFile.absolutePath + "-wal").delete()
            File(dbFile.absolutePath + "-shm").delete()
        }
    }

    @Test
    fun `migration 6 to 7 preserves v6 data and creates sheet tables`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "m6_7_${System.nanoTime()}.db")

        try {
            val config = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `accounts` (
                                `id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL,
                                `openingBalance` INTEGER NOT NULL, `openingBalanceDate` INTEGER NOT NULL,
                                `currency` TEXT NOT NULL, `isArchived` INTEGER NOT NULL,
                                `balanceMode` TEXT NOT NULL, `manualBalance` INTEGER,
                                `lastConfirmedAt` INTEGER, `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_type` ON `accounts` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_isArchived` ON `accounts` (`isArchived`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `categories` (
                                `id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL,
                                `iconKey` TEXT NOT NULL, `colorHex` INTEGER NOT NULL,
                                `isArchived` INTEGER NOT NULL, `isDefault` INTEGER NOT NULL,
                                `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_type` ON `categories` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_isArchived` ON `categories` (`isArchived`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `transactions` (
                                `id` TEXT NOT NULL, `type` TEXT NOT NULL, `amount` INTEGER NOT NULL,
                                `description` TEXT NOT NULL, `merchant` TEXT, `occurredAt` INTEGER NOT NULL,
                                `accountId` TEXT NOT NULL, `categoryId` TEXT, `source` TEXT NOT NULL,
                                `sourcePackage` TEXT, `sourceFingerprint` TEXT, `note` TEXT,
                                `reviewStatus` TEXT NOT NULL, `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL, `transferGroupId` TEXT,
                                `transferDirection` TEXT, `linkedPlannedItemId` TEXT,
                                PRIMARY KEY(`id`),
                                FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                                FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_occurredAt` ON `transactions` (`occurredAt`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_accountId` ON `transactions` (`accountId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_type` ON `transactions` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_reviewStatus` ON `transactions` (`reviewStatus`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transferGroupId` ON `transactions` (`transferGroupId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_sourceFingerprint` ON `transactions` (`sourceFingerprint`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `balance_adjustments` (
                                `id` TEXT NOT NULL, `accountId` TEXT NOT NULL,
                                `deltaAmount` INTEGER NOT NULL, `note` TEXT,
                                `adjustedAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL,
                                PRIMARY KEY(`id`),
                                FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_adjustments_accountId` ON `balance_adjustments` (`accountId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_adjustments_adjustedAt` ON `balance_adjustments` (`adjustedAt`)")

                        DatabaseMigrations.MIGRATION_1_2.migrate(db)
                        DatabaseMigrations.MIGRATION_2_3.migrate(db)
                        DatabaseMigrations.MIGRATION_3_4.migrate(db)
                        DatabaseMigrations.MIGRATION_4_5.migrate(db)
                        DatabaseMigrations.MIGRATION_5_6.migrate(db)

                        db.execSQL(
                            """
                            INSERT INTO `accounts` VALUES (
                                'v6-acc-1', 'myBCA', 'BANK', 1500000, 1000, 'IDR', 0, 'CALCULATED', NULL, 1000, 1000, 1000
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `transactions` VALUES (
                                'v6-tx-1', 'EXPENSE', 50000, 'Coffee', 'Cafe', 2000, 'v6-acc-1', NULL,
                                'MANUAL', NULL, NULL, NULL, 'VERIFIED', 2000, 2000, NULL, NULL, NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `financial_plans` VALUES (
                                'v6-plan-1', 'April Plan', 2026, 4, 1775001600000, 1777507200000,
                                1500000, 'ACTIVE', 1, NULL, 900000, 300000, 0, 0, '', NULL, 2000, 2000
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            """
                            INSERT INTO `planned_items` VALUES (
                                'v6-item-1', 'v6-plan-1', 'EXPENSE', 'Internet', 300000, 1776038400000,
                                NULL, 'ISP', 'MANDATORY', 'PLANNED', NULL, NULL, 2000, 2000
                            )
                            """.trimIndent()
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()

            val helper = FrameworkSQLiteOpenHelperFactory().create(config)
            helper.writableDatabase.close()
            helper.close()

            val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()

            val accounts = migratedDb.accountDao().observeAccountBalances(includeArchived = true).first()
            assertEquals(1, accounts.size)
            assertEquals(1_450_000L, accounts.single().computedBalance)

            val plans = migratedDb.financialPlanDao().observePrimaryPlans().first()
            assertEquals(1, plans.size)
            assertEquals("April Plan", plans.single().name)
            val plannedItems = migratedDb.plannedItemDao().observeByPlan("v6-plan-1").first()
            assertEquals(1, plannedItems.size)

            val dao = migratedDb.calculationSheetDao()
            dao.insertSheet(
                CalculationSheetEntity(
                    id = "sheet-1",
                    title = "Cashflow Note",
                    description = null,
                    linkedPlanId = "v6-plan-1",
                    createdAt = 3000L,
                    updatedAt = 3000L
                )
            )
            dao.insertBlock(
                CalculationBlockEntity(
                    id = "block-1",
                    sheetId = "sheet-1",
                    sortOrder = 0,
                    title = "Weekly",
                    description = null,
                    sourceBlockId = null,
                    scheduledStartDateMillis = 1776124800000L,
                    scheduledEndDateMillis = 1776729600000L,
                    reminderEnabled = true,
                    createdAt = 3000L,
                    updatedAt = 3000L
                )
            )
            dao.upsertLine(
                CalculationLineEntity(
                    id = "line-1",
                    blockId = "block-1",
                    sortOrder = 0,
                    rawText = "700000",
                    explicitMinAmount = null,
                    explicitMaxAmount = null,
                    scheduledStartDateMillis = null,
                    scheduledEndDateMillis = null,
                    reminderEnabled = false,
                    createdAt = 3000L,
                    updatedAt = 3000L
                )
            )

            val sheets = dao.observeAllSheets().first()
            assertEquals(1, sheets.size)
            assertEquals("Cashflow Note", sheets.single().sheet.title)
            assertEquals(1, sheets.single().blocks.size)
            assertEquals("700000", sheets.single().blocks.single().lines.single().rawText)

            migratedDb.close()
        } finally {
            dbFile.delete()
            File(dbFile.absolutePath + "-wal").delete()
            File(dbFile.absolutePath + "-shm").delete()
        }
    }

    @Test
    fun `migration 1 to 7 chain preserves v1 data and M4 to M6_1 schemas`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbFile = File(context.cacheDir, "migration_1_7_${System.nanoTime()}.db")

        try {
            val foodId = DefaultCategorySeeder.stableUuid("food_drinks")
            val shoppingId = DefaultCategorySeeder.stableUuid("shopping")
            val transportId = DefaultCategorySeeder.stableUuid("transportation")
            val internetId = DefaultCategorySeeder.stableUuid("internet_mobile")
            val billsId = DefaultCategorySeeder.stableUuid("bills")

            val config = SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbFile.absolutePath)
                .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `accounts` (
                                `id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL,
                                `openingBalance` INTEGER NOT NULL, `openingBalanceDate` INTEGER NOT NULL,
                                `currency` TEXT NOT NULL, `isArchived` INTEGER NOT NULL,
                                `balanceMode` TEXT NOT NULL, `manualBalance` INTEGER,
                                `lastConfirmedAt` INTEGER, `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_type` ON `accounts` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_accounts_isArchived` ON `accounts` (`isArchived`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `categories` (
                                `id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL,
                                `iconKey` TEXT NOT NULL, `colorHex` INTEGER NOT NULL,
                                `isArchived` INTEGER NOT NULL, `isDefault` INTEGER NOT NULL,
                                `sortOrder` INTEGER NOT NULL, PRIMARY KEY(`id`)
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_type` ON `categories` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_categories_isArchived` ON `categories` (`isArchived`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `transactions` (
                                `id` TEXT NOT NULL, `type` TEXT NOT NULL, `amount` INTEGER NOT NULL,
                                `description` TEXT NOT NULL, `merchant` TEXT, `occurredAt` INTEGER NOT NULL,
                                `accountId` TEXT NOT NULL, `categoryId` TEXT, `source` TEXT NOT NULL,
                                `sourcePackage` TEXT, `sourceFingerprint` TEXT, `note` TEXT,
                                `reviewStatus` TEXT NOT NULL, `createdAt` INTEGER NOT NULL,
                                `updatedAt` INTEGER NOT NULL, `transferGroupId` TEXT,
                                `transferDirection` TEXT, `linkedPlannedItemId` TEXT,
                                PRIMARY KEY(`id`),
                                FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                                FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_occurredAt` ON `transactions` (`occurredAt`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_accountId` ON `transactions` (`accountId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_type` ON `transactions` (`type`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_reviewStatus` ON `transactions` (`reviewStatus`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_transferGroupId` ON `transactions` (`transferGroupId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_sourceFingerprint` ON `transactions` (`sourceFingerprint`)")
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS `balance_adjustments` (
                                `id` TEXT NOT NULL, `accountId` TEXT NOT NULL,
                                `deltaAmount` INTEGER NOT NULL, `note` TEXT,
                                `adjustedAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL,
                                PRIMARY KEY(`id`),
                                FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                            )
                            """.trimIndent()
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_adjustments_accountId` ON `balance_adjustments` (`accountId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_balance_adjustments_adjustedAt` ON `balance_adjustments` (`adjustedAt`)")

                        db.execSQL("INSERT INTO `accounts` VALUES ('v1-bca', 'BCA', 'BANK', 2000000, 1000, 'IDR', 0, 'CALCULATED', NULL, 1000, 1000, 1000)")
                        listOf(
                            foodId to "Food & Drinks",
                            shoppingId to "Shopping",
                            transportId to "Transportation",
                            internetId to "Internet & Mobile",
                            billsId to "Bills"
                        ).forEachIndexed { idx, (id, name) ->
                            db.execSQL("INSERT INTO `categories` VALUES ('$id', '$name', 'EXPENSE', 'category', 0, 0, 1, $idx)")
                        }
                        db.execSQL(
                            "INSERT INTO `transactions` VALUES ('v1-tx', 'EXPENSE', 120000, 'Groceries', 'Alfamart', 2000, 'v1-bca', '$shoppingId', 'MANUAL', NULL, NULL, NULL, 'VERIFIED', 2000, 2000, NULL, NULL, NULL)"
                        )
                        db.execSQL(
                            "INSERT INTO `balance_adjustments` VALUES ('v1-adj', 'v1-bca', -20000, 'Audit diff', 3000, 3000)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()

            val helper = FrameworkSQLiteOpenHelperFactory().create(config)
            helper.writableDatabase.close()
            helper.close()

            val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbFile.absolutePath)
                .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
                .allowMainThreadQueries()
                .build()

            val accounts = migratedDb.accountDao().observeAccountBalances(includeArchived = true).first()
            assertEquals(1, accounts.size)
            assertEquals(1_860_000L, accounts.single().computedBalance)

            assertEquals(5, migratedDb.categoryDao().getAll().size)
            assertEquals(4, migratedDb.categoryRuleDao().getAll().size)
            assertEquals(11, migratedDb.notificationSourceDao().getAll().size)

            migratedDb.calculationSheetDao().insertSheet(
                CalculationSheetEntity(
                    id = "sheet-v7",
                    title = "Post Migration Sheet",
                    description = null,
                    linkedPlanId = null,
                    createdAt = 4000L,
                    updatedAt = 4000L
                )
            )
            assertEquals(1, migratedDb.calculationSheetDao().getAllSheets().size)

            migratedDb.close()
        } finally {
            dbFile.delete()
            File(dbFile.absolutePath + "-wal").delete()
            File(dbFile.absolutePath + "-shm").delete()
        }
    }
}

