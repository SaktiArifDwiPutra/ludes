package com.personalfinance.placeholder.presentation.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.domain.sheet.CalculationBlock
import com.personalfinance.placeholder.domain.sheet.CalculationLine
import com.personalfinance.placeholder.domain.sheet.CalculationSheet
import com.personalfinance.placeholder.domain.sheet.EvaluatedCalculationBlock
import com.personalfinance.placeholder.domain.sheet.EvaluatedCalculationSheet
import com.personalfinance.placeholder.domain.sheet.EvaluatedSheetLine
import com.personalfinance.placeholder.domain.sheet.SheetCalendarEntry
import com.personalfinance.placeholder.domain.sheet.SheetCalendarSourceType
import com.personalfinance.placeholder.domain.sheet.SheetLineKind
import com.personalfinance.placeholder.presentation.components.SectionPlaceholderState
import com.personalfinance.placeholder.presentation.theme.FinanceTheme

@Composable
fun CalculationSheetsTabContent(
    uiState: CalculationSheetUiState,
    onSelectSheet: (String) -> Unit,
    onNewSheet: () -> Unit,
    onEditSheet: (CalculationSheet) -> Unit,
    onDeleteSheet: (CalculationSheet) -> Unit,
    onUndo: (String) -> Unit,
    onRedo: (String) -> Unit,
    onNewBlock: (String) -> Unit,
    onEditBlock: (CalculationBlock) -> Unit,
    onScheduleBlock: (CalculationBlock) -> Unit,
    onDeleteBlock: (CalculationBlock) -> Unit,
    onMultilineTextChange: (sheetId: String, block: CalculationBlock, text: String) -> Unit,
    onQuickAppend: (sheetId: String, block: CalculationBlock, text: String, min: Long?, max: Long?) -> Unit,
    onEditSingleLine: (sheetId: String, block: CalculationBlock, line: CalculationLine) -> Unit,
    onInsertLineAfter: (sheetId: String, block: CalculationBlock, afterLine: CalculationLine?) -> Unit,
    onMoveLine: (sheetId: String, block: CalculationBlock, line: CalculationLine, dir: Int) -> Unit,
    onDeleteLine: (sheetId: String, block: CalculationBlock, line: CalculationLine) -> Unit,
    onScheduleLine: (CalculationLine) -> Unit,
    modifier: Modifier = Modifier
) {
    if (uiState.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val activeEvaluated = uiState.selectedSheet
    if (activeEvaluated == null) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SectionPlaceholderState(
                icon = Icons.Outlined.Calculate,
                title = "Financial Calculation Sheet",
                description = "Write or paste financial notes, expenses, income estimates, and ranges. Every line calculates a live running balance without affecting real accounts.",
                nextStepHint = "Create a calculation sheet to begin",
                modifier = Modifier.weight(1f, fill = false)
            )
            Button(onClick = onNewSheet) {
                Icon(Icons.Outlined.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("New Calculation Sheet")
            }
        }
        return
    }

    val sheet = activeEvaluated.sheet
    var sheetMenuExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Sheet selector chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                uiState.sheets.forEach { candidate ->
                    FilterChip(
                        selected = candidate.id == sheet.id,
                        onClick = { onSelectSheet(candidate.id) },
                        label = { Text(candidate.title, maxLines = 1, softWrap = false) }
                    )
                }
                TextButton(
                    onClick = onNewSheet,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Sheet", maxLines = 1, softWrap = false)
                }
            }
        }

        // 2. Concise Sheet Header + Projection Summary
        item {
            SheetSummaryCard(
                evaluated = activeEvaluated,
                canUndo = uiState.canUndo,
                canRedo = uiState.canRedo,
                sheetMenuExpanded = sheetMenuExpanded,
                onToggleMenu = { sheetMenuExpanded = it },
                onEditSheet = { onEditSheet(sheet) },
                onDeleteSheet = { onDeleteSheet(sheet) },
                onUndo = { onUndo(sheet.id) },
                onRedo = { onRedo(sheet.id) },
                onAddBlock = { onNewBlock(sheet.id) }
            )
        }

        // 3. Calculation Blocks
        activeEvaluated.evaluatedBlocks.forEach { evalBlock ->
            item(key = evalBlock.block.id) {
                val block = evalBlock.block
                val sourceBlockTitle = block.sourceBlockId?.let { srcId ->
                    sheet.blocks.firstOrNull { it.id == srcId }?.title
                }
                CalculationBlockCard(
                    sheetId = sheet.id,
                    evaluated = evalBlock,
                    sourceBlockTitle = sourceBlockTitle,
                    externalRevision = uiState.externalRevision,
                    onEditBlock = { onEditBlock(block) },
                    onScheduleBlock = { onScheduleBlock(block) },
                    onDeleteBlock = { onDeleteBlock(block) },
                    onMultilineTextChange = { text -> onMultilineTextChange(sheet.id, block, text) },
                    onQuickAppend = { text, minVal, maxVal ->
                        onQuickAppend(sheet.id, block, text, minVal, maxVal)
                    },
                    onEditLine = { line -> onEditSingleLine(sheet.id, block, line) },
                    onInsertLineAfter = { line -> onInsertLineAfter(sheet.id, block, line) },
                    onMoveLine = { line, dir -> onMoveLine(sheet.id, block, line, dir) },
                    onDeleteLine = { line -> onDeleteLine(sheet.id, block, line) },
                    onScheduleLine = onScheduleLine
                )
            }
        }
    }
}

@Composable
private fun SheetSummaryCard(
    evaluated: EvaluatedCalculationSheet,
    canUndo: Boolean,
    canRedo: Boolean,
    sheetMenuExpanded: Boolean,
    onToggleMenu: (Boolean) -> Unit,
    onEditSheet: () -> Unit,
    onDeleteSheet: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onAddBlock: () -> Unit
) {
    val semantic = FinanceTheme.semanticColors
    val sheet = evaluated.sheet
    val finalColor = when {
        evaluated.finalProjectedBalance.min < 0L -> semantic.expense
        evaluated.finalProjectedBalance.max > 0L -> semantic.income
        else -> semantic.neutral
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = sheet.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = sheet.description ?: "Planning notes • Isolated from actual accounts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onUndo, enabled = canUndo) {
                    Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                }
                IconButton(onClick = onRedo, enabled = canRedo) {
                    Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo")
                }
                Box {
                    IconButton(onClick = { onToggleMenu(true) }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Sheet options")
                    }
                    DropdownMenu(
                        expanded = sheetMenuExpanded,
                        onDismissRequest = { onToggleMenu(false) }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Rename / Edit note") },
                            leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                            onClick = {
                                onToggleMenu(false)
                                onEditSheet()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete sheet") },
                            leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                            onClick = {
                                onToggleMenu(false)
                                onDeleteSheet()
                            }
                        )
                    }
                }
            }

            HorizontalDivider()

            SheetSummaryRow("Opening", formatMoneyRange(evaluated.totalOpeningBalance))
            SheetSummaryRow(
                "Positive (+)",
                formatMoneyRange(evaluated.totalPositiveOperations, includePlusSignForPositive = true),
                valueColor = semantic.income
            )
            SheetSummaryRow(
                "Negative (-)",
                "-${formatMoneyRange(evaluated.totalNegativeOperations)}",
                valueColor = semantic.expense
            )
            SheetSummaryRow(
                if (evaluated.finalProjectedBalance.isExact) "Projected Balance" else "Projected Range (Min – Max)",
                formatMoneyRange(evaluated.finalProjectedBalance, includePlusSignForPositive = true),
                valueColor = finalColor,
                bold = true
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (evaluated.unresolvedOrInvalidLineCount > 0) {
                        Text(
                            text = "${evaluated.unresolvedOrInvalidLineCount} line(s) flagged",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.warning,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    if (evaluated.datedEntryCount > 0) {
                        Text(
                            text = "${evaluated.datedEntryCount} dated schedule item(s)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                FilledTonalButton(
                    onClick = onAddBlock,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.AutoMirrored.Outlined.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Block", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun SheetSummaryRow(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    bold: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
            fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium,
            color = valueColor,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 14.sp)
        )
    }
}

private enum class BlockEditorMode {
    NOTEBOOK,
    LINES
}

@Composable
private fun CalculationBlockCard(
    sheetId: String,
    evaluated: EvaluatedCalculationBlock,
    sourceBlockTitle: String?,
    externalRevision: Long,
    onEditBlock: () -> Unit,
    onScheduleBlock: () -> Unit,
    onDeleteBlock: () -> Unit,
    onMultilineTextChange: (String) -> Unit,
    onQuickAppend: (rawText: String, minVal: Long?, maxVal: Long?) -> Unit,
    onEditLine: (CalculationLine) -> Unit,
    onInsertLineAfter: (CalculationLine?) -> Unit,
    onMoveLine: (CalculationLine, Int) -> Unit,
    onDeleteLine: (CalculationLine) -> Unit,
    onScheduleLine: (CalculationLine) -> Unit
) {
    val block = evaluated.block
    val semantic = FinanceTheme.semanticColors
    var editorMode by remember(block.id) { mutableStateOf(BlockEditorMode.NOTEBOOK) }
    var blockMenuExpanded by remember { mutableStateOf(false) }
    var draftText by remember(block.id, externalRevision) {
        mutableStateOf(block.lines.joinToString("\n") { it.rawText })
    }
    var quickCalcText by remember(block.id) { mutableStateOf("") }
    var showRangeHelper by remember { mutableStateOf(false) }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Block Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = block.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!block.description.isNullOrBlank()) {
                        Text(
                            text = block.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        if (sourceBlockTitle != null) {
                            Icon(
                                imageVector = Icons.Outlined.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "From $sourceBlockTitle (${formatMoneyRange(evaluated.startingBalance)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (block.scheduledStartDateMillis != null) {
                            Icon(
                                imageVector = Icons.Outlined.Event,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = DateFormatter.formatDate(block.scheduledStartDateMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Box {
                    IconButton(onClick = { blockMenuExpanded = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "Block options")
                    }
                    DropdownMenu(
                        expanded = blockMenuExpanded,
                        onDismissRequest = { blockMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit block / link") },
                            onClick = {
                                blockMenuExpanded = false
                                onEditBlock()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Set date / reminder") },
                            onClick = {
                                blockMenuExpanded = false
                                onScheduleBlock()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete block") },
                            onClick = {
                                blockMenuExpanded = false
                                onDeleteBlock()
                            }
                        )
                    }
                }
            }

            // Notebook vs Structured Lines switch
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf(
                    BlockEditorMode.NOTEBOOK to "Notebook + Live Calc",
                    BlockEditorMode.LINES to "Edit Lines (${evaluated.evaluatedLines.size})"
                ).forEachIndexed { idx, (mode, label) ->
                    SegmentedButton(
                        selected = editorMode == mode,
                        onClick = { editorMode = mode },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                    ) {
                        Text(
                            text = label,
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp)
                        )
                    }
                }
            }

            if (evaluated.hasLinkCycleError) {
                Surface(
                    color = semantic.warningContainer,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Circular block link detected; edit block link to restore inheritance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.warning,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (editorMode == BlockEditorMode.NOTEBOOK) {
                // Primary Multiline Notebook Input
                OutlinedTextField(
                    value = draftText,
                    onValueChange = { next ->
                        draftText = next
                        onMultilineTextChange(next)
                    },
                    label = { Text("Write or paste lines") },
                    placeholder = { Text("700000\n-250000 (Abang)\n-100000 (Irl)") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    minLines = 3,
                    maxLines = 12,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sheet_block_multiline_${block.id}")
                )

                // Live Running Balance Ledger beside each parsed operation
                val nonEmptyEval = evaluated.evaluatedLines.filter { it.parsed.kind != SheetLineKind.EMPTY }
                if (nonEmptyEval.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            nonEmptyEval.forEachIndexed { index, evalLine ->
                                if (index > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                }
                                RunningLedgerLineRow(
                                    evalLine = evalLine,
                                    onScheduleLine = { onScheduleLine(evalLine.line) }
                                )
                            }
                        }
                    }
                }
            } else {
                // Structured line-by-line edit / reorder / insert / delete / date assignment
                if (evaluated.evaluatedLines.isEmpty()) {
                    TextButton(onClick = { onInsertLineAfter(null) }) {
                        Icon(Icons.Outlined.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Insert first line")
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        evaluated.evaluatedLines.forEachIndexed { idx, evalLine ->
                            StructuredLineManageRow(
                                evalLine = evalLine,
                                canMoveUp = idx > 0,
                                canMoveDown = idx < evaluated.evaluatedLines.lastIndex,
                                onEdit = { onEditLine(evalLine.line) },
                                onInsertBelow = { onInsertLineAfter(evalLine.line) },
                                onMoveUp = { onMoveLine(evalLine.line, -1) },
                                onMoveDown = { onMoveLine(evalLine.line, 1) },
                                onSchedule = { onScheduleLine(evalLine.line) },
                                onDelete = { onDeleteLine(evalLine.line) }
                            )
                        }
                    }
                }
            }

            // Secondary Quick Calculator Bar at Bottom of Active Block
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = quickCalcText,
                        onValueChange = { quickCalcText = it },
                        placeholder = { Text("Quick calc: -50000 (Jajan)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (quickCalcText.isNotBlank()) {
                                    onQuickAppend(quickCalcText, null, null)
                                    quickCalcText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sheet_quick_calc_input_${block.id}")
                    )
                    FilledTonalButton(
                        onClick = {
                            if (quickCalcText.isNotBlank()) {
                                onQuickAppend(quickCalcText, null, null)
                                quickCalcText = ""
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text("Add", maxLines = 1, softWrap = false)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            if (!quickCalcText.startsWith("-")) {
                                quickCalcText = "-" + quickCalcText.removePrefix("+").trimStart()
                            }
                        },
                        label = { Text("- Expense") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            if (!quickCalcText.startsWith("+")) {
                                quickCalcText = "+" + quickCalcText.removePrefix("-").trimStart()
                            }
                        },
                        label = { Text("+ Income") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = { showRangeHelper = true },
                        label = { Text("+ Range") }
                    )
                    Spacer(Modifier.weight(1f, fill = false))
                    Text(
                        text = "End: ${formatMoneyRange(evaluated.endingBalance)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (evaluated.endingBalance.min < 0L) semantic.expense else semantic.income,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }

    if (showRangeHelper) {
        RangeHelperDialog(
            onDismiss = { showRangeHelper = false },
            onInsertLine = { rawText, minVal, maxVal ->
                showRangeHelper = false
                onQuickAppend(rawText, minVal, maxVal)
            }
        )
    }
}

@Composable
private fun RunningLedgerLineRow(
    evalLine: EvaluatedSheetLine,
    onScheduleLine: () -> Unit
) {
    val parsed = evalLine.parsed
    val semantic = FinanceTheme.semanticColors
    val isWarning = parsed.isWarningOrError

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                when (parsed.kind) {
                    SheetLineKind.OPENING_BALANCE -> Text(
                        text = "OPEN",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    SheetLineKind.POSITIVE_OPERATION -> Text(
                        text = "+",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.income,
                        fontWeight = FontWeight.Bold
                    )
                    SheetLineKind.NEGATIVE_OPERATION -> Text(
                        text = "−",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.expense,
                        fontWeight = FontWeight.Bold
                    )
                    else -> Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = "Invalid line",
                        tint = semantic.warning,
                        modifier = Modifier.size(16.dp)
                    )
                }
                val displayText = parsed.label?.takeIf { it.isNotBlank() }?.let { lbl ->
                    val amountText = parsed.deltaRange?.let { formatMoneyRange(it) } ?: parsed.rawText.trim()
                    "$lbl ($amountText)"
                } ?: parsed.rawText.trim()
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (parsed.kind == SheetLineKind.OPENING_BALANCE) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isWarning) semantic.warning else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (evalLine.line.scheduledStartDateMillis != null) {
                    Icon(
                        imageVector = Icons.Outlined.Event,
                        contentDescription = "Scheduled date",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            if (isWarning && !parsed.warningMessage.isNullOrBlank()) {
                Text(
                    text = parsed.warningMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.warning
                )
            }
        }

        if (evalLine.runningBalanceAfter != null) {
            Text(
                text = formatMoneyRange(evalLine.runningBalanceAfter),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = if (evalLine.runningBalanceAfter.min < 0L) semantic.expense else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        } else {
            TextButton(
                onClick = onScheduleLine,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = if (isWarning) "Fix" else "Date",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun StructuredLineManageRow(
    evalLine: EvaluatedSheetLine,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onInsertBelow: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onSchedule: () -> Unit,
    onDelete: () -> Unit
) {
    val semantic = FinanceTheme.semanticColors
    val parsed = evalLine.parsed
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (parsed.isWarningOrError) {
            semantic.warningContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = evalLine.line.rawText.ifBlank { "(blank line)" },
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (evalLine.runningBalanceAfter != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "= ${formatMoneyRange(evalLine.runningBalanceAfter)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            if (parsed.isWarningOrError && !parsed.warningMessage.isNullOrBlank()) {
                Text(
                    text = parsed.warningMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.warning
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit line", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onInsertBelow, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.Add, contentDescription = "Insert line below", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onMoveUp, enabled = canMoveUp, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onMoveDown, enabled = canMoveDown, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onSchedule, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.Event, contentDescription = "Set date", modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete line", modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
fun SheetCalendarEntryRow(entry: SheetCalendarEntry) {
    val semantic = FinanceTheme.semanticColors
    val dotColor = when {
        entry.hasInvalidSyntax -> semantic.warning
        entry.isIncome == true -> semantic.income
        entry.isIncome == false -> semantic.expense
        else -> MaterialTheme.colorScheme.primary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (entry.reminderEnabled) {
                    Icon(
                        imageVector = Icons.Outlined.NotificationsActive,
                        contentDescription = "Reminder enabled",
                        tint = semantic.warning,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            val kindTag = if (entry.sourceType == SheetCalendarSourceType.BLOCK) "Sheet Block" else "Sheet Line"
            Text(
                text = "${entry.formattedDateRange} • $kindTag • ${entry.sheetTitle}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (entry.amountRange != null) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = when (entry.isIncome) {
                    true -> formatMoneyRange(entry.amountRange, includePlusSignForPositive = true)
                    false -> "-${formatMoneyRange(entry.amountRange)}"
                    null -> formatMoneyRange(entry.amountRange)
                },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = dotColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

