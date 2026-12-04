package com.personalfinance.placeholder.domain.sheet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class CalculationSheetEngineTest {

    private val engine = CalculationSheetEngine(CalculationSheetParser())
    private val zone = ZoneId.of("Asia/Jakarta")

    private fun line(id: String, sort: Int, raw: String, dateMillis: Long? = null) = CalculationLine(
        id = id,
        blockId = "blk",
        sortOrder = sort,
        rawText = raw,
        scheduledStartDateMillis = dateMillis,
        createdAt = sort.toLong(),
        updatedAt = sort.toLong()
    )

    @Test
    fun `computes exact running balances for example multiline block`() {
        val block = CalculationBlock(
            id = "b1",
            sheetId = "s1",
            sortOrder = 0,
            title = "Pengeluaran Awal",
            createdAt = 1L,
            updatedAt = 1L,
            lines = listOf(
                line("1", 0, "700000"),
                line("2", 1, "-250000 (Abang)"),
                line("3", 2, "-100000 (Irl)"),
                line("4", 3, "-280000 (SPYL)"),
                line("5", 4, "-38000 (TPYL)")
            )
        )

        val eval = engine.evaluateSingleBlock(block)
        assertEquals(MoneyRange.exact(700_000L), eval.startingBalance)
        assertEquals(MoneyRange.exact(0L), eval.totalPositive)
        assertEquals(MoneyRange.exact(668_000L), eval.totalNegative)
        assertEquals(MoneyRange.exact(32_000L), eval.endingBalance)
        assertEquals(0, eval.invalidLineCount)

        val balances = eval.evaluatedLines.map { it.runningBalanceAfter?.min }
        assertEquals(listOf(700_000L, 450_000L, 350_000L, 70_000L, 32_000L), balances)
    }

    @Test
    fun `interval arithmetic preserves min and max outcomes cleanly and handles invalid lines without corruption`() {
        val block = CalculationBlock(
            id = "b1",
            sheetId = "s1",
            sortOrder = 0,
            title = "Simulasi Cair",
            createdAt = 1L,
            updatedAt = 1L,
            lines = listOf(
                line("1", 0, "100000"),
                line("2", 1, "+800.000..1.000.000 (Bonus)"),
                line("3", 2, "800-1 (Invalid shorthand)"),
                line("4", 3, "-200.000..350.000 (Tagihan)"),
                line("5", 4, "-900000 (Overdraft test)")
            )
        )

        val eval = engine.evaluateSingleBlock(block)
        assertEquals(1, eval.invalidLineCount)
        assertNull(eval.evaluatedLines[2].runningBalanceAfter)
        assertFalse(eval.evaluatedLines[2].parsed.isValid)

        // After +[800k..1M]: [900k..1.1M]
        assertEquals(MoneyRange(900_000L, 1_100_000L), eval.evaluatedLines[1].runningBalanceAfter)
        // After -[200k..350k]: [900k - 350k, 1.1M - 200k] = [550k, 900k]
        assertEquals(MoneyRange(550_000L, 900_000L), eval.evaluatedLines[3].runningBalanceAfter)
        // After -900k: [-350k, 0] (negative balance supported cleanly)
        assertEquals(MoneyRange(-350_000L, 0L), eval.endingBalance)
    }

    @Test
    fun `linked blocks inherit source ending balance while independent blocks stay isolated and cycles are guarded`() {
        val blockA = CalculationBlock(
            id = "a",
            sheetId = "s1",
            sortOrder = 0,
            title = "Pengeluaran Awal",
            createdAt = 1L,
            updatedAt = 1L,
            lines = listOf(
                line("a1", 0, "700000"),
                line("a2", 1, "-668000 (Bills)")
            )
        )
        val blockBLinked = CalculationBlock(
            id = "b",
            sheetId = "s1",
            sortOrder = 1,
            title = "Sisa Uang",
            sourceBlockId = "a",
            createdAt = 2L,
            updatedAt = 2L,
            lines = listOf(
                line("b1", 0, "+500000 (Bonus)"),
                line("b2", 1, "-100000 (Jajan)")
            )
        )
        val blockCIndependent = CalculationBlock(
            id = "c",
            sheetId = "s1",
            sortOrder = 2,
            title = "Dana Terpisah",
            sourceBlockId = null,
            createdAt = 3L,
            updatedAt = 3L,
            lines = listOf(
                line("c1", 0, "200000"),
                line("c2", 1, "-50000 (Parking)")
            )
        )

        val date1 = ZonedDateTime.of(2026, 12, 15, 9, 0, 0, 0, zone).toInstant().toEpochMilli()
        val sheet = CalculationSheet(
            id = "s1",
            title = "Januari",
            createdAt = 1L,
            updatedAt = 1L,
            blocks = listOf(
                blockA,
                blockBLinked,
                blockCIndependent.copy(scheduledStartDateMillis = date1, reminderEnabled = true)
            )
        )

        val evaluated = engine.evaluateSheet(sheet)
        assertEquals(MoneyRange.exact(32_000L), evaluated.evaluatedBlocks[0].endingBalance)
        assertEquals(MoneyRange.exact(32_000L), evaluated.evaluatedBlocks[1].startingBalance)
        assertEquals(MoneyRange.exact(432_000L), evaluated.evaluatedBlocks[1].endingBalance)
        assertEquals(MoneyRange.exact(150_000L), evaluated.evaluatedBlocks[2].endingBalance)

        // Sheet terminal total = B (432k) + C (150k) = 582k (does NOT double-count A!)
        assertEquals(MoneyRange.exact(582_000L), evaluated.finalProjectedBalance)
        assertEquals(1, evaluated.datedEntryCount)

        val calendar = engine.buildCalendarEntries(listOf(evaluated), zone)
        assertEquals(1, calendar.size)
        assertTrue(calendar.single().reminderEnabled)
        assertEquals(MoneyRange.exact(150_000L), calendar.single().amountRange)

        // Cycle protection check
        val cyclicSheet = sheet.copy(
            blocks = listOf(
                blockA.copy(sourceBlockId = "b"),
                blockBLinked.copy(sourceBlockId = "a")
            )
        )
        val cyclicEval = engine.evaluateSheet(cyclicSheet)
        assertTrue(cyclicEval.evaluatedBlocks.any { it.hasLinkCycleError })
    }
}

