package com.personalfinance.placeholder.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.personalfinance.placeholder.data.local.dao.AccountDao
import com.personalfinance.placeholder.data.local.dao.AccountOwnershipDao
import com.personalfinance.placeholder.data.local.dao.BalanceAdjustmentDao
import com.personalfinance.placeholder.data.local.dao.CalculationSheetDao
import com.personalfinance.placeholder.data.local.dao.CategoryDao
import com.personalfinance.placeholder.data.local.dao.CategoryRuleDao
import com.personalfinance.placeholder.data.local.dao.FinancialPlanDao
import com.personalfinance.placeholder.data.local.dao.NotificationCandidateDao
import com.personalfinance.placeholder.data.local.dao.NotificationDedupDao
import com.personalfinance.placeholder.data.local.dao.NotificationSourceDao
import com.personalfinance.placeholder.data.local.dao.PlannedItemDao
import com.personalfinance.placeholder.data.local.dao.TransactionDao
import com.personalfinance.placeholder.data.local.entity.AccountEntity
import com.personalfinance.placeholder.data.local.entity.AccountOwnershipEntity
import com.personalfinance.placeholder.data.local.entity.BalanceAdjustmentEntity
import com.personalfinance.placeholder.data.local.entity.CalculationBlockEntity
import com.personalfinance.placeholder.data.local.entity.CalculationLineEntity
import com.personalfinance.placeholder.data.local.entity.CalculationSheetEntity
import com.personalfinance.placeholder.data.local.entity.CategoryEntity
import com.personalfinance.placeholder.data.local.entity.CategoryRuleEntity
import com.personalfinance.placeholder.data.local.entity.FinancialPlanEntity
import com.personalfinance.placeholder.data.local.entity.NotificationCandidateEntity
import com.personalfinance.placeholder.data.local.entity.NotificationDedupEntity
import com.personalfinance.placeholder.data.local.entity.NotificationSourceEntity
import com.personalfinance.placeholder.data.local.entity.PlannedItemEntity
import com.personalfinance.placeholder.data.local.entity.TransactionEntity

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        CategoryRuleEntity::class,
        TransactionEntity::class,
        BalanceAdjustmentEntity::class,
        NotificationSourceEntity::class,
        AccountOwnershipEntity::class,
        NotificationCandidateEntity::class,
        NotificationDedupEntity::class,
        FinancialPlanEntity::class,
        PlannedItemEntity::class,
        CalculationSheetEntity::class,
        CalculationBlockEntity::class,
        CalculationLineEntity::class
    ],
    version = AppDatabase.DATABASE_VERSION,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {

    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun categoryRuleDao(): CategoryRuleDao
    abstract fun transactionDao(): TransactionDao
    abstract fun balanceAdjustmentDao(): BalanceAdjustmentDao
    abstract fun notificationSourceDao(): NotificationSourceDao
    abstract fun accountOwnershipDao(): AccountOwnershipDao
    abstract fun notificationCandidateDao(): NotificationCandidateDao
    abstract fun notificationDedupDao(): NotificationDedupDao
    abstract fun financialPlanDao(): FinancialPlanDao
    abstract fun plannedItemDao(): PlannedItemDao
    abstract fun calculationSheetDao(): CalculationSheetDao

    companion object {
        const val DATABASE_NAME = "personal_finance.db"
        const val DATABASE_VERSION = 7
    }
}
