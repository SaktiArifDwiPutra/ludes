package com.personalfinance.placeholder.notification.parser.parsers

import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.notification.parser.NotificationInput
import com.personalfinance.placeholder.notification.parser.NotificationParser
import com.personalfinance.placeholder.notification.parser.NotificationTextParsingUtils
import com.personalfinance.placeholder.notification.parser.ParsedNotificationResult
import javax.inject.Inject

/**
 * Shared modular base for Indonesian e-wallet parsers (`GoPay`, `DANA`, `OVO`, `ShopeePay`)
 * until real-device app-specific formats are captured and verified.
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
        val hasSuccessMarker = SUCCESS_MARKERS.any { lower.contains(it) }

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

        val hasIncomingKeyword = NotificationTextParsingUtils.isRefundOrCashbackCredit(lower) ||
            INCOMING_MARKERS.any { lower.contains(it) }
        val isOutgoingTransfer = OUTGOING_TRANSFER_MARKERS.any { lower.contains(it) } ||
            (lower.contains("transfer") && !hasIncomingKeyword)
        val isOutgoingSpend = EXPENSE_MARKERS.any { lower.contains(it) } ||
            NotificationTextParsingUtils.isAdminFeeDebit(lower)
        val isIncoming = NotificationTextParsingUtils.isRefundOrCashbackCredit(lower) || (
            !isOutgoingTransfer &&
                !isOutgoingSpend &&
                hasIncomingKeyword
            )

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
                NotificationTextParsingUtils.extractDestinationInstitution(
                    text = combined,
                    excludeInstitution = institutionName
                )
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

    private companion object {
        val SUCCESS_MARKERS = listOf(
            "berhasil", "sukses", "top up", "top-up", "isi saldo", "pembayaran", "bayar",
            "diterima", "received", "paid", "payment", "spent", "transfer", "kirim saldo",
            "kirim uang", "tarik saldo", "withdraw", "refund", "pengembalian dana", "cashback",
            "biaya admin", "admin fee", "success", "successful"
        )

        val INCOMING_MARKERS = listOf(
            "top up", "top-up", "isi saldo", "saldo masuk", "uang masuk", "dana masuk",
            "transfer masuk", "diterima", "menerima saldo", "menerima transfer", "bertambah",
            "received", "added to your", "uang diterima"
        )

        val OUTGOING_TRANSFER_MARKERS = listOf(
            "transfer ke", "transfer saldo", "kirim saldo", "kirim uang", "send money",
            "tarik saldo", "tarik tunai", "withdraw", "ke rekening", "ke rek", "ke bank"
        )

        val EXPENSE_MARKERS = listOf(
            "pembayaran", "bayar", "qris", "pembelian", "merchant", "payment", "paid", "spent"
        )
    }
}

class GoPayNotificationParser @Inject constructor() : BaseEWalletNotificationParser() {
    override val parserId: String = "gopay"
    override val institutionName: String = "GoPay"
    override val supportedPackages: Set<String> = setOf("com.gojek.app", "com.gojek.gopay")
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
