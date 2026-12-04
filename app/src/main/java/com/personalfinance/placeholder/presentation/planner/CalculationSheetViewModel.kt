package com.personalfinance.placeholder.presentation.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.repository.CalculationSheetRepository
import com.personalfinance.placeholder.domain.sheet.CalculationBlock
import com.personalfinance.placeholder.domain.sheet.CalculationLine
import com.personalfinance.placeholder.domain.sheet.CalculationSheet
import com.personalfinance.placeholder.domain.sheet.CalculationSheetEngine
import com.personalfinance.placeholder.domain.sheet.EvaluatedCalculationSheet
import com.personalfinance.placeholder.domain.sheet.SheetCalendarEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject

data class CalculationSheetUiState(
    val isLoading: Boolean = true,
    val sheets: List<CalculationSheet> = emptyList(),
    val selectedSheet: EvaluatedCalculationSheet? = null,
    val calendarEntries: List<SheetCalendarEntry> = emptyList(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    /** Increments whenever an external mutation (quick calc, undo/redo, line action) updates block text so multiline editors resync cleanly. */
    val externalRevision: Long = 0L,
    val formErrorMessage: String? = null,
    val snackbarMessage: String? = null
)

private data class BlockLinesSnapshot(
    val sheetId: String,
    val blockId: String,
    val beforeLines: List<CalculationLine>,
    val afterLines: List<CalculationLine>
)

@HiltViewModel
class CalculationSheetViewModel @Inject constructor(
    private val sheetRepository: CalculationSheetRepository,
    private val engine: CalculationSheetEngine,
    private val clock: Clock,
    private val zoneId: ZoneId
) : ViewModel() {

    private val selectedSheetIdFlow = MutableStateFlow<String?>(null)
    private val externalRevisionFlow = MutableStateFlow(0L)
    private val undoStackFlow = MutableStateFlow<List<BlockLinesSnapshot>>(emptyList())
    private val redoStackFlow = MutableStateFlow<List<BlockLinesSnapshot>>(emptyList())
    private val formErrorFlow = MutableStateFlow<String?>(null)
    private val snackbarFlow = MutableStateFlow<String?>(null)

    private val controlsFlow = combine(
        selectedSheetIdFlow,
        externalRevisionFlow,
        undoStackFlow,
        redoStackFlow,
        combine(formErrorFlow, snackbarFlow) { err, snack -> err to snack }
    ) { selectedId, rev, undo, redo, (err, snack) ->
        ControlsState(selectedId, rev, undo, redo, err, snack)
    }

    val uiState: StateFlow<CalculationSheetUiState> = combine(
        sheetRepository.observeSheets(),
        controlsFlow
    ) { sheets, controls ->
        val evaluatedAll = sheets.map { engine.evaluateSheet(it) }
        val activeEvaluated = evaluatedAll.firstOrNull { it.sheet.id == controls.selectedId }
            ?: evaluatedAll.firstOrNull()
        val calendarEntries = engine.buildCalendarEntries(evaluatedAll, zoneId)
        val activeSheetId = activeEvaluated?.sheet?.id

        CalculationSheetUiState(
            isLoading = false,
            sheets = sheets,
            selectedSheet = activeEvaluated,
            calendarEntries = calendarEntries,
            canUndo = controls.undo.any { it.sheetId == activeSheetId },
            canRedo = controls.redo.any { it.sheetId == activeSheetId },
            externalRevision = controls.revision,
            formErrorMessage = controls.formError,
            snackbarMessage = controls.snackbar
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CalculationSheetUiState()
    )

    fun selectSheet(sheetId: String) {
        selectedSheetIdFlow.value = sheetId
    }

    fun clearFormError() {
        formErrorFlow.value = null
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    fun createSheet(
        title: String,
        description: String?,
        starterText: String? = null,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            when (val res = sheetRepository.createSheet(title, description)) {
                is AppResult.Success -> {
                    val createdSheet = res.data
                    if (!starterText.isNullOrBlank()) {
                        val firstBlock = createdSheet.blocks.firstOrNull()
                        if (firstBlock != null) {
                            val lines = buildLinesFromMultiline(firstBlock.id, starterText, emptyList(), clock.millis())
                            sheetRepository.replaceBlockLines(firstBlock.id, lines)
                        }
                    }
                    selectedSheetIdFlow.value = createdSheet.id
                    formErrorFlow.value = null
                    externalRevisionFlow.value += 1L
                    snackbarFlow.value = "Calculation sheet created."
                    onSuccess()
                }
                is AppResult.Error -> formErrorFlow.value = res.message
            }
        }
    }

    fun updateSheetMetadata(
        sheetId: String,
        title: String,
        description: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            when (val res = sheetRepository.updateSheetMetadata(sheetId, title, description)) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    snackbarFlow.value = "Sheet updated."
                    onSuccess()
                }
                is AppResult.Error -> formErrorFlow.value = res.message
            }
        }
    }

    fun deleteSheet(sheetId: String) {
        viewModelScope.launch {
            when (val res = sheetRepository.deleteSheet(sheetId)) {
                is AppResult.Success -> {
                    if (selectedSheetIdFlow.value == sheetId) selectedSheetIdFlow.value = null
                    undoStackFlow.value = undoStackFlow.value.filterNot { it.sheetId == sheetId }
                    redoStackFlow.value = redoStackFlow.value.filterNot { it.sheetId == sheetId }
                    snackbarFlow.value = "Sheet deleted."
                }
                is AppResult.Error -> snackbarFlow.value = res.message
            }
        }
    }

    fun createBlock(
        sheetId: String,
        title: String,
        description: String?,
        sourceBlockId: String?,
        initialRawText: String = "",
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            when (
                val res = sheetRepository.createBlock(
                    sheetId = sheetId,
                    title = title,
                    description = description,
                    sourceBlockId = sourceBlockId,
                    initialRawText = initialRawText
                )
            ) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    externalRevisionFlow.value += 1L
                    snackbarFlow.value = "Block '${res.data.title}' added."
                    onSuccess()
                }
                is AppResult.Error -> formErrorFlow.value = res.message
            }
        }
    }

    fun updateBlockMetadata(
        blockId: String,
        title: String,
        description: String?,
        sourceBlockId: String?,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            when (val res = sheetRepository.updateBlockMetadata(blockId, title, description, sourceBlockId)) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    snackbarFlow.value = "Block updated."
                    onSuccess()
                }
                is AppResult.Error -> formErrorFlow.value = res.message
            }
        }
    }

    fun updateBlockSchedule(
        blockId: String,
        startDateMillis: Long?,
        endDateMillis: Long?,
        reminderEnabled: Boolean,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            when (val res = sheetRepository.updateBlockSchedule(blockId, startDateMillis, endDateMillis, reminderEnabled)) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    snackbarFlow.value = if (startDateMillis != null) "Block date saved." else "Block date cleared."
                    onSuccess()
                }
                is AppResult.Error -> formErrorFlow.value = res.message
            }
        }
    }

    fun updateLineSchedule(
        lineId: String,
        startDateMillis: Long?,
        endDateMillis: Long?,
        reminderEnabled: Boolean,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            when (val res = sheetRepository.updateLineSchedule(lineId, startDateMillis, endDateMillis, reminderEnabled)) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    snackbarFlow.value = if (startDateMillis != null) "Line date saved." else "Line date cleared."
                    onSuccess()
                }
                is AppResult.Error -> formErrorFlow.value = res.message
            }
        }
    }

    fun deleteBlock(blockId: String) {
        viewModelScope.launch {
            when (val res = sheetRepository.deleteBlock(blockId)) {
                is AppResult.Success -> {
                    undoStackFlow.value = undoStackFlow.value.filterNot { it.blockId == blockId }
                    redoStackFlow.value = redoStackFlow.value.filterNot { it.blockId == blockId }
                    snackbarFlow.value = "Block deleted."
                }
                is AppResult.Error -> snackbarFlow.value = res.message
            }
        }
    }

    fun applyMultilineText(
        sheetId: String,
        block: CalculationBlock,
        newText: String,
        bumpRevision: Boolean = false
    ) {
        val currentText = block.lines.joinToString("\n") { it.rawText }
        if (newText == currentText) return

        val now = clock.millis()
        val nextLines = buildLinesFromMultiline(block.id, newText, block.lines, now)
        commitLinesWithHistory(
            sheetId = sheetId,
            blockId = block.id,
            beforeLines = block.lines,
            afterLines = nextLines,
            bumpRevision = bumpRevision
        )
    }

    fun quickAppendOperation(
        sheetId: String,
        block: CalculationBlock,
        rawOperationText: String,
        explicitMinAmount: Long? = null,
        explicitMaxAmount: Long? = null
    ) {
        val trimmed = rawOperationText.trimEnd()
        if (trimmed.isBlank()) return

        val now = clock.millis()
        val newLine = CalculationLine(
            id = UUID.randomUUID().toString(),
            blockId = block.id,
            sortOrder = block.lines.size,
            rawText = trimmed,
            explicitMinAmount = explicitMinAmount,
            explicitMaxAmount = explicitMaxAmount,
            createdAt = now,
            updatedAt = now
        )
        val after = block.lines + newLine
        commitLinesWithHistory(
            sheetId = sheetId,
            blockId = block.id,
            beforeLines = block.lines,
            afterLines = after,
            bumpRevision = true
        )
    }

    fun editSingleLine(
        sheetId: String,
        block: CalculationBlock,
        lineId: String,
        newRawText: String
    ) {
        val idx = block.lines.indexOfFirst { it.id == lineId }
        if (idx < 0) return
        val now = clock.millis()
        val existing = block.lines[idx]
        if (existing.rawText == newRawText) return
        val updated = existing.copy(
            rawText = newRawText,
            explicitMinAmount = null,
            explicitMaxAmount = null,
            updatedAt = now
        )
        val after = block.lines.toMutableList().apply { set(idx, updated) }
        commitLinesWithHistory(sheetId, block.id, block.lines, after, bumpRevision = true)
    }

    fun insertLineAfter(
        sheetId: String,
        block: CalculationBlock,
        afterLineId: String?,
        rawText: String
    ) {
        if (rawText.isBlank()) return
        val now = clock.millis()
        val newLine = CalculationLine(
            id = UUID.randomUUID().toString(),
            blockId = block.id,
            sortOrder = 0,
            rawText = rawText.trimEnd(),
            createdAt = now,
            updatedAt = now
        )
        val mutable = block.lines.toMutableList()
        val insertIdx = if (afterLineId == null) {
            0
        } else {
            val found = mutable.indexOfFirst { it.id == afterLineId }
            if (found >= 0) found + 1 else mutable.size
        }
        mutable.add(insertIdx, newLine)
        val reindexed = mutable.mapIndexed { i, line -> line.copy(sortOrder = i, updatedAt = now) }
        commitLinesWithHistory(sheetId, block.id, block.lines, reindexed, bumpRevision = true)
    }

    fun moveLine(
        sheetId: String,
        block: CalculationBlock,
        lineId: String,
        direction: Int
    ) {
        val fromIdx = block.lines.indexOfFirst { it.id == lineId }
        if (fromIdx < 0) return
        val toIdx = fromIdx + direction
        if (toIdx !in block.lines.indices) return
        val now = clock.millis()
        val mutable = block.lines.toMutableList()
        val moved = mutable.removeAt(fromIdx)
        mutable.add(toIdx, moved)
        val reindexed = mutable.mapIndexed { i, line -> line.copy(sortOrder = i, updatedAt = now) }
        commitLinesWithHistory(sheetId, block.id, block.lines, reindexed, bumpRevision = true)
    }

    fun deleteLine(
        sheetId: String,
        block: CalculationBlock,
        lineId: String
    ) {
        val after = block.lines.filterNot { it.id == lineId }
            .mapIndexed { i, line -> line.copy(sortOrder = i) }
        if (after.size == block.lines.size) return
        commitLinesWithHistory(sheetId, block.id, block.lines, after, bumpRevision = true)
    }

    fun undo(activeSheetId: String) {
        val stack = undoStackFlow.value
        val idx = stack.indexOfLast { it.sheetId == activeSheetId }
        if (idx < 0) return
        val snap = stack[idx]
        undoStackFlow.value = stack.toMutableList().apply { removeAt(idx) }
        redoStackFlow.value = (redoStackFlow.value + snap).takeLast(MAX_HISTORY)

        viewModelScope.launch {
            sheetRepository.replaceBlockLines(snap.blockId, snap.beforeLines)
            externalRevisionFlow.value += 1L
        }
    }

    fun redo(activeSheetId: String) {
        val stack = redoStackFlow.value
        val idx = stack.indexOfLast { it.sheetId == activeSheetId }
        if (idx < 0) return
        val snap = stack[idx]
        redoStackFlow.value = stack.toMutableList().apply { removeAt(idx) }
        undoStackFlow.value = (undoStackFlow.value + snap).takeLast(MAX_HISTORY)

        viewModelScope.launch {
            sheetRepository.replaceBlockLines(snap.blockId, snap.afterLines)
            externalRevisionFlow.value += 1L
        }
    }

    private fun commitLinesWithHistory(
        sheetId: String,
        blockId: String,
        beforeLines: List<CalculationLine>,
        afterLines: List<CalculationLine>,
        bumpRevision: Boolean
    ) {
        val snap = BlockLinesSnapshot(sheetId, blockId, beforeLines, afterLines)
        undoStackFlow.value = (undoStackFlow.value + snap).takeLast(MAX_HISTORY)
        redoStackFlow.value = redoStackFlow.value.filterNot { it.sheetId == sheetId }

        viewModelScope.launch {
            sheetRepository.replaceBlockLines(blockId, afterLines)
            if (bumpRevision) {
                externalRevisionFlow.value += 1L
            }
        }
    }

    private fun buildLinesFromMultiline(
        blockId: String,
        multiline: String,
        previousLines: List<CalculationLine>,
        now: Long
    ): List<CalculationLine> {
        val split = if (multiline.isEmpty()) {
            emptyList()
        } else {
            multiline.replace("\r\n", "\n").split("\n")
        }
        return split.mapIndexed { index, raw ->
            val prev = previousLines.getOrNull(index)
            if (prev != null) {
                val textChanged = prev.rawText != raw
                prev.copy(
                    sortOrder = index,
                    rawText = raw,
                    explicitMinAmount = if (textChanged) null else prev.explicitMinAmount,
                    explicitMaxAmount = if (textChanged) null else prev.explicitMaxAmount,
                    updatedAt = now
                )
            } else {
                CalculationLine(
                    id = UUID.randomUUID().toString(),
                    blockId = blockId,
                    sortOrder = index,
                    rawText = raw,
                    createdAt = now,
                    updatedAt = now
                )
            }
        }
    }

    private data class ControlsState(
        val selectedId: String?,
        val revision: Long,
        val undo: List<BlockLinesSnapshot>,
        val redo: List<BlockLinesSnapshot>,
        val formError: String?,
        val snackbar: String?
    )

    private companion object {
        const val MAX_HISTORY = 30
    }
}

