package com.personalfinance.placeholder.presentation.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.personalfinance.placeholder.presentation.components.SectionPlaceholderState

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    SectionPlaceholderState(
        icon = Icons.Outlined.Home,
        title = "Financial Overview",
        description = "Monthly income, expenses, recorded account balances, and budget status will appear here once accounts and transactions are connected.",
        nextStepHint = "100% offline local storage • Next milestone adds Room persistence & accounts",
        modifier = modifier
    )
}

