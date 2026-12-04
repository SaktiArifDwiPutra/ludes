package com.personalfinance.placeholder.domain.sheet

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure line parser for LUDES Financial Calculation Sheets.
 *
 * Syntax rules:
 * - Preserves the user's [rawText] verbatim (never mutates original text).
 * - First non-empty line in an unlinked block with a bare positive amount (`700000`, `700.000`,
 *   or explicit range `700.000..900.000`) is parsed as [SheetLineKind.OPENING_BALANCE].
 * - Subsequent bare numbers (or bare numbers inside a block linked to another block's ending balance)
 *   are rejected as [SheetLineKind.AMBIGUOUS_BARE_NUMBER] so intermediate results or missing signs
 *   are never double-counted or silently treated as income.
 * - Positive operations require explicit `+` (`+650000 (Income)` or `+800.000..1.000.000 (Bonus)`).
 * - Negative operations require explicit `-` (`-250000 (Abang)` or `-200.000..300.000 (Bill)`).
 * - Ambiguous shorthand (`800-1`, `1.5-1.7`, inverted range `900000..700000`) is flagged explicitly
 *   as [SheetLineKind.AMBIGUOUS_SHORTHAND] instead of guessing intent.
 * - Uses strictly integer [Long] currency math with overflow guards.
 */
@Singleton
class CalculationSheetParser @Inject constructor() {

    fun parseLine(
        rawText: String,
        allowOpeningBalance: Boolean,
        explicitMinAmount: Long? = null,
        explicitMaxAmount: Long? = null
    ): ParsedSheetLineResult {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return ParsedSheetLineResult(
                kind = SheetLineKind.EMPTY,
                rawText = rawText,
                label = null
            )
        }

        val (expressionPart, label) = splitTrailingLabel(trimmed)
        if (expressionPart.isEmpty()) {
            return invalid(rawText, label, "Missing numeric amount before label.")
        }

        val firstChar = expressionPart.first()
        val hasExplicitSign = firstChar == '+' || firstChar == '-'
        val signChar = if (hasExplicitSign) firstChar else null
        val body = if (hasExplicitSign) expressionPart.substring(1).trim() else expressionPart

        if (body.isEmpty()) {
            return invalid(rawText, label, "Missing amount after '${firstChar}'.")
        }

        // Reject extra operators inside an unbracketed expression except supported range separators
        if (explicitMinAmount != null && explicitMaxAmount != null && hasExplicitSign) {
            if (explicitMinAmount <= 0L || explicitMaxAmount < explicitMinAmount) {
                return invalid(rawText, label, "Structured estimate range must have positive min <= max.")
            }
            return if (signChar == '+') {
                ParsedSheetLineResult(
                    kind = SheetLineKind.POSITIVE_OPERATION,
                    rawText = rawText,
                    label = label,
                    deltaMin = explicitMinAmount,
                    deltaMax = explicitMaxAmount
                )
            } else {
                ParsedSheetLineResult(
                    kind = SheetLineKind.NEGATIVE_OPERATION,
                    rawText = rawText,
                    label = label,
                    deltaMin = explicitMinAmount,
                    deltaMax = explicitMaxAmount
                )
            }
        }

        val rangeAttempt = tryParseExplicitRange(body)
        when (rangeAttempt) {
            is RangeParseResult.Matched -> {
                return buildSignedOrOpeningResult(
                    rawText = rawText,
                    label = label,
                    signChar = signChar,
                    allowOpeningBalance = allowOpeningBalance,
                    minAmount = rangeAttempt.min,
                    maxAmount = rangeAttempt.max
                )
            }
            is RangeParseResult.Ambiguous -> {
                return ParsedSheetLineResult(
                    kind = SheetLineKind.AMBIGUOUS_SHORTHAND,
                    rawText = rawText,
                    label = label,
                    warningMessage = rangeAttempt.reason
                )
            }
            RangeParseResult.Overflow -> {
                return ParsedSheetLineResult(
                    kind = SheetLineKind.OVERFLOW_ERROR,
                    rawText = rawText,
                    label = label,
                    warningMessage = "Amount exceeds supported integer range."
                )
            }
            RangeParseResult.NotARange -> Unit
        }

        // Single amount parsing
        return when (val single = parseSinglePositiveIdr(body)) {
            is SingleAmountResult.Valid -> {
                buildSignedOrOpeningResult(
                    rawText = rawText,
                    label = label,
                    signChar = signChar,
                    allowOpeningBalance = allowOpeningBalance,
                    minAmount = single.amount,
                    maxAmount = single.amount
                )
            }
            is SingleAmountResult.Ambiguous -> ParsedSheetLineResult(
                kind = SheetLineKind.AMBIGUOUS_SHORTHAND,
                rawText = rawText,
                label = label,
                warningMessage = single.reason
            )
            SingleAmountResult.Overflow -> ParsedSheetLineResult(
                kind = SheetLineKind.OVERFLOW_ERROR,
                rawText = rawText,
                label = label,
                warningMessage = "Amount exceeds supported integer range."
            )
            is SingleAmountResult.Invalid -> invalid(rawText, label, single.reason)
        }
    }

    private fun buildSignedOrOpeningResult(
        rawText: String,
        label: String?,
        signChar: Char?,
        allowOpeningBalance: Boolean,
        minAmount: Long,
        maxAmount: Long
    ): ParsedSheetLineResult {
        return when (signChar) {
            '+' -> ParsedSheetLineResult(
                kind = SheetLineKind.POSITIVE_OPERATION,
                rawText = rawText,
                label = label,
                deltaMin = minAmount,
                deltaMax = maxAmount
            )
            '-' -> ParsedSheetLineResult(
                kind = SheetLineKind.NEGATIVE_OPERATION,
                rawText = rawText,
                label = label,
                deltaMin = minAmount,
                deltaMax = maxAmount
            )
            else -> {
                if (allowOpeningBalance) {
                    ParsedSheetLineResult(
                        kind = SheetLineKind.OPENING_BALANCE,
                        rawText = rawText,
                        label = label,
                        deltaMin = minAmount,
                        deltaMax = maxAmount
                    )
                } else {
                    ParsedSheetLineResult(
                        kind = SheetLineKind.AMBIGUOUS_BARE_NUMBER,
                        rawText = rawText,
                        label = label,
                        warningMessage = "Bare amount after opening balance needs '+' or '-' sign."
                    )
                }
            }
        }
    }

    private fun splitTrailingLabel(trimmed: String): Pair<String, String?> {
        if (!trimmed.endsWith(")")) return trimmed to null
        val openIdx = trimmed.lastIndexOf('(')
        if (openIdx <= 0) return trimmed to null
        val expr = trimmed.substring(0, openIdx).trim()
        val label = trimmed.substring(openIdx + 1, trimmed.length - 1).trim().takeIf { it.isNotEmpty() }
        return expr to label
    }

    private fun tryParseExplicitRange(body: String): RangeParseResult {
        val separatorMatch = EXPLICIT_RANGE_SEPARATOR_REGEX.find(body)
        if (separatorMatch == null) {
            // Check for bare shorthand hyphen like `800-1` or `1.5-1.7`
            val dashIdx = body.indexOf('-')
            if (dashIdx > 0 && dashIdx < body.lastIndex) {
                val left = body.substring(0, dashIdx).trim()
                val right = body.substring(dashIdx + 1).trim()
                return validateAndBuildRange(left, right, separator = "-")
            }
            return RangeParseResult.NotARange
        }

        val left = body.substring(0, separatorMatch.range.first).trim()
        val right = body.substring(separatorMatch.range.last + 1).trim()
        return validateAndBuildRange(left, right, separator = separatorMatch.value.trim())
    }

    private fun validateAndBuildRange(leftRaw: String, rightRaw: String, separator: String): RangeParseResult {
        if (leftRaw.isEmpty() || rightRaw.isEmpty()) {
            return RangeParseResult.Ambiguous("Incomplete range '$leftRaw$separator$rightRaw'.")
        }

        // Detect decimal shorthand like 1.5 or 1.7 or shorthand values < 1000 with hyphen separator (800-1)
        val leftSingle = parseSinglePositiveIdr(leftRaw)
        val rightSingle = parseSinglePositiveIdr(rightRaw)

        if (leftSingle is SingleAmountResult.Overflow || rightSingle is SingleAmountResult.Overflow) {
            return RangeParseResult.Overflow
        }
        if (leftSingle is SingleAmountResult.Ambiguous) {
            return RangeParseResult.Ambiguous(leftSingle.reason)
        }
        if (rightSingle is SingleAmountResult.Ambiguous) {
            return RangeParseResult.Ambiguous(rightSingle.reason)
        }
        if (leftSingle !is SingleAmountResult.Valid || rightSingle !is SingleAmountResult.Valid) {
            return RangeParseResult.Ambiguous("Could not parse range bounds; use full IDR amounts e.g. +800000..1000000.")
        }

        val leftHasCurrencyOrGrouping = hasCurrencyPrefixOrThousandsGrouping(leftRaw)
        val rightHasCurrencyOrGrouping = hasCurrencyPrefixOrThousandsGrouping(rightRaw)

        // Strict guard against ambiguous shorthand like `800-1` or `500-700` with bare hyphen when < 1000
        if (separator == "-" &&
            (!leftHasCurrencyOrGrouping || !rightHasCurrencyOrGrouping) &&
            (leftSingle.amount < 1_000L || rightSingle.amount < 1_000L)
        ) {
            return RangeParseResult.Ambiguous(
                "Ambiguous shorthand '$leftRaw-$rightRaw'; write full amounts e.g. 800000..1000000."
            )
        }

        if (leftSingle.amount > rightSingle.amount) {
            return RangeParseResult.Ambiguous(
                "Range minimum (${leftSingle.amount}) exceeds maximum (${rightSingle.amount}); swap bounds or use '-'."
            )
        }

        return RangeParseResult.Matched(leftSingle.amount, rightSingle.amount)
    }

    private fun hasCurrencyPrefixOrThousandsGrouping(token: String): Boolean {
        val trimmed = token.trim()
        return trimmed.startsWith("Rp", ignoreCase = true) ||
            trimmed.startsWith("IDR", ignoreCase = true) ||
            GROUPED_IDR_REGEX.matches(stripCurrencyPrefix(trimmed))
    }

    private fun stripCurrencyPrefix(token: String): String =
        token.trim()
            .replaceFirst(CURRENCY_PREFIX_REGEX, "")
            .trim()

    private fun parseSinglePositiveIdr(rawToken: String): SingleAmountResult {
        val clean = stripCurrencyPrefix(rawToken)
        if (clean.isEmpty()) {
            return SingleAmountResult.Invalid("Empty numeric value.")
        }
        if (UNIT_SHORTHAND_SUFFIX_REGEX.containsMatchIn(clean)) {
            return SingleAmountResult.Ambiguous(
                "Unit shorthand ('$clean') is ambiguous; enter full rupiah digits e.g. 800000."
            )
        }

        // Remove Indonesian `.00` or `,00` trailing cents only when preceded by valid integer body
        val withoutZeroCents = clean.replace(TRAILING_ZERO_CENTS_REGEX, "")
        if (SHORT_DECIMAL_REGEX.matches(withoutZeroCents)) {
            return SingleAmountResult.Ambiguous(
                "Ambiguous decimal '$clean'; use full rupiah amount without decimal shorthand."
            )
        }

        val normalizedDigits = when {
            PLAIN_DIGITS_REGEX.matches(withoutZeroCents) -> withoutZeroCents
            GROUPED_IDR_REGEX.matches(withoutZeroCents) -> withoutZeroCents.replace(".", "").replace(",", "")
            else -> return SingleAmountResult.Invalid("Unrecognized amount format '$rawToken'.")
        }

        val parsed = normalizedDigits.toLongOrNull()
            ?: return SingleAmountResult.Overflow
        if (parsed < 0L) {
            return SingleAmountResult.Invalid("Amount must not be negative.")
        }
        return SingleAmountResult.Valid(parsed)
    }

    private fun invalid(rawText: String, label: String?, message: String): ParsedSheetLineResult =
        ParsedSheetLineResult(
            kind = SheetLineKind.INVALID,
            rawText = rawText,
            label = label,
            warningMessage = message
        )

    private sealed interface RangeParseResult {
        data class Matched(val min: Long, val max: Long) : RangeParseResult
        data class Ambiguous(val reason: String) : RangeParseResult
        data object Overflow : RangeParseResult
        data object NotARange : RangeParseResult
    }

    private sealed interface SingleAmountResult {
        data class Valid(val amount: Long) : SingleAmountResult
        data class Ambiguous(val reason: String) : SingleAmountResult
        data object Overflow : SingleAmountResult
        data class Invalid(val reason: String) : SingleAmountResult
    }

    private companion object {
        val CURRENCY_PREFIX_REGEX = Regex("""^(?:Rp\.?|IDR)\s*""", RegexOption.IGNORE_CASE)
        val EXPLICIT_RANGE_SEPARATOR_REGEX = Regex("""\.\.|–|—|~|\s+(?:sd|s\.d\.?|to)\s+""", RegexOption.IGNORE_CASE)
        val TRAILING_ZERO_CENTS_REGEX = Regex("""([.,]00)$""")
        val PLAIN_DIGITS_REGEX = Regex("""^\d+$""")
        val GROUPED_IDR_REGEX = Regex("""^\d{1,3}(?:[.,]\d{3})+$""")
        val SHORT_DECIMAL_REGEX = Regex("""^\d{1,6}[.,]\d{1,2}$""")
        val UNIT_SHORTHAND_SUFFIX_REGEX = Regex("""^\d+(?:[.,]\d+)?\s*[a-zA-Z]+$""")
    }
}
