package com.personalfinance.placeholder.presentation.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.model.FinancialPlan
import com.personalfinance.placeholder.domain.model.LivingBudgetSummary
import com.personalfinance.placeholder.domain.model.PlannedItem
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import com.personalfinance.placeholder.domain.model.PlannerCalendarEntry
import com.personalfinance.placeholder.domain.model.PlannerCalendarEntryType
import com.personalfinance.placeholder.domain.model.PlannerProjectionSummary
import com.personalfinance.placeholder.domain.planner.PlannedItemReconciliationRow
import com.personalfinance.placeholder.domain.sheet.CalculationBlock
import com.personalfinance.placeholder.domain.sheet.CalculationLine
import com.personalfinance.placeholder.domain.sheet.CalculationSheet
import com.personalfinance.placeholder.presentation.components.SectionPlaceholderState
import com.personalfinance.placeholder.presentation.planner.BlockFormDialog
import com.personalfinance.placeholder.presentation.planner.CalculationSheetViewModel
import com.personalfinance.placeholder.presentation.planner.CalculationSheetsTabContent
import com.personalfinance.placeholder.presentation.planner.CloneScenarioDialog
import com.personalfinance.placeholder.presentation.planner.EditScenarioAssumptionsDialog
import com.personalfinance.placeholder.presentation.planner.LineTextEditDialog
import com.personalfinance.placeholder.presentation.planner.LivingBudgetConfigDialog
import com.personalfinance.placeholder.presentation.planner.PlanFormDialog
import com.personalfinance.placeholder.presentation.planner.PlannedItemFormDialog
import com.personalfinance.placeholder.presentation.planner.PlannerItemUi
import com.personalfinance.placeholder.presentation.planner.PlannerSectionTab
import com.personalfinance.placeholder.presentation.planner.PlannerUiState
import com.personalfinance.placeholder.presentation.planner.PlannerViewModel
import com.personalfinance.placeholder.presentation.planner.TransactionLinkPickerDialog
import com.personalfinance.placeholder.presentation.planner.reconciliationTabItems
import com.personalfinance.placeholder.presentation.planner.scenariosTabItems
import com.personalfinance.placeholder.presentation.planner.ScheduleDateDialog
import com.personalfinance.placeholder.presentation.planner.SheetCalendarEntryRow
import com.personalfinance.placeholder.presentation.planner.SheetFormDialog
import com.personalfinance.placeholder.presentation.theme.FinanceTheme

private enum class PlannerWorkspaceMode(val label: String) {
    SHEETS("Sheets"),
    CALENDAR("Calendar"),
    BUDGETS("Living Budget")
}

@Composable
fun PlannerScreen(
    modifier: Modifier = Modifier,
    sheetViewModel: CalculationSheetViewModel = hiltViewModel(),
    budgetViewModel: PlannerViewModel = hiltViewModel()
) {
    val sheetState by sheetViewModel.uiState.collectAsStateWithLifecycle()
    val budgetState by budgetViewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var workspaceMode by remember { mutableStateOf(PlannerWorkspaceMode.SHEETS) }

    // Sheet / block / line dialogs
    var showSheetDialog by remember { mutableStateOf(false) }
    var editingSheet by remember { mutableStateOf<CalculationSheet?>(null) }
    var pendingDeleteSheet by remember { mutableStateOf<CalculationSheet?>(null) }

    var showBlockDialog by remember { mutableStateOf(false) }
    var blockParentSheetId by remember { mutableStateOf<String?>(null) }
    var editingBlock by remember { mutableStateOf<CalculationBlock?>(null) }

    var schedulingBlock by remember { mutableStateOf<CalculationBlock?>(null) }
    var schedulingLine by remember { mutableStateOf<CalculationLine?>(null) }
    var editingLineContext by remember { mutableStateOf<Triple<String, CalculationBlock, CalculationLine>?>(null) }
    var insertingAfterContext by remember { mutableStateOf<Triple<String, CalculationBlock, CalculationLine?>?>(null) }

    // Existing M6 Plan / Living Budget dialogs
    var showPlanDialog by remember { mutableStateOf(false) }
    var editingPlan by remember { mutableStateOf<FinancialPlan?>(null) }
    var showLivingBudgetDialog by remember { mutableStateOf(false) }
    var showItemDialog by remember { mutableStateOf(false) }
    var targetPlanIdForItemDialog by remember { mutableStateOf<String?>(null) }
    var editingItem by remember { mutableStateOf<PlannedItem?>(null) }
    var pendingDeletePlan by remember { mutableStateOf<FinancialPlan?>(null) }

    // M7 Scenario & Reconciliation dialogs
    var showCloneScenarioDialog by remember { mutableStateOf(false) }
    var editingScenarioAssumptions by remember { mutableStateOf<FinancialPlan?>(null) }
    var pendingApplyScenario by remember { mutableStateOf<FinancialPlan?>(null) }
    var pendingDeleteScenario by remember { mutableStateOf<FinancialPlan?>(null) }
    var linkingRowContext by remember { mutableStateOf<PlannedItemReconciliationRow?>(null) }

    LaunchedEffect(sheetState.snackbarMessage) {
        val msg = sheetState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        sheetViewModel.clearSnackbar()
    }

    LaunchedEffect(budgetState.snackbarMessage) {
        val msg = budgetState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        budgetViewModel.clearSnackbar()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            when (workspaceMode) {
                PlannerWorkspaceMode.SHEETS -> {
                    FloatingActionButton(
                        onClick = {
                            sheetViewModel.clearFormError()
                            val currentSheet = sheetState.selectedSheet?.sheet
                            if (currentSheet == null) {
                                editingSheet = null
                                showSheetDialog = true
                            } else {
                                blockParentSheetId = currentSheet.id
                                editingBlock = null
                                showBlockDialog = true
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = if (sheetState.selectedSheet == null) "New sheet" else "New block"
                        )
                    }
                }
                PlannerWorkspaceMode.CALENDAR -> Unit
                PlannerWorkspaceMode.BUDGETS -> {
                    FloatingActionButton(
                        onClick = {
                            budgetViewModel.clearFormError()
                            val activePlan = budgetState.selectedPlan
                            if (activePlan == null) {
                                editingPlan = null
                                showPlanDialog = true
                            } else if (budgetState.selectedSection == PlannerSectionTab.SCENARIOS) {
                                val sc = budgetState.selectedScenario
                                if (sc == null) {
                                    showCloneScenarioDialog = true
                                } else {
                                    editingItem = null
                                    targetPlanIdForItemDialog = sc.id
                                    showItemDialog = true
                                }
                            } else {
                                editingItem = null
                                targetPlanIdForItemDialog = activePlan.id
                                showItemDialog = true
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = when {
                                budgetState.selectedPlan == null -> "Create monthly plan"
                                budgetState.selectedSection == PlannerSectionTab.SCENARIOS &&
                                    budgetState.selectedScenario == null -> "Clone scenario"
                                else -> "Add planned item"
                            }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top Mode Switcher (Sheets | Calendar | Living Budget)
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                PlannerWorkspaceMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = workspaceMode == mode,
                        onClick = { workspaceMode = mode },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = PlannerWorkspaceMode.entries.size
                        )
                    ) {
                        Text(
                            text = mode.label,
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp)
                        )
                    }
                }
            }

            when (workspaceMode) {
                PlannerWorkspaceMode.SHEETS -> {
                    CalculationSheetsTabContent(
                        uiState = sheetState,
                        onSelectSheet = sheetViewModel::selectSheet,
                        onNewSheet = {
                            editingSheet = null
                            sheetViewModel.clearFormError()
                            showSheetDialog = true
                        },
                        onEditSheet = { sheet ->
                            editingSheet = sheet
                            sheetViewModel.clearFormError()
                            showSheetDialog = true
                        },
                        onDeleteSheet = { sheet -> pendingDeleteSheet = sheet },
                        onUndo = sheetViewModel::undo,
                        onRedo = sheetViewModel::redo,
                        onNewBlock = { sheetId ->
                            blockParentSheetId = sheetId
                            editingBlock = null
                            sheetViewModel.clearFormError()
                            showBlockDialog = true
                        },
                        onEditBlock = { block ->
                            blockParentSheetId = block.sheetId
                            editingBlock = block
                            sheetViewModel.clearFormError()
                            showBlockDialog = true
                        },
                        onScheduleBlock = { block -> schedulingBlock = block },
                        onDeleteBlock = { block -> sheetViewModel.deleteBlock(block.id) },
                        onMultilineTextChange = { sheetId, block, text ->
                            sheetViewModel.applyMultilineText(sheetId, block, text)
                        },
                        onQuickAppend = { sheetId, block, text, minVal, maxVal ->
                            sheetViewModel.quickAppendOperation(sheetId, block, text, minVal, maxVal)
                        },
                        onEditSingleLine = { sheetId, block, line ->
                            editingLineContext = Triple(sheetId, block, line)
                        },
                        onInsertLineAfter = { sheetId, block, afterLine ->
                            insertingAfterContext = Triple(sheetId, block, afterLine)
                        },
                        onMoveLine = { sheetId, block, line, dir ->
                            sheetViewModel.moveLine(sheetId, block, line.id, dir)
                        },
                        onDeleteLine = { sheetId, block, line ->
                            sheetViewModel.deleteLine(sheetId, block, line.id)
                        },
                        onScheduleLine = { line -> schedulingLine = line },
                        modifier = Modifier.weight(1f)
                    )
                }

                PlannerWorkspaceMode.CALENDAR -> {
                    UnifiedPlannerCalendarContent(
                        sheetEntries = sheetState.calendarEntries,
                        planEntries = budgetState.calendarEntries,
                        includeActual = budgetState.includeActualOnCalendar,
                        hasBudgetPlan = budgetState.selectedPlan != null,
                        onToggleIncludeActual = budgetViewModel::toggleIncludeActualCalendar,
                        modifier = Modifier.weight(1f)
                    )
                }

                PlannerWorkspaceMode.BUDGETS -> {
                    if (budgetState.isLoading) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    } else if (budgetState.selectedPlan == null) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            SectionPlaceholderState(
                                icon = Icons.Outlined.CalendarMonth,
                                title = "Monthly Living Budget",
                                description = "Optionally track fixed monthly plans, emergency reserves, and daily/weekly spending allowances against actual expenses.",
                                nextStepHint = "Isolated from real balances",
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Button(
                                onClick = {
                                    editingPlan = null
                                    budgetViewModel.clearFormError()
                                    showPlanDialog = true
                                }
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Create Monthly Plan")
                            }
                        }
                    } else {
                        val activePlan = budgetState.selectedPlan!!
                        PlannerLoadedContent(
                            uiState = budgetState,
                            plan = activePlan,
                            onSelectPlan = budgetViewModel::selectPlan,
                            onCreatePlan = {
                                editingPlan = null
                                budgetViewModel.clearFormError()
                                showPlanDialog = true
                            },
                            onEditPlan = {
                                editingPlan = activePlan
                                budgetViewModel.clearFormError()
                                showPlanDialog = true
                            },
                            onDeletePlan = { pendingDeletePlan = activePlan },
                            onSelectSection = budgetViewModel::selectSection,
                            onConfigureLivingBudget = {
                                budgetViewModel.clearFormError()
                                showLivingBudgetDialog = true
                            },
                            onAddItem = {
                                editingItem = null
                                targetPlanIdForItemDialog = activePlan.id
                                budgetViewModel.clearFormError()
                                showItemDialog = true
                            },
                            onEditItem = { item ->
                                editingItem = item
                                targetPlanIdForItemDialog = activePlan.id
                                budgetViewModel.clearFormError()
                                showItemDialog = true
                            },
                            onUpdateItemStatus = budgetViewModel::updatePlannedItemStatus,
                            onDeleteItem = budgetViewModel::deletePlannedItem,
                            onToggleIncludeActual = budgetViewModel::toggleIncludeActualCalendar,
                            onSelectScenario = budgetViewModel::selectScenario,
                            onCloneScenario = {
                                budgetViewModel.clearFormError()
                                showCloneScenarioDialog = true
                            },
                            onEditScenarioAssumptions = { sc ->
                                budgetViewModel.clearFormError()
                                editingScenarioAssumptions = sc
                            },
                            onRequestApplyScenario = { sc -> pendingApplyScenario = sc },
                            onRequestDeleteScenario = { sc -> pendingDeleteScenario = sc },
                            onAddScenarioItem = { sc ->
                                editingItem = null
                                targetPlanIdForItemDialog = sc.id
                                budgetViewModel.clearFormError()
                                showItemDialog = true
                            },
                            onEditScenarioItem = { sc, item ->
                                editingItem = item
                                targetPlanIdForItemDialog = sc.id
                                budgetViewModel.clearFormError()
                                showItemDialog = true
                            },
                            onOpenTransactionPicker = { row -> linkingRowContext = row },
                            onQuickLinkTransaction = budgetViewModel::linkTransactionToPlannedItem,
                            onUnlinkTransaction = budgetViewModel::unlinkTransactionFromPlannedItem,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    // Sheet dialogs
    if (showSheetDialog) {
        SheetFormDialog(
            editingSheet = editingSheet,
            errorMessage = sheetState.formErrorMessage,
            onClearError = sheetViewModel::clearFormError,
            onDismiss = {
                sheetViewModel.clearFormError()
                showSheetDialog = false
            },
            onSave = { title, desc, starter ->
                val currentEditing = editingSheet
                if (currentEditing == null) {
                    sheetViewModel.createSheet(title, desc, starter) { showSheetDialog = false }
                } else {
                    sheetViewModel.updateSheetMetadata(currentEditing.id, title, desc) {
                        showSheetDialog = false
                    }
                }
            }
        )
    }

    if (pendingDeleteSheet != null) {
        val target = pendingDeleteSheet!!
        AlertDialog(
            onDismissRequest = { pendingDeleteSheet = null },
            title = { Text("Delete Calculation Sheet") },
            text = { Text("Delete \"${target.title}\" and all its calculation blocks? Actual transactions are never affected.") },
            confirmButton = {
                Button(onClick = {
                    sheetViewModel.deleteSheet(target.id)
                    pendingDeleteSheet = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSheet = null }) { Text("Cancel") }
            }
        )
    }

    if (showBlockDialog && blockParentSheetId != null) {
        val parentSheetId = blockParentSheetId!!
        val blocksInSheet = sheetState.sheets.firstOrNull { it.id == parentSheetId }?.blocks.orEmpty()
        val editingId = editingBlock?.id
        val candidateSources = blocksInSheet.filter { it.id != editingId }
        BlockFormDialog(
            editingBlock = editingBlock,
            candidateSourceBlocks = candidateSources,
            errorMessage = sheetState.formErrorMessage,
            onClearError = sheetViewModel::clearFormError,
            onDismiss = {
                sheetViewModel.clearFormError()
                showBlockDialog = false
            },
            onSave = { title, desc, sourceId ->
                if (editingBlock == null) {
                    sheetViewModel.createBlock(parentSheetId, title, desc, sourceId) {
                        showBlockDialog = false
                    }
                } else {
                    sheetViewModel.updateBlockMetadata(editingBlock!!.id, title, desc, sourceId) {
                        showBlockDialog = false
                    }
                }
            }
        )
    }

    if (schedulingBlock != null) {
        val targetBlock = schedulingBlock!!
        ScheduleDateDialog(
            title = "Schedule Block: ${targetBlock.title}",
            initialStartMillis = targetBlock.scheduledStartDateMillis,
            initialEndMillis = targetBlock.scheduledEndDateMillis,
            initialReminderEnabled = targetBlock.reminderEnabled,
            defaultPickerMillis = System.currentTimeMillis(),
            onDismiss = { schedulingBlock = null },
            onSave = { start, end, reminder ->
                sheetViewModel.updateBlockSchedule(targetBlock.id, start, end, reminder) {
                    schedulingBlock = null
                }
            }
        )
    }

    if (schedulingLine != null) {
        val targetLine = schedulingLine!!
        ScheduleDateDialog(
            title = "Schedule Line",
            initialStartMillis = targetLine.scheduledStartDateMillis,
            initialEndMillis = targetLine.scheduledEndDateMillis,
            initialReminderEnabled = targetLine.reminderEnabled,
            defaultPickerMillis = System.currentTimeMillis(),
            onDismiss = { schedulingLine = null },
            onSave = { start, end, reminder ->
                sheetViewModel.updateLineSchedule(targetLine.id, start, end, reminder) {
                    schedulingLine = null
                }
            }
        )
    }

    if (editingLineContext != null) {
        val (sId, blk, line) = editingLineContext!!
        LineTextEditDialog(
            title = "Edit Calculation Line",
            initialText = line.rawText,
            onDismiss = { editingLineContext = null },
            onConfirm = { newText ->
                sheetViewModel.editSingleLine(sId, blk, line.id, newText)
                editingLineContext = null
            }
        )
    }

    if (insertingAfterContext != null) {
        val (sId, blk, afterLine) = insertingAfterContext!!
        LineTextEditDialog(
            title = "Insert Calculation Line",
            initialText = "",
            onDismiss = { insertingAfterContext = null },
            onConfirm = { newText ->
                sheetViewModel.insertLineAfter(sId, blk, afterLine?.id, newText)
                insertingAfterContext = null
            }
        )
    }

    // Preserved M6 Monthly Plan / Living Budget dialogs
    if (showPlanDialog) {
        val (defStart, defEnd) = budgetViewModel.defaultNewPlanDates()
        PlanFormDialog(
            editingPlan = editingPlan,
            defaultName = budgetViewModel.defaultNewPlanTitle(),
            defaultStartMillis = defStart,
            defaultEndMillis = defEnd,
            suggestedNetWorth = budgetState.currentNetWorthSuggestion,
            errorMessage = budgetState.formErrorMessage,
            onClearError = budgetViewModel::clearFormError,
            onDismiss = {
                budgetViewModel.clearFormError()
                showPlanDialog = false
            },
            onSave = { name, start, end, startingFundsRaw, status, note ->
                budgetViewModel.savePlan(
                    editingPlanId = editingPlan?.id,
                    name = name,
                    startDateMillis = start,
                    endDateMillis = end,
                    startingFundsRaw = startingFundsRaw,
                    status = status,
                    note = note,
                    onSuccess = { showPlanDialog = false }
                )
            }
        )
    }

    val activePlanForDialogs = budgetState.selectedPlan
    if (showLivingBudgetDialog && activePlanForDialogs != null) {
        LivingBudgetConfigDialog(
            plan = activePlanForDialogs,
            expenseCategories = budgetState.expenseCategories,
            errorMessage = budgetState.formErrorMessage,
            onClearError = budgetViewModel::clearFormError,
            onDismiss = {
                budgetViewModel.clearFormError()
                showLivingBudgetDialog = false
            },
            onSave = { livingRaw, reserveRaw, rolloverEnabled, rolloverRaw, categoryIds ->
                budgetViewModel.saveLivingBudgetConfig(
                    planId = activePlanForDialogs.id,
                    livingBudgetRaw = livingRaw,
                    emergencyReserveRaw = reserveRaw,
                    rolloverEnabled = rolloverEnabled,
                    rolloverRaw = rolloverRaw,
                    selectedCategoryIds = categoryIds,
                    onSuccess = { showLivingBudgetDialog = false }
                )
            }
        )
    }

    if (showItemDialog && activePlanForDialogs != null) {
        val itemPlanId = targetPlanIdForItemDialog ?: activePlanForDialogs.id
        val itemDefaultDate = if (itemPlanId == budgetState.selectedScenario?.id) {
            budgetState.selectedScenario?.startDateMillis ?: activePlanForDialogs.startDateMillis
        } else {
            activePlanForDialogs.startDateMillis
        }
        PlannedItemFormDialog(
            editingItem = editingItem,
            defaultDateMillis = itemDefaultDate,
            incomeCategories = budgetState.incomeCategories,
            expenseCategories = budgetState.expenseCategories,
            errorMessage = budgetState.formErrorMessage,
            onClearError = budgetViewModel::clearFormError,
            onDismiss = {
                budgetViewModel.clearFormError()
                showItemDialog = false
            },
            onSave = { kind, name, amountRaw, dueDateMillis, categoryId, sourceOrPayee, priority, status, note ->
                budgetViewModel.savePlannedItem(
                    editingItemId = editingItem?.id,
                    planId = itemPlanId,
                    kind = kind,
                    name = name,
                    amountRaw = amountRaw,
                    dueDateMillis = dueDateMillis,
                    categoryId = categoryId,
                    sourceOrPayee = sourceOrPayee,
                    priority = priority,
                    status = status,
                    note = note,
                    onSuccess = { showItemDialog = false }
                )
            }
        )
    }

    if (showCloneScenarioDialog && activePlanForDialogs != null) {
        CloneScenarioDialog(
            primaryPlan = activePlanForDialogs,
            errorMessage = budgetState.formErrorMessage,
            onClearError = budgetViewModel::clearFormError,
            onDismiss = {
                budgetViewModel.clearFormError()
                showCloneScenarioDialog = false
            },
            onClone = { name, preset, note ->
                budgetViewModel.clonePlanAsScenario(
                    sourcePlanId = activePlanForDialogs.id,
                    name = name,
                    preset = preset,
                    note = note,
                    onSuccess = { showCloneScenarioDialog = false }
                )
            }
        )
    }

    if (editingScenarioAssumptions != null) {
        val targetScenario = editingScenarioAssumptions!!
        EditScenarioAssumptionsDialog(
            scenario = targetScenario,
            errorMessage = budgetState.formErrorMessage,
            onClearError = budgetViewModel::clearFormError,
            onDismiss = {
                budgetViewModel.clearFormError()
                editingScenarioAssumptions = null
            },
            onSave = { name, startingRaw, livingRaw, reserveRaw, note ->
                budgetViewModel.saveScenarioAssumptions(
                    scenario = targetScenario,
                    name = name,
                    startingFundsRaw = startingRaw,
                    livingBudgetRaw = livingRaw,
                    emergencyReserveRaw = reserveRaw,
                    note = note,
                    onSuccess = { editingScenarioAssumptions = null }
                )
            }
        )
    }

    if (pendingApplyScenario != null && activePlanForDialogs != null) {
        val target = pendingApplyScenario!!
        AlertDialog(
            onDismissRequest = { pendingApplyScenario = null },
            title = { Text("Apply Scenario to Primary Plan?") },
            text = {
                Text(
                    "Replace planned items, starting funds, living budget, and emergency reserve in \"${activePlanForDialogs.name}\" with \"${target.name}\"? Actual transactions will remain untouched, and any existing plan-to-transaction links will be reset."
                )
            },
            confirmButton = {
                Button(onClick = {
                    budgetViewModel.applyScenarioToPrimaryPlan(target.id)
                    pendingApplyScenario = null
                }) { Text("Apply Scenario") }
            },
            dismissButton = {
                TextButton(onClick = { pendingApplyScenario = null }) { Text("Cancel") }
            }
        )
    }

    if (pendingDeleteScenario != null) {
        val target = pendingDeleteScenario!!
        AlertDialog(
            onDismissRequest = { pendingDeleteScenario = null },
            title = { Text("Delete Scenario") },
            text = { Text("Delete isolated scenario \"${target.name}\"? Your primary plan and actual transactions are never affected.") },
            confirmButton = {
                Button(onClick = {
                    budgetViewModel.deleteScenario(target.id)
                    pendingDeleteScenario = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteScenario = null }) { Text("Cancel") }
            }
        )
    }

    if (linkingRowContext != null) {
        val row = linkingRowContext!!
        TransactionLinkPickerDialog(
            row = row,
            unlinkedTransactions = budgetState.reconciliation.unlinkedActualTransactions,
            onDismiss = { linkingRowContext = null },
            onSelectTransaction = { tx ->
                budgetViewModel.linkTransactionToPlannedItem(row.plannedItem.id, tx.id)
                linkingRowContext = null
            }
        )
    }

    if (pendingDeletePlan != null) {
        val target = pendingDeletePlan!!
        AlertDialog(
            onDismissRequest = { pendingDeletePlan = null },
            title = { Text("Delete Monthly Plan") },
            text = { Text("Delete \"${target.name}\" and all its planned items? Actual transactions are never affected.") },
            confirmButton = {
                Button(onClick = {
                    budgetViewModel.deletePlan(target.id)
                    pendingDeletePlan = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeletePlan = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun UnifiedPlannerCalendarContent(
    sheetEntries: List<com.personalfinance.placeholder.domain.sheet.SheetCalendarEntry>,
    planEntries: List<PlannerCalendarEntry>,
    includeActual: Boolean,
    hasBudgetPlan: Boolean,
    onToggleIncludeActual: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (hasBudgetPlan) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Include actual ledger transactions",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = includeActual, onCheckedChange = onToggleIncludeActual)
                }
            }
        }

        if (sheetEntries.isEmpty() && planEntries.isEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "No dated calculation blocks, lines, or planned items yet. Attach a date to any block or line in Sheets to view it chronologically here.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        if (sheetEntries.isNotEmpty()) {
            item {
                Text(
                    text = "From Calculation Sheets",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            items(sheetEntries, key = { it.id }) { entry ->
                SheetCalendarEntryRow(entry = entry)
                HorizontalDivider()
            }
        }

        if (planEntries.isNotEmpty()) {
            item {
                Text(
                    text = "From Monthly Plan & Actuals",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
            items(planEntries, key = { it.id }) { entry ->
                PlannerCalendarRow(entry = entry)
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun PlannerLoadedContent(
    uiState: PlannerUiState,
    plan: FinancialPlan,
    onSelectPlan: (String) -> Unit,
    onCreatePlan: () -> Unit,
    onEditPlan: () -> Unit,
    onDeletePlan: () -> Unit,
    onSelectSection: (PlannerSectionTab) -> Unit,
    onConfigureLivingBudget: () -> Unit,
    onAddItem: () -> Unit,
    onEditItem: (PlannedItem) -> Unit,
    onUpdateItemStatus: (String, PlannedItemStatus) -> Unit,
    onDeleteItem: (String) -> Unit,
    onToggleIncludeActual: (Boolean) -> Unit,
    onSelectScenario: (String) -> Unit,
    onCloneScenario: () -> Unit,
    onEditScenarioAssumptions: (FinancialPlan) -> Unit,
    onRequestApplyScenario: (FinancialPlan) -> Unit,
    onRequestDeleteScenario: (FinancialPlan) -> Unit,
    onAddScenarioItem: (FinancialPlan) -> Unit,
    onEditScenarioItem: (FinancialPlan, PlannedItem) -> Unit,
    onOpenTransactionPicker: (PlannedItemReconciliationRow) -> Unit,
    onQuickLinkTransaction: (plannedItemId: String, transactionId: String) -> Unit,
    onUnlinkTransaction: (plannedItemId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var planMenuExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                uiState.plans.forEach { itemPlan ->
                    FilterChip(
                        selected = itemPlan.id == plan.id,
                        onClick = { onSelectPlan(itemPlan.id) },
                        label = { Text(itemPlan.name, maxLines = 1, softWrap = false) }
                    )
                }
                TextButton(onClick = onCreatePlan) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Plan", maxLines = 1, softWrap = false)
                }
            }
        }

        item {
            ElevatedCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = plan.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${DateFormatter.formatDate(plan.startDateMillis)} – ${DateFormatter.formatDate(plan.endDateMillis)} • ${plan.status.name.lowercase().replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(onClick = { planMenuExpanded = true }) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "Plan options")
                        }
                        DropdownMenu(
                            expanded = planMenuExpanded,
                            onDismissRequest = { planMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit plan") },
                                leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null) },
                                onClick = {
                                    planMenuExpanded = false
                                    onEditPlan()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Configure living budget") },
                                leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                                onClick = {
                                    planMenuExpanded = false
                                    onConfigureLivingBudget()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete plan") },
                                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null) },
                                onClick = {
                                    planMenuExpanded = false
                                    onDeletePlan()
                                }
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlannerSectionTab.entries.forEach { tab ->
                    FilterChip(
                        selected = uiState.selectedSection == tab,
                        onClick = { onSelectSection(tab) },
                        label = {
                            Text(
                                text = tab.label,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }
        }

        when (uiState.selectedSection) {
            PlannerSectionTab.OVERVIEW -> {
                item { ProjectionSummaryCard(projection = uiState.projection) }
                item {
                    LivingBudgetCard(
                        livingBudget = uiState.livingBudget,
                        eligibleCategoryCount = plan.livingBudgetCategoryIds.size,
                        onConfigure = onConfigureLivingBudget
                    )
                }
                item { OutflowBreakdownCard(projection = uiState.projection, onAddItem = onAddItem) }
            }

            PlannerSectionTab.ITEMS -> {
                if (uiState.items.isEmpty()) {
                    item {
                        Text(
                            text = "No planned items yet. Tap + to add expected income or expenses.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(uiState.items, key = { it.item.id }) { itemUi ->
                        PlannedItemCard(
                            itemUi = itemUi,
                            onEdit = { onEditItem(itemUi.item) },
                            onUpdateStatus = { st -> onUpdateItemStatus(itemUi.item.id, st) },
                            onDelete = { onDeleteItem(itemUi.item.id) }
                        )
                    }
                }
            }

            PlannerSectionTab.SCENARIOS -> {
                scenariosTabItems(
                    uiState = uiState,
                    onSelectScenario = onSelectScenario,
                    onCloneScenario = onCloneScenario,
                    onEditAssumptions = onEditScenarioAssumptions,
                    onRequestApplyScenario = onRequestApplyScenario,
                    onRequestDeleteScenario = onRequestDeleteScenario,
                    onAddScenarioItem = onAddScenarioItem,
                    onEditScenarioItem = onEditScenarioItem,
                    onUpdateScenarioItemStatus = onUpdateItemStatus,
                    onDeleteScenarioItem = onDeleteItem
                )
            }

            PlannerSectionTab.RECONCILE -> {
                reconciliationTabItems(
                    reconciliation = uiState.reconciliation,
                    onOpenTransactionPicker = onOpenTransactionPicker,
                    onQuickLinkMatch = onQuickLinkTransaction,
                    onUnlinkTransaction = onUnlinkTransaction
                )
            }

            PlannerSectionTab.CALENDAR -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Show actual transactions",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = uiState.includeActualOnCalendar, onCheckedChange = onToggleIncludeActual)
                    }
                }
                items(uiState.calendarEntries, key = { it.id }) { entry ->
                    PlannerCalendarRow(entry = entry)
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun ProjectionSummaryCard(projection: PlannerProjectionSummary) {
    val semantic = FinanceTheme.semanticColors
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Projection Summary", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            KeyValueRow("Starting Funds", IdrFormatter.format(projection.startingFunds))
            KeyValueRow("Expected Income", IdrFormatter.format(projection.totalExpectedIncome, includePlusSign = true), semantic.income)
            if (projection.totalUncertainIncome > 0L) {
                KeyValueRow("Confirmed Income", IdrFormatter.format(projection.totalConfirmedIncome, includePlusSign = true), semantic.neutral)
            }
            KeyValueRow("Consumption Expenses", "-${IdrFormatter.format(projection.totalConsumptionExpenses)}", semantic.expense)
            KeyValueRow("Savings Allocations", "-${IdrFormatter.format(projection.totalSavingsAllocation)}", semantic.transfer)
            HorizontalDivider()
            KeyValueRow("Projected Remaining", IdrFormatter.format(projection.projectedRemaining, includePlusSign = true), if (projection.projectedRemaining >= 0L) semantic.income else semantic.expense, bold = true)
            KeyValueRow("Conservative Remaining", IdrFormatter.format(projection.conservativeProjectedRemaining, includePlusSign = true), if (projection.conservativeProjectedRemaining >= 0L) semantic.income else semantic.expense, bold = true)
        }
    }
}

@Composable
private fun LivingBudgetCard(
    livingBudget: LivingBudgetSummary,
    eligibleCategoryCount: Int,
    onConfigure: () -> Unit
) {
    val semantic = FinanceTheme.semanticColors
    val barColor = when {
        livingBudget.isOverspent || livingBudget.usageBasisPoints >= 10_000 -> semantic.expense
        livingBudget.usageBasisPoints >= 8_000 -> semantic.warning
        else -> semantic.income
    }
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Living Budget", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (eligibleCategoryCount == 0) "Tracking all actual expenses" else "Tracking $eligibleCategoryCount category(ies)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onConfigure) { Text("Configure", maxLines = 1, softWrap = false) }
            }
            if (livingBudget.totalSpendableLivingBudget == 0L && livingBudget.actualEligibleSpending == 0L) {
                Text("Set a Living Budget pool to compute remaining daily and weekly allowances.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                KeyValueRow("Total Living Budget", IdrFormatter.format(livingBudget.totalSpendableLivingBudget))
                KeyValueRow("Actual Spent (${livingBudget.formattedUsagePercent})", "-${IdrFormatter.format(livingBudget.actualEligibleSpending)}", semantic.expense)
                Surface(modifier = Modifier.fillMaxWidth().height(8.dp), shape = RoundedCornerShape(4.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(modifier = Modifier.fillMaxWidth(livingBudget.usageFraction).height(8.dp).clip(RoundedCornerShape(4.dp)).background(barColor))
                    }
                }
                KeyValueRow("Remaining Living Budget", IdrFormatter.format(livingBudget.remainingLivingBudget, includePlusSign = true), if (livingBudget.isOverspent) semantic.expense else semantic.income, bold = true)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Daily (${livingBudget.remainingDays}d)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(IdrFormatter.format(livingBudget.dailyAllowance), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                    Surface(modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Weekly Limit", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(IdrFormatter.format(livingBudget.weeklyAllowance), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OutflowBreakdownCard(projection: PlannerProjectionSummary, onAddItem: () -> Unit) {
    val semantic = FinanceTheme.semanticColors
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Planned Outflows", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                TextButton(onClick = onAddItem) { Text("Add Item", maxLines = 1, softWrap = false) }
            }
            KeyValueRow("Mandatory", IdrFormatter.format(projection.totalMandatoryExpenses))
            KeyValueRow("Needs", IdrFormatter.format(projection.totalNeeds))
            KeyValueRow("Wants", IdrFormatter.format(projection.totalWants))
            HorizontalDivider()
            KeyValueRow("Savings Allocation", IdrFormatter.format(projection.totalSavingsAllocation), semantic.transfer, bold = true)
        }
    }
}

@Composable
private fun PlannedItemCard(
    itemUi: PlannerItemUi,
    onEdit: () -> Unit,
    onUpdateStatus: (PlannedItemStatus) -> Unit,
    onDelete: () -> Unit
) {
    val item = itemUi.item
    val semantic = FinanceTheme.semanticColors
    val accent = when {
        itemUi.isOverdue -> semantic.warning
        item.kind == PlannedItemKind.INCOME -> semantic.income
        item.priority == PlannedPriority.SAVINGS -> semantic.transfer
        else -> semantic.expense
    }
    var statusMenuExpanded by remember { mutableStateOf(false) }

    OutlinedCard(modifier = Modifier.fillMaxWidth(), onClick = onEdit) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${DateFormatter.formatDate(item.dueDateMillis)} • ${item.priority.name.lowercase()}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (item.kind == PlannedItemKind.INCOME) IdrFormatter.format(item.amount, includePlusSign = true) else "-${IdrFormatter.format(item.amount)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Box {
                    SuggestionChip(onClick = { statusMenuExpanded = true }, label = { Text(item.status.name.lowercase()) })
                    DropdownMenu(expanded = statusMenuExpanded, onDismissRequest = { statusMenuExpanded = false }) {
                        PlannedItemStatus.validFor(item.kind).forEach { nextStatus ->
                            DropdownMenuItem(text = { Text(nextStatus.name.lowercase()) }, onClick = { statusMenuExpanded = false; onUpdateStatus(nextStatus) })
                        }
                    }
                }
                IconButton(onClick = onDelete) { Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete") }
            }
        }
    }
}

@Composable
private fun PlannerCalendarRow(entry: PlannerCalendarEntry) {
    val semantic = FinanceTheme.semanticColors
    val badgeColor = when (entry.entryType) {
        PlannerCalendarEntryType.PLANNED_INCOME -> semantic.income
        PlannerCalendarEntryType.PLANNED_EXPENSE -> if (entry.isSavings) semantic.transfer else semantic.expense
        PlannerCalendarEntryType.ACTUAL_TRANSACTION -> semantic.neutral
        PlannerCalendarEntryType.OVERDUE_ITEM -> semantic.warning
    }
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(badgeColor))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(entry.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${entry.formattedDate} • ${entry.subtitle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (entry.isIncome) IdrFormatter.format(entry.amount, includePlusSign = true) else "-${IdrFormatter.format(entry.amount)}",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = badgeColor,
            maxLines = 1
        )
    }
}

@Composable
private fun KeyValueRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface, bold: Boolean = false) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal, color = if (bold) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text(value, style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium, color = valueColor, maxLines = 1)
    }
}
