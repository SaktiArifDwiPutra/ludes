package com.personalfinance.placeholder.presentation.planner

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.CompareArrows
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Publish
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SuggestionChip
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.model.FinancialPlan
import com.personalfinance.placeholder.domain.model.PlannedItem
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import com.personalfinance.placeholder.domain.planner.PlanReconciliationSummary
import com.personalfinance.placeholder.domain.planner.PlannedItemReconciliationRow
import com.personalfinance.placeholder.domain.planner.PlannedReconciliationState
import com.personalfinance.placeholder.domain.planner.ScenarioComparison
import com.personalfinance.placeholder.presentation.theme.FinanceTheme

fun LazyListScope.scenariosTabItems(
    uiState: PlannerUiState,
    onSelectScenario: (String) -> Unit,
    onCloneScenario: () -> Unit,
    onEditAssumptions: (FinancialPlan) -> Unit,
    onRequestApplyScenario: (FinancialPlan) -> Unit,
    onRequestDeleteScenario: (FinancialPlan) -> Unit,
    onAddScenarioItem: (FinancialPlan) -> Unit,
    onEditScenarioItem: (FinancialPlan, PlannedItem) -> Unit,
    onUpdateScenarioItemStatus: (String, PlannedItemStatus) -> Unit,
    onDeleteScenarioItem: (String) -> Unit
) {
    item {
        ScenarioIntroBannerCard(onCloneScenario = onCloneScenario)
    }

    if (uiState.scenarios.isEmpty()) {
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "No what-if scenarios yet",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Clone \"${uiState.selectedPlan?.name ?: "Primary Plan"}\" to test what happens if expected income does not arrive, savings are increased, or an unexpected expense occurs.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    item {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            uiState.scenarios.forEach { scenario ->
                FilterChip(
                    selected = uiState.selectedScenario?.id == scenario.id,
                    onClick = { onSelectScenario(scenario.id) },
                    label = { Text(scenario.name, maxLines = 1, softWrap = false) }
                )
            }
        }
    }

    val activeScenario = uiState.selectedScenario
    val comparison = uiState.scenarioComparison
    if (activeScenario != null && comparison != null) {
        item {
            ScenarioComparisonCard(
                comparison = comparison,
                onEditAssumptions = { onEditAssumptions(activeScenario) },
                onRequestApply = { onRequestApplyScenario(activeScenario) },
                onRequestDelete = { onRequestDeleteScenario(activeScenario) }
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Simulated Items (${uiState.scenarioItems.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(
                    onClick = { onAddScenarioItem(activeScenario) },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Simulate Item", maxLines = 1, softWrap = false)
                }
            }
        }

        if (uiState.scenarioItems.isEmpty()) {
            item {
                Text(
                    text = "No planned items in this scenario yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(uiState.scenarioItems, key = { "sc_${it.item.id}" }) { itemUi ->
                ScenarioPlannedItemRow(
                    itemUi = itemUi,
                    onEdit = { onEditScenarioItem(activeScenario, itemUi.item) },
                    onUpdateStatus = { st -> onUpdateScenarioItemStatus(itemUi.item.id, st) },
                    onDelete = { onDeleteScenarioItem(itemUi.item.id) }
                )
            }
        }
    }
}

fun LazyListScope.reconciliationTabItems(
    reconciliation: PlanReconciliationSummary,
    onOpenTransactionPicker: (PlannedItemReconciliationRow) -> Unit,
    onQuickLinkMatch: (plannedItemId: String, transactionId: String) -> Unit,
    onUnlinkTransaction: (plannedItemId: String) -> Unit
) {
    item {
        PlanVsActualSummaryCard(summary = reconciliation)
    }

    if (reconciliation.rows.isEmpty()) {
        item {
            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Add planned income or expense items first, then link them with actual recorded transactions here without double-counting.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            }
        }
        return
    }

    item {
        Text(
            text = "Planned Items vs. Actual Ledger",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
    }

    items(reconciliation.rows, key = { "rec_${it.plannedItem.id}" }) { row ->
        PlannedReconciliationRowCard(
            row = row,
            onOpenPicker = { onOpenTransactionPicker(row) },
            onQuickLink = { txId -> onQuickLinkMatch(row.plannedItem.id, txId) },
            onUnlink = { onUnlinkTransaction(row.plannedItem.id) }
        )
    }
}

@Composable
private fun ScenarioIntroBannerCard(onCloneScenario: () -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Science,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Isolated Scenario Simulation",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Scenario edits never touch your primary plan or actual ledger.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onCloneScenario,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Clone", maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun ScenarioComparisonCard(
    comparison: ScenarioComparison,
    onEditAssumptions: () -> Unit,
    onRequestApply: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val semantic = FinanceTheme.semanticColors
    val remainingDelta = comparison.projectedRemainingDelta
    val deltaColor = when {
        remainingDelta > 0L -> semantic.income
        remainingDelta < 0L -> semantic.expense
        else -> MaterialTheme.colorScheme.onSurfaceVariant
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = comparison.scenarioPlan.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Compared against ${comparison.baselinePlan.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onEditAssumptions) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Edit scenario assumptions")
                }
                IconButton(onClick = onRequestDelete) {
                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete scenario")
                }
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.CompareArrows,
                            contentDescription = null,
                            tint = deltaColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Projected Delta",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Text(
                        text = IdrFormatter.format(remainingDelta, includePlusSign = true),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = deltaColor
                    )
                }
            }

            ComparisonMetricRow(
                label = "Expected Income",
                baseline = IdrFormatter.format(comparison.baselineProjection.totalExpectedIncome),
                scenario = IdrFormatter.format(comparison.scenarioProjection.totalExpectedIncome),
                delta = comparison.expectedIncomeDelta,
                positiveIsGood = true
            )
            ComparisonMetricRow(
                label = "Consumption",
                baseline = IdrFormatter.format(comparison.baselineProjection.totalConsumptionExpenses),
                scenario = IdrFormatter.format(comparison.scenarioProjection.totalConsumptionExpenses),
                delta = comparison.consumptionExpensesDelta,
                positiveIsGood = false
            )
            ComparisonMetricRow(
                label = "Savings",
                baseline = IdrFormatter.format(comparison.baselineProjection.totalSavingsAllocation),
                scenario = IdrFormatter.format(comparison.scenarioProjection.totalSavingsAllocation),
                delta = comparison.savingsAllocationDelta,
                positiveIsGood = true
            )
            HorizontalDivider()
            ComparisonMetricRow(
                label = "Projected Remaining",
                baseline = IdrFormatter.format(comparison.baselineProjection.projectedRemaining, includePlusSign = true),
                scenario = IdrFormatter.format(comparison.scenarioProjection.projectedRemaining, includePlusSign = true),
                delta = comparison.projectedRemainingDelta,
                positiveIsGood = true,
                bold = true
            )
            ComparisonMetricRow(
                label = "Conservative",
                baseline = IdrFormatter.format(comparison.baselineProjection.conservativeProjectedRemaining, includePlusSign = true),
                scenario = IdrFormatter.format(comparison.scenarioProjection.conservativeProjectedRemaining, includePlusSign = true),
                delta = comparison.conservativeRemainingDelta,
                positiveIsGood = true
            )

            Button(
                onClick = onRequestApply,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Apply Scenario to Primary Plan")
            }
        }
    }
}

@Composable
private fun ComparisonMetricRow(
    label: String,
    baseline: String,
    scenario: String,
    delta: Long,
    positiveIsGood: Boolean,
    bold: Boolean = false
) {
    val semantic = FinanceTheme.semanticColors
    val deltaColor = when {
        delta == 0L -> MaterialTheme.colorScheme.onSurfaceVariant
        (delta > 0L) == positiveIsGood -> semantic.income
        else -> semantic.expense
    }
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = if (bold) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (delta == 0L) "No change" else IdrFormatter.format(delta, includePlusSign = true),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = deltaColor
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Primary: $baseline",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Scenario: $scenario",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ScenarioPlannedItemRow(
    itemUi: PlannerItemUi,
    onEdit: () -> Unit,
    onUpdateStatus: (PlannedItemStatus) -> Unit,
    onDelete: () -> Unit
) {
    val item = itemUi.item
    val semantic = FinanceTheme.semanticColors
    val accent = when {
        item.status == PlannedItemStatus.CANCELLED || item.status == PlannedItemStatus.SKIPPED ->
            MaterialTheme.colorScheme.onSurfaceVariant
        item.kind == PlannedItemKind.INCOME -> semantic.income
        item.priority == PlannedPriority.SAVINGS -> semantic.transfer
        else -> semantic.expense
    }
    var statusMenuExpanded by remember { mutableStateOf(false) }

    OutlinedCard(modifier = Modifier.fillMaxWidth(), onClick = onEdit) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${DateFormatter.formatDate(item.dueDateMillis)} • ${item.priority.name.lowercase()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box {
                        SuggestionChip(
                            onClick = { statusMenuExpanded = true },
                            label = { Text(item.status.name.lowercase()) }
                        )
                        DropdownMenu(
                            expanded = statusMenuExpanded,
                            onDismissRequest = { statusMenuExpanded = false }
                        ) {
                            PlannedItemStatus.validFor(item.kind).forEach { nextStatus ->
                                DropdownMenuItem(
                                    text = { Text(nextStatus.name.lowercase()) },
                                    onClick = {
                                        statusMenuExpanded = false
                                        onUpdateStatus(nextStatus)
                                    }
                                )
                            }
                        }
                    }
                }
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
                maxLines = 1
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete scenario item")
            }
        }
    }
}

@Composable
private fun PlanVsActualSummaryCard(summary: PlanReconciliationSummary) {
    val semantic = FinanceTheme.semanticColors
    val totalActive = summary.linkedCount + summary.unlinkedPendingCount

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Plan vs. Actual Reconciliation",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${summary.linkedCount}/$totalActive linked",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            ReconciliationStatLine(
                label = "Planned vs Period Actual Income",
                planned = IdrFormatter.format(summary.totalPlannedIncome),
                actual = IdrFormatter.format(summary.periodActualIncome),
                variance = summary.incomeVariance,
                varianceColor = if (summary.incomeVariance >= 0L) semantic.income else semantic.warning
            )
            HorizontalDivider()
            ReconciliationStatLine(
                label = "Planned Outflows vs Period Expenses",
                planned = IdrFormatter.format(summary.totalPlannedOutflows),
                actual = IdrFormatter.format(summary.periodActualExpenses),
                variance = summary.outflowVariance,
                varianceColor = if (summary.outflowVariance <= 0L) semantic.income else semantic.expense
            )
            Text(
                text = "${summary.unlinkedActualTransactions.size} unlinked actual transaction(s) in this plan window.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReconciliationStatLine(
    label: String,
    planned: String,
    actual: String,
    variance: Long,
    varianceColor: Color
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Diff: ${IdrFormatter.format(variance, includePlusSign = true)}",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = varianceColor
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Planned: $planned", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Actual: $actual", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PlannedReconciliationRowCard(
    row: PlannedItemReconciliationRow,
    onOpenPicker: () -> Unit,
    onQuickLink: (String) -> Unit,
    onUnlink: () -> Unit
) {
    val item = row.plannedItem
    val semantic = FinanceTheme.semanticColors
    val linkedTx = row.linkedTransaction

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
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
                    Text(
                        text = "Planned ${IdrFormatter.format(item.amount)} • ${DateFormatter.formatDate(item.dueDateMillis)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(8.dp))
                when (row.state) {
                    PlannedReconciliationState.LINKED -> {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "Linked",
                            tint = semantic.income
                        )
                    }
                    PlannedReconciliationState.PENDING_UNLINKED -> {
                        OutlinedButton(
                            onClick = onOpenPicker,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Link", maxLines = 1, softWrap = false)
                        }
                    }
                    PlannedReconciliationState.CANCELLED_OR_SKIPPED -> {
                        Text(
                            text = item.status.name.lowercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (linkedTx != null) {
                val diff = row.varianceAmount ?: 0L
                val diffLabel = when {
                    diff == 0L -> "Exact amount match"
                    item.kind == PlannedItemKind.EXPENSE && diff > 0L -> "+${IdrFormatter.format(diff)} over planned"
                    item.kind == PlannedItemKind.EXPENSE && diff < 0L -> "${IdrFormatter.format(-diff)} under planned"
                    diff > 0L -> "+${IdrFormatter.format(diff)} above expected"
                    else -> "-${IdrFormatter.format(-diff)} below expected"
                }
                val diffColor = when {
                    diff == 0L -> semantic.income
                    item.kind == PlannedItemKind.EXPENSE && diff > 0L -> semantic.expense
                    item.kind == PlannedItemKind.INCOME && diff < 0L -> semantic.warning
                    else -> semantic.income
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Linked: ${linkedTx.merchant?.takeIf { it.isNotBlank() } ?: linkedTx.description}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Actual ${IdrFormatter.format(linkedTx.amount)} on ${DateFormatter.formatDate(linkedTx.occurredAt)} • $diffLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = diffColor
                            )
                        }
                        TextButton(onClick = onUnlink) {
                            Icon(Icons.Outlined.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Unlink", maxLines = 1, softWrap = false)
                        }
                    }
                }
            } else if (row.state == PlannedReconciliationState.PENDING_UNLINKED && row.suggestedMatches.isNotEmpty()) {
                val topMatch = row.suggestedMatches.first()
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Suggested: ${topMatch.transaction.merchant?.takeIf { it.isNotBlank() } ?: topMatch.transaction.description} (${IdrFormatter.format(topMatch.transaction.amount)})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${topMatch.confidence.name} match • ${topMatch.reason}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onQuickLink(topMatch.transaction.id) }) {
                            Text("Link Match", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}
