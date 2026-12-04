package com.personalfinance.placeholder.presentation.accounts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.AccountOwnershipIdentifier
import com.personalfinance.placeholder.presentation.theme.FinanceTheme

@Composable
fun AccountOwnershipDialog(
    account: Account,
    identifiers: List<AccountOwnershipIdentifier>,
    onDismiss: () -> Unit,
    onSaveIdentifier: (
        id: String?,
        institutionName: String,
        ownerName: String,
        accountIdentifier: String,
        maskedIdentifier: String,
        alias: String,
        isVerified: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onToggleVerified: (id: String, verified: Boolean) -> Unit,
    onDeleteIdentifier: (id: String) -> Unit
) {
    var editingId by remember { mutableStateOf<String?>(null) }
    var institutionName by remember { mutableStateOf(account.name) }
    var ownerName by remember { mutableStateOf("") }
    var accountIdentifier by remember { mutableStateOf("") }
    var maskedIdentifier by remember { mutableStateOf("") }
    var alias by remember { mutableStateOf("") }
    var isVerified by remember { mutableStateOf(false) }

    fun resetForm() {
        editingId = null
        institutionName = account.name
        ownerName = ""
        accountIdentifier = ""
        maskedIdentifier = ""
        alias = ""
        isVerified = false
    }

    val semanticColors = FinanceTheme.semanticColors

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ownership IDs: ${account.name}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Register identifiers (account/phone number, masked ID like ****1234, owner name, or alias) so LUDES can recognize transfers between your own accounts. Only explicitly verified IDs qualify for high-confidence matching.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (identifiers.isNotEmpty()) {
                    identifiers.forEach { item ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = item.institutionName,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = if (item.isVerified) "Verified" else "Unverified",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (item.isVerified) semanticColors.income else semanticColors.warning
                                    )
                                }
                                listOfNotNull(
                                    item.accountIdentifier?.let { "ID: $it" },
                                    item.maskedIdentifier?.let { "Masked: $it" },
                                    item.ownerName?.let { "Owner: $it" },
                                    item.alias?.let { "Alias: $it" }
                                ).forEach { line ->
                                    Text(
                                        text = line,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = {
                                        onToggleVerified(item.id, !item.isVerified)
                                    }) {
                                        Text(if (item.isVerified) "Unverify" else "Verify")
                                    }
                                    TextButton(onClick = {
                                        editingId = item.id
                                        institutionName = item.institutionName
                                        ownerName = item.ownerName.orEmpty()
                                        accountIdentifier = item.accountIdentifier.orEmpty()
                                        maskedIdentifier = item.maskedIdentifier.orEmpty()
                                        alias = item.alias.orEmpty()
                                        isVerified = item.isVerified
                                    }) {
                                        Text("Edit")
                                    }
                                    TextButton(onClick = { onDeleteIdentifier(item.id) }) {
                                        Text("Remove", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                }

                Text(
                    text = if (editingId == null) "Add Ownership Identifier" else "Edit Ownership Identifier",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = institutionName,
                    onValueChange = { institutionName = it },
                    label = { Text("Institution / app (e.g., BCA, SeaBank, DANA)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = accountIdentifier,
                    onValueChange = { accountIdentifier = it },
                    label = { Text("Account or phone number (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = maskedIdentifier,
                    onValueChange = { maskedIdentifier = it },
                    label = { Text("Masked ID shown in notifications (e.g. ****1234)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Account owner name (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    label = { Text("Alias (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isVerified,
                        onCheckedChange = { isVerified = it }
                    )
                    Text(
                        text = "I confirm this identifier belongs to me",
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (editingId != null) {
                        TextButton(onClick = { resetForm() }) {
                            Text("Cancel edit")
                        }
                    }
                    Button(onClick = {
                        onSaveIdentifier(
                            editingId,
                            institutionName,
                            ownerName,
                            accountIdentifier,
                            maskedIdentifier,
                            alias,
                            isVerified
                        ) {
                            resetForm()
                        }
                    }) {
                        Text(if (editingId == null) "Add ID" else "Save ID")
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        }
    )
}

