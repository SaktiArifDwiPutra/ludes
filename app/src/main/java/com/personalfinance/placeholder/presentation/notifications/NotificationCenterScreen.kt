package com.personalfinance.placeholder.presentation.notifications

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.NotificationReviewCandidate
import com.personalfinance.placeholder.domain.model.NotificationSourceConfig
import com.personalfinance.placeholder.domain.model.OwnershipConfidence
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.notification.service.NotificationAccessHelper
import com.personalfinance.placeholder.presentation.theme.FinanceTheme

@Composable
fun NotificationCenterScreen(
    modifier: Modifier = Modifier,
    viewModel: NotificationCenterViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    var resolvingCandidate by remember { mutableStateOf<NotificationReviewCandidate?>(null) }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionStatus(
                    NotificationAccessHelper.isNotificationAccessGranted(context)
                )
                viewModel.attemptRebind(silent = true) { store ->
                    NotificationAccessHelper.requestRebindIfNeeded(
                        context = context.applicationContext,
                        stateStore = store,
                        nowMillis = System.currentTimeMillis(),
                        manualRequest = false
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        viewModel.refreshPermissionStatus(NotificationAccessHelper.isNotificationAccessGranted(context))
        viewModel.attemptRebind(silent = true) { store ->
            NotificationAccessHelper.requestRebindIfNeeded(
                context = context.applicationContext,
                stateStore = store,
                nowMillis = System.currentTimeMillis(),
                manualRequest = false
            )
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PermissionOnboardingCard(
                    listenerStatus = uiState.listenerUiStatus,
                    isPermissionGranted = uiState.isPermissionGranted,
                    isDetectionEnabled = uiState.isDetectionEnabled,
                    onToggleDetection = viewModel::setDetectionEnabled,
                    onReconnectListener = {
                        viewModel.attemptRebind(silent = false) { store ->
                            NotificationAccessHelper.requestRebindIfNeeded(
                                context = context.applicationContext,
                                stateStore = store,
                                nowMillis = System.currentTimeMillis(),
                                manualRequest = true
                            )
                        }
                    },
                    onOpenSettings = {
                        if (!NotificationAccessHelper.openNotificationListenerSettings(context)) {
                            viewModel.onSettingsLaunchFailed("Notification Listener Settings could not be opened on this device.")
                        }
                    }
                )
            }

            item {
                HyperOsReliabilityGuidanceCard(
                    onOpenAppDetails = {
                        if (!NotificationAccessHelper.openAppDetailsSettings(context)) {
                            viewModel.onSettingsLaunchFailed("App Info settings screen is unavailable on this device.")
                        }
                    },
                    onOpenAutostartOrBackground = {
                        if (!NotificationAccessHelper.openAutostartOrAppSettings(context)) {
                            viewModel.onSettingsLaunchFailed("Autostart/background settings are unavailable on this device.")
                        }
                    }
                )
            }

            item {
                Text(
                    text = "Monitored Financial Apps",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            items(
                items = uiState.sources,
                key = { it.packageName }
            ) { source ->
                NotificationSourceCard(
                    source = source,
                    accounts = uiState.activeAccounts,
                    onToggleEnabled = { enabled ->
                        viewModel.setSourceEnabled(source.packageName, enabled)
                    },
                    onSelectAccount = { accountId ->
                        viewModel.setSourceDefaultAccount(source.packageName, accountId)
                    }
                )
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Review Queue (${uiState.pendingCandidates.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (uiState.pendingCandidates.isEmpty()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Text(
                            text = "No pending notification candidates. Uncertain transactions, unverified parser formats, and ambiguous transfers appear here for your confirmation.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                items(
                    items = uiState.pendingCandidates,
                    key = { it.id }
                ) { candidate ->
                    ReviewCandidateCard(
                        candidate = candidate,
                        onReviewAndConfirm = { resolvingCandidate = candidate },
                        onIgnore = { viewModel.ignoreCandidate(candidate.id) }
                    )
                }
            }
        }
    }

    resolvingCandidate?.let { candidate ->
        ResolveCandidateDialog(
            candidate = candidate,
            accounts = uiState.activeAccounts,
            incomeCategories = uiState.incomeCategories,
            expenseCategories = uiState.expenseCategories,
            onDismiss = { resolvingCandidate = null },
            onConfirmSingle = { type, amountRaw, accountId, categoryId, desc, merchant, note, rememberRule ->
                viewModel.confirmCandidateAsIncomeOrExpense(
                    candidate = candidate,
                    type = type,
                    amountRaw = amountRaw,
                    accountId = accountId,
                    categoryId = categoryId,
                    description = desc,
                    merchant = merchant,
                    note = note,
                    rememberRule = rememberRule,
                    onSuccess = { resolvingCandidate = null }
                )
            },
            onConfirmTransfer = { fromId, toId, amountRaw, feeRaw, feeCategoryId, desc, note ->
                viewModel.confirmCandidateAsTransfer(
                    candidate = candidate,
                    fromAccountId = fromId,
                    toAccountId = toId,
                    amountRaw = amountRaw,
                    feeRaw = feeRaw,
                    feeCategoryId = feeCategoryId,
                    description = desc,
                    note = note,
                    onSuccess = { resolvingCandidate = null }
                )
            }
        )
    }
}

@Composable
private fun PermissionOnboardingCard(
    listenerStatus: ListenerUiStatus,
    isPermissionGranted: Boolean,
    isDetectionEnabled: Boolean,
    onToggleDetection: (Boolean) -> Unit,
    onReconnectListener: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val semanticColors = FinanceTheme.semanticColors
    val (statusLabel, statusColor) = when (listenerStatus) {
        ListenerUiStatus.ACTIVE_AND_CONNECTED ->
            "Active: Notification Access granted & listener connected" to semanticColors.income
        ListenerUiStatus.ACCESS_GRANTED_CONNECTED_DISABLED ->
            "Listener connected, but global detection is turned off" to semanticColors.warning
        ListenerUiStatus.ACCESS_GRANTED_DISCONNECTED ->
            "Permission granted, but listener service is disconnected" to semanticColors.expense
        ListenerUiStatus.ACCESS_NOT_GRANTED ->
            "Notification Access: Not granted" to semanticColors.warning
    }

    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Local Notification Detection",
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelLarge,
                color = statusColor
            )

            if (listenerStatus == ListenerUiStatus.ACCESS_GRANTED_DISCONNECTED) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Android/HyperOS has permission allowlisted for LUDES, but the background listener is not currently bound (often after app updates or background restriction). Tap Reconnect Listener below; if it stays disconnected, enable Autostart/Unrestricted battery or toggle Notification Access off and back on.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Button(
                    onClick = onReconnectListener,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Reconnect Listener")
                }
            }

            Text(
                text = "LUDES reads notifications strictly on this device to detect transactions from apps you enable below. Full payloads are never logged or transmitted, and LUDES never asks for bank credentials, PINs, or OTPs.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Enable detection",
                    style = MaterialTheme.typography.bodyMedium
                )
                Switch(
                    checked = isDetectionEnabled,
                    onCheckedChange = onToggleDetection
                )
            }
            OutlinedButton(
                onClick = onOpenSettings,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    if (isPermissionGranted) {
                        "Manage Android Notification Access"
                    } else {
                        "Grant Notification Access in Android Settings"
                    }
                )
            }
        }
    }
}

@Composable
private fun HyperOsReliabilityGuidanceCard(
    onOpenAppDetails: () -> Unit,
    onOpenAutostartOrBackground: () -> Unit
) {
    ElevatedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Background Listener Reliability (HyperOS / Android)",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "On HyperOS / MIUI and strict battery-saving ROMs, background notification listeners can still be suspended by the system after app updates or reboots. To improve reliability:\n• Enable Autostart for LUDES (where available).\n• Allow background activity / set Battery saver to Unrestricted.\n• Toggle Notification Access off and back on if Android fails to rebind.\nThese settings help OS retention, though permanent background execution cannot be guaranteed across all OEM power policies.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenAutostartOrBackground,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Autostart / Background", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenAppDetails,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("App Info & Battery", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun NotificationSourceCard(
    source: NotificationSourceConfig,
    accounts: List<Account>,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectAccount: (String?) -> Unit
) {
    var showAccountMenu by remember { mutableStateOf(false) }
    val linkedName = accounts.firstOrNull { it.id == source.defaultAccountId }?.name ?: "None"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = source.displayName,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${source.packageName} • " + if (source.isFormatVerified) {
                            "Format verified"
                        } else {
                            "Format unverified (routes to review)"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = source.isEnabled,
                    onCheckedChange = onToggleEnabled
                )
            }

            Box {
                OutlinedButton(onClick = { showAccountMenu = true }) {
                    Text("Default LUDES account: $linkedName")
                }
                DropdownMenu(
                    expanded = showAccountMenu,
                    onDismissRequest = { showAccountMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("None (ask in review)") },
                        onClick = {
                            showAccountMenu = false
                            onSelectAccount(null)
                        }
                    )
                    accounts.forEach { account ->
                        DropdownMenuItem(
                            text = { Text(account.name) },
                            onClick = {
                                showAccountMenu = false
                                onSelectAccount(account.id)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewCandidateCard(
    candidate: NotificationReviewCandidate,
    onReviewAndConfirm: () -> Unit,
    onIgnore: () -> Unit
) {
    val semanticColors = FinanceTheme.semanticColors
    val confidenceColor = when (candidate.ownershipConfidence) {
        OwnershipConfidence.HIGH -> semanticColors.income
        OwnershipConfidence.MEDIUM -> semanticColors.warning
        OwnershipConfidence.LOW -> semanticColors.neutral
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${candidate.sourceAppLabel} • ${candidate.classification.name}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Ownership: ${candidate.ownershipConfidence.name}",
                    style = MaterialTheme.typography.labelMedium,
                    color = confidenceColor
                )
            }

            candidate.amount?.let { amount ->
                Text(
                    text = IdrFormatter.format(amount),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Text(
                text = candidate.description,
                style = MaterialTheme.typography.bodyMedium
            )
            Text(
                text = candidate.reviewReason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Posted: ${DateFormatter.formatDateTime(candidate.notificationPostedAt)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onIgnore) {
                    Text("Ignore")
                }
                Button(onClick = onReviewAndConfirm) {
                    Text("Review & Confirm")
                }
            }
        }
    }
}

@Composable
private fun ResolveCandidateDialog(
    candidate: NotificationReviewCandidate,
    accounts: List<Account>,
    incomeCategories: List<Category>,
    expenseCategories: List<Category>,
    onDismiss: () -> Unit,
    onConfirmSingle: (
        type: TransactionType,
        amountRaw: String,
        accountId: String?,
        categoryId: String?,
        description: String,
        merchant: String,
        note: String,
        rememberRule: Boolean
    ) -> Unit,
    onConfirmTransfer: (
        fromAccountId: String?,
        toAccountId: String?,
        amountRaw: String,
        feeRaw: String,
        feeCategoryId: String?,
        description: String,
        note: String
    ) -> Unit
) {
    var selectedType by remember {
        mutableStateOf(candidate.proposedType ?: TransactionType.EXPENSE)
    }
    var amountRaw by remember { mutableStateOf(candidate.amount?.toString().orEmpty()) }
    var description by remember { mutableStateOf(candidate.description) }
    var merchant by remember { mutableStateOf(candidate.merchant.orEmpty()) }
    var note by remember {
        mutableStateOf(candidate.referenceNumber?.let { "Ref: $it" }.orEmpty())
    }
    var selectedAccountId by remember {
        mutableStateOf(candidate.suggestedSourceAccountId ?: accounts.firstOrNull()?.id)
    }
    var destinationAccountId by remember {
        mutableStateOf(
            candidate.suggestedDestinationAccountId
                ?: accounts.firstOrNull { it.id != selectedAccountId }?.id
        )
    }
    var selectedCategoryId by remember { mutableStateOf<String?>(candidate.suggestedCategoryId) }
    var feeRaw by remember { mutableStateOf("") }
    var rememberRule by remember { mutableStateOf(false) }

    val categories = if (selectedType == TransactionType.INCOME) incomeCategories else expenseCategories
    val typeOptions = listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirm Notification") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    typeOptions.forEachIndexed { index, type ->
                        SegmentedButton(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = typeOptions.size)
                        ) {
                            Text(
                                when (type) {
                                    TransactionType.EXPENSE -> "Expense"
                                    TransactionType.INCOME -> "Income"
                                    TransactionType.TRANSFER -> "Transfer"
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountRaw,
                    onValueChange = { input -> amountRaw = input.filter { it.isDigit() } },
                    label = { Text("Amount (IDR)") },
                    prefix = { Text("Rp") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                AccountPickerButton(
                    label = if (selectedType == TransactionType.TRANSFER) "From account" else "Account",
                    accounts = accounts,
                    selectedId = selectedAccountId,
                    onSelect = { selectedAccountId = it }
                )

                if (selectedType == TransactionType.TRANSFER) {
                    AccountPickerButton(
                        label = "To account",
                        accounts = accounts,
                        selectedId = destinationAccountId,
                        onSelect = { destinationAccountId = it }
                    )
                    OutlinedTextField(
                        value = feeRaw,
                        onValueChange = { input -> feeRaw = input.filter { it.isDigit() } },
                        label = { Text("Transfer fee (optional)") },
                        prefix = { Text("Rp") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(text = "Category", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = { selectedCategoryId = null },
                            label = { Text("Uncategorized") }
                        )
                        categories.forEach { cat ->
                            FilterChip(
                                selected = selectedCategoryId == cat.id,
                                onClick = { selectedCategoryId = cat.id },
                                label = { Text(cat.name) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedType != TransactionType.TRANSFER) {
                    OutlinedTextField(
                        value = merchant,
                        onValueChange = { merchant = it },
                        label = { Text("Merchant (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                val ruleKeyword = merchant.trim().ifEmpty { description.trim() }
                if (selectedType != TransactionType.TRANSFER &&
                    selectedCategoryId != null &&
                    ruleKeyword.isNotEmpty()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = rememberRule,
                            onCheckedChange = { rememberRule = it }
                        )
                        Text(
                            text = "Remember rule for future \"$ruleKeyword\" transactions",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = accounts.isNotEmpty() &&
                    (selectedType != TransactionType.TRANSFER || accounts.size >= 2),
                onClick = {
                    if (selectedType == TransactionType.TRANSFER) {
                        onConfirmTransfer(
                            selectedAccountId,
                            destinationAccountId,
                            amountRaw,
                            feeRaw,
                            expenseCategories.firstOrNull { it.name == "Bills" }?.id,
                            description,
                            note
                        )
                    } else {
                        onConfirmSingle(
                            selectedType,
                            amountRaw,
                            selectedAccountId,
                            selectedCategoryId,
                            description,
                            merchant,
                            note,
                            rememberRule
                        )
                    }
                }
            ) {
                Text("Confirm")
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
private fun AccountPickerButton(
    label: String,
    accounts: List<Account>,
    selectedId: String?,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val name = accounts.firstOrNull { it.id == selectedId }?.name ?: "Select account"

    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("$label: $name")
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

