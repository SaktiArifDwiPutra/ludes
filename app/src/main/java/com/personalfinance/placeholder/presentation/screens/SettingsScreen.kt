package com.personalfinance.placeholder.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalfinance.placeholder.BuildConfig
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.presentation.settings.BackupRestorePreviewDialog
import com.personalfinance.placeholder.presentation.settings.BackupViewModel

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onOpenNotificationCenter: () -> Unit = {},
    onOpenCategoriesAndRules: () -> Unit = {},
    backupViewModel: BackupViewModel = hiltViewModel()
) {
    val backupState by backupViewModel.uiState.collectAsStateWithLifecycle()

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            backupViewModel.exportJsonToUri(uri)
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            backupViewModel.exportCsvToUri(uri)
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            backupViewModel.inspectBackupUri(uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.Top
    ) {
        if (backupState.isBusy) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            backupState.busyLabel?.let { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                )
            }
        }

        if (backupState.statusMessage != null || backupState.errorMessage != null) {
            val isError = backupState.errorMessage != null
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                colors = CardDefaults.cardColors(
                    containerColor = if (isError) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = backupState.errorMessage ?: backupState.statusMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isError) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = backupViewModel::clearFeedback) {
                        Text("Dismiss")
                    }
                }
            }
        }

        SettingsSectionHeader(title = "Privacy & Storage")
        ListItem(
            headlineContent = { Text("Offline-only mode") },
            supportingContent = {
                Text("All financial data stays locally on this device. No network sync, accounts, or analytics.")
            }
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        SettingsSectionHeader(title = "Detection & Automation")
        ListItem(
            modifier = Modifier.clickable(onClick = onOpenNotificationCenter),
            headlineContent = { Text("Notification detection & review queue") },
            supportingContent = {
                Text("Configure notification access, monitored financial apps, and confirm pending candidates.")
            }
        )
        ListItem(
            modifier = Modifier.clickable(onClick = onOpenCategoriesAndRules),
            headlineContent = { Text("Categories & auto-categorization rules") },
            supportingContent = {
                Text("Add, edit, or archive categories and manage local keyword/merchant rules.")
            }
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        SettingsSectionHeader(title = "Backup & Restore")
        ListItem(
            modifier = Modifier.clickable(enabled = !backupState.isBusy) {
                exportJsonLauncher.launch(backupViewModel.suggestedJsonFilename())
            },
            leadingContent = {
                Icon(
                    imageVector = Icons.Outlined.CloudDownload,
                    contentDescription = "Export JSON backup"
                )
            },
            headlineContent = { Text("Export full JSON backup") },
            supportingContent = {
                val summary = backupState.localSummary
                val countText = if (summary != null) {
                    "Currently ${summary.accountCount} accounts, ${summary.transactionCount} transactions, ${summary.calculationSheetCount} sheets."
                } else {
                    "Includes all accounts, transactions, plans, calculation sheets, rules, and local settings."
                }
                Text(countText)
            }
        )
        ListItem(
            modifier = Modifier.clickable(enabled = !backupState.isBusy) {
                importJsonLauncher.launch(arrayOf("application/json", "text/json", "text/plain", "*/*"))
            },
            leadingContent = {
                Icon(
                    imageVector = Icons.Outlined.Restore,
                    contentDescription = "Restore JSON backup"
                )
            },
            headlineContent = { Text("Restore from JSON backup") },
            supportingContent = {
                Text("Validate file and preview record counts before choosing Safe Merge or Full Replace.")
            }
        )
        ListItem(
            modifier = Modifier.clickable(enabled = !backupState.isBusy) {
                exportCsvLauncher.launch(backupViewModel.suggestedCsvFilename())
            },
            leadingContent = {
                Icon(
                    imageVector = Icons.Outlined.TableChart,
                    contentDescription = "Export CSV transactions"
                )
            },
            headlineContent = { Text("Export transactions to CSV") },
            supportingContent = {
                Text("Spreadsheet-compatible RFC 4180 export of active recorded transactions.")
            }
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        SettingsSectionHeader(title = "Application Info")
        ListItem(
            headlineContent = { Text("App version") },
            supportingContent = { Text("${BuildConfig.VERSION_NAME} (LUDES Offline-First)") }
        )
        ListItem(
            headlineContent = { Text("Database schema version") },
            supportingContent = { Text("Room SQLite v${AppDatabase.DATABASE_VERSION} (non-destructive migrations)") }
        )
        ListItem(
            headlineContent = { Text("Placeholder package ID") },
            supportingContent = { Text(BuildConfig.APPLICATION_ID) }
        )
    }

    val pendingPreview = backupState.pendingPreview
    if (pendingPreview != null) {
        BackupRestorePreviewDialog(
            summary = pendingPreview,
            recommendedMode = backupState.recommendedRestoreMode,
            selectedMode = backupState.selectedRestoreMode,
            fullReplaceAcknowledged = backupState.fullReplaceAcknowledged,
            isBusy = backupState.isBusy,
            errorMessage = backupState.errorMessage,
            onSelectMode = backupViewModel::selectRestoreMode,
            onSetFullReplaceAcknowledged = backupViewModel::setFullReplaceAcknowledged,
            onConfirm = backupViewModel::confirmRestore,
            onDismiss = backupViewModel::dismissRestorePreview
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics { heading() }
    )
}
