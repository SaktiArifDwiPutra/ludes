package com.personalfinance.placeholder.notification.parser.parsers

import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.notification.parser.NotificationInput
import com.personalfinance.placeholder.notification.parser.NotificationParser
import com.personalfinance.placeholder.notification.parser.NotificationTextParsingUtils
import com.personalfinance.placeholder.notification.parser.ParsedNotificationResult
import javax.inject.Inject

/**
 * Modular parser for SeaBank notifications (`isFormatVerified = false` until real-device verified).
 */
class SeaBankNotificationParser @Inject constructor() : NotificationParser {

    override val parserId: String = "seabank"
    override val institutionName: String = "SeaBank"
    override val supportedPackages: Set<String> = setOf("id.co.bankbkemobile.digitalbank")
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
        val hasSuccessMarker = listOf("berhasil", "sukses", "transfer masuk", "dana masuk", "pembayaran")
            .any { lower.contains(it) }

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

        val isIncoming = lower.contains("transfer masuk") || lower.contains("dana masuk") || lower.contains("menerima")
        val isOutgoingTransfer = !isIncoming && (lower.contains("transfer") || lower.contains("kirim"))
        val proposedType = when {
            isIncoming -> TransactionType.INCOME
            isOutgoingTransfer -> TransactionType.TRANSFER
            else -> TransactionType.EXPENSE
        }

        return ParsedNotificationResult(
            classification = NotificationClassification.SUCCESSFUL,
            parserId = parserId,
            sourceInstitution = institutionName,
            proposedType = proposedType,
            amount = amount,
            merchantOrCounterparty = NotificationTextParsingUtils.extractCounterpartyOrMerchant(combined),
            recipientName = if (proposedType == TransactionType.TRANSFER) {
                NotificationTextParsingUtils.extractCounterpartyOrMerchant(combined)
            } else {
                null
            },
            destinationInstitution = if (proposedType == TransactionType.TRANSFER) {
                NotificationTextParsingUtils.extractDestinationInstitution(combined)
            } else {
                null
            },
            destinationIdentifier = NotificationTextParsingUtils.extractDestinationIdentifier(combined),
            referenceNumber = NotificationTextParsingUtils.extractReferenceNumber(combined),
            extractedOccurredAt = input.postedAt,
            safeSummary = summary,
            isFormatVerified = isFormatVerified
        )
    }
}

