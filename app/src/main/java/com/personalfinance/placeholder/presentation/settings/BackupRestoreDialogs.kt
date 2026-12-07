package com.personalfinance.placeholder.presentation.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.personalfinance.placeholder.domain.backup.BackupRestoreMode
import com.personalfinance.placeholder.domain.backup.BackupValidationSummary

@Composable
fun BackupRestorePreviewDialog(
    summary: BackupValidationSummary,
    recommendedMode: BackupRestoreMode,
    selectedMode: BackupRestoreMode,
    fullReplaceAcknowledged: Boolean,
    isBusy: Boolean,
    errorMessage: String?,
    onSelectMode: (BackupRestoreMode) -> Unit,
    onSetFullReplaceAcknowledged: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val canConfirm = !isBusy && (
        selectedMode == BackupRestoreMode.MERGE || fullReplaceAcknowledged
        )

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = { Text("Backup Preview") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isBusy) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                if (errorMessage != null) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Created: ${summary.createdAtIso}",
                            style = MaterialTheme.typography.labelMedium
                        )
                        Text(
                            text = "Format v${summary.backupFormatVersion} • DB schema v${summary.databaseVersion}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        SummaryRow("Accounts", summary.accountCount)
                        SummaryRow("Transactions", summary.transactionCount)
                        SummaryRow("Categories & rules", summary.categoryCount + summary.categoryRuleCount)
                        SummaryRow("Balance adjustments", summary.balanceAdjustmentCount)
                        SummaryRow("Financial plans & items", summary.planCount + summary.plannedItemCount)
                        SummaryRow(
                            "Calculation sheets / blocks / lines",
                            summary.calculationSheetCount + summary.calculationBlockCount + summary.calculationLineCount,
                            detail = "${summary.calculationSheetCount} / ${summary.calculationBlockCount} / ${summary.calculationLineCount}"
                        )
                        SummaryRow(
                            "Notification config & review items",
                            summary.notificationSourceCount + summary.ownershipIdentifierCount + summary.reviewCandidateCount
                        )
                    }
                }

                Text(
                    text = "Restore mode",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )

                RestoreModeOption(
                    selected = selectedMode == BackupRestoreMode.MERGE,
                    title = if (recommendedMode == BackupRestoreMode.MERGE) {
                        "Safe Merge (Recommended)"
                    } else {
                        "Safe Merge"
                    },
                    description = "Adds missing accounts, categories, plans, calculation sheets, and non-duplicate transactions (including complete transfer pairs and transfer fees) while keeping existing local records.",
                    enabled = !isBusy,
                    onClick = { onSelectMode(BackupRestoreMode.MERGE) }
                )

                RestoreModeOption(
                    selected = selectedMode == BackupRestoreMode.FULL_REPLACE,
                    title = if (recommendedMode == BackupRestoreMode.FULL_REPLACE) {
                        "Full Replace (Recommended for empty database)"
                    } else {
                        "Full Replace (Destructive)"
                    },
                    description = "Deletes current local data and restores an exact snapshot of all accounts, transactions, plans, calculation sheets, rules, and notification detection settings from this backup.",
                    enabled = !isBusy,
                    onClick = { onSelectMode(BackupRestoreMode.FULL_REPLACE) }
                )

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Text(
                        text = if (selectedMode == BackupRestoreMode.FULL_REPLACE) {
                            "Selected mode: Full Replace — best after clearing app data or setting up a new device so every record and notification preference is restored identically."
                        } else {
                            "Selected mode: Safe Merge — preserves existing local records and adds missing entries from the backup without duplicating transactions or creating half-transfers."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                if (selectedMode == BackupRestoreMode.FULL_REPLACE) {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Warning: Current data on this device will be permanently replaced inside a single atomic transaction.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                fontWeight = FontWeight.Medium
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isBusy) {
                                        onSetFullReplaceAcknowledged(!fullReplaceAcknowledged)
                                    },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = fullReplaceAcknowledged,
                                    enabled = !isBusy,
                                    onCheckedChange = onSetFullReplaceAcknowledged
                                )
                                Text(
                                    text = "I understand this will overwrite all local data",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = canConfirm,
                colors = if (selectedMode == BackupRestoreMode.FULL_REPLACE) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Text(
                    if (selectedMode == BackupRestoreMode.FULL_REPLACE) {
                        "Replace All Data"
                    } else {
                        "Merge Backup"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SummaryRow(
    label: String,
    count: Int,
    detail: String? = null
) {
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
            text = detail ?: count.toString(),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun RestoreModeOption(
    selected: Boolean,
    title: String,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top
    ) {
        RadioButton(
            selected = selected,
            enabled = enabled,
            onClick = onClick
        )
        Column(modifier = Modifier.padding(top = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
