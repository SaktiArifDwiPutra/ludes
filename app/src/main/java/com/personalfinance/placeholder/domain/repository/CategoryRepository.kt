package com.personalfinance.placeholder.domain.repository

import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.CategoryType
import kotlinx.coroutines.flow.Flow

interface CategoryRepository {
    fun observeCategories(
        type: CategoryType? = null,
        includeArchived: Boolean = false
    ): Flow<List<Category>>

    suspend fun ensureDefaultCategoriesSeeded(): AppResult<Unit>

    suspend fun createCategory(
        name: String,
        type: CategoryType,
        iconKey: String,
        colorHex: Long
    ): AppResult<Category>

    suspend fun updateCategory(
        id: String,
        name: String,
        iconKey: String,
        colorHex: Long
    ): AppResult<Category>

    suspend fun setCategoryArchived(id: String, archived: Boolean): AppResult<Unit>
}

