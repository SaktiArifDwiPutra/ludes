package com.personalfinance.placeholder.domain.backup

import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.Transaction
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure RFC 4180 CSV exporter for actual recorded transactions (spreadsheet portability).
 * Excludes dismissed transactions by default unless requested, preserves integer IDR `Long`
 * amounts without floating-point rounding, and neutralizes leading spreadsheet formula prefixes.
 */
@Singleton
class TransactionCsvExporter @Inject constructor() {

    fun export(
        transactions: List<Transaction>,
        accountsById: Map<String, Account>,
        categoriesById: Map<String, Category>,
        zoneId: ZoneId,
        includeDismissed: Boolean = false
    ): Pair<String, Int> {
        val filtered = transactions
            .asSequence()
            .filter { includeDismissed || it.reviewStatus != ReviewStatus.DISMISSED }
            .sortedWith(compareBy<Transaction> { it.occurredAt }.thenBy { it.createdAt })
            .toList()

        val sb = StringBuilder()
        sb.append(
            "id,occurredAtIso,type,amount,currency,account,category,description,merchant,source,reviewStatus,transferGroupId,transferDirection,note\r\n"
        )

        for (tx in filtered) {
            val account = accountsById[tx.accountId]
            val category = tx.categoryId?.let { categoriesById[it] }
            val occurredIso = DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(
                ZonedDateTime.ofInstant(Instant.ofEpochMilli(tx.occurredAt), zoneId)
            )
            val cols = listOf(
                tx.id,
                occurredIso,
                tx.type.name,
                tx.amount.toString(),
                account?.currency ?: "IDR",
                sanitizeSpreadsheetText(account?.name.orEmpty()),
                sanitizeSpreadsheetText(category?.name.orEmpty()),
                sanitizeSpreadsheetText(tx.description),
                sanitizeSpreadsheetText(tx.merchant.orEmpty()),
                tx.source.name,
                tx.reviewStatus.name,
                tx.transferGroupId.orEmpty(),
                tx.transferDirection?.name.orEmpty(),
                sanitizeSpreadsheetText(tx.note.orEmpty())
            )
            sb.append(cols.joinToString(",") { escapeCsvField(it) })
            sb.append("\r\n")
        }

        return sb.toString() to filtered.size
    }

    private fun sanitizeSpreadsheetText(raw: String): String {
        if (raw.isEmpty()) return raw
        return when (raw.first()) {
            '=', '+', '-', '@', '\t', '\r' -> "'$raw"
            else -> raw
        }
    }

    private fun escapeCsvField(value: String): String {
        val needsQuotes = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (!needsQuotes) {
            value
        } else {
            "\"${value.replace("\"", "\"\"")}\""
        }
    }
}
