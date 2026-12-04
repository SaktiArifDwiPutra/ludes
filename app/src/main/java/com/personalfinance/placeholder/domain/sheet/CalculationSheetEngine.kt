package com.personalfinance.placeholder.domain.sheet

import com.personalfinance.placeholder.core.format.DateFormatter
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure calculation engine for LUDES Hybrid Financial Calculation Sheets.
 *
 * Guarantees:
 * - Strictly integer [Long] arithmetic (`Long` [MoneyRange]) — never `Float` or `Double`.
 * - Overflow-safe via [Math.addExact] and [Math.subtractExact].
 * - Blocks are completely independent unless `sourceBlockId` explicitly links a block's starting
 *   balance to another block's ending balance (with cycle protection).
 * - Invalid/ambiguous lines are flagged inline without corrupting valid calculations.
 * - Zero interaction with actual transactions, account balances, or actual analytics.
 */
@Singleton
class CalculationSheetEngine @Inject constructor(
    private val parser: CalculationSheetParser
) {

    fun evaluateSheet(sheet: CalculationSheet): EvaluatedCalculationSheet {
        val orderedBlocks = sheet.blocks.sortedWith(
            compareBy<CalculationBlock> { it.sortOrder }.thenBy { it.createdAt }
        )
        val blocksById = orderedBlocks.associateBy { it.id }
        val memo = HashMap<String, EvaluatedCalculationBlock>()
        val visiting = HashSet<String>()

        fun evaluateBlockRecursive(blockId: String): EvaluatedCalculationBlock? {
            memo[blockId]?.let { return it }
            val block = blocksById[blockId] ?: return null
            if (!visiting.add(blockId)) {
                return evaluateBlockInternal(
                    block = block,
                    inheritedStart = null,
                    hasCycleError = true
                )
            }

            val linkedParentResult = block.sourceBlockId
                ?.takeIf { it in blocksById }
                ?.let { parentId ->
                    if (parentId in visiting) {
                        null
                    } else {
                        evaluateBlockRecursive(parentId)
                    }
                }
            val cycleDetected = block.sourceBlockId != null &&
                block.sourceBlockId in blocksById &&
                linkedParentResult == null

            val evaluated = evaluateBlockInternal(
                block = block,
                inheritedStart = linkedParentResult?.endingBalance,
                hasCycleError = cycleDetected
            )
            visiting.remove(blockId)
            memo[blockId] = evaluated
            return evaluated
        }

        val evaluatedBlocks = orderedBlocks.mapNotNull { evaluateBlockRecursive(it.id) }

        val openingSum = sumRangesSafe(
            evaluatedBlocks
                .filter { it.block.sourceBlockId == null || it.block.sourceBlockId !in blocksById }
                .map { it.startingBalance }
        )
        val totalPositive = sumRangesSafe(evaluatedBlocks.map { it.totalPositive })
        val totalNegative = sumRangesSafe(evaluatedBlocks.map { it.totalNegative })
        // Only root/leaf terminal projections if chained, or if blocks are chained:
        // Wait: if Block B links from Block A, summing both A.ending + B.ending would double-count!
        // Summing terminal blocks (blocks not referenced as sourceBlockId by another block in the sheet)
        // accurately reflects combined sheet outcome across both independent blocks and chains.
        val referencedAsSources = evaluatedBlocks.mapNotNull { it.block.sourceBlockId }.toSet()
        val terminalBlocks = evaluatedBlocks.filter { it.block.id !in referencedAsSources }
        val finalProjected = if (terminalBlocks.isNotEmpty()) {
            sumRangesSafe(terminalBlocks.map { it.endingBalance })
        } else {
            MoneyRange.ZERO
        }

        val unresolvedCount = evaluatedBlocks.sumOf { it.invalidLineCount }
        val datedCount = evaluatedBlocks.sumOf { evalBlock ->
            (if (evalBlock.block.scheduledStartDateMillis != null) 1 else 0) +
                evalBlock.evaluatedLines.count { it.line.scheduledStartDateMillis != null }
        }

        return EvaluatedCalculationSheet(
            sheet = sheet,
            evaluatedBlocks = evaluatedBlocks,
            totalOpeningBalance = openingSum,
            totalPositiveOperations = totalPositive,
            totalNegativeOperations = totalNegative,
            finalProjectedBalance = finalProjected,
            unresolvedOrInvalidLineCount = unresolvedCount,
            datedEntryCount = datedCount
        )
    }

    fun evaluateSingleBlock(
        block: CalculationBlock,
        inheritedStartBalance: MoneyRange? = null
    ): EvaluatedCalculationBlock = evaluateBlockInternal(
        block = block,
        inheritedStart = inheritedStartBalance,
        hasCycleError = false
    )

    private fun evaluateBlockInternal(
        block: CalculationBlock,
        inheritedStart: MoneyRange?,
        hasCycleError: Boolean
    ): EvaluatedCalculationBlock {
        val orderedLines = block.lines.sortedWith(
            compareBy<CalculationLine> { it.sortOrder }.thenBy { it.createdAt }
        )

        var currentRunning: MoneyRange = inheritedStart ?: MoneyRange.ZERO
        var openingBalance: MoneyRange = inheritedStart ?: MoneyRange.ZERO
        var allowOpeningOnNextValue = inheritedStart == null && !hasCycleError
        var totalPos = MoneyRange.ZERO
        var totalNeg = MoneyRange.ZERO
        var invalidCount = if (hasCycleError) 1 else 0

        val evaluatedLines = ArrayList<EvaluatedSheetLine>(orderedLines.size)

        for (line in orderedLines) {
            val parsed = parser.parseLine(
                rawText = line.rawText,
                allowOpeningBalance = allowOpeningOnNextValue,
                explicitMinAmount = line.explicitMinAmount,
                explicitMaxAmount = line.explicitMaxAmount
            )

            when (parsed.kind) {
                SheetLineKind.EMPTY -> {
                    evaluatedLines.add(
                        EvaluatedSheetLine(
                            line = line,
                            parsed = parsed,
                            runningBalanceAfter = null
                        )
                    )
                }

                SheetLineKind.OPENING_BALANCE -> {
                    val delta = parsed.deltaRange ?: MoneyRange.ZERO
                    openingBalance = delta
                    currentRunning = delta
                    allowOpeningOnNextValue = false
                    evaluatedLines.add(
                        EvaluatedSheetLine(
                            line = line,
                            parsed = parsed,
                            runningBalanceAfter = currentRunning
                        )
                    )
                }

                SheetLineKind.POSITIVE_OPERATION -> {
                    allowOpeningOnNextValue = false
                    val delta = parsed.deltaRange ?: MoneyRange.ZERO
                    val nextRunning = addIntervalOrNull(currentRunning, delta)
                    val nextPos = addIntervalOrNull(totalPos, delta)
                    if (nextRunning == null || nextPos == null) {
                        invalidCount += 1
                        evaluatedLines.add(
                            EvaluatedSheetLine(
                                line = line,
                                parsed = parsed.copy(
                                    kind = SheetLineKind.OVERFLOW_ERROR,
                                    warningMessage = "Running balance overflowed supported integer range."
                                ),
                                runningBalanceAfter = null
                            )
                        )
                    } else {
                        currentRunning = nextRunning
                        totalPos = nextPos
                        evaluatedLines.add(
                            EvaluatedSheetLine(
                                line = line,
                                parsed = parsed,
                                runningBalanceAfter = currentRunning
                            )
                        )
                    }
                }

                SheetLineKind.NEGATIVE_OPERATION -> {
                    allowOpeningOnNextValue = false
                    val delta = parsed.deltaRange ?: MoneyRange.ZERO
                    val nextRunning = subtractIntervalOrNull(currentRunning, delta)
                    val nextNeg = addIntervalOrNull(totalNeg, delta)
                    if (nextRunning == null || nextNeg == null) {
                        invalidCount += 1
                        evaluatedLines.add(
                            EvaluatedSheetLine(
                                line = line,
                                parsed = parsed.copy(
                                    kind = SheetLineKind.OVERFLOW_ERROR,
                                    warningMessage = "Running balance overflowed supported integer range."
                                ),
                                runningBalanceAfter = null
                            )
                        )
                    } else {
                        currentRunning = nextRunning
                        totalNeg = nextNeg
                        evaluatedLines.add(
                            EvaluatedSheetLine(
                                line = line,
                                parsed = parsed,
                                runningBalanceAfter = currentRunning
                            )
                        )
                    }
                }

                SheetLineKind.AMBIGUOUS_BARE_NUMBER,
                SheetLineKind.AMBIGUOUS_SHORTHAND,
                SheetLineKind.OVERFLOW_ERROR,
                SheetLineKind.INVALID -> {
                    invalidCount += 1
                    evaluatedLines.add(
                        EvaluatedSheetLine(
                            line = line,
                            parsed = parsed,
                            runningBalanceAfter = null
                        )
                    )
                }
            }
        }

        return EvaluatedCalculationBlock(
            block = block,
            startingBalance = openingBalance,
            totalPositive = totalPos,
            totalNegative = totalNeg,
            endingBalance = currentRunning,
            invalidLineCount = invalidCount,
            hasLinkCycleError = hasCycleError,
            evaluatedLines = evaluatedLines
        )
    }

    fun buildCalendarEntries(
        evaluatedSheets: List<EvaluatedCalculationSheet>,
        zoneId: ZoneId
    ): List<SheetCalendarEntry> {
        val entries = mutableListOf<SheetCalendarEntry>()
        for (evalSheet in evaluatedSheets) {
            val sheet = evalSheet.sheet
            for (evalBlock in evalSheet.evaluatedBlocks) {
                val block = evalBlock.block
                val blockStart = block.scheduledStartDateMillis
                if (blockStart != null) {
                    entries.add(
                        SheetCalendarEntry(
                            id = "block:${block.id}",
                            sourceType = SheetCalendarSourceType.BLOCK,
                            sheetId = sheet.id,
                            sheetTitle = sheet.title,
                            blockId = block.id,
                            blockTitle = block.title,
                            title = block.title,
                            description = block.description,
                            startDateMillis = blockStart,
                            endDateMillis = block.scheduledEndDateMillis,
                            formattedDateRange = formatDateOrRange(blockStart, block.scheduledEndDateMillis, zoneId),
                            amountRange = evalBlock.endingBalance,
                            isIncome = null,
                            reminderEnabled = block.reminderEnabled,
                            hasInvalidSyntax = evalBlock.invalidLineCount > 0
                        )
                    )
                }

                for (evalLine in evalBlock.evaluatedLines) {
                    val line = evalLine.line
                    val lineStart = line.scheduledStartDateMillis ?: continue
                    val parsed = evalLine.parsed
                    val title = parsed.label?.takeIf { it.isNotBlank() } ?: line.rawText.trim()
                    val isIncome = when (parsed.kind) {
                        SheetLineKind.POSITIVE_OPERATION, SheetLineKind.OPENING_BALANCE -> true
                        SheetLineKind.NEGATIVE_OPERATION -> false
                        else -> null
                    }
                    entries.add(
                        SheetCalendarEntry(
                            id = "line:${line.id}",
                            sourceType = SheetCalendarSourceType.LINE,
                            sheetId = sheet.id,
                            sheetTitle = sheet.title,
                            blockId = block.id,
                            blockTitle = block.title,
                            title = title,
                            description = "${sheet.title} • ${block.title}",
                            startDateMillis = lineStart,
                            endDateMillis = line.scheduledEndDateMillis,
                            formattedDateRange = formatDateOrRange(lineStart, line.scheduledEndDateMillis, zoneId),
                            amountRange = parsed.deltaRange,
                            isIncome = isIncome,
                            reminderEnabled = line.reminderEnabled,
                            hasInvalidSyntax = parsed.isWarningOrError
                        )
                    )
                }
            }
        }

        return entries.sortedWith(
            compareBy<SheetCalendarEntry> { it.startDateMillis }
                .thenBy { it.sourceType }
                .thenBy { it.title }
        )
    }

    private fun formatDateOrRange(startMillis: Long, endMillis: Long?, zoneId: ZoneId): String {
        val startStr = DateFormatter.formatDate(startMillis, zoneId)
        if (endMillis == null || endMillis == startMillis) return startStr
        val endStr = DateFormatter.formatDate(endMillis, zoneId)
        return if (startStr == endStr) startStr else "$startStr – $endStr"
    }

    private fun addIntervalOrNull(a: MoneyRange, b: MoneyRange): MoneyRange? = try {
        MoneyRange(
            min = Math.addExact(a.min, b.min),
            max = Math.addExact(a.max, b.max)
        )
    } catch (_: ArithmeticException) {
        null
    }

    private fun subtractIntervalOrNull(a: MoneyRange, b: MoneyRange): MoneyRange? = try {
        // Subtracting [b.min, b.max] from [a.min, a.max] yields [a.min - b.max, a.max - b.min]
        MoneyRange(
            min = Math.subtractExact(a.min, b.max),
            max = Math.subtractExact(a.max, b.min)
        )
    } catch (_: ArithmeticException) {
        null
    }

    private fun sumRangesSafe(ranges: List<MoneyRange>): MoneyRange {
        var acc = MoneyRange.ZERO
        for (r in ranges) {
            acc = addIntervalOrNull(acc, r) ?: return acc
        }
        return acc
    }
}

