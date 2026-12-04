package com.personalfinance.placeholder.presentation.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.sheet.CalculationBlock
import com.personalfinance.placeholder.domain.sheet.CalculationSheet
import com.personalfinance.placeholder.domain.sheet.MoneyRange
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

fun formatMoneyRange(range: MoneyRange, includePlusSignForPositive: Boolean = false): String =
    if (range.isExact) {
        IdrFormatter.format(range.min, includePlusSign = includePlusSignForPositive)
    } else {
        "${IdrFormatter.format(range.min, includePlusSign = includePlusSignForPositive)} – ${IdrFormatter.format(range.max, includePlusSign = includePlusSignForPositive)}"
    }

@Composable
fun SheetFormDialog(
    editingSheet: CalculationSheet?,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, starterText: String?) -> Unit
) {
    var title by remember { mutableStateOf(editingSheet?.title ?: "") }
    var description by remember { mutableStateOf(editingSheet?.description ?: "") }
    var includeExampleStarter by remember { mutableStateOf(editingSheet == null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingSheet == null) "New Calculation Sheet" else "Edit Sheet Details") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        onClearError()
                    },
                    label = { Text("Sheet title (e.g. Januari 2027)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (editingSheet == null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Start with a sample block",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = includeExampleStarter,
                            onCheckedChange = { includeExampleStarter = it }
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
                    val starter = if (editingSheet == null && includeExampleStarter) {
                        "700000\n-250000 (Abang)\n-100000 (Irl)\n-280000 (SPYL)\n-38000 (TPYL)"
                    } else {
                        null
                    }
                    onSave(title, description, starter)
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun BlockFormDialog(
    editingBlock: CalculationBlock?,
    candidateSourceBlocks: List<CalculationBlock>,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (title: String, description: String, sourceBlockId: String?) -> Unit
) {
    var title by remember { mutableStateOf(editingBlock?.title ?: "") }
    var description by remember { mutableStateOf(editingBlock?.description ?: "") }
    var sourceBlockId by remember { mutableStateOf(editingBlock?.sourceBlockId) }
    var sourceDropdownExpanded by remember { mutableStateOf(false) }

    val selectedSourceTitle = sourceBlockId?.let { id ->
        candidateSourceBlocks.firstOrNull { it.id == id }?.title
    } ?: "Independent (starts at block line 1)"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingBlock == null) "New Calculation Block" else "Edit Block") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        onClearError()
                    },
                    label = { Text("Block title (e.g. Pengeluaran Awal, Simulasi Cair)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (candidateSourceBlocks.isNotEmpty()) {
                    Text(
                        text = "Starting Balance Source",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { sourceDropdownExpanded = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(selectedSourceTitle, maxLines = 1)
                        }
                        DropdownMenu(
                            expanded = sourceDropdownExpanded,
                            onDismissRequest = { sourceDropdownExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Independent (none)") },
                                onClick = {
                                    sourceBlockId = null
                                    sourceDropdownExpanded = false
                                    onClearError()
                                }
                            )
                            candidateSourceBlocks.forEach { candidate ->
                                DropdownMenuItem(
                                    text = { Text("Link ending balance of: ${candidate.title}") },
                                    onClick = {
                                        sourceBlockId = candidate.id
                                        sourceDropdownExpanded = false
                                        onClearError()
                                    }
                                )
                            }
                        }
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
            Button(onClick = { onSave(title, description, sourceBlockId) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun RangeHelperDialog(
    onDismiss: () -> Unit,
    onInsertLine: (rawText: String, minAmount: Long, maxAmount: Long) -> Unit
) {
    var isPositive by remember { mutableStateOf(true) }
    var minRaw by remember { mutableStateOf("") }
    var maxRaw by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Insert Estimate Range") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf(true to "Income (+)", false to "Expense (-)").forEachIndexed { idx, (pos, text) ->
                        SegmentedButton(
                            selected = isPositive == pos,
                            onClick = { isPositive = pos },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                        ) { Text(text) }
                    }
                }
                OutlinedTextField(
                    value = minRaw,
                    onValueChange = {
                        minRaw = it.filter { c -> c.isDigit() }
                        localError = null
                    },
                    label = { Text("Minimum (IDR)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = maxRaw,
                    onValueChange = {
                        maxRaw = it.filter { c -> c.isDigit() }
                        localError = null
                    },
                    label = { Text("Maximum (IDR)") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label (optional, e.g. Bonus)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (localError != null) {
                    Text(
                        text = localError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val minVal = minRaw.toLongOrNull()
                    val maxVal = maxRaw.toLongOrNull()
                    if (minVal == null || maxVal == null || minVal <= 0L || maxVal < minVal) {
                        localError = "Enter positive whole rupiah amounts with min <= max."
                    } else {
                        val sign = if (isPositive) "+" else "-"
                        val minStr = IdrFormatter.format(minVal).removePrefix("Rp")
                        val maxStr = IdrFormatter.format(maxVal).removePrefix("Rp")
                        val labelSuffix = label.trim().takeIf { it.isNotEmpty() }?.let { " ($it)" } ?: ""
                        onInsertLine("$sign$minStr..$maxStr$labelSuffix", minVal, maxVal)
                    }
                }
            ) { Text("Add") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleDateDialog(
    title: String,
    initialStartMillis: Long?,
    initialEndMillis: Long?,
    initialReminderEnabled: Boolean,
    defaultPickerMillis: Long,
    onDismiss: () -> Unit,
    onSave: (startMillis: Long?, endMillis: Long?, reminderEnabled: Boolean) -> Unit
) {
    var startMillis by remember { mutableStateOf(initialStartMillis) }
    var endMillis by remember { mutableStateOf(initialEndMillis) }
    var reminderEnabled by remember { mutableStateOf(initialReminderEnabled) }
    var pickingStart by remember { mutableStateOf(false) }
    var pickingEnd by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { pickingStart = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        startMillis?.let { "Date / Start: ${DateFormatter.formatDate(it)}" }
                            ?: "Select date"
                    )
                }
                if (startMillis != null) {
                    OutlinedButton(
                        onClick = { pickingEnd = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            endMillis?.let { "End date: ${DateFormatter.formatDate(it)}" }
                                ?: "Add optional end date (range)"
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Optional reminder marker",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = reminderEnabled,
                            onCheckedChange = { reminderEnabled = it }
                        )
                    }
                    TextButton(
                        onClick = {
                            startMillis = null
                            endMillis = null
                            reminderEnabled = false
                        }
                    ) { Text("Clear date") }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(startMillis, endMillis, reminderEnabled) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (pickingStart) {
        val state = rememberDatePickerState(initialSelectedDateMillis = startMillis ?: defaultPickerMillis)
        DatePickerDialog(
            onDismissRequest = { pickingStart = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        val pickedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        startMillis = pickedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }
                    pickingStart = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingStart = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }

    if (pickingEnd) {
        val state = rememberDatePickerState(initialSelectedDateMillis = endMillis ?: startMillis ?: defaultPickerMillis)
        DatePickerDialog(
            onDismissRequest = { pickingEnd = false },
            confirmButton = {
                TextButton(onClick = {
                    val millis = state.selectedDateMillis
                    if (millis != null) {
                        val pickedDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        endMillis = pickedDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }
                    pickingEnd = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickingEnd = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
fun LineTextEditDialog(
    title: String,
    initialText: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by remember { mutableStateOf(initialText) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text("Operation line (e.g. -50000 (Jajan))") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(value) }) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

