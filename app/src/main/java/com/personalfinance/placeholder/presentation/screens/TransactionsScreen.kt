package com.personalfinance.placeholder.presentation.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.personalfinance.placeholder.presentation.components.SectionPlaceholderState

@Composable
fun TransactionsScreen(modifier: Modifier = Modifier) {
    SectionPlaceholderState(
        icon = Icons.AutoMirrored.Outlined.ReceiptLong,
        title = "Transactions",
        description = "No transactions recorded yet. Manual entry, transfers between accounts, filters, search, and notification-detected records will be listed here.",
        nextStepHint = "Actual transaction tracking begins in M2",
        modifier = modifier
    )
}

