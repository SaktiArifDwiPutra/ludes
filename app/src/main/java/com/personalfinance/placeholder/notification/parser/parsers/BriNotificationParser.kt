package com.personalfinance.placeholder.notification.parser.parsers

import javax.inject.Inject

/**
 * Modular parser for BRImo (`id.co.bri.brimo`) notifications.
 *
 * `isFormatVerified = false` until real-device push notifications from `id.co.bri.brimo` are captured
 * and validated end-to-end.
 */
class BriNotificationParser @Inject constructor() : BaseBankNotificationParser() {

    override val parserId: String = "brimo"
    override val institutionName: String = "BRI"
    override val supportedPackages: Set<String> = setOf("id.co.bri.brimo")

    override val extraSuccessKeywords: List<String> = listOf(
        "briva", "qris transfer", "transaksi brimo"
    )

    override val extraExpenseKeywords: List<String> = listOf(
        "briva", "tagihan", "pembelian"
    )

    override val extraTransferKeywords: List<String> = listOf(
        "qris transfer"
    )
}

