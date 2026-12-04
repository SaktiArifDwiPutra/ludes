package com.personalfinance.placeholder.presentation.transactions

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionFormDialog(
    editingTransaction: Transaction?,
    editingTransfer: TransferEditPayload?,
    activeAccounts: List<Account>,
    incomeCategories: List<Category>,
    expenseCategories: List<Category>,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSaveIncomeOrExpense: (
        editingId: String?,
        type: TransactionType,
        amountRaw: String,
        accountId: String?,
        categoryId: String?,
        description: String,
        merchant: String,
        occurredAt: Long,
        note: String
    ) -> Unit,
    onSaveTransfer: (
        editingTransferGroupId: String?,
        fromAccountId: String?,
        toAccountId: String?,
        amountRaw: String,
        feeRaw: String,
        feeCategoryId: String?,
        description: String,
        occurredAt: Long,
        note: String
    ) -> Unit
) {
    val isTransferEdit = editingTransfer != null
    val isSingleEdit = editingTransaction != null

    var selectedType by remember {
        mutableStateOf(
            when {
                isTransferEdit -> TransactionType.TRANSFER
                editingTransaction != null -> editingTransaction.type
                else -> TransactionType.EXPENSE
            }
        )
    }

    var amountRaw by remember {
        mutableStateOf(
            editingTransfer?.amount?.toString()
                ?: editingTransaction?.amount?.toString()
                ?: ""
        )
    }
    var feeRaw by remember {
        mutableStateOf(
            editingTransfer?.feeAmount?.takeIf { it > 0L }?.toString() ?: ""
        )
    }
    var selectedAccountId by remember {
        mutableStateOf(
            editingTransaction?.accountId ?: activeAccounts.firstOrNull()?.id
        )
    }
    var fromAccountId by remember {
        mutableStateOf(
            editingTransfer?.fromAccountId ?: activeAccounts.firstOrNull()?.id
        )
    }
    var toAccountId by remember {
        mutableStateOf(
            editingTransfer?.toAccountId ?: activeAccounts.getOrNull(1)?.id
        )
    }

    var selectedCategoryId by remember {
        mutableStateOf(
            editingTransaction?.categoryId
        )
    }
    var feeCategoryId by remember {
        mutableStateOf(
            editingTransfer?.feeCategoryId
                ?: expenseCategories.firstOrNull { it.name == "Bills" }?.id
                ?: expenseCategories.firstOrNull()?.id
        )
    }

    var description by remember {
        mutableStateOf(
            editingTransfer?.description
                ?: editingTransaction?.description
                ?: ""
        )
    }
    var merchant by remember {
        mutableStateOf(editingTransaction?.merchant.orEmpty())
    }
    var note by remember {
        mutableStateOf(
            editingTransfer?.note ?: editingTransaction?.note.orEmpty()
        )
    }
    var occurredAt by remember {
        mutableLongStateOf(
            editingTransfer?.occurredAt
                ?: editingTransaction?.occurredAt
                ?: System.currentTimeMillis()
        )
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val availableCategories = when (selectedType) {
        TransactionType.INCOME -> incomeCategories
        TransactionType.EXPENSE -> expenseCategories
        TransactionType.TRANSFER -> expenseCategories
    }

    val typeOptions = if (isSingleEdit) {
        listOf(TransactionType.EXPENSE, TransactionType.INCOME)
    } else if (isTransferEdit) {
        listOf(TransactionType.TRANSFER)
    } else {
        listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    isTransferEdit -> "Edit Transfer"
                    isSingleEdit -> "Edit Transaction"
                    else -> "Add Transaction"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeAccounts.isEmpty()) {
                    Text(
                        text = "Create at least one account in the Accounts tab before recording transactions.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                if (typeOptions.size > 1) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        typeOptions.forEachIndexed { index, type ->
                            SegmentedButton(
                                selected = selectedType == type,
                                onClick = {
                                    selectedType = type
                                    onClearError()
                                    if (type != TransactionType.TRANSFER &&
                                        availableCategories.none { it.id == selectedCategoryId }
                                    ) {
                                        selectedCategoryId = null
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = typeOptions.size)
                            ) {
                                Text(
                                    text = when (type) {
                                        TransactionType.INCOME -> "Income"
                                        TransactionType.EXPENSE -> "Expense"
                                        TransactionType.TRANSFER -> "Transfer"
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = amountRaw,
                    onValueChange = { input ->
                        amountRaw = input.filter { it.isDigit() }
                        onClearError()
                    },
                    label = { Text("Amount (IDR)") },
                    prefix = { Text("Rp") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedType == TransactionType.TRANSFER) {
                    if (activeAccounts.size < 2) {
                        Text(
                            text = "Transfers require at least two active accounts.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    AccountDropdownField(
                        label = "From account",
                        accounts = activeAccounts,
                        selectedAccountId = fromAccountId,
                        onSelect = {
                            fromAccountId = it
                            onClearError()
                        }
                    )

                    AccountDropdownField(
                        label = "To account",
                        accounts = activeAccounts,
                        selectedAccountId = toAccountId,
                        onSelect = {
                            toAccountId = it
                            onClearError()
                        }
                    )

                    OutlinedTextField(
                        value = feeRaw,
                        onValueChange = { input ->
                            feeRaw = input.filter { it.isDigit() }
                            onClearError()
                        },
                        label = { Text("Transfer fee (optional)") },
                        placeholder = { Text("0") },
                        prefix = { Text("Rp") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (feeRaw.isNotBlank() && (feeRaw.toLongOrNull() ?: 0L) > 0L) {
                        Text(
                            text = "Fee category (recorded as expense)",
                            style = MaterialTheme.typography.labelMedium
                        )
                        CategoryChipRow(
                            categories = expenseCategories,
                            selectedCategoryId = feeCategoryId,
                            onSelect = { feeCategoryId = it }
                        )
                    }

                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            description = it
                            onClearError()
                        },
                        label = { Text("Description (optional)") },
                        placeholder = { Text("Auto-filled as From → To") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    AccountDropdownField(
                        label = "Account",
                        accounts = activeAccounts,
                        selectedAccountId = selectedAccountId,
                        onSelect = {
                            selectedAccountId = it
                            onClearError()
                        }
                    )

                    Text(text = "Category", style = MaterialTheme.typography.labelMedium)
                    CategoryChipRow(
                        categories = availableCategories,
                        selectedCategoryId = selectedCategoryId,
                        onSelect = { selectedCategoryId = it }
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            description = it
                            onClearError()
                        },
                        label = { Text("Description") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = merchant,
                        onValueChange = { merchant = it },
                        label = { Text("Merchant (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(text = "Date & time", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(DateFormatter.formatDate(occurredAt))
                    }
                    OutlinedButton(
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(0.75f)
                    ) {
                        Text(DateFormatter.formatTime(occurredAt))
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = activeAccounts.isNotEmpty() &&
                    (selectedType != TransactionType.TRANSFER || activeAccounts.size >= 2),
                onClick = {
                    if (selectedType == TransactionType.TRANSFER) {
                        onSaveTransfer(
                            editingTransfer?.transferGroupId,
                            fromAccountId,
                            toAccountId,
                            amountRaw,
                            feeRaw,
                            feeCategoryId,
                            description,
                            occurredAt,
                            note
                        )
                    } else {
                        onSaveIncomeOrExpense(
                            editingTransaction?.id,
                            selectedType,
                            amountRaw,
                            selectedAccountId,
                            selectedCategoryId,
                            description,
                            merchant,
                            occurredAt,
                            note
                        )
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (showDatePicker) {
        val zone = ZoneId.systemDefault()
        val currentZoned = Instant.ofEpochMilli(occurredAt).atZone(zone)
        val initialUtcMillis = currentZoned.toLocalDate()
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMillis)

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    val selectedMillis = datePickerState.selectedDateMillis
                    if (selectedMillis != null) {
                        val pickedDate = Instant.ofEpochMilli(selectedMillis)
                            .atZone(ZoneOffset.UTC)
                            .toLocalDate()
                        occurredAt = pickedDate.atTime(currentZoned.toLocalTime())
                            .atZone(zone)
                            .toInstant()
                            .toEpochMilli()
                    }
                    showDatePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val zone = ZoneId.systemDefault()
        val currentZoned = Instant.ofEpochMilli(occurredAt).atZone(zone)
        val timePickerState = rememberTimePickerState(
            initialHour = currentZoned.hour,
            initialMinute = currentZoned.minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(onClick = {
                    val pickedTime = LocalTime.of(timePickerState.hour, timePickerState.minute)
                    occurredAt = currentZoned.toLocalDate()
                        .atTime(pickedTime)
                        .atZone(zone)
                        .toInstant()
                        .toEpochMilli()
                    showTimePicker = false
                }) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AccountDropdownField(
    label: String,
    accounts: List<Account>,
    selectedAccountId: String?,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = accounts.firstOrNull { it.id == selectedAccountId }?.name ?: "Select account"

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("$label: $selectedName")
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            accounts.forEach { account ->
                DropdownMenuItem(
                    text = { Text(account.name) },
                    onClick = {
                        expanded = false
                        onSelect(account.id)
                    }
                )
            }
        }
    }
}

@Composable
private fun CategoryChipRow(
    categories: List<Category>,
    selectedCategoryId: String?,
    onSelect: (String?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selectedCategoryId == null,
            onClick = { onSelect(null) },
            label = { Text("Uncategorized") }
        )
        categories.forEach { category ->
            FilterChip(
                selected = selectedCategoryId == category.id,
                onClick = { onSelect(category.id) },
                label = { Text(category.name) }
            )
        }
    }
}

@Composable
fun TransactionDetailDialog(
    item: TransactionItemUi,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onToggleReview: () -> Unit,
    onRequestDelete: () -> Unit
) {
    val tx = item.transaction
    val typeLabel = when (tx.type) {
        TransactionType.INCOME -> "Income"
        TransactionType.EXPENSE -> "Expense"
        TransactionType.TRANSFER -> when (tx.transferDirection) {
            TransferDirection.OUTGOING -> "Transfer (Outgoing)"
            TransferDirection.INCOMING -> "Transfer (Incoming)"
            null -> "Transfer"
        }
    }
    val sourceLabel = when (tx.source) {
        TransactionSource.MANUAL -> "Manual"
        TransactionSource.NOTIFICATION -> "Notification"
        TransactionSource.IMPORT -> "Import"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tx.description) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = IdrFormatter.format(tx.amount),
                    style = MaterialTheme.typography.headlineMedium
                )
                HorizontalDivider()
                DetailLine("Type", typeLabel)
                DetailLine("Account", item.accountName)
                if (tx.type != TransactionType.TRANSFER) {
                    DetailLine("Category", item.categoryName ?: "Uncategorized")
                }
                tx.merchant?.let { DetailLine("Merchant", it) }
                DetailLine("Date & Time", DateFormatter.formatDateTime(tx.occurredAt))
                DetailLine("Source", sourceLabel)
                tx.sourcePackage?.let { DetailLine("Source App", it) }
                DetailLine(
                    "Status",
                    when (tx.reviewStatus) {
                        ReviewStatus.VERIFIED -> "Verified"
                        ReviewStatus.NEEDS_REVIEW -> "Needs review"
                        ReviewStatus.DISMISSED -> "Dismissed"
                    }
                )
                tx.note?.let { DetailLine("Note", it) }
                if (tx.transferGroupId != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (tx.type == TransactionType.TRANSFER) {
                            "Linked transfer: editing or deleting applies to both accounts and any attached transfer fee."
                        } else {
                            "Linked to a transfer group. Deleting removes the transfer pair as well."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onToggleReview) {
                    Text(
                        if (tx.reviewStatus == ReviewStatus.NEEDS_REVIEW) "Mark verified" else "Flag review"
                    )
                }
                Button(onClick = onEdit) {
                    Text("Edit")
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onRequestDelete) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

