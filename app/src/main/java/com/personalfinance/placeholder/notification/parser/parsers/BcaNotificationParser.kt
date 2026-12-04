package com.personalfinance.placeholder.notification.parser.parsers

import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.notification.parser.NotificationInput
import com.personalfinance.placeholder.notification.parser.NotificationParser
import com.personalfinance.placeholder.notification.parser.NotificationTextParsingUtils
import com.personalfinance.placeholder.notification.parser.ParsedNotificationResult
import javax.inject.Inject

/**
 * Modular parser for myBCA / BCA mobile notifications.
 *
 * `isFormatVerified = false` until tested against captured real-device notifications;
 * unrecognized formats return [NotificationClassification.UNKNOWN] rather than guessing.
 */
class BcaNotificationParser @Inject constructor() : NotificationParser {

    override val parserId: String = "bca"
    override val institutionName: String = "BCA"
    override val supportedPackages: Set<String> = setOf(
        "com.bca.mybca.omni.android",
        "com.bca"
    )
    override val isFormatVerified: Boolean = false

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
        val hasSuccessMarker = listOf(
            "berhasil", "sukses", "terkirim", "diterima", "pembayaran qris", "transaksi berhasil",
            "spent", "paid", "payment", "purchase", "debit", "debited", "charged", "success", "successful"
        ).any { lower.contains(it) }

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

        val isIncoming = lower.contains("dana masuk") || lower.contains("transfer masuk") || lower.contains("diterima dari")
        val isSpendingKeyword = listOf("spent", "paid", "purchase", "pembayaran", "qris", "debit", "debited", "charged")
            .any { lower.contains(it) }
        val isTransfer = !isIncoming && !isSpendingKeyword &&
            (lower.contains("transfer") || lower.contains("bi-fast") || lower.contains("bifast"))
        val proposedType = when {
            isTransfer -> TransactionType.TRANSFER
            isIncoming -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }

        val destInstitution = if (proposedType == TransactionType.TRANSFER) {
            NotificationTextParsingUtils.extractDestinationInstitution(combined, excludeInstitution = null)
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
}

