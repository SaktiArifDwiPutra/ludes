package com.personalfinance.placeholder.data.repository

import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.DefaultCategorySeeder
import com.personalfinance.placeholder.data.local.dao.CategoryDao
import com.personalfinance.placeholder.data.local.entity.CategoryEntity
import com.personalfinance.placeholder.data.mapper.toDomain
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CategoryRepositoryImpl @Inject constructor(
    private val categoryDao: CategoryDao
) : CategoryRepository {

    override fun observeCategories(
        type: CategoryType?,
        includeArchived: Boolean
    ): Flow<List<Category>> = categoryDao.observeCategories(type, includeArchived)
        .map { entities -> entities.map { it.toDomain() } }

    override suspend fun ensureDefaultCategoriesSeeded(): AppResult<Unit> {
        categoryDao.insertAllIgnore(DefaultCategorySeeder.defaultCategories())
        return AppResult.Success(Unit)
    }

    override suspend fun createCategory(
        name: String,
        type: CategoryType,
        iconKey: String,
        colorHex: Long
    ): AppResult<Category> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return AppResult.Error("Category name cannot be empty.")
        }
        val entity = CategoryEntity(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            type = type,
            iconKey = iconKey,
            colorHex = colorHex,
            isArchived = false,
            isDefault = false,
            sortOrder = 500
        )
        categoryDao.insert(entity)
        return AppResult.Success(entity.toDomain())
    }

    override suspend fun updateCategory(
        id: String,
        name: String,
        iconKey: String,
        colorHex: Long
    ): AppResult<Category> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            return AppResult.Error("Category name cannot be empty.")
        }
        val existing = categoryDao.getById(id)
            ?: return AppResult.Error("Category not found.")
        val updated = existing.copy(
            name = trimmed,
            iconKey = iconKey,
            colorHex = colorHex
        )
        categoryDao.update(updated)
        return AppResult.Success(updated.toDomain())
    }

    override suspend fun setCategoryArchived(id: String, archived: Boolean): AppResult<Unit> {
        categoryDao.getById(id) ?: return AppResult.Error("Category not found.")
        categoryDao.setArchived(id, archived)
        return AppResult.Success(Unit)
    }
}

