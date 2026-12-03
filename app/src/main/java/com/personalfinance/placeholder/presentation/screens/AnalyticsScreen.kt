package com.personalfinance.placeholder.presentation.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.personalfinance.placeholder.presentation.components.SectionPlaceholderState

@Composable
fun AnalyticsScreen(modifier: Modifier = Modifier) {
    SectionPlaceholderState(
        icon = Icons.Outlined.BarChart,
        title = "Analytics",
        description = "Income vs. expense trends, category breakdowns, and frequent merchants are computed strictly from actual recorded transactions (excluding transfers).",
        nextStepHint = "Charts and period comparisons arrive in M5",
        modifier = modifier
    )
}

