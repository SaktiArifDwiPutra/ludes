package com.personalfinance.placeholder.notification.dedup

import com.personalfinance.placeholder.data.local.dao.NotificationCandidateDao
import com.personalfinance.placeholder.data.local.dao.NotificationDedupDao
import com.personalfinance.placeholder.data.local.dao.TransactionDao
import com.personalfinance.placeholder.notification.parser.NotificationInput
import com.personalfinance.placeholder.notification.parser.ParsedNotificationResult
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

sealed interface DedupCheckResult {
    data class Unique(
        val fingerprint: String,
        val transferPairKey: String?
    ) : DedupCheckResult

    data class Duplicate(val reason: String) : DedupCheckResult
}

/**
 * Multi-signal notification deduplicator using SHA-256 fingerprints, reference numbers,
 * Android notification key tracking, and cross-app internal transfer pair keys.
 */
@Singleton
class NotificationDeduplicator @Inject constructor(
    private val dedupDao: NotificationDedupDao,
    private val candidateDao: NotificationCandidateDao,
    private val transactionDao: TransactionDao
) {
    suspend fun check(
        input: NotificationInput,
        parsed: ParsedNotificationResult,
        sourceAccountId: String? = null,
        destinationAccountId: String? = null
    ): DedupCheckResult {
        val occurredAt = parsed.extractedOccurredAt ?: input.postedAt
        val fingerprint = buildFingerprint(
            sourcePackage = input.packageName,
            amount = parsed.amount,
            referenceNumber = parsed.referenceNumber,
            merchantOrCounterparty = parsed.merchantOrCounterparty,
            destinationIdentifier = parsed.destinationIdentifier,
            occurredAt = occurredAt
        )

        if (dedupDao.existsByFingerprint(fingerprint) ||
            transactionDao.countBySourceFingerprint(fingerprint) > 0 ||
            candidateDao.findPendingByFingerprint(fingerprint) != null
        ) {
            return DedupCheckResult.Duplicate("Matching notification fingerprint already processed.")
        }

        val ref = parsed.referenceNumber?.trim()?.takeIf { it.isNotEmpty() }
        if (ref != null && dedupDao.existsByReference(input.packageName, ref, parsed.amount)) {
            return DedupCheckResult.Duplicate("Duplicate transaction reference number ($ref).")
        }

        val key = input.notificationKey?.trim()?.takeIf { it.isNotEmpty() }
        if (key != null && (
            dedupDao.existsByNotificationKey(key, input.packageName, parsed.amount) ||
                candidateDao.findPendingByNotificationKey(key) != null
            )
        ) {
            return DedupCheckResult.Duplicate("Notification update/re-delivery for active notification key.")
        }

        val transferPairKey = if (sourceAccountId != null && destinationAccountId != null && parsed.amount != null) {
            buildTransferPairKey(sourceAccountId, destinationAccountId, parsed.amount)
        } else {
            null
        }

        if (transferPairKey != null) {
            val existsInWindow = dedupDao.existsTransferPairInWindow(
                transferPairKey = transferPairKey,
                minTimeMillis = occurredAt - TRANSFER_PAIR_WINDOW_MILLIS,
                maxTimeMillis = occurredAt + TRANSFER_PAIR_WINDOW_MILLIS
            )
            if (existsInWindow) {
                return DedupCheckResult.Duplicate("Matching internal transfer already recorded from counterparty notification.")
            }
        }

        return DedupCheckResult.Unique(
            fingerprint = fingerprint,
            transferPairKey = transferPairKey
        )
    }

    companion object {
        const val TRANSFER_PAIR_WINDOW_MILLIS: Long = 5 * 60 * 1000L // 5 minutes
        private const val BURST_TIME_BUCKET_MILLIS: Long = 60 * 1000L // 1 minute

        fun buildFingerprint(
            sourcePackage: String,
            amount: Long?,
            referenceNumber: String?,
            merchantOrCounterparty: String?,
            destinationIdentifier: String?,
            occurredAt: Long
        ): String {
            val normalizedRef = referenceNumber?.trim()?.uppercase().orEmpty()
            val rawKey = if (normalizedRef.isNotEmpty()) {
                "ref|$sourcePackage|${amount ?: 0L}|$normalizedRef"
            } else {
                val timeBucket = occurredAt / BURST_TIME_BUCKET_MILLIS
                val counterparty = merchantOrCounterparty?.trim()?.lowercase().orEmpty()
                val destId = destinationIdentifier?.trim()?.lowercase().orEmpty()
                "msg|$sourcePackage|${amount ?: 0L}|$timeBucket|$counterparty|$destId"
            }
            return sha256Hex(rawKey)
        }

        fun buildTransferPairKey(
            accountIdA: String,
            accountIdB: String,
            amount: Long
        ): String {
            val (first, second) = if (accountIdA <= accountIdB) {
                accountIdA to accountIdB
            } else {
                accountIdB to accountIdA
            }
            return sha256Hex("xfer|$first|$second|$amount")
        }

        private fun sha256Hex(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}

