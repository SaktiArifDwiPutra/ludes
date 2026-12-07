package com.personalfinance.placeholder.notification.pipeline

import android.util.Log
import androidx.room.withTransaction
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.data.local.AppDatabase
import com.personalfinance.placeholder.data.local.dao.AccountDao
import com.personalfinance.placeholder.data.local.dao.AccountOwnershipDao
import com.personalfinance.placeholder.data.local.dao.CategoryDao
import com.personalfinance.placeholder.data.local.dao.CategoryRuleDao
import com.personalfinance.placeholder.data.local.dao.NotificationCandidateDao
import com.personalfinance.placeholder.data.local.dao.NotificationDedupDao
import com.personalfinance.placeholder.data.local.dao.NotificationSourceDao
import com.personalfinance.placeholder.data.local.entity.NotificationCandidateEntity
import com.personalfinance.placeholder.data.local.entity.NotificationDedupEntity
import com.personalfinance.placeholder.data.mapper.toDomain
import com.personalfinance.placeholder.domain.categorization.CategoryRuleMatcher
import com.personalfinance.placeholder.domain.model.AccountOwnershipIdentifier
import com.personalfinance.placeholder.domain.model.CandidateStatus
import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.OwnershipConfidence
import com.personalfinance.placeholder.domain.model.OwnershipMatchResult
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.repository.TransactionRepository
import com.personalfinance.placeholder.notification.NotificationSettingsStore
import com.personalfinance.placeholder.notification.dedup.DedupCheckResult
import com.personalfinance.placeholder.notification.dedup.NotificationDeduplicator
import com.personalfinance.placeholder.notification.ownership.AccountOwnershipMatcher
import com.personalfinance.placeholder.notification.parser.NotificationInput
import com.personalfinance.placeholder.notification.parser.NotificationParserRegistry
import com.personalfinance.placeholder.notification.parser.NotificationTextParsingUtils
import java.time.Clock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

sealed interface NotificationProcessOutcome {
    data object DetectionDisabled : NotificationProcessOutcome
    data object SourceNotMonitored : NotificationProcessOutcome
    data class DuplicateSkipped(val reason: String) : NotificationProcessOutcome
    data class IgnoredNonTransaction(val classification: NotificationClassification) : NotificationProcessOutcome
    data object BalanceNotificationIgnored : NotificationProcessOutcome
    data class AutoConfirmedTransaction(val transactionId: String) : NotificationProcessOutcome
    data class AutoConfirmedTransfer(val transferGroupId: String) : NotificationProcessOutcome
    data class QueuedForReview(val candidateId: String, val reason: String) : NotificationProcessOutcome
}

@Singleton
class NotificationProcessor @Inject constructor(
    private val database: AppDatabase,
    private val settingsStore: NotificationSettingsStore,
    private val accountDao: AccountDao,
    private val sourceDao: NotificationSourceDao,
    private val ownershipDao: AccountOwnershipDao,
    private val candidateDao: NotificationCandidateDao,
    private val dedupDao: NotificationDedupDao,
    private val categoryDao: CategoryDao,
    private val categoryRuleDao: CategoryRuleDao,
    private val parserRegistry: NotificationParserRegistry,
    private val ownershipMatcher: AccountOwnershipMatcher,
    private val categoryRuleMatcher: CategoryRuleMatcher,
    private val deduplicator: NotificationDeduplicator,
    private val transactionRepository: TransactionRepository,
    private val clock: Clock
) {

    suspend fun process(
        input: NotificationInput,
        bypassGlobalToggle: Boolean = false
    ): NotificationProcessOutcome {
        Log.d(
            TAG,
            "Stage=PROCESSOR_START pkg=${input.packageName} hasTitle=${!input.title.isNullOrBlank()} hasBody=${!input.body.isNullOrBlank()} hasSubText=${!input.subText.isNullOrBlank()} bypassGlobal=$bypassGlobalToggle"
        )
        if (!bypassGlobalToggle && !settingsStore.isEnabledSync()) {
            Log.d(TAG, "Stage=FILTERED_GLOBAL pkg=${input.packageName} reason=global_detection_disabled")
            return NotificationProcessOutcome.DetectionDisabled
        }

        val sourceConfig = sourceDao.getByPackage(input.packageName)
        if (sourceConfig == null || !sourceConfig.isEnabled) {
            Log.d(
                TAG,
                "Stage=FILTERED_SOURCE pkg=${input.packageName} sourceKnown=${sourceConfig != null} enabled=${sourceConfig?.isEnabled == true}"
            )
            return NotificationProcessOutcome.SourceNotMonitored
        }

        val combinedLower = listOfNotNull(input.title, input.body, input.subText)
            .joinToString(" ")
            .lowercase()
        if (NotificationTextParsingUtils.containsSensitiveAuthContent(combinedLower)) {
            Log.d(TAG, "Stage=FILTERED_AUTH pkg=${input.packageName} reason=sensitive_auth_keyword_guard")
            return NotificationProcessOutcome.IgnoredNonTransaction(NotificationClassification.UNKNOWN)
        }

        val parsed = parserRegistry.parse(input)
        Log.d(
            TAG,
            "Stage=PARSED pkg=${input.packageName} parser=${parsed.parserId} class=${parsed.classification} type=${parsed.proposedType} hasAmount=${parsed.amount != null} hasRef=${parsed.referenceNumber != null} verified=${parsed.isFormatVerified}"
        )

        when (parsed.classification) {
            NotificationClassification.FAILED,
            NotificationClassification.PENDING,
            NotificationClassification.PROMOTION -> {
                Log.d(TAG, "Stage=IGNORED_CLASS pkg=${input.packageName} parser=${parsed.parserId} class=${parsed.classification}")
                return NotificationProcessOutcome.IgnoredNonTransaction(parsed.classification)
            }
            NotificationClassification.BALANCE -> {
                Log.d(TAG, "Stage=IGNORED_CLASS pkg=${input.packageName} parser=${parsed.parserId} class=BALANCE")
                return NotificationProcessOutcome.BalanceNotificationIgnored
            }
            NotificationClassification.UNKNOWN,
            NotificationClassification.SUCCESSFUL -> Unit
        }

        val ownedIdentifiers = ownershipDao.getAll().map { it.toDomain() }
        val sourceAccountId = resolveSourceAccountId(
            configuredDefaultAccountId = sourceConfig.defaultAccountId,
            sourcePackage = input.packageName,
            sourceInstitution = parsed.sourceInstitution ?: sourceConfig.institutionName,
            ownedIdentifiers = ownedIdentifiers
        )

        val ownershipMatch = if (parsed.proposedType == TransactionType.TRANSFER) {
            ownershipMatcher.match(
                destinationInstitution = parsed.destinationInstitution,
                destinationIdentifier = parsed.destinationIdentifier,
                recipientName = parsed.recipientName ?: parsed.merchantOrCounterparty,
                ownedIdentifiers = ownedIdentifiers,
                excludeAccountId = sourceAccountId
            )
        } else {
            OwnershipMatchResult(
                confidence = OwnershipConfidence.LOW,
                reason = "Not an outgoing transfer notification."
            )
        }

        val destinationAccountId = ownershipMatch.matchedAccountId

        val dedupCheck = deduplicator.check(
            input = input,
            parsed = parsed,
            sourceAccountId = sourceAccountId,
            destinationAccountId = destinationAccountId
        )
        if (dedupCheck is DedupCheckResult.Duplicate) {
            Log.d(
                TAG,
                "Stage=DEDUP_SKIPPED pkg=${input.packageName} reasonCode=${dedupCheck.reasonCode} hasAmount=${parsed.amount != null} hasRef=${parsed.referenceNumber != null}"
            )
            return NotificationProcessOutcome.DuplicateSkipped(dedupCheck.reason)
        }
        val unique = dedupCheck as DedupCheckResult.Unique

        // Cross-app incoming credit deduplication: if this is an incoming notification for an account
        // that just received an internal transfer from another user account in the time window, skip it.
        val occurredAt = parsed.extractedOccurredAt ?: input.postedAt
        val parsedAmount = parsed.amount
        val parsedType = parsed.proposedType
        if (parsed.classification == NotificationClassification.SUCCESSFUL &&
            parsedType == TransactionType.INCOME &&
            sourceAccountId != null &&
            parsedAmount != null
        ) {
            val otherUserAccounts = (
                accountDao.getAllActiveAccountIds() + ownedIdentifiers.map { it.accountId }
                ).distinct().filter { it != sourceAccountId }
            val matchedCrossAppTransfer = otherUserAccounts.any { otherId ->
                val pairKey = NotificationDeduplicator.buildTransferPairKey(otherId, sourceAccountId, parsedAmount)
                dedupDao.existsTransferPairInWindow(
                    transferPairKey = pairKey,
                    minTimeMillis = occurredAt - NotificationDeduplicator.TRANSFER_PAIR_WINDOW_MILLIS,
                    maxTimeMillis = occurredAt + NotificationDeduplicator.TRANSFER_PAIR_WINDOW_MILLIS
                )
            }
            if (matchedCrossAppTransfer) {
                Log.d(
                    TAG,
                    "Stage=DEDUP_SKIPPED pkg=${input.packageName} reasonCode=cross_app_transfer_pair hasAmount=true"
                )
                return NotificationProcessOutcome.DuplicateSkipped(
                    "Counterparty notification matches an existing internal transfer."
                )
            }
        }

        val suggestedCategoryId = if (parsedType != TransactionType.TRANSFER) {
            val enabledRules = categoryRuleDao.getEnabledRules().map { it.toDomain() }
            val activeCategories = categoryDao.getActiveCategories().map { it.toDomain() }
            categoryRuleMatcher.match(
                merchant = parsed.merchantOrCounterparty,
                description = parsed.safeSummary,
                sourcePackage = input.packageName,
                transactionType = parsedType,
                rules = enabledRules,
                activeCategories = activeCategories
            )?.targetCategoryId
        } else {
            null
        }

        val canAutoCreateTransfer = parsed.classification == NotificationClassification.SUCCESSFUL &&
            parsedType == TransactionType.TRANSFER &&
            parsed.isFormatVerified &&
            parsedAmount != null &&
            parsedAmount > 0L &&
            sourceAccountId != null &&
            destinationAccountId != null &&
            sourceAccountId != destinationAccountId &&
            ownershipMatch.confidence == OwnershipConfidence.HIGH

        if (canAutoCreateTransfer) {
            val transferOutcome = database.withTransaction {
                val res = transactionRepository.createTransfer(
                    fromAccountId = sourceAccountId,
                    toAccountId = destinationAccountId,
                    amount = parsedAmount,
                    feeAmount = 0L,
                    feeCategoryId = null,
                    description = parsed.safeSummary,
                    occurredAt = occurredAt,
                    note = parsed.referenceNumber?.let { "Ref: $it" },
                    source = TransactionSource.NOTIFICATION,
                    sourcePackage = input.packageName,
                    sourceFingerprint = unique.fingerprint
                )
                if (res is AppResult.Success) {
                    dedupDao.insertIgnore(
                        NotificationDedupEntity(
                            fingerprint = unique.fingerprint,
                            sourcePackage = input.packageName,
                            androidNotificationKey = input.notificationKey,
                            referenceNumber = parsed.referenceNumber,
                            amount = parsedAmount,
                            transactionOccurredAt = occurredAt,
                            transferPairKey = unique.transferPairKey,
                            createdAt = clock.millis()
                        )
                    )
                    NotificationProcessOutcome.AutoConfirmedTransfer(res.data)
                } else {
                    null
                }
            }
            if (transferOutcome != null) {
                Log.d(
                    TAG,
                    "Stage=AUTO_CONFIRMED_TRANSFER pkg=${input.packageName} ownership=${ownershipMatch.confidence}"
                )
                return transferOutcome
            }
            Log.w(TAG, "Stage=AUTO_CONFIRM_FALLBACK pkg=${input.packageName} type=TRANSFER")
        }

        val canAutoCreateSingle = parsed.classification == NotificationClassification.SUCCESSFUL &&
            (parsedType == TransactionType.INCOME || parsedType == TransactionType.EXPENSE) &&
            parsed.isFormatVerified &&
            parsedAmount != null &&
            parsedAmount > 0L &&
            sourceAccountId != null

        if (canAutoCreateSingle) {
            val singleOutcome = database.withTransaction {
                val res = transactionRepository.createIncomeOrExpense(
                    type = parsedType,
                    amount = parsedAmount,
                    accountId = sourceAccountId,
                    categoryId = suggestedCategoryId,
                    description = parsed.safeSummary,
                    merchant = parsed.merchantOrCounterparty,
                    occurredAt = occurredAt,
                    note = parsed.referenceNumber?.let { "Ref: $it" },
                    source = TransactionSource.NOTIFICATION,
                    sourcePackage = input.packageName,
                    sourceFingerprint = unique.fingerprint
                )
                if (res is AppResult.Success) {
                    dedupDao.insertIgnore(
                        NotificationDedupEntity(
                            fingerprint = unique.fingerprint,
                            sourcePackage = input.packageName,
                            androidNotificationKey = input.notificationKey,
                            referenceNumber = parsed.referenceNumber,
                            amount = parsedAmount,
                            transactionOccurredAt = occurredAt,
                            transferPairKey = null,
                            createdAt = clock.millis()
                        )
                    )
                    NotificationProcessOutcome.AutoConfirmedTransaction(res.data.id)
                } else {
                    null
                }
            }
            if (singleOutcome != null) {
                Log.d(
                    TAG,
                    "Stage=AUTO_CONFIRMED_TX pkg=${input.packageName} type=$parsedType hasSuggestedCategory=${suggestedCategoryId != null}"
                )
                return singleOutcome
            }
            Log.w(TAG, "Stage=AUTO_CONFIRM_FALLBACK pkg=${input.packageName} type=$parsedType")
        }

        val reviewReason = buildReviewReason(
            classification = parsed.classification,
            isFormatVerified = parsed.isFormatVerified,
            proposedType = parsed.proposedType,
            amount = parsed.amount,
            sourceAccountId = sourceAccountId,
            ownershipMatch = ownershipMatch
        )

        val now = clock.millis()
        val candidateId = UUID.randomUUID().toString()
        candidateDao.upsert(
            NotificationCandidateEntity(
                id = candidateId,
                sourcePackage = input.packageName,
                sourceAppLabel = sourceConfig.displayName,
                classification = parsed.classification,
                proposedType = parsed.proposedType,
                amount = parsed.amount,
                currency = "IDR",
                merchant = parsed.merchantOrCounterparty,
                description = parsed.safeSummary,
                senderLabel = parsed.senderInfo,
                recipientName = parsed.recipientName,
                destinationInstitution = parsed.destinationInstitution,
                destinationIdentifier = parsed.destinationIdentifier,
                referenceNumber = parsed.referenceNumber,
                suggestedSourceAccountId = sourceAccountId,
                suggestedDestinationAccountId = destinationAccountId,
                suggestedCategoryId = suggestedCategoryId,
                ownershipConfidence = ownershipMatch.confidence,
                ownershipReason = ownershipMatch.reason,
                notificationPostedAt = input.postedAt,
                extractedOccurredAt = parsed.extractedOccurredAt,
                dedupFingerprint = unique.fingerprint,
                androidNotificationKey = input.notificationKey,
                status = CandidateStatus.PENDING_REVIEW,
                linkedTransactionId = null,
                linkedTransferGroupId = null,
                reviewReason = reviewReason,
                createdAt = now,
                updatedAt = now
            )
        )
        Log.d(
            TAG,
            "Stage=PERSISTED_REVIEW pkg=${input.packageName} class=${parsed.classification} type=${parsed.proposedType} ownership=${ownershipMatch.confidence} hasSourceAccount=${sourceAccountId != null}"
        )
        return NotificationProcessOutcome.QueuedForReview(candidateId, reviewReason)
    }

    private companion object {
        const val TAG = "LudesNotifPipeline"
    }

    private fun resolveSourceAccountId(
        configuredDefaultAccountId: String?,
        sourcePackage: String,
        sourceInstitution: String,
        ownedIdentifiers: List<AccountOwnershipIdentifier>
    ): String? {
        if (configuredDefaultAccountId != null) return configuredDefaultAccountId
        val matchingVerified = ownedIdentifiers.filter { record ->
            record.isVerified && (
                record.packageName == sourcePackage ||
                    record.institutionName.equals(sourceInstitution, ignoreCase = true)
                )
        }.distinctBy { it.accountId }
        return if (matchingVerified.size == 1) matchingVerified.first().accountId else null
    }

    private fun buildReviewReason(
        classification: NotificationClassification,
        isFormatVerified: Boolean,
        proposedType: TransactionType?,
        amount: Long?,
        sourceAccountId: String?,
        ownershipMatch: OwnershipMatchResult
    ): String = when {
        classification == NotificationClassification.UNKNOWN ->
            "Notification format could not be reliably classified."
        amount == null || amount <= 0L ->
            "Could not extract a valid IDR amount."
        proposedType == TransactionType.TRANSFER && ownershipMatch.confidence != OwnershipConfidence.HIGH ->
            "Transfer destination ownership (${ownershipMatch.confidence.name}): ${ownershipMatch.reason}"
        sourceAccountId == null ->
            "No default or uniquely verified LUDES account linked to this app."
        !isFormatVerified ->
            "Parser format not yet verified on live notifications; please confirm details."
        else ->
            "Requires manual confirmation."
    }
}

