package com.personalfinance.placeholder.notification.parser.parsers

import javax.inject.Inject

/**
 * Modular parser for myBCA / BCA mobile notifications.
 *
 * Package coverage: `com.bca.mybca.omni.android` (myBCA) and `com.bca` (BCA mobile).
 * `isFormatVerified = false` for pipeline safety (only the myBCA `Spent` notification wording
 * has been observed on a real device so far; remaining formats are documented/synthetic fixtures).
 */
class BcaNotificationParser @Inject constructor() : BaseBankNotificationParser() {

    override val parserId: String = "bca"
    override val institutionName: String = "BCA"
    override val supportedPackages: Set<String> = setOf(
        "com.bca.mybca.omni.android",
        "com.bca"
    )

    override val extraSuccessKeywords: List<String> = listOf(
        "m-transfer", "m-info", "cr [dana masuk]", "mutasi rekening"
    )

    override val extraIncomingKeywords: List<String> = listOf(
        "cr [dana masuk]", "m-info"
    )

    override val extraTransferKeywords: List<String> = listOf(
        "m-transfer"
    )
}
