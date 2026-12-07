package com.personalfinance.placeholder.presentation.planner

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.domain.model.FinancialPlan
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.planner.PlannedItemReconciliationRow
import com.personalfinance.placeholder.domain.planner.ScenarioPreset

@Composable
fun CloneScenarioDialog(
    primaryPlan: FinancialPlan,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onClone: (name: String, preset: ScenarioPreset, note: String) -> Unit
) {
    var name by remember(primaryPlan.id) { mutableStateOf("What-If: ${primaryPlan.name}") }
    var preset by remember { mutableStateOf(ScenarioPreset.BLANK_CLONE) }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clone Plan as Scenario") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Creates an isolated copy of \"${primaryPlan.name}\" that never changes your primary plan or actual transactions.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        onClearError()
                    },
                    label = { Text("Scenario Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Simulation Preset", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ScenarioPreset.entries.forEach { entry ->
                        FilterChip(
                            selected = preset == entry,
                            onClick = { preset = entry },
                            label = {
                                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                    Text(entry.label, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = entry.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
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
            Button(onClick = { onClone(name, preset, note) }) {
                Text("Create Scenario")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun EditScenarioAssumptionsDialog(
    scenario: FinancialPlan,
    errorMessage: String?,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        startingFundsRaw: String,
        livingBudgetRaw: String,
        emergencyReserveRaw: String,
        note: String
    ) -> Unit
) {
    var name by remember(scenario.id) { mutableStateOf(scenario.name) }
    var startingFunds by remember(scenario.id) { mutableStateOf(scenario.startingFunds.toString()) }
    var livingBudget by remember(scenario.id) { mutableStateOf(scenario.livingBudgetAmount.toString()) }
    var emergencyReserve by remember(scenario.id) { mutableStateOf(scenario.emergencyReserveAmount.toString()) }
    var note by remember(scenario.id) { mutableStateOf(scenario.note.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Scenario Assumptions") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        onClearError()
                    },
                    label = { Text("Scenario Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = startingFunds,
                    onValueChange = {
                        startingFunds = it
                        onClearError()
                    },
                    label = { Text("Starting Funds (IDR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = livingBudget,
                    onValueChange = {
                        livingBudget = it
                        onClearError()
                    },
                    label = { Text("Living Budget Pool (IDR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emergencyReserve,
                    onValueChange = {
                        emergencyReserve = it
                        onClearError()
                    },
                    label = { Text("Emergency Reserve Excluded (IDR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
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
            Button(onClick = { onSave(name, startingFunds, livingBudget, emergencyReserve, note) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun TransactionLinkPickerDialog(
    row: PlannedItemReconciliationRow,
    unlinkedTransactions: List<Transaction>,
    onDismiss: () -> Unit,
    onSelectTransaction: (Transaction) -> Unit
) {
    val item = row.plannedItem
    val expectedTxType = if (item.kind == PlannedItemKind.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
    val suggestedIds = row.suggestedMatches.map { it.transaction.id }.toSet()
    val otherEligible = unlinkedTransactions.filter { it.type == expectedTxType && it.id !in suggestedIds }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Link \"${item.name}\"") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Linking marks this item ${if (item.kind == PlannedItemKind.INCOME) "received" else "paid"} without altering the actual transaction amount or creating a duplicate record.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (row.suggestedMatches.isEmpty() && otherEligible.isEmpty()) {
                    Text(
                        text = "No unlinked ${expectedTxType.name.lowercase()} transactions exist in this plan period yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (row.suggestedMatches.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Suggested Matches",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            items(row.suggestedMatches, key = { "sug_${it.transaction.id}" }) { match ->
                                PickerTransactionOptionCard(
                                    tx = match.transaction,
                                    plannedAmount = item.amount,
                                    badge = "${match.confidence.name} • ${match.reason}",
                                    onClick = { onSelectTransaction(match.transaction) }
                                )
                            }
                        }
                        if (otherEligible.isNotEmpty()) {
                            item {
                                Text(
                                    text = "Other Unlinked Transactions",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            items(otherEligible, key = { "oth_${it.id}" }) { tx ->
                                PickerTransactionOptionCard(
                                    tx = tx,
                                    plannedAmount = item.amount,
                                    badge = null,
                                    onClick = { onSelectTransaction(tx) }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
private fun PickerTransactionOptionCard(
    tx: Transaction,
    plannedAmount: Long,
    badge: String?,
    onClick: () -> Unit
) {
    val diff = tx.amount - plannedAmount
    OutlinedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    text = tx.merchant?.takeIf { it.isNotBlank() } ?: tx.description,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = IdrFormatter.format(tx.amount),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = "${DateFormatter.formatDate(tx.occurredAt)} • Diff: ${if (diff == 0L) "Exact" else IdrFormatter.format(diff, includePlusSign = true)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (badge != null) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
