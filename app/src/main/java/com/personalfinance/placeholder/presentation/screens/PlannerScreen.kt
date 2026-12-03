package com.personalfinance.placeholder.presentation.screens

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.personalfinance.placeholder.presentation.components.SectionPlaceholderState

@Composable
fun PlannerScreen(modifier: Modifier = Modifier) {
    SectionPlaceholderState(
        icon = Icons.Outlined.CalendarMonth,
        title = "Financial Planner",
        description = "Plan upcoming income, mandatory bills, savings allocations, living budget allowances, and isolated what-if scenarios separately from actual records.",
        nextStepHint = "Monthly planning and living budget arrive in M6",
        modifier = modifier
    )
}

