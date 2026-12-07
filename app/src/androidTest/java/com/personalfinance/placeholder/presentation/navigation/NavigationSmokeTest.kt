package com.personalfinance.placeholder.presentation.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.personalfinance.placeholder.MainActivity
import org.junit.Rule
import org.junit.Test

class NavigationSmokeTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun bottomNavigationAndSettingsNavigationWork() {
        composeTestRule.onNodeWithText("Home").assertIsDisplayed()

        composeTestRule.onNodeWithText("Transactions").performClick()
        composeTestRule.onNodeWithText("Transactions").assertIsDisplayed()

        composeTestRule.onNodeWithText("Analytics").performClick()
        composeTestRule.onNodeWithText("Analytics").assertIsDisplayed()

        composeTestRule.onNodeWithText("Accounts").performClick()
        composeTestRule.onNodeWithText("Accounts").assertIsDisplayed()

        composeTestRule.onNodeWithText("Planner").performClick()
        composeTestRule.onNodeWithText("Planner").assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Open settings").performClick()
        composeTestRule.onNodeWithText("Offline-only mode").assertIsDisplayed()
        composeTestRule.onNodeWithText("Backup & Restore").assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Navigate back").performClick()
        composeTestRule.onNodeWithText("Planner").assertIsDisplayed()
    }
}
