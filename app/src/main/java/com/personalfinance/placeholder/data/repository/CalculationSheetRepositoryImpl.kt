package com.personalfinance.placeholder.data.repository

import androidx.room.withTransaction
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.dao.CalculationSheetDao
import com.personalfinance.placeholder.data.local.entity.CalculationBlockEntity
import com.personalfinance.placeholder.data.local.entity.CalculationLineEntity
import com.personalfinance.placeholder.data.local.entity.CalculationSheetEntity
import com.personalfinance.placeholder.data.mapper.toDomain
import com.personalfinance.placeholder.data.mapper.toEntity
import com.personalfinance.placeholder.domain.repository.CalculationSheetRepository
import com.personalfinance.placeholder.domain.sheet.CalculationBlock
import com.personalfinance.placeholder.domain.sheet.CalculationLine
import com.personalfinance.placeholder.domain.sheet.CalculationSheet
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CalculationSheetRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
    private val dao: CalculationSheetDao,
    private val clock: Clock
) : CalculationSheetRepository {

    override fun observeSheets(): Flow<List<CalculationSheet>> =
        dao.observeAllSheets().map { list -> list.map { it.toDomain() } }

    override fun observeSheet(sheetId: String): Flow<CalculationSheet?> =
        dao.observeSheetById(sheetId).map { it?.toDomain() }

    override suspend fun createSheet(
        title: String,
        description: String?,
        linkedPlanId: String?
    ): AppResult<CalculationSheet> {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) return AppResult.Error("Sheet title cannot be empty.")

        val now = clock.millis()
        val sheetId = UUID.randomUUID().toString()
        val defaultBlockId = UUID.randomUUID().toString()

        val sheetEntity = CalculationSheetEntity(
            id = sheetId,
            title = trimmedTitle,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            linkedPlanId = linkedPlanId,
            createdAt = now,
            updatedAt = now
        )
        val initialBlockEntity = CalculationBlockEntity(
            id = defaultBlockId,
            sheetId = sheetId,
            sortOrder = 0,
            title = "Pengeluaran & Saldo",
            description = null,
            sourceBlockId = null,
            scheduledStartDateMillis = null,
            scheduledEndDateMillis = null,
            reminderEnabled = false,
            createdAt = now,
            updatedAt = now
        )

        database.withTransaction {
            dao.insertSheet(sheetEntity)
            dao.insertBlock(initialBlockEntity)
        }

        return AppResult.Success(
            CalculationSheet(
                id = sheetEntity.id,
                title = sheetEntity.title,
                description = sheetEntity.description,
                linkedPlanId = sheetEntity.linkedPlanId,
                createdAt = now,
                updatedAt = now,
                blocks = listOf(initialBlockEntity.toDomain(emptyList()))
            )
        )
    }

    override suspend fun updateSheetMetadata(
        sheetId: String,
        title: String,
        description: String?
    ): AppResult<Unit> {
        val existing = dao.getSheetById(sheetId) ?: return AppResult.Error("Calculation sheet not found.")
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) return AppResult.Error("Sheet title cannot be empty.")

        dao.updateSheet(
            existing.copy(
                title = trimmedTitle,
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                updatedAt = clock.millis()
            )
        )
        return AppResult.Success(Unit)
    }

    override suspend fun deleteSheet(sheetId: String): AppResult<Unit> {
        dao.getSheetById(sheetId) ?: return AppResult.Error("Calculation sheet not found.")
        dao.deleteSheetById(sheetId)
        return AppResult.Success(Unit)
    }

    override suspend fun createBlock(
        sheetId: String,
        title: String,
        description: String?,
        sourceBlockId: String?,
        initialRawText: String
    ): AppResult<CalculationBlock> {
        dao.getSheetById(sheetId) ?: return AppResult.Error("Calculation sheet not found.")
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) return AppResult.Error("Block title cannot be empty.")

        if (sourceBlockId != null) {
            val source = dao.getBlockById(sourceBlockId)
                ?: return AppResult.Error("Linked source block not found.")
            if (source.sheetId != sheetId) {
                return AppResult.Error("Linked block must belong to the same sheet.")
            }
        }

        val now = clock.millis()
        val blockId = UUID.randomUUID().toString()
        val nextSortOrder = dao.getMaxBlockSortOrder(sheetId) + 1
        val blockEntity = CalculationBlockEntity(
            id = blockId,
            sheetId = sheetId,
            sortOrder = nextSortOrder,
            title = trimmedTitle,
            description = description?.trim()?.takeIf { it.isNotEmpty() },
            sourceBlockId = sourceBlockId,
            scheduledStartDateMillis = null,
            scheduledEndDateMillis = null,
            reminderEnabled = false,
            createdAt = now,
            updatedAt = now
        )

        val initialLines = if (initialRawText.isEmpty()) {
            emptyList()
        } else {
            initialRawText.replace("\r\n", "\n").split("\n").mapIndexed { index, raw ->
                CalculationLineEntity(
                    id = UUID.randomUUID().toString(),
                    blockId = blockId,
                    sortOrder = index,
                    rawText = raw,
                    explicitMinAmount = null,
                    explicitMaxAmount = null,
                    scheduledStartDateMillis = null,
                    scheduledEndDateMillis = null,
                    reminderEnabled = false,
                    createdAt = now,
                    updatedAt = now
                )
            }
        }

        database.withTransaction {
            dao.insertBlock(blockEntity)
            if (initialLines.isNotEmpty()) {
                dao.upsertLines(initialLines)
            }
            dao.touchSheet(sheetId, now)
        }

        return AppResult.Success(blockEntity.toDomain(initialLines.map { it.toDomain() }))
    }

    override suspend fun updateBlockMetadata(
        blockId: String,
        title: String,
        description: String?,
        sourceBlockId: String?
    ): AppResult<Unit> {
        val existing = dao.getBlockById(blockId) ?: return AppResult.Error("Block not found.")
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) return AppResult.Error("Block title cannot be empty.")
        if (sourceBlockId == blockId) return AppResult.Error("A block cannot link to itself.")

        if (sourceBlockId != null) {
            val sheetBlocks = dao.getBlocksBySheet(existing.sheetId).associateBy { it.id }
            if (sourceBlockId !in sheetBlocks) {
                return AppResult.Error("Linked source block must belong to the same sheet.")
            }
            if (wouldCreateLinkCycle(blockId, sourceBlockId, sheetBlocks)) {
                return AppResult.Error("Linking to this block would create a circular dependency.")
            }
        }

        val now = clock.millis()
        database.withTransaction {
            dao.updateBlock(
                existing.copy(
                    title = trimmedTitle,
                    description = description?.trim()?.takeIf { it.isNotEmpty() },
                    sourceBlockId = sourceBlockId,
                    updatedAt = now
                )
            )
            dao.touchSheet(existing.sheetId, now)
        }
        return AppResult.Success(Unit)
    }

    override suspend fun updateBlockSchedule(
        blockId: String,
        scheduledStartDateMillis: Long?,
        scheduledEndDateMillis: Long?,
        reminderEnabled: Boolean
    ): AppResult<Unit> {
        val existing = dao.getBlockById(blockId) ?: return AppResult.Error("Block not found.")
        if (scheduledStartDateMillis != null &&
            scheduledEndDateMillis != null &&
            scheduledEndDateMillis < scheduledStartDateMillis
        ) {
            return AppResult.Error("End date must not precede start date.")
        }
        val now = clock.millis()
        database.withTransaction {
            dao.updateBlock(
                existing.copy(
                    scheduledStartDateMillis = scheduledStartDateMillis,
                    scheduledEndDateMillis = if (scheduledStartDateMillis == null) null else scheduledEndDateMillis,
                    reminderEnabled = if (scheduledStartDateMillis == null) false else reminderEnabled,
                    updatedAt = now
                )
            )
            dao.touchSheet(existing.sheetId, now)
        }
        return AppResult.Success(Unit)
    }

    override suspend fun deleteBlock(blockId: String): AppResult<Unit> {
        val existing = dao.getBlockById(blockId) ?: return AppResult.Error("Block not found.")
        val now = clock.millis()
        database.withTransaction {
            dao.clearSourceLinksTo(blockId, now)
            dao.deleteBlockById(blockId)
            dao.touchSheet(existing.sheetId, now)
        }
        return AppResult.Success(Unit)
    }

    override suspend fun replaceBlockLines(
        blockId: String,
        lines: List<CalculationLine>
    ): AppResult<Unit> {
        val block = dao.getBlockById(blockId) ?: return AppResult.Error("Block not found.")
        val now = clock.millis()
        val entities = lines.mapIndexed { idx, line ->
            line.copy(blockId = blockId, sortOrder = idx, updatedAt = now).toEntity()
        }
        database.withTransaction {
            dao.deleteLinesByBlock(blockId)
            if (entities.isNotEmpty()) {
                dao.upsertLines(entities)
            }
            dao.updateBlock(block.copy(updatedAt = now))
            dao.touchSheet(block.sheetId, now)
        }
        return AppResult.Success(Unit)
    }

    override suspend fun appendLineToBlock(
        blockId: String,
        rawText: String,
        explicitMinAmount: Long?,
        explicitMaxAmount: Long?
    ): AppResult<CalculationLine> {
        val block = dao.getBlockById(blockId) ?: return AppResult.Error("Block not found.")
        if (rawText.trim().isEmpty()) return AppResult.Error("Line cannot be blank.")

        val now = clock.millis()
        val line = CalculationLineEntity(
            id = UUID.randomUUID().toString(),
            blockId = blockId,
            sortOrder = dao.getMaxLineSortOrder(blockId) + 1,
            rawText = rawText.trimEnd(),
            explicitMinAmount = explicitMinAmount,
            explicitMaxAmount = explicitMaxAmount,
            scheduledStartDateMillis = null,
            scheduledEndDateMillis = null,
            reminderEnabled = false,
            createdAt = now,
            updatedAt = now
        )
        database.withTransaction {
            dao.upsertLine(line)
            dao.updateBlock(block.copy(updatedAt = now))
            dao.touchSheet(block.sheetId, now)
        }
        return AppResult.Success(line.toDomain())
    }

    override suspend fun updateLineSchedule(
        lineId: String,
        scheduledStartDateMillis: Long?,
        scheduledEndDateMillis: Long?,
        reminderEnabled: Boolean
    ): AppResult<Unit> {
        val existing = dao.getLineById(lineId) ?: return AppResult.Error("Calculation line not found.")
        if (scheduledStartDateMillis != null &&
            scheduledEndDateMillis != null &&
            scheduledEndDateMillis < scheduledStartDateMillis
        ) {
            return AppResult.Error("End date must not precede start date.")
        }
        val block = dao.getBlockById(existing.blockId)
        val now = clock.millis()
        database.withTransaction {
            dao.updateLineSchedule(
                lineId = lineId,
                startMillis = scheduledStartDateMillis,
                endMillis = if (scheduledStartDateMillis == null) null else scheduledEndDateMillis,
                reminderEnabled = if (scheduledStartDateMillis == null) false else reminderEnabled,
                updatedAt = now
            )
            if (block != null) {
                dao.touchSheet(block.sheetId, now)
            }
        }
        return AppResult.Success(Unit)
    }

    private fun wouldCreateLinkCycle(
        blockId: String,
        candidateSourceId: String,
        sheetBlocks: Map<String, CalculationBlockEntity>
    ): Boolean {
        val visited = HashSet<String>()
        var cursor: String? = candidateSourceId
        while (cursor != null) {
            if (cursor == blockId) return true
            if (!visited.add(cursor)) return true
            cursor = sheetBlocks[cursor]?.sourceBlockId
        }
        return false
    }
}

