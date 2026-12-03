package com.personalfinance.placeholder.core.format

/**
 * Formats integer Indonesian Rupiah (IDR) minor units ([Long]) without floating-point arithmetic.
 *
 * Whole rupiah values are formatted with dot thousands separators per Indonesian convention,
 * e.g., `1250000L -> "Rp1.250.000"` and `-50000L -> "-Rp50.000"`.
 */
object IdrFormatter {

    fun format(amount: Long, includePlusSign: Boolean = false): String {
        val prefix = when {
            amount < 0L -> "-Rp"
            amount > 0L && includePlusSign -> "+Rp"
            else -> "Rp"
        }

        // Convert via unsigned magnitude so Long.MIN_VALUE does not overflow.
        val magnitude = if (amount < 0L) {
            (amount.inv().toULong() + 1uL)
        } else {
            amount.toULong()
        }

        val digits = magnitude.toString()
        val grouped = buildString(digits.length + digits.length / 3) {
            for (index in digits.indices) {
                if (index > 0 && (digits.length - index) % 3 == 0) {
                    append('.')
                }
                append(digits[index])
            }
        }
        return prefix + grouped
    }

    /**
     * Formats an IDR amount from user numeric input string into grouped digits without currency
     * prefix, returning null when the string is not a valid non-negative whole number.
     */
    fun parseWholeRupiah(raw: String): Long? {
        val cleaned = raw.trim()
            .removePrefix("Rp")
            .removePrefix("rp")
            .replace(".", "")
            .replace(",", "")
            .replace(" ", "")
        if (cleaned.isEmpty() || !cleaned.all { it.isDigit() }) {
            return null
        }
        return cleaned.toLongOrNull()
    }
}

