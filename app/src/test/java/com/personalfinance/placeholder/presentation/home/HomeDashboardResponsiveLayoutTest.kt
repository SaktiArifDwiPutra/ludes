package com.personalfinance.placeholder.presentation.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personalfinance.placeholder.domain.analytics.AccountBalanceSnapshot
import com.personalfinance.placeholder.domain.analytics.CashflowTrendBucket
import com.personalfinance.placeholder.domain.analytics.CategoryBreakdownItem
import com.personalfinance.placeholder.domain.analytics.PeriodSummary
import com.personalfinance.placeholder.domain.analytics.RecentTransactionSummaryItem
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.presentation.navigation.AppDestination
import com.personalfinance.placeholder.presentation.navigation.FinanceBottomNavigationBar
import com.personalfinance.placeholder.presentation.screens.HomeDashboardContent
import com.personalfinance.placeholder.presentation.theme.PersonalFinanceTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w400dp-h880dp-xxhdpi")
class HomeDashboardResponsiveLayoutTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleUiState(): HomeUiState = HomeUiState(
        isLoading = false,
        totalNetWorth = 12_450_000L,
        activeAccountCount = 3,
        currentMonthLabel = "Desember 2026",
        currentMonthSummary = PeriodSummary(
            totalIncome = 8_500_000L,
            totalExpense = 2_340_000L,
            netCashflow = 6_160_000L,
            incomeCount = 2,
            expenseCount = 8,
            excludedTransferCount = 1
        ),
        monthlyTrend = listOf(
            CashflowTrendBucket("2026-07", "Jul 26", 0L, 0L, 1L),
            CashflowTrendBucket("2026-08", "Agu 26", 7_000_000L, 2_100_000L, 2L),
            CashflowTrendBucket("2026-09", "Sep 26", 0L, 650_000L, 3L),
            CashflowTrendBucket("2026-10", "Okt 26", 8_200_000L, 45_000L, 4L),
            CashflowTrendBucket("2026-11", "Nov 26", 7_900_000L, 3_200_000L, 5L),
            CashflowTrendBucket("2026-12", "Des 26", 8_500_000L, 2_340_000L, 6L)
        ),
        topExpenseCategories = listOf(
            CategoryBreakdownItem("1", "Food & Drinks", 0xFFE07A5F, 1_120_000L, 5, 4786),
            CategoryBreakdownItem("2", "Shopping", 0xFF81B29A, 820_000L, 2, 3504),
            CategoryBreakdownItem("3", "Bills", 0xFF4D908E, 400_000L, 1, 1709)
        ),
        accountSnapshots = listOf(
            AccountBalanceSnapshot("a1", "myBCA", "Bank", "CALC", 7_200_000L),
            AccountBalanceSnapshot("a2", "SeaBank", "Bank", "CALC", 4_100_000L),
            AccountBalanceSnapshot("a3", "GoPay", "E-Wallet", "CALC", 1_150_000L)
        ),
        recentTransactions = listOf(
            RecentTransactionSummaryItem(
                transaction = Transaction(
                    id = "t1",
                    type = TransactionType.EXPENSE,
                    amount = 42_000L,
                    description = "QRIS Alfamart",
                    merchant = "Alfamart",
                    occurredAt = 1_796_360_000_000L,
                    accountId = "a1",
                    source = TransactionSource.NOTIFICATION,
                    createdAt = 1L,
                    updatedAt = 1L
                ),
                accountName = "myBCA",
                categoryName = "Shopping",
                categoryColorHex = 0xFF81B29A
            )
        ),
        pendingReviewCount = 1
    )

    private fun renderAtDynamicWidth(initialWidth: Dp): (Dp) -> Unit {
        val widthState = mutableStateOf(initialWidth)
        composeRule.setContent {
            val activeWidth by widthState
            PersonalFinanceTheme(darkTheme = true) {
                Box(modifier = Modifier.width(activeWidth)) {
                    Scaffold(
                        bottomBar = {
                            FinanceBottomNavigationBar(
                                selectedRoute = AppDestination.Home.route,
                                onSelectDestination = {}
                            )
                        }
                    ) { innerPadding ->
                        HomeDashboardContent(
                            uiState = sampleUiState(),
                            snackbarHostState = remember { SnackbarHostState() },
                            onQuickAddClick = {},
                            onOpenTransactions = {},
                            onOpenAnalytics = {},
                            onOpenAccounts = {},
                            onOpenNotificationCenter = {},
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        return { nextWidth ->
            widthState.value = nextWidth
            composeRule.waitForIdle()
        }
    }

    private fun SemanticsNodeInteraction.readTextLayout(): TextLayoutResult {
        val node: SemanticsNode = fetchSemanticsNode()
        val results = mutableListOf<TextLayoutResult>()
        val action = node.config[SemanticsActions.GetTextLayoutResult]
        val success = action.action?.invoke(results) ?: false
        assertTrue("Expected GetTextLayoutResult to succeed for node", success && results.isNotEmpty())
        return results.first()
    }

    @Test
    fun `bottom navigation keeps all 5 tabs aligned on a single unbroken line at 360dp and 320dp`() {
        val setWidth = renderAtDynamicWidth(360.dp)
        listOf(360.dp, 320.dp).forEach { screenWidth ->
            setWidth(screenWidth)

            val labels = listOf("Home", "Transactions", "Analytics", "Accounts", "Planner")
            val bounds = labels.map { label ->
                val node = composeRule.onNode(
                    hasText(label) and hasAnyAncestor(hasTestTag("finance_bottom_nav"))
                )
                node.assertIsDisplayed()
                val layout = node.readTextLayout()
                assertEquals("Bottom nav '$label' wrapped at $screenWidth", 1, layout.lineCount)
                assertFalse(
                    "Bottom nav '$label' overflowed at $screenWidth: w=${layout.didOverflowWidth} h=${layout.didOverflowHeight} size=${layout.size} constraints=${layout.layoutInput.constraints} fontSize=${layout.layoutInput.style.fontSize}",
                    layout.hasVisualOverflow
                )
                node.getBoundsInRoot()
            }

            // Equal horizontal centers spacing & shared vertical alignment
            val topDiff = bounds.maxOf { it.top.value } - bounds.minOf { it.top.value }
            assertTrue("Bottom nav items vertically misaligned at $screenWidth (diff=$topDiff)", topDiff <= 2f)

            for (i in 0 until bounds.lastIndex) {
                assertTrue(
                    "Bottom nav labels overlapped at index $i for $screenWidth",
                    bounds[i].right <= bounds[i + 1].left
                )
            }
            val expectedCenters = labels.indices.map { i ->
                screenWidth.value / 5f * i + screenWidth.value / 10f
            }
            bounds.forEachIndexed { i, rect ->
                val center = (rect.left.value + rect.right.value) / 2f
                assertTrue(
                    "Tab '${labels[i]}' center=$center drifted too far from ${expectedCenters[i]} at $screenWidth",
                    abs(center - expectedCenters[i]) <= 6f
                )
            }
        }
    }

    @Test
    fun `Top Expenses header, quick-add buttons, and Cashflow chart remain clean without wrapping at 360dp and 320dp`() {
        // 360dp (POCO M7 portrait density class)
        val setWidth = renderAtDynamicWidth(360.dp)
        composeRule.onNodeWithTag("home_lazy_column").performScrollToNode(hasText("Add Transaction"))
        composeRule.onNodeWithText("Add Transaction").also { node ->
            node.assertIsDisplayed()
            val layout = node.readTextLayout()
            assertEquals("Add Transaction button wrapped at 360dp", 1, layout.lineCount)
            assertFalse("Add Transaction button clipped at 360dp", layout.hasVisualOverflow)
        }

        // Scroll to chart and inspect all month labels + selected readout
        composeRule.onNodeWithTag("home_lazy_column").performScrollToNode(hasText("6-Month Cashflow"))
        composeRule.onNodeWithTag("home_lazy_column").performScrollToNode(hasTestTag("chart_selected_summary"))
        val monthKeys = listOf("2026-07", "2026-08", "2026-09", "2026-10", "2026-11", "2026-12")
        val monthBounds = monthKeys.map { key ->
            val node = composeRule.onNodeWithTag("chart_x_label_$key")
            node.assertIsDisplayed()
            val layout = node.readTextLayout()
            assertEquals("Month label '$key' wrapped at 360dp", 1, layout.lineCount)
            assertFalse("Month label '$key' overflowed at 360dp", layout.hasVisualOverflow)
            node.getBoundsInRoot()
        }
        for (i in 0 until monthBounds.lastIndex) {
            assertTrue(
                "Month labels touched/overlapped between ${monthKeys[i]} and ${monthKeys[i + 1]}",
                monthBounds[i].right <= monthBounds[i + 1].left
            )
        }
        composeRule.onNodeWithTag("chart_selected_summary").assertIsDisplayed()

        // Scroll to Top Expenses and assert Details stays 1 line without overlapping title
        composeRule.onNodeWithTag("home_lazy_column").performScrollToNode(hasTestTag("top_expenses_title"))
        val titleBounds = composeRule.onNodeWithTag("top_expenses_title").also { it.assertIsDisplayed() }.getBoundsInRoot()
        val detailsLabel = composeRule.onNodeWithTag("top_expenses_details_label", useUnmergedTree = true)
        detailsLabel.assertIsDisplayed()
        val detailsLayout = detailsLabel.readTextLayout()
        assertEquals("Details button wrapped onto multiple lines at 360dp", 1, detailsLayout.lineCount)
        assertFalse(
            "Details button overflowed at 360dp: w=${detailsLayout.didOverflowWidth} h=${detailsLayout.didOverflowHeight} size=${detailsLayout.size} lineBottom=${detailsLayout.getLineBottom(0)} constraints=${detailsLayout.layoutInput.constraints} density=${detailsLayout.layoutInput.density}",
            detailsLayout.hasVisualOverflow
        )
        val detailsBounds = composeRule.onNodeWithTag("top_expenses_details_action").getBoundsInRoot()
        assertTrue("Top Expenses title collided with Details button", titleBounds.right <= detailsBounds.left)

        // 320dp narrower phone width: Top Expenses switches to compact accessible IconButton, chart & buttons stay single-line
        setWidth(320.dp)
        composeRule.onNodeWithTag("home_lazy_column").performScrollToNode(hasText("6-Month Cashflow"))
        composeRule.onNodeWithTag("home_lazy_column").performScrollToNode(hasTestTag("chart_selected_summary"))
        monthKeys.forEach { key ->
            val layout = composeRule.onNodeWithTag("chart_x_label_$key").readTextLayout()
            assertEquals("Month label '$key' wrapped at 320dp", 1, layout.lineCount)
            assertFalse("Month label '$key' overflowed at 320dp", layout.hasVisualOverflow)
        }

        composeRule.onNodeWithTag("home_lazy_column").performScrollToNode(hasTestTag("top_expenses_title"))
        val narrowTitleBounds = composeRule.onNodeWithTag("top_expenses_title").also { it.assertIsDisplayed() }.getBoundsInRoot()
        val narrowAction = composeRule.onNodeWithContentDescription("Details").also { it.assertIsDisplayed() }.getBoundsInRoot()
        assertTrue("Narrow Top Expenses title overlapped compact icon action at 320dp", narrowTitleBounds.right <= narrowAction.left)
        composeRule.onNodeWithTag("home_quick_add_fab").assertIsDisplayed()
    }
}
