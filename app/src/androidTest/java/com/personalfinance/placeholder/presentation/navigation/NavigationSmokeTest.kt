package com.personalfinance.placeholder.presentation.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.personalfinance.placeholder.presentation.theme.PersonalFinanceTheme
import org.junit.Rule
import org.junit.Test

class NavigationSmokeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun bottomNavigationAndSettingsNavigationWork() {
        composeTestRule.setContent {
            PersonalFinanceTheme {
                FinanceAppScaffold()
            }
        }

        composeTestRule.onNodeWithText("Financial Overview").assertIsDisplayed()

        composeTestRule.onNodeWithText("Transactions").performClick()
        composeTestRule.onNodeWithText("Actual transaction tracking begins in M2").assertIsDisplayed()

        composeTestRule.onNodeWithText("Analytics").performClick()
        composeTestRule.onNodeWithText("Charts and period comparisons arrive in M5").assertIsDisplayed()

        composeTestRule.onNodeWithText("Accounts").performClick()
        composeTestRule.onNodeWithText("Accounts & Wallets").assertIsDisplayed()

        composeTestRule.onNodeWithText("Planner").performClick()
        composeTestRule.onNodeWithText("Financial Planner").assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Open settings").performClick()
        composeTestRule.onNodeWithText("Offline-only mode").assertIsDisplayed()
    }
}

