package com.personalfinance.placeholder.notification.parser.parsers

import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.notification.parser.NotificationInput
import com.personalfinance.placeholder.notification.parser.NotificationParser
import com.personalfinance.placeholder.notification.parser.NotificationTextParsingUtils
import com.personalfinance.placeholder.notification.parser.ParsedNotificationResult
import javax.inject.Inject

/**
 * Shared modular base for e-wallet parsers (GoPay, DANA, OVO) until real-device
 * app-specific formats are captured and verified.
 */
abstract class BaseEWalletNotificationParser : NotificationParser {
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
        val hasSuccessMarker = listOf("berhasil", "sukses", "top up", "top-up", "pembayaran", "bayar", "diterima")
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

        val isIncoming = lower.contains("top up") || lower.contains("top-up") ||
            lower.contains("saldo masuk") || lower.contains("diterima")
        val isOutgoingTransfer = !isIncoming && (lower.contains("transfer") || lower.contains("kirim saldo"))
        val proposedType = when {
            isIncoming -> TransactionType.INCOME
            isOutgoingTransfer -> TransactionType.TRANSFER
            else -> TransactionType.EXPENSE
        }

        val counterparty = NotificationTextParsingUtils.extractCounterpartyOrMerchant(combined)
        return ParsedNotificationResult(
            classification = NotificationClassification.SUCCESSFUL,
            parserId = parserId,
            sourceInstitution = institutionName,
            proposedType = proposedType,
            amount = amount,
            merchantOrCounterparty = counterparty,
            recipientName = if (proposedType == TransactionType.TRANSFER) counterparty else null,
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

class GoPayNotificationParser @Inject constructor() : BaseEWalletNotificationParser() {
    override val parserId: String = "gopay"
    override val institutionName: String = "GoPay"
    override val supportedPackages: Set<String> = setOf("com.gojek.app")
}

class DanaNotificationParser @Inject constructor() : BaseEWalletNotificationParser() {
    override val parserId: String = "dana"
    override val institutionName: String = "DANA"
    override val supportedPackages: Set<String> = setOf("id.dana")
}

class OvoNotificationParser @Inject constructor() : BaseEWalletNotificationParser() {
    override val parserId: String = "ovo"
    override val institutionName: String = "OVO"
    override val supportedPackages: Set<String> = setOf("ovo.id")
}

class ShopeePayNotificationParser @Inject constructor() : BaseEWalletNotificationParser() {
    override val parserId: String = "shopeepay"
    override val institutionName: String = "ShopeePay"
    override val supportedPackages: Set<String> = setOf("com.shopee.id", "com.shopeepay.id")
}

