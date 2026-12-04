package com.personalfinance.placeholder.presentation.planner

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.FinancialPlan
import com.personalfinance.placeholder.domain.model.PlanStatus
import com.personalfinance.placeholder.domain.model.PlannedItem
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanFormDialog(
    editingPlan: FinancialPlan?,
    defaultName: String,
    defaultStartMillis: Long,
    defaultEndMillis: Long,
    suggestedNetWorth: Long,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        startMillis: Long,
        endMillis: Long,
        startingFundsRaw: String,
        status: PlanStatus,
        note: String
    ) -> Unit
) {
    var name by remember { mutableStateOf(editingPlan?.name ?: defaultName) }
    var startMillis by remember { mutableLongStateOf(editingPlan?.startDateMillis ?: defaultStartMillis) }
    var endMillis by remember { mutableLongStateOf(editingPlan?.endDateMillis ?: defaultEndMillis) }
    var startingFundsRaw by remember { mutableStateOf(editingPlan?.startingFunds?.toString() ?: "") }
    var status by remember { mutableStateOf(editingPlan?.status ?: PlanStatus.ACTIVE) }
    var note by remember { mutableStateOf(editingPlan?.note ?: "") }
    var pickingStartDate by remember { mutableStateOf(false) }
    var pickingEndDate by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingPlan == null) "New Monthly Plan" else "Edit Monthly Plan") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        onClearError()
                    },
                    label = { Text("Plan name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = startingFundsRaw,
                    onValueChange = {
                        startingFundsRaw = it.filter { ch -> ch.isDigit() }
                        onClearError()
                    },
                    label = { Text("Starting funds (IDR, optional)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (suggestedNetWorth > 0L && editingPlan == null) {
                    TextButton(
                        onClick = {
                            startingFundsRaw = suggestedNetWorth.toString()
                            onClearError()
                        }
                    ) {
                        Text("Use active accounts balance (${IdrFormatter.format(suggestedNetWorth)})")
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { pickingStartDate = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Start: ${DateFormatter.formatDate(startMillis)}", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { pickingEndDate = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("End: ${DateFormatter.formatDate(endMillis)}", maxLines = 1)
                    }
                }

                if (editingPlan != null) {
                    Text("Status", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PlanStatus.entries.forEach { st ->
                            FilterChip(
                                selected = status == st,
                                onClick = { status = st },
                                label = { Text(st.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, startMillis, endMillis, startingFundsRaw, status, note) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (pickingStartDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = startMillis)
        DatePickerDialog(
            onDismissRequest = { pickingStartDate = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        val pickedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        startMillis = pickedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }
                    pickingStartDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingStartDate = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }

    if (pickingEndDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = endMillis)
        DatePickerDialog(
            onDismissRequest = { pickingEndDate = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        val pickedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        endMillis = pickedDate.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1L
                    }
                    pickingEndDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingEndDate = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LivingBudgetConfigDialog(
    plan: FinancialPlan,
    expenseCategories: List<Category>,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        livingBudgetRaw: String,
        emergencyReserveRaw: String,
        rolloverEnabled: Boolean,
        rolloverRaw: String,
        selectedCategoryIds: Set<String>
    ) -> Unit
) {
    var livingBudgetRaw by remember { mutableStateOf(plan.livingBudgetAmount.takeIf { it > 0L }?.toString() ?: "") }
    var reserveRaw by remember { mutableStateOf(plan.emergencyReserveAmount.takeIf { it > 0L }?.toString() ?: "") }
    var rolloverEnabled by remember { mutableStateOf(plan.rolloverEnabled) }
    var rolloverRaw by remember { mutableStateOf(plan.rolloverAmount.takeIf { it > 0L }?.toString() ?: "") }
    var selectedCategories by remember { mutableStateOf(plan.livingBudgetCategoryIds) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure Living Budget") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = livingBudgetRaw,
                    onValueChange = {
                        livingBudgetRaw = it.filter { ch -> ch.isDigit() }
                        onClearError()
                    },
                    label = { Text("Living budget pool (IDR)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = reserveRaw,
                    onValueChange = {
                        reserveRaw = it.filter { ch -> ch.isDigit() }
                        onClearError()
                    },
                    label = { Text("Emergency reserve (excluded from spendable)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Include prior rollover",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = rolloverEnabled,
                        onCheckedChange = {
                            rolloverEnabled = it
                            onClearError()
                        }
                    )
                }

                if (rolloverEnabled) {
                    OutlinedTextField(
                        value = rolloverRaw,
                        onValueChange = {
                            rolloverRaw = it.filter { ch -> ch.isDigit() }
                            onClearError()
                        },
                        label = { Text("Rollover amount (IDR)") },
                        prefix = { Text("Rp ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(
                    text = "Eligible expense categories (none selected = count all expenses)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    expenseCategories.forEach { cat ->
                        val checked = cat.id in selectedCategories
                        FilterChip(
                            selected = checked,
                            onClick = {
                                selectedCategories = if (checked) {
                                    selectedCategories - cat.id
                                } else {
                                    selectedCategories + cat.id
                                }
                            },
                            label = { Text(cat.name) }
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(livingBudgetRaw, reserveRaw, rolloverEnabled, rolloverRaw, selectedCategories)
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannedItemFormDialog(
    editingItem: PlannedItem?,
    defaultDateMillis: Long,
    incomeCategories: List<Category>,
    expenseCategories: List<Category>,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        kind: PlannedItemKind,
        name: String,
        amountRaw: String,
        dueDateMillis: Long,
        categoryId: String?,
        sourceOrPayee: String,
        priority: PlannedPriority,
        status: PlannedItemStatus,
        note: String
    ) -> Unit
) {
    var kind by remember { mutableStateOf(editingItem?.kind ?: PlannedItemKind.EXPENSE) }
    var name by remember { mutableStateOf(editingItem?.name ?: "") }
    var amountRaw by remember { mutableStateOf(editingItem?.amount?.toString() ?: "") }
    var dueDateMillis by remember { mutableLongStateOf(editingItem?.dueDateMillis ?: defaultDateMillis) }
    var categoryId by remember { mutableStateOf(editingItem?.categoryId) }
    var sourceOrPayee by remember { mutableStateOf(editingItem?.sourceOrPayee ?: "") }
    var priority by remember { mutableStateOf(editingItem?.priority ?: PlannedPriority.MANDATORY) }
    var status by remember {
        mutableStateOf(
            editingItem?.status ?: if (kind == PlannedItemKind.INCOME) {
                PlannedItemStatus.EXPECTED
            } else {
                PlannedItemStatus.PLANNED
            }
        )
    }
    var note by remember { mutableStateOf(editingItem?.note ?: "") }
    var pickingDate by remember { mutableStateOf(false) }
    var categoryMenuExpanded by remember { mutableStateOf(false) }

    val availableCategories = if (kind == PlannedItemKind.INCOME) incomeCategories else expenseCategories
    val validStatuses = PlannedItemStatus.validFor(kind)
    val selectedCategoryName = availableCategories.firstOrNull { it.id == categoryId }?.name ?: "None"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingItem == null) "Add Planned Item" else "Edit Planned Item") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(
                        PlannedItemKind.EXPENSE to "Outflow / Savings",
                        PlannedItemKind.INCOME to "Planned Income"
                    ).forEachIndexed { idx, (itemKind, label) ->
                        SegmentedButton(
                            selected = kind == itemKind,
                            onClick = {
                                kind = itemKind
                                categoryId = null
                                status = if (itemKind == PlannedItemKind.INCOME) {
                                    PlannedItemStatus.EXPECTED
                                } else {
                                    PlannedItemStatus.PLANNED
                                }
                                onClearError()
                            },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                        ) { Text(label, maxLines = 1) }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        onClearError()
                    },
                    label = { Text("Item name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountRaw,
                    onValueChange = {
                        amountRaw = it.filter { ch -> ch.isDigit() }
                        onClearError()
                    },
                    label = { Text("Amount (IDR)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    onClick = { pickingDate = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (kind == PlannedItemKind.INCOME) {
                            "Expected Date: ${DateFormatter.formatDate(dueDateMillis)}"
                        } else {
                            "Due Date: ${DateFormatter.formatDate(dueDateMillis)}"
                        }
                    )
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { categoryMenuExpanded = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Category: $selectedCategoryName")
                    }
                    DropdownMenu(
                        expanded = categoryMenuExpanded,
                        onDismissRequest = { categoryMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("None") },
                            onClick = {
                                categoryId = null
                                categoryMenuExpanded = false
                            }
                        )
                        availableCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat.name) },
                                onClick = {
                                    categoryId = cat.id
                                    categoryMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                if (kind == PlannedItemKind.EXPENSE) {
                    Text("Priority", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PlannedPriority.entries.forEach { prio ->
                            FilterChip(
                                selected = priority == prio,
                                onClick = { priority = prio },
                                label = { Text(prio.name.lowercase().replaceFirstChar { it.uppercase() }) }
                            )
                        }
                    }
                }

                Text("Status", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    validStatuses.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.name.lowercase().replaceFirstChar { it.uppercase() }) }
                        )
                    }
                }

                OutlinedTextField(
                    value = sourceOrPayee,
                    onValueChange = { sourceOrPayee = it },
                    label = { Text(if (kind == PlannedItemKind.INCOME) "Source (optional)" else "Payee / Biller (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(kind, name, amountRaw, dueDateMillis, categoryId, sourceOrPayee, priority, status, note)
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (pickingDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = dueDateMillis)
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        val pickedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        dueDateMillis = pickedDate.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }
                    pickingDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

