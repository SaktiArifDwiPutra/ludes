package com.personalfinance.placeholder.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.personalfinance.placeholder.data.local.entity.CalculationBlockEntity
import com.personalfinance.placeholder.data.local.entity.CalculationLineEntity
import com.personalfinance.placeholder.data.local.entity.CalculationSheetEntity
import com.personalfinance.placeholder.data.local.entity.CalculationSheetWithBlocks
import kotlinx.coroutines.flow.Flow

@Dao
interface CalculationSheetDao {

    @Transaction
    @Query("SELECT * FROM calculation_sheets ORDER BY updatedAt DESC, createdAt DESC")
    fun observeAllSheets(): Flow<List<CalculationSheetWithBlocks>>

    @Transaction
    @Query("SELECT * FROM calculation_sheets WHERE id = :sheetId LIMIT 1")
    fun observeSheetById(sheetId: String): Flow<CalculationSheetWithBlocks?>

    @Query("SELECT * FROM calculation_sheets WHERE id = :sheetId LIMIT 1")
    suspend fun getSheetById(sheetId: String): CalculationSheetEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSheet(sheet: CalculationSheetEntity)

    @Update
    suspend fun updateSheet(sheet: CalculationSheetEntity)

    @Query("DELETE FROM calculation_sheets WHERE id = :sheetId")
    suspend fun deleteSheetById(sheetId: String)

    @Query("SELECT * FROM calculation_blocks WHERE id = :blockId LIMIT 1")
    suspend fun getBlockById(blockId: String): CalculationBlockEntity?

    @Query("SELECT * FROM calculation_blocks WHERE sheetId = :sheetId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getBlocksBySheet(sheetId: String): List<CalculationBlockEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM calculation_blocks WHERE sheetId = :sheetId")
    suspend fun getMaxBlockSortOrder(sheetId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertBlock(block: CalculationBlockEntity)

    @Update
    suspend fun updateBlock(block: CalculationBlockEntity)

    @Query("UPDATE calculation_blocks SET sourceBlockId = NULL, updatedAt = :updatedAt WHERE sourceBlockId = :deletedBlockId")
    suspend fun clearSourceLinksTo(deletedBlockId: String, updatedAt: Long)

    @Query("DELETE FROM calculation_blocks WHERE id = :blockId")
    suspend fun deleteBlockById(blockId: String)

    @Query("SELECT * FROM calculation_lines WHERE id = :lineId LIMIT 1")
    suspend fun getLineById(lineId: String): CalculationLineEntity?

    @Query("SELECT * FROM calculation_lines WHERE blockId = :blockId ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getLinesByBlock(blockId: String): List<CalculationLineEntity>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM calculation_lines WHERE blockId = :blockId")
    suspend fun getMaxLineSortOrder(blockId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLine(line: CalculationLineEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLines(lines: List<CalculationLineEntity>)

    @Query("DELETE FROM calculation_lines WHERE blockId = :blockId")
    suspend fun deleteLinesByBlock(blockId: String)

    @Query("UPDATE calculation_lines SET scheduledStartDateMillis = :startMillis, scheduledEndDateMillis = :endMillis, reminderEnabled = :reminderEnabled, updatedAt = :updatedAt WHERE id = :lineId")
    suspend fun updateLineSchedule(
        lineId: String,
        startMillis: Long?,
        endMillis: Long?,
        reminderEnabled: Boolean,
        updatedAt: Long
    )

    @Query("UPDATE calculation_sheets SET updatedAt = :updatedAt WHERE id = :sheetId")
    suspend fun touchSheet(sheetId: String, updatedAt: Long)

    @Query("SELECT * FROM calculation_sheets ORDER BY createdAt ASC")
    suspend fun getAllSheets(): List<CalculationSheetEntity>

    @Query("SELECT * FROM calculation_blocks ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllBlocks(): List<CalculationBlockEntity>

    @Query("SELECT * FROM calculation_lines ORDER BY sortOrder ASC, createdAt ASC")
    suspend fun getAllLines(): List<CalculationLineEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSheetsIgnore(sheets: List<CalculationSheetEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertBlocksIgnore(blocks: List<CalculationBlockEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLinesIgnore(lines: List<CalculationLineEntity>)

    @Query("DELETE FROM calculation_lines")
    suspend fun deleteAllLines()

    @Query("DELETE FROM calculation_blocks")
    suspend fun deleteAllBlocks()

    @Query("DELETE FROM calculation_sheets")
    suspend fun deleteAllSheets()
}

