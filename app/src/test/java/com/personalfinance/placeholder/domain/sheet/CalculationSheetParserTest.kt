package com.personalfinance.placeholder.domain.sheet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculationSheetParserTest {

    private val parser = CalculationSheetParser()

    @Test
    fun `parses opening balance, positive and negative operations, labels, and whitespace`() {
        val opening = parser.parseLine("  700000  ", allowOpeningBalance = true)
        assertEquals(SheetLineKind.OPENING_BALANCE, opening.kind)
        assertEquals(700_000L, opening.deltaMin)
        assertEquals(700_000L, opening.deltaMax)
        assertTrue(opening.isValid)

        val groupedOpening = parser.parseLine("Rp 1.250.000 (Saldo Awal)", allowOpeningBalance = true)
        assertEquals(SheetLineKind.OPENING_BALANCE, groupedOpening.kind)
        assertEquals(1_250_000L, groupedOpening.deltaMin)
        assertEquals("Saldo Awal", groupedOpening.label)

        val expense = parser.parseLine("-250000 (Abang)", allowOpeningBalance = false)
        assertEquals(SheetLineKind.NEGATIVE_OPERATION, expense.kind)
        assertEquals(250_000L, expense.deltaMin)
        assertEquals("Abang", expense.label)

        val income = parser.parseLine(" + 650.000 (Income) ", allowOpeningBalance = false)
        assertEquals(SheetLineKind.POSITIVE_OPERATION, income.kind)
        assertEquals(650_000L, income.deltaMin)
        assertEquals("Income", income.label)
    }

    @Test
    fun `rejects ambiguous bare numbers after opening balance and preserves verbatim text`() {
        val raw = "  450000 (Intermediate?) "
        val res = parser.parseLine(raw, allowOpeningBalance = false)
        assertEquals(SheetLineKind.AMBIGUOUS_BARE_NUMBER, res.kind)
        assertFalse(res.isValid)
        assertEquals(raw, res.rawText)
        assertNull(res.deltaMin)
    }

    @Test
    fun `handles empty lines, invalid text, and overflow integers safely`() {
        val empty = parser.parseLine("   ", allowOpeningBalance = true)
        assertEquals(SheetLineKind.EMPTY, empty.kind)
        assertTrue(empty.isValid)

        val invalid = parser.parseLine("catatan random tanpa angka", allowOpeningBalance = false)
        assertEquals(SheetLineKind.INVALID, invalid.kind)
        assertFalse(invalid.isValid)

        val overflow = parser.parseLine("+99999999999999999999 (Terlalu besar)", allowOpeningBalance = false)
        assertEquals(SheetLineKind.OVERFLOW_ERROR, overflow.kind)
        assertFalse(overflow.isValid)
    }

    @Test
    fun `parses explicit min-max ranges and rejects ambiguous shorthand`() {
        val explicitRange = parser.parseLine("+800000..1000000 (Est Bonus)", allowOpeningBalance = false)
        assertEquals(SheetLineKind.POSITIVE_OPERATION, explicitRange.kind)
        assertEquals(800_000L, explicitRange.deltaMin)
        assertEquals(1_000_000L, explicitRange.deltaMax)
        assertEquals("Est Bonus", explicitRange.label)

        val rpSpacedRange = parser.parseLine("-Rp 200.000 - Rp 350.000 (Listrik)", allowOpeningBalance = false)
        assertEquals(SheetLineKind.NEGATIVE_OPERATION, rpSpacedRange.kind)
        assertEquals(200_000L, rpSpacedRange.deltaMin)
        assertEquals(350_000L, rpSpacedRange.deltaMax)

        // Ambiguous shorthands must NOT be guessed automatically
        listOf(
            "800-1",
            "+800-1 (Shorthand)",
            "+1.5-1.7 (Bonus)",
            "-1.5jt (Gaji?)",
            "+900000..700000 (Inverted)"
        ).forEach { sample ->
            val rejected = parser.parseLine(sample, allowOpeningBalance = false)
            assertEquals("Expected AMBIGUOUS_SHORTHAND for '$sample'", SheetLineKind.AMBIGUOUS_SHORTHAND, rejected.kind)
            assertFalse(rejected.isValid)
            assertEquals(sample, rejected.rawText)
        }
    }
}

