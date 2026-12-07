package com.personalfinance.placeholder.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.personalfinance.placeholder.data.local.entity.CategoryRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryRuleDao {

    @Query("SELECT * FROM category_rules ORDER BY priority DESC, createdAt ASC")
    fun observeAll(): Flow<List<CategoryRuleEntity>>

    @Query("SELECT * FROM category_rules ORDER BY priority DESC, createdAt ASC")
    suspend fun getAll(): List<CategoryRuleEntity>

    @Query("SELECT * FROM category_rules WHERE isEnabled = 1 ORDER BY priority DESC, createdAt ASC")
    suspend fun getEnabledRules(): List<CategoryRuleEntity>

    @Query("SELECT * FROM category_rules WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CategoryRuleEntity?

    @Query("SELECT * FROM category_rules WHERE LOWER(pattern) = LOWER(:pattern) LIMIT 1")
    suspend fun findByPatternIgnoreCase(pattern: String): CategoryRuleEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(rules: List<CategoryRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(rule: CategoryRuleEntity)

    @Update
    suspend fun update(rule: CategoryRuleEntity)

    @Query("UPDATE category_rules SET isEnabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean, updatedAt: Long)

    @Query("DELETE FROM category_rules WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM category_rules")
    suspend fun deleteAll()
}

