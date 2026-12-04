package com.personalfinance.placeholder.presentation.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personalfinance.placeholder.BuildConfig
import com.personalfinance.placeholder.data.local.AppDatabase

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    onOpenNotificationCenter: () -> Unit = {},
    onOpenCategoriesAndRules: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.Top
    ) {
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

        SettingsSectionHeader(title = "Upcoming Controls")
        ListItem(
            headlineContent = { Text("Backup & restore") },
            supportingContent = {
                Text("JSON full backup and CSV export via system file picker will be added in M8.")
            }
        )
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

        SettingsSectionHeader(title = "Application Info")
        ListItem(
            headlineContent = { Text("App version") },
            supportingContent = { Text("${BuildConfig.VERSION_NAME} (M4 Parsers & Categorization)") }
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
    )
}

