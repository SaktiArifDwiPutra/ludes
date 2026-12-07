package com.personalfinance.placeholder.di

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DatabaseMigrations
import com.personalfinance.placeholder.data.local.DefaultCategoryRuleSeeder
import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.data.local.DefaultNotificationSourceSeeder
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
import com.personalfinance.placeholder.data.repository.AccountRepositoryImpl
import com.personalfinance.placeholder.data.repository.BackupRepositoryImpl
import com.personalfinance.placeholder.data.repository.CalculationSheetRepositoryImpl
import com.personalfinance.placeholder.data.repository.CategoryRepositoryImpl
import com.personalfinance.placeholder.data.repository.CategoryRuleRepositoryImpl
import com.personalfinance.placeholder.data.repository.NotificationRepositoryImpl
import com.personalfinance.placeholder.data.repository.PlannerRepositoryImpl
import com.personalfinance.placeholder.data.repository.TransactionRepositoryImpl
import com.personalfinance.placeholder.domain.repository.AccountRepository
import com.personalfinance.placeholder.domain.repository.BackupRepository
import com.personalfinance.placeholder.domain.repository.CalculationSheetRepository
import com.personalfinance.placeholder.domain.repository.CategoryRepository
import com.personalfinance.placeholder.domain.repository.CategoryRuleRepository
import com.personalfinance.placeholder.domain.repository.NotificationRepository
import com.personalfinance.placeholder.domain.repository.PlannerRepository
import com.personalfinance.placeholder.domain.repository.TransactionRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .addMigrations(*DatabaseMigrations.ALL_MIGRATIONS)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    seedDefaultCategories(db)
                    seedDefaultCategoryRules(db)
                    seedDefaultNotificationSources(db)
                }
            })
            .build()
    }

    private fun seedDefaultCategories(db: SupportSQLiteDatabase) {
        DefaultCategorySeeder.defaultCategories().forEach { category ->
            val values = ContentValues().apply {
                put("id", category.id)
                put("name", category.name)
                put("type", category.type.name)
                put("iconKey", category.iconKey)
                put("colorHex", category.colorHex)
                put("isArchived", if (category.isArchived) 1 else 0)
                put("isDefault", if (category.isDefault) 1 else 0)
                put("sortOrder", category.sortOrder)
            }
            db.insert("categories", SQLiteDatabase.CONFLICT_IGNORE, values)
        }
    }

    private fun seedDefaultCategoryRules(db: SupportSQLiteDatabase) {
        DefaultCategoryRuleSeeder.defaultRules().forEach { rule ->
            val values = ContentValues().apply {
                put("id", rule.id)
                put("name", rule.name)
                put("pattern", rule.pattern)
                if (rule.sourcePackage != null) put("sourcePackage", rule.sourcePackage) else putNull("sourcePackage")
                if (rule.transactionType != null) put("transactionType", rule.transactionType.name) else putNull("transactionType")
                put("targetCategoryId", rule.targetCategoryId)
                put("priority", rule.priority)
                put("isEnabled", if (rule.isEnabled) 1 else 0)
                put("createdAt", rule.createdAt)
                put("updatedAt", rule.updatedAt)
            }
            db.insert("category_rules", SQLiteDatabase.CONFLICT_IGNORE, values)
        }
    }

    private fun seedDefaultNotificationSources(db: SupportSQLiteDatabase) {
        DefaultNotificationSourceSeeder.defaultSources().forEach { source ->
            val values = ContentValues().apply {
                put("packageName", source.packageName)
                put("displayName", source.displayName)
                put("institutionName", source.institutionName)
                put("isEnabled", if (source.isEnabled) 1 else 0)
                put("isFormatVerified", if (source.isFormatVerified) 1 else 0)
                putNull("defaultAccountId")
                put("updatedAt", source.updatedAt)
            }
            db.insert("notification_sources", SQLiteDatabase.CONFLICT_IGNORE, values)
        }
    }

    @Provides
    fun provideAccountDao(database: AppDatabase): AccountDao = database.accountDao()

    @Provides
    fun provideCategoryDao(database: AppDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideCategoryRuleDao(database: AppDatabase): CategoryRuleDao = database.categoryRuleDao()

    @Provides
    fun provideTransactionDao(database: AppDatabase): TransactionDao = database.transactionDao()

    @Provides
    fun provideBalanceAdjustmentDao(database: AppDatabase): BalanceAdjustmentDao =
        database.balanceAdjustmentDao()

    @Provides
    fun provideNotificationSourceDao(database: AppDatabase): NotificationSourceDao =
        database.notificationSourceDao()

    @Provides
    fun provideAccountOwnershipDao(database: AppDatabase): AccountOwnershipDao =
        database.accountOwnershipDao()

    @Provides
    fun provideNotificationCandidateDao(database: AppDatabase): NotificationCandidateDao =
        database.notificationCandidateDao()

    @Provides
    fun provideNotificationDedupDao(database: AppDatabase): NotificationDedupDao =
        database.notificationDedupDao()

    @Provides
    fun provideFinancialPlanDao(database: AppDatabase): FinancialPlanDao =
        database.financialPlanDao()

    @Provides
    fun providePlannedItemDao(database: AppDatabase): PlannedItemDao =
        database.plannedItemDao()

    @Provides
    fun provideCalculationSheetDao(database: AppDatabase): CalculationSheetDao =
        database.calculationSheetDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAccountRepository(impl: AccountRepositoryImpl): AccountRepository

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(impl: CategoryRepositoryImpl): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindCategoryRuleRepository(impl: CategoryRuleRepositoryImpl): CategoryRuleRepository

    @Binds
    @Singleton
    abstract fun bindTransactionRepository(impl: TransactionRepositoryImpl): TransactionRepository

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(impl: NotificationRepositoryImpl): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindPlannerRepository(impl: PlannerRepositoryImpl): PlannerRepository

    @Binds
    @Singleton
    abstract fun bindCalculationSheetRepository(impl: CalculationSheetRepositoryImpl): CalculationSheetRepository

    @Binds
    @Singleton
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository
}

