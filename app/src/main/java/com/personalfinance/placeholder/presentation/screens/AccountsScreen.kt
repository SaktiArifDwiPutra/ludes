package com.personalfinance.placeholder.presentation.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Wallet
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.model.AccountOwnershipIdentifier
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.AccountWithBalance
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.presentation.accounts.AccountOwnershipDialog
import com.personalfinance.placeholder.presentation.accounts.AccountsViewModel
import com.personalfinance.placeholder.presentation.components.SectionPlaceholderState

private data class AccountPreset(
    val label: String,
    val type: AccountType
)

private val accountPresets = listOf(
    AccountPreset("BCA / myBCA", AccountType.BANK),
    AccountPreset("SeaBank", AccountType.BANK),
    AccountPreset("DANA", AccountType.EWALLET),
    AccountPreset("GoPay", AccountType.EWALLET),
    AccountPreset("OVO", AccountType.EWALLET),
    AccountPreset("ShopeePay", AccountType.EWALLET),
    AccountPreset("Cash", AccountType.CASH)
)

@Composable
fun AccountsScreen(
    modifier: Modifier = Modifier,
    viewModel: AccountsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<AccountWithBalance?>(null) }
    var adjustingAccount by remember { mutableStateOf<AccountWithBalance?>(null) }
    var ownershipAccount by remember { mutableStateOf<AccountWithBalance?>(null) }
    var deletingAccount by remember { mutableStateOf<AccountWithBalance?>(null) }

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearError()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(imageVector = Icons.Outlined.Add, contentDescription = "Add account")
            }
        }
    ) { innerPadding ->
        when {
            uiState.isLoading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            uiState.accounts.isEmpty() && !uiState.showArchived -> {
                SectionPlaceholderState(
                    icon = Icons.Outlined.AccountBalanceWallet,
                    title = "No accounts yet",
                    description = "Add your bank accounts, e-wallets, or cash wallet to start tracking balances offline.",
                    nextStepHint = "Tap + to add BCA, SeaBank, DANA, GoPay, Cash, or a custom account",
                    modifier = Modifier.padding(innerPadding)
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        RecordedTotalHeader(
                            totalBalance = uiState.totalActiveBalance,
                            activeCount = uiState.activeAccountCount,
                            showArchived = uiState.showArchived,
                            onToggleShowArchived = viewModel::toggleShowArchived
                        )
                    }

                    if (uiState.accounts.isEmpty()) {
                        item {
                            Text(
                                text = "No accounts match the current filter.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 24.dp)
                            )
                        }
                    } else {
                        items(
                            items = uiState.accounts,
                            key = { it.account.id }
                        ) { item ->
                            val accountOwnerships = uiState.ownershipIdentifiersByAccount[item.account.id].orEmpty()
                            AccountRowCard(
                                item = item,
                                ownershipIdentifiers = accountOwnerships,
                                onEdit = { editingAccount = item },
                                onAdjustBalance = { adjustingAccount = item },
                                onManageOwnership = { ownershipAccount = item },
                                onToggleArchive = {
                                    viewModel.setArchived(item.account.id, !item.account.isArchived)
                                },
                                onDelete = { deletingAccount = item }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        AccountEditorDialog(
            initialAccount = null,
            onDismiss = { showCreateDialog = false },
            onSave = { name, type, openingBalanceRaw, mode ->
                viewModel.createAccount(
                    name = name,
                    type = type,
                    openingBalanceRaw = openingBalanceRaw,
                    balanceMode = mode,
                    onSuccess = { showCreateDialog = false }
                )
            }
        )
    }

    editingAccount?.let { account ->
        AccountEditorDialog(
            initialAccount = account,
            onDismiss = { editingAccount = null },
            onSave = { name, type, _, mode ->
                viewModel.updateAccount(
                    id = account.account.id,
                    name = name,
                    type = type,
                    balanceMode = mode,
                    onSuccess = { editingAccount = null }
                )
            }
        )
    }

    adjustingAccount?.let { account ->
        AdjustBalanceDialog(
            account = account,
            onDismiss = { adjustingAccount = null },
            onConfirm = { newBalanceRaw, note ->
                viewModel.updateBalance(
                    account = account,
                    targetBalanceRaw = newBalanceRaw,
                    note = note,
                    onSuccess = { adjustingAccount = null }
                )
            }
        )
    }

    ownershipAccount?.let { account ->
        val identifiers = uiState.ownershipIdentifiersByAccount[account.account.id].orEmpty()
        AccountOwnershipDialog(
            account = account.account,
            identifiers = identifiers,
            onDismiss = { ownershipAccount = null },
            onSaveIdentifier = { id, inst, owner, accNum, masked, alias, verified, onDone ->
                viewModel.saveOwnershipIdentifier(
                    id = id,
                    accountId = account.account.id,
                    institutionName = inst,
                    ownerName = owner,
                    accountIdentifier = accNum,
                    maskedIdentifier = masked,
                    alias = alias,
                    isVerified = verified,
                    onSuccess = onDone
                )
            },
            onToggleVerified = viewModel::setOwnershipVerified,
            onDeleteIdentifier = viewModel::deleteOwnershipIdentifier
        )
    }

    deletingAccount?.let { account ->
        AlertDialog(
            onDismissRequest = { deletingAccount = null },
            title = { Text("Delete account?") },
            text = {
                Text(
                    "Delete \"${account.account.name}\"? Accounts with existing transactions cannot be deleted and should be archived instead."
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteAccount(account.account.id)
                    deletingAccount = null
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingAccount = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun RecordedTotalHeader(
    totalBalance: Long,
    activeCount: Int,
    showArchived: Boolean,
    onToggleShowArchived: (Boolean) -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Combined Recorded Balance ($activeCount active)",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = IdrFormatter.format(totalBalance),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Estimated from opening balances, recorded entries, and manual confirmations — not a live bank balance.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Show archived accounts",
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = showArchived,
                    onCheckedChange = onToggleShowArchived
                )
            }
        }
    }
}

@Composable
private fun AccountRowCard(
    item: AccountWithBalance,
    ownershipIdentifiers: List<AccountOwnershipIdentifier>,
    onEdit: () -> Unit,
    onAdjustBalance: () -> Unit,
    onManageOwnership: () -> Unit,
    onToggleArchive: () -> Unit,
    onDelete: () -> Unit
) {
    val account = item.account
    var menuExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = accountTypeIcon(account.type),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = account.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${accountTypeLabel(account.type)} • ${balanceModeLabel(account.balanceMode)}" +
                            if (account.isArchived) " • Archived" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(
                            imageVector = Icons.Outlined.MoreVert,
                            contentDescription = "Account actions for ${account.name}"
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit details") },
                            onClick = {
                                menuExpanded = false
                                onEdit()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Manage ownership IDs") },
                            onClick = {
                                menuExpanded = false
                                onManageOwnership()
                            }
                        )
                        if (account.balanceMode != BalanceMode.CALCULATED) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (account.balanceMode == BalanceMode.MANUAL) {
                                            "Update balance"
                                        } else {
                                            "Record balance adjustment"
                                        }
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onAdjustBalance()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (account.isArchived) "Unarchive" else "Archive") },
                            onClick = {
                                menuExpanded = false
                                onToggleArchive()
                            }
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            onClick = {
                                menuExpanded = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = IdrFormatter.format(item.displayBalance),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            account.lastConfirmedAt?.let { confirmedAt ->
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Last confirmed: ${DateFormatter.formatDateTime(confirmedAt)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (ownershipIdentifiers.isNotEmpty()) {
                val verifiedCount = ownershipIdentifiers.count { it.isVerified }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${ownershipIdentifiers.size} ownership ID(s) • $verifiedCount verified",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun AccountEditorDialog(
    initialAccount: AccountWithBalance?,
    onDismiss: () -> Unit,
    onSave: (name: String, type: AccountType, openingBalanceRaw: String, mode: BalanceMode) -> Unit
) {
    val isEditing = initialAccount != null
    var name by remember { mutableStateOf(initialAccount?.account?.name.orEmpty()) }
    var selectedType by remember { mutableStateOf(initialAccount?.account?.type ?: AccountType.BANK) }
    var openingBalanceRaw by remember {
        mutableStateOf(initialAccount?.account?.openingBalance?.toString() ?: "")
    }
    var selectedMode by remember {
        mutableStateOf(initialAccount?.account?.balanceMode ?: BalanceMode.CALCULATED)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Edit Account" else "New Account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!isEditing) {
                    Text(
                        text = "Quick presets",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        accountPresets.forEach { preset ->
                            SuggestionChip(
                                onClick = {
                                    name = preset.label
                                    selectedType = preset.type
                                },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Account name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(text = "Type", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AccountType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(accountTypeLabel(type)) }
                        )
                    }
                }

                if (!isEditing) {
                    OutlinedTextField(
                        value = openingBalanceRaw,
                        onValueChange = { input ->
                            openingBalanceRaw = input.filter { it.isDigit() }
                        },
                        label = { Text("Opening balance (IDR)") },
                        placeholder = { Text("0") },
                        prefix = { Text("Rp") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text(text = "Balance mode", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BalanceMode.entries.forEach { mode ->
                        FilterChip(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode },
                            label = { Text(balanceModeLabel(mode)) }
                        )
                    }
                }
                Text(
                    text = balanceModeDescription(selectedMode),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(name, selectedType, openingBalanceRaw, selectedMode)
            }) {
                Text(if (isEditing) "Save" else "Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun AdjustBalanceDialog(
    account: AccountWithBalance,
    onDismiss: () -> Unit,
    onConfirm: (newBalanceRaw: String, note: String) -> Unit
) {
    var balanceRaw by remember { mutableStateOf(account.displayBalance.toString()) }
    var note by remember { mutableStateOf("") }
    val isHybrid = account.account.balanceMode == BalanceMode.HYBRID

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isHybrid) "Record Balance Adjustment" else "Update Confirmed Balance") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isHybrid) {
                        "Current computed balance: ${IdrFormatter.format(account.computedBalance)}. Entering a new target creates an explicit adjustment entry without changing past transactions."
                    } else {
                        "Enter the current balance for ${account.account.name}."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = balanceRaw,
                    onValueChange = { input -> balanceRaw = input.filter { it.isDigit() } },
                    label = { Text("Actual confirmed balance (IDR)") },
                    prefix = { Text("Rp") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                if (isHybrid) {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Reason / note (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(balanceRaw, note) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun accountTypeIcon(type: AccountType): ImageVector = when (type) {
    AccountType.BANK -> Icons.Outlined.AccountBalance
    AccountType.EWALLET -> Icons.Outlined.Wallet
    AccountType.CASH -> Icons.Outlined.Payments
    AccountType.CUSTOM -> Icons.Outlined.AccountBalanceWallet
}

private fun accountTypeLabel(type: AccountType): String = when (type) {
    AccountType.BANK -> "Bank"
    AccountType.EWALLET -> "E-Wallet"
    AccountType.CASH -> "Cash"
    AccountType.CUSTOM -> "Custom"
}

private fun balanceModeLabel(mode: BalanceMode): String = when (mode) {
    BalanceMode.MANUAL -> "Manual"
    BalanceMode.CALCULATED -> "Calculated"
    BalanceMode.HYBRID -> "Hybrid"
}

private fun balanceModeDescription(mode: BalanceMode): String = when (mode) {
    BalanceMode.MANUAL -> "Manual: you update the recorded balance yourself."
    BalanceMode.CALCULATED -> "Calculated: computed from opening balance plus transactions."
    BalanceMode.HYBRID -> "Hybrid: calculated from transactions and reconcilable via explicit adjustments."
}
