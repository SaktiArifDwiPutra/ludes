package com.personalfinance.placeholder.data.local

import com.personalfinance.placeholder.data.local.entity.NotificationSourceEntity

/**
 * Seeds candidate Indonesian financial notification sources.
 * Sources start enabled (`isEnabled = true`) once Android Notification Access is granted,
 * while remaining `isFormatVerified = false` so unverified formats route safely to the
 * Review Queue rather than silently mutating balances.
 */
object DefaultNotificationSourceSeeder {

    fun defaultSources(timestampMillis: Long = 0L): List<NotificationSourceEntity> = listOf(
        NotificationSourceEntity(
            packageName = "com.bca.mybca.omni.android",
            displayName = "myBCA",
            institutionName = "BCA",
            isEnabled = true,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "com.bca",
            displayName = "BCA mobile",
            institutionName = "BCA",
            isEnabled = true,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "id.co.bankbkemobile.digitalbank",
            displayName = "SeaBank",
            institutionName = "SeaBank",
            isEnabled = true,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "com.gojek.app",
            displayName = "GoPay / Gojek",
            institutionName = "GoPay",
            isEnabled = true,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "com.gojek.gopay",
            displayName = "GoPay",
            institutionName = "GoPay",
            isEnabled = true,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "id.dana",
            displayName = "DANA",
            institutionName = "DANA",
            isEnabled = true,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "ovo.id",
            displayName = "OVO",
            institutionName = "OVO",
            isEnabled = true,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "com.shopeepay.id",
            displayName = "ShopeePay",
            institutionName = "ShopeePay",
            isEnabled = true,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "com.shopee.id",
            displayName = "Shopee",
            institutionName = "ShopeePay",
            isEnabled = true,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "id.bmri.livin",
            displayName = "Livin' by Mandiri",
            institutionName = "Mandiri",
            isEnabled = true,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "id.co.bri.brimo",
            displayName = "BRImo",
            institutionName = "BRI",
            isEnabled = true,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        )
    )
}
