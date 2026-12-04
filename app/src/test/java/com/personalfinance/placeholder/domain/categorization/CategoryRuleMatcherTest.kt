package com.personalfinance.placeholder.domain.categorization

import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.CategoryRule
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryRuleMatcherTest {

    private val matcher = CategoryRuleMatcher()

    private val shopping = Category("c-shop", "Shopping", CategoryType.EXPENSE, "bag", 0xFF81B29AL)
    private val food = Category("c-food", "Food & Drinks", CategoryType.EXPENSE, "food", 0xFFE07A5FL)
    private val bills = Category("c-bills", "Bills", CategoryType.EXPENSE, "bill", 0xFF4D908EL)
    private val transport = Category("c-trans", "Transportation", CategoryType.EXPENSE, "car", 0xFF3D405BL)
    private val archivedCat = Category("c-arch", "Old", CategoryType.EXPENSE, "old", 0xFF000000L, isArchived = true)

    @Test
    fun `matches keyword patterns case-insensitively and ignores transfers`() {
        val rules = listOf(
            CategoryRule("r1", "Alfamart", "Alfamart", null, TransactionType.EXPENSE, shopping.id, 100, true, 1L, 1L),
            CategoryRule("r2", "PLN", "PLN", null, TransactionType.EXPENSE, bills.id, 100, true, 1L, 1L),
            CategoryRule("r3", "Grab", "Grab", null, TransactionType.EXPENSE, transport.id, 100, true, 1L, 1L)
        )
        val categories = listOf(shopping, food, bills, transport)

        val matchAlfamart = matcher.match(
            merchant = "alfamart kemang",
            description = "Spent 40.000 at alfamart kemang",
            sourcePackage = "com.bca.mybca.omni.android",
            transactionType = TransactionType.EXPENSE,
            rules = rules,
            activeCategories = categories
        )
        assertEquals(shopping.id, matchAlfamart?.targetCategoryId)

        val matchTransfer = matcher.match(
            merchant = "Grab",
            description = "Transfer",
            sourcePackage = "com.bca.mybca.omni.android",
            transactionType = TransactionType.TRANSFER,
            rules = rules,
            activeCategories = categories
        )
        assertNull(matchTransfer)
    }

    @Test
    fun `higher priority rule overrides general rule and skips disabled or archived targets`() {
        val rules = listOf(
            CategoryRule("r-general", "Alfamart General", "Alfamart", null, TransactionType.EXPENSE, shopping.id, 100, true, 1L, 1L),
            CategoryRule("r-override", "Alfamart Coffee Override", "Alfamart", "com.gojek.app", TransactionType.EXPENSE, food.id, 250, true, 2L, 2L),
            CategoryRule("r-disabled", "Disabled High", "Alfamart", null, TransactionType.EXPENSE, bills.id, 999, false, 3L, 3L),
            CategoryRule("r-archived", "Archived Target", "Alfamart", null, TransactionType.EXPENSE, archivedCat.id, 999, true, 4L, 4L)
        )

        val matchGoPay = matcher.match(
            merchant = "Alfamart",
            description = "GoPay at Alfamart",
            sourcePackage = "com.gojek.app",
            transactionType = TransactionType.EXPENSE,
            rules = rules,
            activeCategories = listOf(shopping, food, bills, archivedCat)
        )
        assertEquals(food.id, matchGoPay?.targetCategoryId)
        assertEquals("r-override", matchGoPay?.ruleId)
    }
}

