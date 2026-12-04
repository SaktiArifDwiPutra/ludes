package com.personalfinance.placeholder.notification.parser

import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Minimal, sanitized notification payload passed from Android's NotificationListenerService
 * to the pure-Kotlin parsing pipeline.
 */
data class NotificationInput(
    val packageName: String,
    val notificationKey: String?,
    val postedAt: Long,
    val title: String?,
    val body: String?,
    val subText: String? = null
)

data class ParsedNotificationResult(
    val classification: NotificationClassification,
    val parserId: String,
    val sourceInstitution: String?,
    val proposedType: TransactionType? = null,
    val amount: Long? = null,
    val merchantOrCounterparty: String? = null,
    val senderInfo: String? = null,
    val recipientName: String? = null,
    val destinationInstitution: String? = null,
    val destinationIdentifier: String? = null,
    val referenceNumber: String? = null,
    val extractedOccurredAt: Long? = null,
    val safeSummary: String,
    val isFormatVerified: Boolean = false
)

interface NotificationParser {
    val parserId: String
    val institutionName: String
    val supportedPackages: Set<String>
    val isFormatVerified: Boolean
        get() = false

    fun canHandle(packageName: String): Boolean = packageName in supportedPackages

    fun parse(input: NotificationInput): ParsedNotificationResult
}

@Singleton
class NotificationParserRegistry @Inject constructor(
    private val parsers: Set<@JvmSuppressWildcards NotificationParser>
) {
    fun findParser(packageName: String): NotificationParser? =
        parsers.firstOrNull { it.canHandle(packageName) }

    fun parse(input: NotificationInput): ParsedNotificationResult {
        val title = input.title?.trim().orEmpty()
        val body = input.body?.trim().orEmpty()
        if (title.isEmpty() && body.isEmpty()) {
            return ParsedNotificationResult(
                classification = NotificationClassification.UNKNOWN,
                parserId = "none",
                sourceInstitution = null,
                safeSummary = "Empty notification content",
                isFormatVerified = false
            )
        }

        val parser = findParser(input.packageName)
            ?: return ParsedNotificationResult(
                classification = NotificationClassification.UNKNOWN,
                parserId = "unsupported",
                sourceInstitution = null,
                safeSummary = title.ifEmpty { body }.take(120),
                isFormatVerified = false
            )

        return runCatching { parser.parse(input) }
            .getOrElse {
                ParsedNotificationResult(
                    classification = NotificationClassification.UNKNOWN,
                    parserId = parser.parserId,
                    sourceInstitution = parser.institutionName,
                    safeSummary = title.ifEmpty { body }.take(120),
                    isFormatVerified = parser.isFormatVerified
                )
            }
    }
}

