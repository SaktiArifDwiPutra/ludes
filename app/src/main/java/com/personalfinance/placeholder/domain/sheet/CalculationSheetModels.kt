package com.personalfinance.placeholder.domain.sheet

enum class SheetLineKind {
    EMPTY,
    OPENING_BALANCE,
    POSITIVE_OPERATION,
    NEGATIVE_OPERATION,
    AMBIGUOUS_BARE_NUMBER,
    AMBIGUOUS_SHORTHAND,
    OVERFLOW_ERROR,
    INVALID
}

/**
 * Exact integer IDR interval ([min] <= [max]) so uncertain estimates propagate
 * minimum and maximum outcomes without floating-point arithmetic.
 */
data class MoneyRange(
    val min: Long,
    val max: Long
) {
    init {
        require(min <= max) { "MoneyRange requires min <= max ($min > $max)" }
    }

    val isExact: Boolean get() = min == max

    companion object {
        val ZERO = MoneyRange(0L, 0L)
        fun exact(amount: Long): MoneyRange = MoneyRange(amount, amount)
    }
}

data class ParsedSheetLineResult(
    val kind: SheetLineKind,
    val rawText: String,
    val label: String?,
    val deltaMin: Long? = null,
    val deltaMax: Long? = null,
    val warningMessage: String? = null
) {
    val isValid: Boolean
        get() = kind == SheetLineKind.EMPTY ||
            kind == SheetLineKind.OPENING_BALANCE ||
            kind == SheetLineKind.POSITIVE_OPERATION ||
            kind == SheetLineKind.NEGATIVE_OPERATION

    val isWarningOrError: Boolean get() = !isValid

    val deltaRange: MoneyRange?
        get() = if (deltaMin != null && deltaMax != null) MoneyRange(deltaMin, deltaMax) else null
}

data class CalculationLine(
    val id: String,
    val blockId: String,
    val sortOrder: Int,
    val rawText: String,
    val explicitMinAmount: Long? = null,
    val explicitMaxAmount: Long? = null,
    val scheduledStartDateMillis: Long? = null,
    val scheduledEndDateMillis: Long? = null,
    val reminderEnabled: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
)

data class CalculationBlock(
    val id: String,
    val sheetId: String,
    val sortOrder: Int,
    val title: String,
    val description: String? = null,
    val sourceBlockId: String? = null,
    val scheduledStartDateMillis: Long? = null,
    val scheduledEndDateMillis: Long? = null,
    val reminderEnabled: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long,
    val lines: List<CalculationLine> = emptyList()
)

data class CalculationSheet(
    val id: String,
    val title: String,
    val description: String? = null,
    val linkedPlanId: String? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val blocks: List<CalculationBlock> = emptyList()
)

data class EvaluatedSheetLine(
    val line: CalculationLine,
    val parsed: ParsedSheetLineResult,
    val runningBalanceAfter: MoneyRange?
)

data class EvaluatedCalculationBlock(
    val block: CalculationBlock,
    val startingBalance: MoneyRange,
    val totalPositive: MoneyRange,
    val totalNegative: MoneyRange,
    val endingBalance: MoneyRange,
    val invalidLineCount: Int,
    val hasLinkCycleError: Boolean,
    val evaluatedLines: List<EvaluatedSheetLine>
)

data class EvaluatedCalculationSheet(
    val sheet: CalculationSheet,
    val evaluatedBlocks: List<EvaluatedCalculationBlock>,
    val totalOpeningBalance: MoneyRange,
    val totalPositiveOperations: MoneyRange,
    val totalNegativeOperations: MoneyRange,
    val finalProjectedBalance: MoneyRange,
    val unresolvedOrInvalidLineCount: Int,
    val datedEntryCount: Int
)

enum class SheetCalendarSourceType {
    BLOCK,
    LINE
}

data class SheetCalendarEntry(
    val id: String,
    val sourceType: SheetCalendarSourceType,
    val sheetId: String,
    val sheetTitle: String,
    val blockId: String,
    val blockTitle: String,
    val title: String,
    val description: String?,
    val startDateMillis: Long,
    val endDateMillis: Long?,
    val formattedDateRange: String,
    val amountRange: MoneyRange?,
    val isIncome: Boolean?,
    val reminderEnabled: Boolean,
    val hasInvalidSyntax: Boolean
)

