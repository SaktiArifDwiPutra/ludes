package com.personalfinance.placeholder.presentation.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.personalfinance.placeholder.presentation.components.SectionPlaceholderState

@Composable
fun AccountsScreen(modifier: Modifier = Modifier) {
    SectionPlaceholderState(
        icon = Icons.Outlined.AccountBalanceWallet,
        title = "Accounts & Wallets",
        description = "Track bank accounts, e-wallets, and cash with Manual, Calculated, or Hybrid balance modes.",
        nextStepHint = "Account creation and Room storage arrive in M1",
        modifier = modifier
    )
}

