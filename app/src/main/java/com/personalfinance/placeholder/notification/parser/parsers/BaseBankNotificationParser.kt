package com.personalfinance.placeholder.notification.parser.parsers

import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.notification.parser.NotificationInput
import com.personalfinance.placeholder.notification.parser.NotificationParser
import com.personalfinance.placeholder.notification.parser.NotificationTextParsingUtils
import com.personalfinance.placeholder.notification.parser.ParsedNotificationResult

/**
 * Shared modular base for Indonesian mobile banking notification parsers (`myBCA`, `BCA mobile`,
 * `SeaBank`, `Livin' by Mandiri`, `BRImo`).
 *
 * Subclasses keep `isFormatVerified = false` unless real-device notification payloads have been
 * directly verified end-to-end; unverified or incomplete messages route safely to Review Queue or
 * return [NotificationClassification.UNKNOWN] without guessing.
 */
abstract class BaseBankNotificationParser : NotificationParser {

    override val isFormatVerified: Boolean = false

    protected open val extraSuccessKeywords: List<String> = emptyList()
    protected open val extraIncomingKeywords: List<String> = emptyList()
    protected open val extraExpenseKeywords: List<String> = emptyList()
    protected open val extraTransferKeywords: List<String> = emptyList()

    override fun parse(input: NotificationInput): ParsedNotificationResult {
        val combined = listOfNotNull(input.title, input.body, input.subText).joinToString(" ").trim()
        val lower = combined.lowercase()
        val summary = NotificationTextParsingUtils.buildSafeSummary(input.title, input.body, institutionName)

        NotificationTextParsingUtils.classifyNonSuccessOrNull(lower)?.let { nonSuccess ->
            return ParsedNotificationResult(
                classification = nonSuccess,
                parserId = parserId,
                sourceInstitution = institutionName,
                amount = NotificationTextParsingUtils.extractPositiveIdrAmount(combined),
                safeSummary = summary,
                isFormatVerified = isFormatVerified
            )
        }

        val amount = NotificationTextParsingUtils.extractPositiveIdrAmount(combined)
        val successMarkers = BASE_SUCCESS_KEYWORDS + extraSuccessKeywords
        val hasSuccessMarker = successMarkers.any { lower.contains(it) }

        if (!hasSuccessMarker || amount == null) {
            return ParsedNotificationResult(
                classification = NotificationClassification.UNKNOWN,
                parserId = parserId,
                sourceInstitution = institutionName,
                amount = amount,
                safeSummary = summary,
                isFormatVerified = isFormatVerified
            )
        }

        val isIncoming = NotificationTextParsingUtils.isRefundOrCashbackCredit(lower) ||
            (BASE_INCOMING_KEYWORDS + extraIncomingKeywords).any { lower.contains(it) }

        val isSpendingKeyword = !lower.contains("qris transfer") &&
            (BASE_EXPENSE_KEYWORDS + extraExpenseKeywords).any { lower.contains(it) }

        val isOutgoingTransfer = !isIncoming && !isSpendingKeyword &&
            (BASE_TRANSFER_KEYWORDS + extraTransferKeywords).any { lower.contains(it) }

        val proposedType = when {
            isIncoming -> TransactionType.INCOME
            isOutgoingTransfer -> TransactionType.TRANSFER
            else -> TransactionType.EXPENSE
        }

        val destInstitution = if (proposedType == TransactionType.TRANSFER) {
            NotificationTextParsingUtils.extractDestinationInstitution(
                text = combined,
                excludeInstitution = institutionName
            )
        } else {
            null
        }
        val destIdentifier = NotificationTextParsingUtils.extractDestinationIdentifier(combined)
        val counterparty = NotificationTextParsingUtils.extractCounterpartyOrMerchant(combined)
        val referenceNumber = NotificationTextParsingUtils.extractReferenceNumber(combined)

        return ParsedNotificationResult(
            classification = NotificationClassification.SUCCESSFUL,
            parserId = parserId,
            sourceInstitution = institutionName,
            proposedType = proposedType,
            amount = amount,
            merchantOrCounterparty = counterparty,
            recipientName = if (proposedType == TransactionType.TRANSFER) counterparty else null,
            destinationInstitution = destInstitution,
            destinationIdentifier = destIdentifier,
            referenceNumber = referenceNumber,
            extractedOccurredAt = input.postedAt,
            safeSummary = summary,
            isFormatVerified = isFormatVerified
        )
    }

    private companion object {
        val BASE_SUCCESS_KEYWORDS = listOf(
            "berhasil", "sukses", "terkirim", "diterima", "pembayaran qris", "transaksi berhasil",
            "spent", "paid", "payment", "purchase", "debit", "debited", "charged", "success",
            "successful", "dana masuk", "transfer masuk", "uang masuk", "refund",
            "pengembalian dana", "cashback masuk", "cashback diterima", "biaya admin", "admin fee",
            "telah dikreditkan", "dikreditkan", "credited"
        )

        val BASE_INCOMING_KEYWORDS = listOf(
            "dana masuk", "transfer masuk", "uang masuk", "saldo masuk", "diterima dari",
            "menerima dana", "menerima transfer", "incoming transfer", "received from",
            "credited", "telah dikreditkan"
        )

        val BASE_EXPENSE_KEYWORDS = listOf(
            "spent", "paid", "purchase", "pembayaran", "bayar", "qris", "debit", "debited",
            "charged", "virtual account"
        )

        val BASE_TRANSFER_KEYWORDS = listOf(
            "transfer", "bi-fast", "bifast", "kirim", "top up", "top-up", "isi saldo",
            "pengisian saldo"
        )
    }
}

