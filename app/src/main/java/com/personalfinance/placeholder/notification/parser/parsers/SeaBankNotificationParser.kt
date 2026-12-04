package com.personalfinance.placeholder.notification.parser.parsers

import javax.inject.Inject

/**
 * Modular parser for SeaBank notifications (`id.co.bankbkemobile.digitalbank`).
 *
 * `isFormatVerified = false` until real-device notifications are captured and verified.
 */
class SeaBankNotificationParser @Inject constructor() : BaseBankNotificationParser() {

    override val parserId: String = "seabank"
    override val institutionName: String = "SeaBank"
    override val supportedPackages: Set<String> = setOf("id.co.bankbkemobile.digitalbank")

    override val extraIncomingKeywords: List<String> = listOf(
        "menerima", "bunga cair", "interest credited"
    )
}
