package com.personalfinance.placeholder.notification.parser.parsers

import javax.inject.Inject

/**
 * Modular parser for Livin' by Mandiri (`id.bmri.livin`) notifications.
 *
 * `isFormatVerified = false` until real-device push notifications from `id.bmri.livin` are captured
 * and validated end-to-end.
 */
class MandiriNotificationParser @Inject constructor() : BaseBankNotificationParser() {

    override val parserId: String = "mandiri"
    override val institutionName: String = "Mandiri"
    override val supportedPackages: Set<String> = setOf("id.bmri.livin")

    override val extraSuccessKeywords: List<String> = listOf(
        "virtual account", "transaksi selesai", "top up berhasil", "transfer berhasil"
    )

    override val extraExpenseKeywords: List<String> = listOf(
        "tagihan", "bill payment"
    )
}

