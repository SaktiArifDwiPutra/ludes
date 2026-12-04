package com.personalfinance.placeholder.domain.repository

import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.sheet.CalculationBlock
import com.personalfinance.placeholder.domain.sheet.CalculationLine
import com.personalfinance.placeholder.domain.sheet.CalculationSheet
import kotlinx.coroutines.flow.Flow

interface CalculationSheetRepository {
    fun observeSheets(): Flow<List<CalculationSheet>>
    fun observeSheet(sheetId: String): Flow<CalculationSheet?>

    suspend fun createSheet(
        title: String,
        description: String? = null,
        linkedPlanId: String? = null
    ): AppResult<CalculationSheet>

    suspend fun updateSheetMetadata(
        sheetId: String,
        title: String,
        description: String?
    ): AppResult<Unit>

    suspend fun deleteSheet(sheetId: String): AppResult<Unit>

    suspend fun createBlock(
        sheetId: String,
        title: String,
        description: String? = null,
        sourceBlockId: String? = null,
        initialRawText: String = ""
    ): AppResult<CalculationBlock>

    suspend fun updateBlockMetadata(
        blockId: String,
        title: String,
        description: String?,
        sourceBlockId: String?
    ): AppResult<Unit>

    suspend fun updateBlockSchedule(
        blockId: String,
        scheduledStartDateMillis: Long?,
        scheduledEndDateMillis: Long?,
        reminderEnabled: Boolean
    ): AppResult<Unit>

    suspend fun deleteBlock(blockId: String): AppResult<Unit>

    /**
     * Replaces lines inside a block atomically from multiline editor input while preserving existing
     * line IDs & date associations where possible, or commits an explicit line list (used for
     * insert/reorder/delete/undo/redo).
     */
    suspend fun replaceBlockLines(
        blockId: String,
        lines: List<CalculationLine>
    ): AppResult<Unit>

    suspend fun appendLineToBlock(
        blockId: String,
        rawText: String,
        explicitMinAmount: Long? = null,
        explicitMaxAmount: Long? = null
    ): AppResult<CalculationLine>

    suspend fun updateLineSchedule(
        lineId: String,
        scheduledStartDateMillis: Long?,
        scheduledEndDateMillis: Long?,
        reminderEnabled: Boolean
    ): AppResult<Unit>
}

