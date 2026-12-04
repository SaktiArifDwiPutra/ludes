package com.personalfinance.placeholder.data.repository

import androidx.room.withTransaction
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.DefaultCategoryRuleSeeder
import com.personalfinance.placeholder.data.local.dao.CategoryDao
import com.personalfinance.placeholder.data.local.dao.CategoryRuleDao
import com.personalfinance.placeholder.data.local.entity.CategoryRuleEntity
import com.personalfinance.placeholder.data.mapper.toDomain
import com.personalfinance.placeholder.domain.model.CategoryRule
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.repository.CategoryRuleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRuleRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val categoryRuleDao: CategoryRuleDao,
    private val categoryDao: CategoryDao,
    private val clock: Clock
) : CategoryRuleRepository {

    override fun observeRules(): Flow<List<CategoryRule>> =
        categoryRuleDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun getEnabledRules(): List<CategoryRule> =
        categoryRuleDao.getEnabledRules().map { it.toDomain() }

    override suspend fun ensureDefaultRulesSeeded() {
        categoryRuleDao.insertAllIgnore(DefaultCategoryRuleSeeder.defaultRules())
    }

    override suspend fun createOrUpdateRule(
        id: String?,
        name: String,
        pattern: String,
        sourcePackage: String?,
        transactionType: TransactionType?,
        targetCategoryId: String,
        priority: Int,
        isEnabled: Boolean
    ): AppResult<CategoryRule> {
        val trimmedName = name.trim()
        val trimmedPattern = pattern.trim()
        if (trimmedName.isEmpty()) {
            return AppResult.Error("Rule name cannot be empty.")
        }
        if (trimmedPattern.isEmpty()) {
            return AppResult.Error("Keyword or merchant pattern cannot be empty.")
        }
        if (transactionType == TransactionType.TRANSFER) {
            return AppResult.Error("Category rules apply to income or expense transactions only.")
        }

        return database.withTransaction {
            categoryDao.getById(targetCategoryId)
                ?: return@withTransaction AppResult.Error("Selected target category not found.")

            val now = clock.millis()
            val cleanSource = sourcePackage?.trim()?.takeIf { it.isNotEmpty() }
            val entity = if (id == null) {
                CategoryRuleEntity(
                    id = UUID.randomUUID().toString(),
                    name = trimmedName,
                    pattern = trimmedPattern,
                    sourcePackage = cleanSource,
                    transactionType = transactionType,
                    targetCategoryId = targetCategoryId,
                    priority = priority,
                    isEnabled = isEnabled,
                    createdAt = now,
                    updatedAt = now
                ).also { categoryRuleDao.insert(it) }
            } else {
                val existing = categoryRuleDao.getById(id)
                    ?: return@withTransaction AppResult.Error("Category rule not found.")
                existing.copy(
                    name = trimmedName,
                    pattern = trimmedPattern,
                    sourcePackage = cleanSource,
                    transactionType = transactionType,
                    targetCategoryId = targetCategoryId,
                    priority = priority,
                    isEnabled = isEnabled,
                    updatedAt = now
                ).also { categoryRuleDao.update(it) }
            }
            AppResult.Success(entity.toDomain())
        }
    }

    override suspend fun upsertRuleFromCorrection(
        merchantOrKeyword: String,
        targetCategoryId: String,
        transactionType: TransactionType?,
        sourcePackage: String?
    ): AppResult<CategoryRule> {
        val trimmedPattern = merchantOrKeyword.trim()
        if (trimmedPattern.isEmpty()) {
            return AppResult.Error("Merchant or keyword pattern cannot be empty.")
        }
        val cleanType = transactionType?.takeIf { it != TransactionType.TRANSFER }
        val cleanSource = sourcePackage?.trim()?.takeIf { it.isNotEmpty() }

        return database.withTransaction {
            categoryDao.getById(targetCategoryId)
                ?: return@withTransaction AppResult.Error("Target category not found.")

            val now = clock.millis()
            val existing = categoryRuleDao.findByPatternIgnoreCase(trimmedPattern)
            val entity = if (existing != null) {
                existing.copy(
                    targetCategoryId = targetCategoryId,
                    transactionType = cleanType ?: existing.transactionType,
                    sourcePackage = cleanSource ?: existing.sourcePackage,
                    priority = maxOf(existing.priority, 200),
                    isEnabled = true,
                    updatedAt = now
                ).also { categoryRuleDao.update(it) }
            } else {
                CategoryRuleEntity(
                    id = UUID.randomUUID().toString(),
                    name = "Rule: $trimmedPattern",
                    pattern = trimmedPattern,
                    sourcePackage = cleanSource,
                    transactionType = cleanType,
                    targetCategoryId = targetCategoryId,
                    priority = 200,
                    isEnabled = true,
                    createdAt = now,
                    updatedAt = now
                ).also { categoryRuleDao.insert(it) }
            }
            AppResult.Success(entity.toDomain())
        }
    }

    override suspend fun setRuleEnabled(id: String, enabled: Boolean): AppResult<Unit> {
        categoryRuleDao.getById(id) ?: return AppResult.Error("Category rule not found.")
        categoryRuleDao.setEnabled(id, enabled, clock.millis())
        return AppResult.Success(Unit)
    }

    override suspend fun deleteRule(id: String): AppResult<Unit> {
        categoryRuleDao.getById(id) ?: return AppResult.Error("Category rule not found.")
        categoryRuleDao.deleteById(id)
        return AppResult.Success(Unit)
    }
}

