package com.personalfinance.placeholder.data.local

import com.personalfinance.placeholder.data.local.entity.NotificationSourceEntity

/**
 * Seeds candidate Indonesian financial notification sources.
 * All sources start disabled and marked `isFormatVerified = false` until real-device
 * notification formats are tested and explicitly enabled by the user.
 */
object DefaultNotificationSourceSeeder {

    fun defaultSources(timestampMillis: Long = 0L): List<NotificationSourceEntity> = listOf(
        NotificationSourceEntity(
            packageName = "com.bca.mybca.omni.android",
            displayName = "myBCA",
            institutionName = "BCA",
            isEnabled = false,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "com.bca",
            displayName = "BCA mobile",
            institutionName = "BCA",
            isEnabled = false,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "id.co.bankbkemobile.digitalbank",
            displayName = "SeaBank",
            institutionName = "SeaBank",
            isEnabled = false,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "com.gojek.app",
            displayName = "GoPay / Gojek",
            institutionName = "GoPay",
            isEnabled = false,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "id.dana",
            displayName = "DANA",
            institutionName = "DANA",
            isEnabled = false,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        ),
        NotificationSourceEntity(
            packageName = "ovo.id",
            displayName = "OVO",
            institutionName = "OVO",
            isEnabled = false,
            isFormatVerified = false,
            defaultAccountId = null,
            updatedAt = timestampMillis
        )
    )
}

