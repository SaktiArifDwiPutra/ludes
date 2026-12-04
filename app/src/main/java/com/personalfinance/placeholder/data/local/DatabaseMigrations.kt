package com.personalfinance.placeholder.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Registry of explicit, non-destructive Room schema migrations.
 * Destructive fallback migrations are strictly prohibited for user financial data.
 */
object DatabaseMigrations {

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `notification_sources` (
                    `packageName` TEXT NOT NULL,
                    `displayName` TEXT NOT NULL,
                    `institutionName` TEXT NOT NULL,
                    `isEnabled` INTEGER NOT NULL,
                    `isFormatVerified` INTEGER NOT NULL,
                    `defaultAccountId` TEXT,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`packageName`),
                    FOREIGN KEY(`defaultAccountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_sources_isEnabled` ON `notification_sources` (`isEnabled`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_sources_defaultAccountId` ON `notification_sources` (`defaultAccountId`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `account_ownership_identifiers` (
                    `id` TEXT NOT NULL,
                    `accountId` TEXT NOT NULL,
                    `institutionName` TEXT NOT NULL,
                    `packageName` TEXT,
                    `ownerName` TEXT,
                    `accountIdentifier` TEXT,
                    `maskedIdentifier` TEXT,
                    `alias` TEXT,
                    `isVerified` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_ownership_identifiers_accountId` ON `account_ownership_identifiers` (`accountId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_ownership_identifiers_institutionName` ON `account_ownership_identifiers` (`institutionName`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_account_ownership_identifiers_packageName` ON `account_ownership_identifiers` (`packageName`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `notification_review_candidates` (
                    `id` TEXT NOT NULL,
                    `sourcePackage` TEXT NOT NULL,
                    `sourceAppLabel` TEXT NOT NULL,
                    `classification` TEXT NOT NULL,
                    `proposedType` TEXT,
                    `amount` INTEGER,
                    `currency` TEXT NOT NULL,
                    `merchant` TEXT,
                    `description` TEXT NOT NULL,
                    `senderLabel` TEXT,
                    `recipientName` TEXT,
                    `destinationInstitution` TEXT,
                    `destinationIdentifier` TEXT,
                    `referenceNumber` TEXT,
                    `suggestedSourceAccountId` TEXT,
                    `suggestedDestinationAccountId` TEXT,
                    `ownershipConfidence` TEXT NOT NULL,
                    `ownershipReason` TEXT,
                    `notificationPostedAt` INTEGER NOT NULL,
                    `extractedOccurredAt` INTEGER,
                    `dedupFingerprint` TEXT NOT NULL,
                    `androidNotificationKey` TEXT,
                    `status` TEXT NOT NULL,
                    `linkedTransactionId` TEXT,
                    `linkedTransferGroupId` TEXT,
                    `reviewReason` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_review_candidates_status` ON `notification_review_candidates` (`status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_review_candidates_sourcePackage` ON `notification_review_candidates` (`sourcePackage`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_review_candidates_dedupFingerprint` ON `notification_review_candidates` (`dedupFingerprint`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_review_candidates_notificationPostedAt` ON `notification_review_candidates` (`notificationPostedAt`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `notification_dedup_records` (
                    `fingerprint` TEXT NOT NULL,
                    `sourcePackage` TEXT NOT NULL,
                    `androidNotificationKey` TEXT,
                    `referenceNumber` TEXT,
                    `amount` INTEGER,
                    `transactionOccurredAt` INTEGER NOT NULL,
                    `transferPairKey` TEXT,
                    `createdAt` INTEGER NOT NULL,
                    PRIMARY KEY(`fingerprint`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_dedup_records_androidNotificationKey` ON `notification_dedup_records` (`androidNotificationKey`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_dedup_records_sourcePackage_referenceNumber` ON `notification_dedup_records` (`sourcePackage`, `referenceNumber`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_dedup_records_transferPairKey` ON `notification_dedup_records` (`transferPairKey`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_notification_dedup_records_transactionOccurredAt` ON `notification_dedup_records` (`transactionOccurredAt`)")

            DefaultNotificationSourceSeeder.defaultSources().forEach { src ->
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `notification_sources`
                    (`packageName`, `displayName`, `institutionName`, `isEnabled`, `isFormatVerified`, `defaultAccountId`, `updatedAt`)
                    VALUES (?, ?, ?, ?, ?, NULL, ?)
                    """.trimIndent(),
                    arrayOf<Any>(
                        src.packageName,
                        src.displayName,
                        src.institutionName,
                        if (src.isEnabled) 1 else 0,
                        if (src.isFormatVerified) 1 else 0,
                        src.updatedAt
                    )
                )
            }
        }
    }

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Enable seeded financial app sources when the user has not explicitly toggled them yet
            // (seeded rows start with updatedAt = 0; user actions record a positive timestamp).
            db.execSQL(
                "UPDATE `notification_sources` SET `isEnabled` = 1 WHERE `updatedAt` = 0"
            )
        }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `category_rules` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `pattern` TEXT NOT NULL,
                    `sourcePackage` TEXT,
                    `transactionType` TEXT,
                    `targetCategoryId` TEXT NOT NULL,
                    `priority` INTEGER NOT NULL,
                    `isEnabled` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`targetCategoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_category_rules_targetCategoryId` ON `category_rules` (`targetCategoryId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_category_rules_isEnabled` ON `category_rules` (`isEnabled`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_category_rules_priority` ON `category_rules` (`priority`)")

            db.execSQL("ALTER TABLE `notification_review_candidates` ADD COLUMN `suggestedCategoryId` TEXT")

            DefaultCategoryRuleSeeder.defaultRules().forEach { rule ->
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `category_rules`
                    (`id`, `name`, `pattern`, `sourcePackage`, `transactionType`, `targetCategoryId`, `priority`, `isEnabled`, `createdAt`, `updatedAt`)
                    SELECT ?, ?, ?, NULL, ?, ?, ?, ?, ?, ?
                    WHERE EXISTS (SELECT 1 FROM `categories` WHERE `id` = ?)
                    """.trimIndent(),
                    arrayOf<Any>(
                        rule.id,
                        rule.name,
                        rule.pattern,
                        rule.transactionType?.name ?: "EXPENSE",
                        rule.targetCategoryId,
                        rule.priority,
                        if (rule.isEnabled) 1 else 0,
                        rule.createdAt,
                        rule.updatedAt,
                        rule.targetCategoryId
                    )
                )
            }
        }
    }

    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            DefaultNotificationSourceSeeder.defaultSources().forEach { src ->
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `notification_sources`
                    (`packageName`, `displayName`, `institutionName`, `isEnabled`, `isFormatVerified`, `defaultAccountId`, `updatedAt`)
                    VALUES (?, ?, ?, ?, ?, NULL, ?)
                    """.trimIndent(),
                    arrayOf<Any>(
                        src.packageName,
                        src.displayName,
                        src.institutionName,
                        if (src.isEnabled) 1 else 0,
                        if (src.isFormatVerified) 1 else 0,
                        src.updatedAt
                    )
                )
            }
        }
    }

    val MIGRATION_5_6: Migration = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `financial_plans` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `periodYear` INTEGER NOT NULL,
                    `periodMonth` INTEGER NOT NULL,
                    `startDateMillis` INTEGER NOT NULL,
                    `endDateMillis` INTEGER NOT NULL,
                    `startingFunds` INTEGER NOT NULL,
                    `status` TEXT NOT NULL,
                    `isPrimary` INTEGER NOT NULL,
                    `parentPlanId` TEXT,
                    `livingBudgetAmount` INTEGER NOT NULL,
                    `emergencyReserveAmount` INTEGER NOT NULL,
                    `rolloverEnabled` INTEGER NOT NULL,
                    `rolloverAmount` INTEGER NOT NULL,
                    `livingBudgetCategoryIdsCsv` TEXT NOT NULL,
                    `note` TEXT,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_plans_periodYear_periodMonth` ON `financial_plans` (`periodYear`, `periodMonth`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_plans_status` ON `financial_plans` (`status`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_financial_plans_isPrimary` ON `financial_plans` (`isPrimary`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `planned_items` (
                    `id` TEXT NOT NULL,
                    `planId` TEXT NOT NULL,
                    `kind` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `amount` INTEGER NOT NULL,
                    `dueDateMillis` INTEGER NOT NULL,
                    `categoryId` TEXT,
                    `sourceOrPayee` TEXT,
                    `priority` TEXT NOT NULL,
                    `status` TEXT NOT NULL,
                    `linkedTransactionId` TEXT,
                    `note` TEXT,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`planId`) REFERENCES `financial_plans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                    FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_items_planId` ON `planned_items` (`planId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_items_dueDateMillis` ON `planned_items` (`dueDateMillis`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_items_kind` ON `planned_items` (`kind`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_planned_items_categoryId` ON `planned_items` (`categoryId`)")
        }
    }

    val MIGRATION_6_7: Migration = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `calculation_sheets` (
                    `id` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `description` TEXT,
                    `linkedPlanId` TEXT,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`linkedPlanId`) REFERENCES `financial_plans`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_calculation_sheets_linkedPlanId` ON `calculation_sheets` (`linkedPlanId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_calculation_sheets_updatedAt` ON `calculation_sheets` (`updatedAt`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `calculation_blocks` (
                    `id` TEXT NOT NULL,
                    `sheetId` TEXT NOT NULL,
                    `sortOrder` INTEGER NOT NULL,
                    `title` TEXT NOT NULL,
                    `description` TEXT,
                    `sourceBlockId` TEXT,
                    `scheduledStartDateMillis` INTEGER,
                    `scheduledEndDateMillis` INTEGER,
                    `reminderEnabled` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`sheetId`) REFERENCES `calculation_sheets`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_calculation_blocks_sheetId_sortOrder` ON `calculation_blocks` (`sheetId`, `sortOrder`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_calculation_blocks_sourceBlockId` ON `calculation_blocks` (`sourceBlockId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_calculation_blocks_scheduledStartDateMillis` ON `calculation_blocks` (`scheduledStartDateMillis`)")

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `calculation_lines` (
                    `id` TEXT NOT NULL,
                    `blockId` TEXT NOT NULL,
                    `sortOrder` INTEGER NOT NULL,
                    `rawText` TEXT NOT NULL,
                    `explicitMinAmount` INTEGER,
                    `explicitMaxAmount` INTEGER,
                    `scheduledStartDateMillis` INTEGER,
                    `scheduledEndDateMillis` INTEGER,
                    `reminderEnabled` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    PRIMARY KEY(`id`),
                    FOREIGN KEY(`blockId`) REFERENCES `calculation_blocks`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_calculation_lines_blockId_sortOrder` ON `calculation_lines` (`blockId`, `sortOrder`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_calculation_lines_scheduledStartDateMillis` ON `calculation_lines` (`scheduledStartDateMillis`)")
        }
    }

    val ALL_MIGRATIONS: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
        MIGRATION_6_7
    )
}
