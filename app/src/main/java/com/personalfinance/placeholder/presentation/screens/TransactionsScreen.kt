package com.personalfinance.placeholder.presentation.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection
import com.personalfinance.placeholder.presentation.components.SectionPlaceholderState
import com.personalfinance.placeholder.presentation.theme.FinanceTheme
import com.personalfinance.placeholder.presentation.transactions.DateRangePreset
import com.personalfinance.placeholder.presentation.transactions.TransactionDetailDialog
import com.personalfinance.placeholder.presentation.transactions.TransactionFormDialog
import com.personalfinance.placeholder.presentation.transactions.TransactionItemUi
import com.personalfinance.placeholder.presentation.transactions.TransactionsUiState
import com.personalfinance.placeholder.presentation.transactions.TransactionsViewModel
import com.personalfinance.placeholder.presentation.transactions.TransferEditPayload

@Composable
fun TransactionsScreen(
    modifier: Modifier = Modifier,
    viewModel: TransactionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showFormDialog by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<Transaction?>(null) }
    var editingTransfer by remember { mutableStateOf<TransferEditPayload?>(null) }
    var selectedDetailItem by remember { mutableStateOf<TransactionItemUi?>(null) }
    var pendingDeleteTransaction by remember { mutableStateOf<Transaction?>(null) }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                editingTransaction = null
                editingTransfer = null
                viewModel.clearFormError()
                showFormDialog = true
            }) {
                Icon(imageVector = Icons.Outlined.Add, contentDescription = "Add transaction")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SearchAndFilterHeader(
                uiState = uiState,
                onSearchChange = viewModel::updateSearchQuery,
                onTypeSelect = viewModel::selectTypeFilter,
                onDatePresetSelect = viewModel::selectDatePreset,
                onAccountSelect = viewModel::selectAccountFilter,
                onCategorySelect = viewModel::selectCategoryFilter,
                onSourceSelect = viewModel::selectSourceFilter,
                onToggleNeedsReview = viewModel::toggleNeedsReviewFilter,
                onClearFilters = viewModel::clearAllFilters
            )

            when {
                uiState.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }

                uiState.dayGroups.isEmpty() -> {
                    val hasFilters = uiState.filter.hasActiveFilters
                    SectionPlaceholderState(
                        icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                        title = if (hasFilters) "No matching transactions" else "No transactions yet",
                        description = if (hasFilters) {
                            "No recorded transactions match your current search or filters."
                        } else {
                            "Record manual income, expenses, or transfers between your accounts. All entries stay locally on your device."
                        },
                        nextStepHint = if (hasFilters) {
                            "Tap \"Clear filters\" above to view all entries"
                        } else if (uiState.activeAccounts.isEmpty()) {
                            "Create an account in the Accounts tab first, then tap + here"
                        } else {
                            "Tap + to add your first transaction or transfer"
                        }
                    )
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.dayGroups.forEach { dayGroup ->
                            item(key = "header_${dayGroup.date}") {
                                Text(
                                    text = dayGroup.formattedDate,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                                )
                            }
                            items(
                                items = dayGroup.items,
                                key = { it.transaction.id }
                            ) { item ->
                                TransactionRowItem(
                                    item = item,
                                    onClick = { selectedDetailItem = item }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormDialog) {
        TransactionFormDialog(
            editingTransaction = editingTransaction,
            editingTransfer = editingTransfer,
            activeAccounts = uiState.activeAccounts,
            incomeCategories = uiState.incomeCategories,
            expenseCategories = uiState.expenseCategories,
            errorMessage = uiState.formErrorMessage,
            onClearError = viewModel::clearFormError,
            onDismiss = {
                showFormDialog = false
                editingTransaction = null
                editingTransfer = null
                viewModel.clearFormError()
            },
            onSaveIncomeOrExpense = { id, type, amountRaw, accountId, categoryId, desc, merchant, occurredAt, note ->
                viewModel.saveIncomeOrExpense(
                    editingId = id,
                    type = type,
                    amountRaw = amountRaw,
                    accountId = accountId,
                    categoryId = categoryId,
                    description = desc,
                    merchant = merchant,
                    occurredAt = occurredAt,
                    note = note,
                    onSuccess = {
                        showFormDialog = false
                        editingTransaction = null
                    }
                )
            },
            onSaveTransfer = { groupId, fromId, toId, amountRaw, feeRaw, feeCategoryId, desc, occurredAt, note ->
                viewModel.saveTransfer(
                    editingTransferGroupId = groupId,
                    fromAccountId = fromId,
                    toAccountId = toId,
                    amountRaw = amountRaw,
                    feeRaw = feeRaw,
                    feeCategoryId = feeCategoryId,
                    description = desc,
                    occurredAt = occurredAt,
                    note = note,
                    onSuccess = {
                        showFormDialog = false
                        editingTransfer = null
                    }
                )
            }
        )
    }

    selectedDetailItem?.let { item ->
        val tx = item.transaction
        TransactionDetailDialog(
            item = item,
            onDismiss = { selectedDetailItem = null },
            onEdit = {
                selectedDetailItem = null
                viewModel.clearFormError()
                val groupId = tx.transferGroupId
                if (groupId != null) {
                    viewModel.loadTransferForEdit(groupId) { payload ->
                        editingTransaction = null
                        editingTransfer = payload
                        showFormDialog = true
                    }
                } else {
                    editingTransfer = null
                    editingTransaction = tx
                    showFormDialog = true
                }
            },
            onToggleReview = {
                viewModel.toggleReviewStatus(tx)
                selectedDetailItem = null
            },
            onRequestDelete = {
                selectedDetailItem = null
                pendingDeleteTransaction = tx
            }
        )
    }

    pendingDeleteTransaction?.let { tx ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTransaction = null },
            title = { Text("Delete transaction?") },
            text = {
                Text(
                    if (tx.transferGroupId != null) {
                        "Delete \"${tx.description}\"? This removes both accounts' linked transfer entries and any attached transfer fee."
                    } else {
                        "Delete \"${tx.description}\" (${IdrFormatter.format(tx.amount)})? This will update your recorded account balance."
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteTransaction(tx.id)
                    pendingDeleteTransaction = null
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTransaction = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    uiState.learnRulePrompt?.let { prompt ->
        var rulePattern by remember(prompt) { mutableStateOf(prompt.keyword) }
        AlertDialog(
            onDismissRequest = viewModel::dismissLearnRulePrompt,
            title = { Text("Apply to future transactions?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "You changed this transaction's category to \"${prompt.targetCategoryName}\". Create a rule for future matching transactions? Past transactions will not be altered.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = rulePattern,
                        onValueChange = { rulePattern = it },
                        label = { Text("Merchant or keyword pattern") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.confirmLearnRuleFromCorrection(rulePattern) }) {
                    Text("Create rule")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissLearnRulePrompt) {
                    Text("This transaction only")
                }
            }
        )
    }
}

@Composable
private fun SearchAndFilterHeader(
    uiState: TransactionsUiState,
    onSearchChange: (String) -> Unit,
    onTypeSelect: (TransactionType?) -> Unit,
    onDatePresetSelect: (DateRangePreset) -> Unit,
    onAccountSelect: (String?) -> Unit,
    onCategorySelect: (String?) -> Unit,
    onSourceSelect: (TransactionSource?) -> Unit,
    onToggleNeedsReview: (Boolean) -> Unit,
    onClearFilters: () -> Unit
) {
    var showAccountMenu by remember { mutableStateOf(false) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showDateMenu by remember { mutableStateOf(false) }
    var showSourceMenu by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = uiState.filter.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search merchant, description, or note") },
            leadingIcon = {
                Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
            },
            trailingIcon = {
                if (uiState.filter.searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(imageVector = Icons.Outlined.Clear, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(
                null to "All",
                TransactionType.EXPENSE to "Expense",
                TransactionType.INCOME to "Income",
                TransactionType.TRANSFER to "Transfer"
            ).forEach { (type, label) ->
                FilterChip(
                    selected = uiState.filter.type == type,
                    onClick = { onTypeSelect(type) },
                    label = { Text(label) }
                )
            }

            Box {
                FilterChip(
                    selected = uiState.datePreset != DateRangePreset.ALL,
                    onClick = { showDateMenu = true },
                    label = { Text(uiState.datePreset.label) }
                )
                DropdownMenu(
                    expanded = showDateMenu,
                    onDismissRequest = { showDateMenu = false }
                ) {
                    DateRangePreset.entries.forEach { preset ->
                        DropdownMenuItem(
                            text = { Text(preset.label) },
                            onClick = {
                                showDateMenu = false
                                onDatePresetSelect(preset)
                            }
                        )
                    }
                }
            }

            Box {
                val selectedAccountName = uiState.allAccounts
                    .firstOrNull { it.id == uiState.filter.accountId }?.name
                FilterChip(
                    selected = uiState.filter.accountId != null,
                    onClick = { showAccountMenu = true },
                    label = { Text(selectedAccountName ?: "Account") }
                )
                DropdownMenu(
                    expanded = showAccountMenu,
                    onDismissRequest = { showAccountMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("All accounts") },
                        onClick = {
                            showAccountMenu = false
                            onAccountSelect(null)
                        }
                    )
                    uiState.allAccounts.forEach { account ->
                        DropdownMenuItem(
                            text = { Text(account.name) },
                            onClick = {
                                showAccountMenu = false
                                onAccountSelect(account.id)
                            }
                        )
                    }
                }
            }

            Box {
                val selectedCategoryName = uiState.allCategories
                    .firstOrNull { it.id == uiState.filter.categoryId }?.name
                FilterChip(
                    selected = uiState.filter.categoryId != null,
                    onClick = { showCategoryMenu = true },
                    label = { Text(selectedCategoryName ?: "Category") }
                )
                DropdownMenu(
                    expanded = showCategoryMenu,
                    onDismissRequest = { showCategoryMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("All categories") },
                        onClick = {
                            showCategoryMenu = false
                            onCategorySelect(null)
                        }
                    )
                    uiState.allCategories.forEach { category ->
                        DropdownMenuItem(
                            text = { Text(category.name) },
                            onClick = {
                                showCategoryMenu = false
                                onCategorySelect(category.id)
                            }
                        )
                    }
                }
            }

            Box {
                val sourceLabel = when (uiState.filter.source) {
                    null -> "Source"
                    TransactionSource.MANUAL -> "Manual"
                    TransactionSource.NOTIFICATION -> "Notification"
                    TransactionSource.IMPORT -> "Import"
                }
                FilterChip(
                    selected = uiState.filter.source != null,
                    onClick = { showSourceMenu = true },
                    label = { Text(sourceLabel) }
                )
                DropdownMenu(
                    expanded = showSourceMenu,
                    onDismissRequest = { showSourceMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("All sources") },
                        onClick = {
                            showSourceMenu = false
                            onSourceSelect(null)
                        }
                    )
                    TransactionSource.entries.forEach { src ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    when (src) {
                                        TransactionSource.MANUAL -> "Manual"
                                        TransactionSource.NOTIFICATION -> "Notification"
                                        TransactionSource.IMPORT -> "Import"
                                    }
                                )
                            },
                            onClick = {
                                showSourceMenu = false
                                onSourceSelect(src)
                            }
                        )
                    }
                }
            }

            FilterChip(
                selected = uiState.filter.onlyNeedsReview,
                onClick = { onToggleNeedsReview(!uiState.filter.onlyNeedsReview) },
                label = { Text("Needs review") }
            )

            if (uiState.filter.hasActiveFilters) {
                TextButton(onClick = onClearFilters) {
                    Text("Clear filters")
                }
            }
        }
        HorizontalDivider()
    }
}

@Composable
private fun TransactionRowItem(
    item: TransactionItemUi,
    onClick: () -> Unit
) {
    val tx = item.transaction
    val semanticColors = FinanceTheme.semanticColors

    val amountColor = when (tx.type) {
        TransactionType.INCOME -> semanticColors.income
        TransactionType.EXPENSE -> semanticColors.expense
        TransactionType.TRANSFER -> semanticColors.transfer
    }

    val amountText = when (tx.type) {
        TransactionType.INCOME -> IdrFormatter.format(tx.amount, includePlusSign = true)
        TransactionType.EXPENSE -> IdrFormatter.format(-tx.amount)
        TransactionType.TRANSFER -> when (tx.transferDirection) {
            TransferDirection.OUTGOING -> "-${IdrFormatter.format(tx.amount)}"
            TransferDirection.INCOMING -> "+${IdrFormatter.format(tx.amount)}"
            null -> IdrFormatter.format(tx.amount)
        }
    }

    val subtitleParts = buildList {
        add(item.accountName)
        if (tx.type == TransactionType.TRANSFER) {
            add(
                when (tx.transferDirection) {
                    TransferDirection.OUTGOING -> "Transfer Out"
                    TransferDirection.INCOMING -> "Transfer In"
                    null -> "Transfer"
                }
            )
        } else {
            add(item.categoryName ?: "Uncategorized")
        }
        tx.merchant?.takeIf { tx.type != TransactionType.TRANSFER }?.let { add(it) }
        add(DateFormatter.formatTime(tx.occurredAt))
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = tx.description,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (tx.reviewStatus == ReviewStatus.NEEDS_REVIEW) {
                        Surface(
                            color = semanticColors.warningContainer,
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Text(
                                text = "Review",
                                style = MaterialTheme.typography.labelSmall,
                                color = semanticColors.warning,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitleParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = amountColor
                )
                Text(
                    text = when (tx.source) {
                        TransactionSource.MANUAL -> "Manual"
                        TransactionSource.NOTIFICATION -> "Auto"
                        TransactionSource.IMPORT -> "Import"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
