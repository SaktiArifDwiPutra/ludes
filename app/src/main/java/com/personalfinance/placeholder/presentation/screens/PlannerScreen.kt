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
import com.personalfinance.placeholder.presentation.components.SectionPlaceholderState
import com.personalfinance.placeholder.presentation.planner.LivingBudgetConfigDialog
import com.personalfinance.placeholder.presentation.planner.PlanFormDialog
import com.personalfinance.placeholder.presentation.planner.PlannedItemFormDialog
import com.personalfinance.placeholder.presentation.planner.PlannerItemUi
import com.personalfinance.placeholder.presentation.planner.PlannerSectionTab
import com.personalfinance.placeholder.presentation.planner.PlannerUiState
import com.personalfinance.placeholder.presentation.planner.PlannerViewModel
import com.personalfinance.placeholder.presentation.theme.FinanceTheme

@Composable
fun PlannerScreen(
    modifier: Modifier = Modifier,
    viewModel: PlannerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showPlanDialog by remember { mutableStateOf(false) }
    var editingPlan by remember { mutableStateOf<FinancialPlan?>(null) }
    var showLivingBudgetDialog by remember { mutableStateOf(false) }
    var showItemDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<PlannedItem?>(null) }
    var pendingDeletePlan by remember { mutableStateOf<FinancialPlan?>(null) }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    viewModel.clearFormError()
                    val activePlan = uiState.selectedPlan
                    if (activePlan == null) {
                        editingPlan = null
                        showPlanDialog = true
                    } else {
                        editingItem = null
                        showItemDialog = true
                    }
                }
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = if (uiState.selectedPlan == null) "Create monthly plan" else "Add planned item"
                )
            }
        }
    ) { innerPadding ->
        if (uiState.isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (uiState.selectedPlan == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                SectionPlaceholderState(
                    icon = Icons.Outlined.CalendarMonth,
                    title = "Monthly Financial Planner",
                    description = "Plan upcoming income, mandatory bills, savings allocations, and a Living Budget allowance separately from actual ledger balances.",
                    nextStepHint = "Tap below to create your first monthly plan",
                    modifier = Modifier.weight(1f, fill = false)
                )
                Button(
                    onClick = {
                        editingPlan = null
                        viewModel.clearFormError()
                        showPlanDialog = true
                    }
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Create Monthly Plan")
                }
            }
        } else {
            val activePlan = uiState.selectedPlan!!
            PlannerLoadedContent(
                uiState = uiState,
                plan = activePlan,
                onSelectPlan = viewModel::selectPlan,
                onCreatePlan = {
                    editingPlan = null
                    viewModel.clearFormError()
                    showPlanDialog = true
                },
                onEditPlan = {
                    editingPlan = activePlan
                    viewModel.clearFormError()
                    showPlanDialog = true
                },
                onDeletePlan = { pendingDeletePlan = activePlan },
                onSelectSection = viewModel::selectSection,
                onConfigureLivingBudget = {
                    viewModel.clearFormError()
                    showLivingBudgetDialog = true
                },
                onAddItem = {
                    editingItem = null
                    viewModel.clearFormError()
                    showItemDialog = true
                },
                onEditItem = { item ->
                    editingItem = item
                    viewModel.clearFormError()
                    showItemDialog = true
                },
                onUpdateItemStatus = viewModel::updatePlannedItemStatus,
                onDeleteItem = viewModel::deletePlannedItem,
                onToggleIncludeActual = viewModel::toggleIncludeActualCalendar,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        }
    }

    if (showPlanDialog) {
        val (defStart, defEnd) = viewModel.defaultNewPlanDates()
        PlanFormDialog(
            editingPlan = editingPlan,
            defaultName = viewModel.defaultNewPlanTitle(),
            defaultStartMillis = defStart,
            defaultEndMillis = defEnd,
            suggestedNetWorth = uiState.currentNetWorthSuggestion,
            errorMessage = uiState.formErrorMessage,
            onClearError = viewModel::clearFormError,
            onDismiss = {
                viewModel.clearFormError()
                showPlanDialog = false
            },
            onSave = { name, start, end, startingFundsRaw, status, note ->
                viewModel.savePlan(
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

    val activePlanForDialogs = uiState.selectedPlan
    if (showLivingBudgetDialog && activePlanForDialogs != null) {
        LivingBudgetConfigDialog(
            plan = activePlanForDialogs,
            expenseCategories = uiState.expenseCategories,
            errorMessage = uiState.formErrorMessage,
            onClearError = viewModel::clearFormError,
            onDismiss = {
                viewModel.clearFormError()
                showLivingBudgetDialog = false
            },
            onSave = { livingRaw, reserveRaw, rolloverEnabled, rolloverRaw, categoryIds ->
                viewModel.saveLivingBudgetConfig(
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
        PlannedItemFormDialog(
            editingItem = editingItem,
            defaultDateMillis = activePlanForDialogs.startDateMillis,
            incomeCategories = uiState.incomeCategories,
            expenseCategories = uiState.expenseCategories,
            errorMessage = uiState.formErrorMessage,
            onClearError = viewModel::clearFormError,
            onDismiss = {
                viewModel.clearFormError()
                showItemDialog = false
            },
            onSave = { kind, name, amountRaw, dueDateMillis, categoryId, sourceOrPayee, priority, status, note ->
                viewModel.savePlannedItem(
                    editingItemId = editingItem?.id,
                    planId = activePlanForDialogs.id,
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

    if (pendingDeletePlan != null) {
        val target = pendingDeletePlan!!
        AlertDialog(
            onDismissRequest = { pendingDeletePlan = null },
            title = { Text("Delete Monthly Plan") },
            text = { Text("Delete \"${target.name}\" and all its planned items? Actual transactions are never affected.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deletePlan(target.id)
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
    modifier: Modifier = Modifier
) {
    var planMenuExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Plan Switcher Row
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

        // 2. Plan Header Banner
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
                        Text(
                            text = "Planned figures are isolated from actual ledger totals",
                            style = MaterialTheme.typography.labelSmall,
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

        // 3. Section Selector (Overview / Planned Items / Calendar)
        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                PlannerSectionTab.entries.forEachIndexed { idx, tab ->
                    SegmentedButton(
                        selected = uiState.selectedSection == tab,
                        onClick = { onSelectSection(tab) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = PlannerSectionTab.entries.size
                        )
                    ) {
                        Text(
                            text = tab.label,
                            maxLines = 1,
                            softWrap = false,
                            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.sp)
                        )
                    }
                }
            }
        }

        when (uiState.selectedSection) {
            PlannerSectionTab.OVERVIEW -> {
                item {
                    ProjectionSummaryCard(projection = uiState.projection)
                }
                item {
                    LivingBudgetCard(
                        livingBudget = uiState.livingBudget,
                        eligibleCategoryCount = plan.livingBudgetCategoryIds.size,
                        onConfigure = onConfigureLivingBudget
                    )
                }
                item {
                    OutflowBreakdownCard(projection = uiState.projection, onAddItem = onAddItem)
                }
            }

            PlannerSectionTab.ITEMS -> {
                if (uiState.items.isEmpty()) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("No planned items yet.", fontWeight = FontWeight.Medium)
                                Text(
                                    text = "Add expected income, mandatory bills, needs/wants, or savings allocations to build your monthly projection.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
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

            PlannerSectionTab.CALENDAR -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Show actual transactions in timeline",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = uiState.includeActualOnCalendar,
                            onCheckedChange = onToggleIncludeActual
                        )
                    }
                }
                if (uiState.calendarEntries.isEmpty()) {
                    item {
                        Text(
                            text = "No scheduled items or matching actual transactions in this plan period.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(uiState.calendarEntries, key = { it.id }) { entry ->
                        PlannerCalendarRow(entry = entry)
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectionSummaryCard(projection: PlannerProjectionSummary) {
    val semantic = FinanceTheme.semanticColors
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Projection Summary",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            KeyValueRow("Starting Funds", IdrFormatter.format(projection.startingFunds))
            KeyValueRow(
                "Expected Income (Confirmed + Uncertain)",
                IdrFormatter.format(projection.totalExpectedIncome, includePlusSign = true),
                valueColor = semantic.income
            )
            if (projection.totalUncertainIncome > 0L) {
                KeyValueRow(
                    "Confirmed Income Only",
                    IdrFormatter.format(projection.totalConfirmedIncome, includePlusSign = true),
                    valueColor = semantic.neutral
                )
            }
            KeyValueRow(
                "Consumption Expenses",
                "-${IdrFormatter.format(projection.totalConsumptionExpenses)}",
                valueColor = semantic.expense
            )
            KeyValueRow(
                "Savings Allocations",
                "-${IdrFormatter.format(projection.totalSavingsAllocation)}",
                valueColor = semantic.transfer
            )
            if (projection.emergencyReserveExcluded > 0L) {
                KeyValueRow(
                    "Emergency Reserve Excluded",
                    IdrFormatter.format(projection.emergencyReserveExcluded),
                    valueColor = semantic.warning
                )
            }

            HorizontalDivider()

            KeyValueRow(
                "Projected Remaining",
                IdrFormatter.format(projection.projectedRemaining, includePlusSign = true),
                valueColor = if (projection.projectedRemaining >= 0L) semantic.income else semantic.expense,
                bold = true
            )
            KeyValueRow(
                "Conservative Remaining (Excl. Uncertain)",
                IdrFormatter.format(projection.conservativeProjectedRemaining, includePlusSign = true),
                valueColor = if (projection.conservativeProjectedRemaining >= 0L) semantic.income else semantic.expense,
                bold = true
            )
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
    val barColor = if (livingBudget.isOverspent || livingBudget.usageBasisPoints >= 10_000) {
        semantic.expense
    } else if (livingBudget.usageBasisPoints >= 8_000) {
        semantic.warning
    } else {
        semantic.income
    }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Living Budget",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (eligibleCategoryCount == 0) {
                            "Tracking all actual expenses"
                        } else {
                            "Tracking $eligibleCategoryCount selected category(ies)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onConfigure) {
                    Text("Configure", maxLines = 1, softWrap = false)
                }
            }

            if (livingBudget.totalSpendableLivingBudget == 0L && livingBudget.actualEligibleSpending == 0L) {
                Text(
                    text = "Set a Living Budget pool to compute remaining daily and weekly allowances from actual spending.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                KeyValueRow("Total Living Budget", IdrFormatter.format(livingBudget.totalSpendableLivingBudget))
                if (livingBudget.rolloverApplied > 0L) {
                    KeyValueRow("Included Rollover", IdrFormatter.format(livingBudget.rolloverApplied, includePlusSign = true))
                }
                KeyValueRow(
                    "Actual Eligible Spent (${livingBudget.formattedUsagePercent})",
                    "-${IdrFormatter.format(livingBudget.actualEligibleSpending)}",
                    valueColor = semantic.expense
                )

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp),
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(livingBudget.usageFraction)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(barColor)
                        )
                    }
                }

                KeyValueRow(
                    label = if (livingBudget.isOverspent) "Remaining (Overspent)" else "Remaining Living Budget",
                    value = IdrFormatter.format(livingBudget.remainingLivingBudget, includePlusSign = true),
                    valueColor = if (livingBudget.isOverspent) semantic.expense else semantic.income,
                    bold = true
                )

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AllowanceMetricBox(
                        label = "Daily Limit (${livingBudget.remainingDays}d left)",
                        amount = livingBudget.dailyAllowance,
                        modifier = Modifier.weight(1f)
                    )
                    AllowanceMetricBox(
                        label = "Weekly Limit",
                        amount = livingBudget.weeklyAllowance,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun AllowanceMetricBox(
    label: String,
    amount: Long,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = IdrFormatter.format(amount),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 14.sp)
            )
        }
    }
}

@Composable
private fun OutflowBreakdownCard(
    projection: PlannerProjectionSummary,
    onAddItem: () -> Unit
) {
    val semantic = FinanceTheme.semanticColors
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Planned Outflows by Priority",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onAddItem) {
                    Text("Add Item", maxLines = 1, softWrap = false)
                }
            }
            KeyValueRow("Mandatory", IdrFormatter.format(projection.totalMandatoryExpenses))
            KeyValueRow("Needs", IdrFormatter.format(projection.totalNeeds))
            KeyValueRow("Wants", IdrFormatter.format(projection.totalWants))
            HorizontalDivider()
            KeyValueRow(
                "Total Consumption",
                IdrFormatter.format(projection.totalConsumptionExpenses),
                valueColor = semantic.expense,
                bold = true
            )
            KeyValueRow(
                "Savings Allocation (Non-Consumption)",
                IdrFormatter.format(projection.totalSavingsAllocation),
                valueColor = semantic.transfer,
                bold = true
            )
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val typeTag = if (item.kind == PlannedItemKind.INCOME) {
                        "Income"
                    } else {
                        item.priority.name.lowercase().replaceFirstChar { it.uppercase() }
                    }
                    val catTag = itemUi.categoryName?.let { " • $it" }.orEmpty()
                    Text(
                        text = "$typeTag$catTag • ${DateFormatter.formatDate(item.dueDateMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (item.kind == PlannedItemKind.INCOME) {
                        IdrFormatter.format(item.amount, includePlusSign = true)
                    } else {
                        "-${IdrFormatter.format(item.amount)}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    maxLines = 1,
                    softWrap = false
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box {
                    SuggestionChip(
                        onClick = { statusMenuExpanded = true },
                        label = {
                            val overduePrefix = if (itemUi.isOverdue) "Overdue • " else ""
                            Text(overduePrefix + item.status.name.lowercase().replaceFirstChar { it.uppercase() })
                        }
                    )
                    DropdownMenu(
                        expanded = statusMenuExpanded,
                        onDismissRequest = { statusMenuExpanded = false }
                    ) {
                        PlannedItemStatus.validFor(item.kind).forEach { nextStatus ->
                            DropdownMenuItem(
                                text = { Text(nextStatus.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                onClick = {
                                    statusMenuExpanded = false
                                    onUpdateStatus(nextStatus)
                                }
                            )
                        }
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete planned item")
                }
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
    val typeBadge = when (entry.entryType) {
        PlannerCalendarEntryType.PLANNED_INCOME -> "Planned In"
        PlannerCalendarEntryType.PLANNED_EXPENSE -> if (entry.isSavings) "Savings" else "Planned Bill"
        PlannerCalendarEntryType.ACTUAL_TRANSACTION -> "Actual"
        PlannerCalendarEntryType.OVERDUE_ITEM -> "Overdue"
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
                .background(badgeColor)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${entry.formattedDate} • $typeBadge • ${entry.subtitle}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = if (entry.isIncome) {
                IdrFormatter.format(entry.amount, includePlusSign = true)
            } else {
                "-${IdrFormatter.format(entry.amount)}"
            },
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = badgeColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun KeyValueRow(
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
            softWrap = false
        )
    }
}
