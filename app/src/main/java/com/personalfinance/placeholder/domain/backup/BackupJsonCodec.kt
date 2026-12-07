package com.personalfinance.placeholder.domain.backup

import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.model.CandidateStatus
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.OwnershipConfidence
import com.personalfinance.placeholder.domain.model.PlanStatus
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Versioned JSON backup serializer and strict structural + referential validator.
 * Rejects unsupported backup versions, malformed types, invalid enums, and broken foreign keys
 * before any database mutation is attempted.
 */
@Singleton
class BackupJsonCodec @Inject constructor() {

    private val jsonFormat = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun encode(payload: BackupPayload): String {
        val root = buildJsonObject {
            put("app", payload.app)
            put("backupFormatVersion", payload.backupFormatVersion)
            put("createdAt", payload.createdAtIso)
            put("databaseVersion", payload.databaseVersion)
            put("data", buildJsonObject {
                put("accounts", buildJsonArray { payload.accounts.forEach { add(encodeAccount(it)) } })
                put("categories", buildJsonArray { payload.categories.forEach { add(encodeCategory(it)) } })
                put("categoryRules", buildJsonArray { payload.categoryRules.forEach { add(encodeCategoryRule(it)) } })
                put("transactions", buildJsonArray { payload.transactions.forEach { add(encodeTransaction(it)) } })
                put("balanceAdjustments", buildJsonArray { payload.balanceAdjustments.forEach { add(encodeBalanceAdjustment(it)) } })
                put("notificationSources", buildJsonArray { payload.notificationSources.forEach { add(encodeNotificationSource(it)) } })
                put("accountOwnershipIdentifiers", buildJsonArray { payload.accountOwnershipIdentifiers.forEach { add(encodeOwnership(it)) } })
                put("notificationReviewCandidates", buildJsonArray { payload.notificationReviewCandidates.forEach { add(encodeCandidate(it)) } })
                put("notificationDedupRecords", buildJsonArray { payload.notificationDedupRecords.forEach { add(encodeDedup(it)) } })
                put("financialPlans", buildJsonArray { payload.financialPlans.forEach { add(encodePlan(it)) } })
                put("plannedItems", buildJsonArray { payload.plannedItems.forEach { add(encodePlannedItem(it)) } })
                put("calculationSheets", buildJsonArray { payload.calculationSheets.forEach { add(encodeSheet(it)) } })
                put("calculationBlocks", buildJsonArray { payload.calculationBlocks.forEach { add(encodeBlock(it)) } })
                put("calculationLines", buildJsonArray { payload.calculationLines.forEach { add(encodeLine(it)) } })
                put("settings", buildJsonObject {
                    put("notificationDetectionEnabled", payload.settings.notificationDetectionEnabled)
                })
            })
        }
        return jsonFormat.encodeToString(JsonObject.serializer(), root)
    }

    fun decodeAndValidate(rawJson: String): AppResult<BackupValidationSummary> {
        if (rawJson.isBlank()) {
            return AppResult.Error("Backup file is empty.")
        }

        val root = runCatching { jsonFormat.parseToJsonElement(rawJson) }
            .getOrElse { return AppResult.Error("Backup file is not valid JSON.") }
            as? JsonObject ?: return AppResult.Error("Backup root must be a JSON object.")

        return try {
            val app = root.requireNonBlankString("app")
            if (app != BackupPayload.APP_IDENTIFIER) {
                return AppResult.Error("Unsupported backup source application '$app'.")
            }

            val formatVersion = root.requireInt("backupFormatVersion")
            if (formatVersion <= 0 || formatVersion > BackupPayload.CURRENT_FORMAT_VERSION) {
                return AppResult.Error(
                    "Unsupported backup format version $formatVersion (supported: 1..${BackupPayload.CURRENT_FORMAT_VERSION})."
                )
            }

            val createdAtIso = root.requireNonBlankString("createdAt")
            runCatching { Instant.parse(createdAtIso) }.getOrElse {
                return AppResult.Error("Invalid backup createdAt timestamp '$createdAtIso'.")
            }

            val dbVersion = root.optionalInt("databaseVersion") ?: 1
            if (dbVersion <= 0) {
                return AppResult.Error("Invalid databaseVersion $dbVersion in backup.")
            }

            val dataObj = root.requireObject("data")

            val accounts = dataObj.requireObjectList("accounts").mapIndexed { idx, obj -> decodeAccount(idx, obj) }
            val categories = dataObj.requireObjectList("categories").mapIndexed { idx, obj -> decodeCategory(idx, obj) }
            val categoryRules = dataObj.optionalObjectList("categoryRules").mapIndexed { idx, obj -> decodeCategoryRule(idx, obj) }
            val transactions = dataObj.requireObjectList("transactions").mapIndexed { idx, obj -> decodeTransaction(idx, obj) }
            val adjustments = dataObj.optionalObjectList("balanceAdjustments").mapIndexed { idx, obj -> decodeBalanceAdjustment(idx, obj) }
            val sources = dataObj.optionalObjectList("notificationSources").mapIndexed { idx, obj -> decodeNotificationSource(idx, obj) }
            val ownerships = dataObj.optionalObjectList("accountOwnershipIdentifiers").mapIndexed { idx, obj -> decodeOwnership(idx, obj) }
            val candidates = dataObj.optionalObjectList("notificationReviewCandidates").mapIndexed { idx, obj -> decodeCandidate(idx, obj) }
            val dedups = dataObj.optionalObjectList("notificationDedupRecords").mapIndexed { idx, obj -> decodeDedup(idx, obj) }
            val plans = dataObj.optionalObjectList("financialPlans").mapIndexed { idx, obj -> decodePlan(idx, obj) }
            val plannedItems = dataObj.optionalObjectList("plannedItems").mapIndexed { idx, obj -> decodePlannedItem(idx, obj) }
            val sheets = dataObj.optionalObjectList("calculationSheets").mapIndexed { idx, obj -> decodeSheet(idx, obj) }
            val blocks = dataObj.optionalObjectList("calculationBlocks").mapIndexed { idx, obj -> decodeBlock(idx, obj) }
            val lines = dataObj.optionalObjectList("calculationLines").mapIndexed { idx, obj -> decodeLine(idx, obj) }
            val settingsObj = dataObj["settings"] as? JsonObject
            val settings = BackupSettingsRecord(
                notificationDetectionEnabled = settingsObj?.optionalBoolean("notificationDetectionEnabled") ?: true
            )

            val payload = BackupPayload(
                app = app,
                backupFormatVersion = formatVersion,
                createdAtIso = createdAtIso,
                databaseVersion = dbVersion,
                accounts = accounts,
                categories = categories,
                categoryRules = categoryRules,
                transactions = transactions,
                balanceAdjustments = adjustments,
                notificationSources = sources,
                accountOwnershipIdentifiers = ownerships,
                notificationReviewCandidates = candidates,
                notificationDedupRecords = dedups,
                financialPlans = plans,
                plannedItems = plannedItems,
                calculationSheets = sheets,
                calculationBlocks = blocks,
                calculationLines = lines,
                settings = settings
            )

            validateReferentialIntegrity(payload)?.let { errorMsg ->
                return AppResult.Error(errorMsg)
            }

            AppResult.Success(
                BackupValidationSummary(
                    app = app,
                    backupFormatVersion = formatVersion,
                    createdAtIso = createdAtIso,
                    databaseVersion = dbVersion,
                    accountCount = accounts.size,
                    categoryCount = categories.size,
                    categoryRuleCount = categoryRules.size,
                    transactionCount = transactions.size,
                    balanceAdjustmentCount = adjustments.size,
                    planCount = plans.size,
                    plannedItemCount = plannedItems.size,
                    calculationSheetCount = sheets.size,
                    calculationBlockCount = blocks.size,
                    calculationLineCount = lines.size,
                    notificationSourceCount = sources.size,
                    ownershipIdentifierCount = ownerships.size,
                    reviewCandidateCount = candidates.size,
                    payload = payload
                )
            )
        } catch (ex: ValidationException) {
            AppResult.Error(ex.message ?: "Backup validation failed.")
        }
    }

    private fun validateReferentialIntegrity(payload: BackupPayload): String? {
        val accountIds = payload.accounts.map { it.id }.toSet()
        if (accountIds.size != payload.accounts.size) return "Backup contains duplicate account IDs."

        val categoryIds = payload.categories.map { it.id }.toSet()
        if (categoryIds.size != payload.categories.size) return "Backup contains duplicate category IDs."

        val txIds = payload.transactions.map { it.id }.toSet()
        if (txIds.size != payload.transactions.size) return "Backup contains duplicate transaction IDs."

        for (tx in payload.transactions) {
            if (tx.amount <= 0L) return "Transaction '${tx.id}' has non-positive amount (${tx.amount})."
            if (tx.accountId !in accountIds) return "Transaction '${tx.id}' references missing account '${tx.accountId}'."
            if (tx.categoryId != null && tx.categoryId !in categoryIds) {
                return "Transaction '${tx.id}' references missing category '${tx.categoryId}'."
            }
            if (tx.type == TransactionType.TRANSFER && (tx.transferGroupId.isNullOrBlank() || tx.transferDirection == null)) {
                return "Transfer transaction '${tx.id}' is missing transferGroupId or transferDirection."
            }
        }

        for (adj in payload.balanceAdjustments) {
            if (adj.accountId !in accountIds) return "Balance adjustment '${adj.id}' references missing account '${adj.accountId}'."
        }
        for (rule in payload.categoryRules) {
            if (rule.targetCategoryId !in categoryIds) {
                return "Category rule '${rule.id}' references missing category '${rule.targetCategoryId}'."
            }
        }
        for (own in payload.accountOwnershipIdentifiers) {
            if (own.accountId !in accountIds) return "Ownership identifier '${own.id}' references missing account '${own.accountId}'."
        }
        for (src in payload.notificationSources) {
            if (src.defaultAccountId != null && src.defaultAccountId !in accountIds) {
                return "Notification source '${src.packageName}' references missing account '${src.defaultAccountId}'."
            }
        }

        val planIds = payload.financialPlans.map { it.id }.toSet()
        if (planIds.size != payload.financialPlans.size) return "Backup contains duplicate financial plan IDs."
        for (plan in payload.financialPlans) {
            if (plan.periodMonth !in 1..12) return "Financial plan '${plan.id}' has invalid month ${plan.periodMonth}."
            if (plan.endDateMillis < plan.startDateMillis) return "Financial plan '${plan.id}' ends before start date."
            if (plan.startingFunds < 0L || plan.livingBudgetAmount < 0L || plan.emergencyReserveAmount < 0L) {
                return "Financial plan '${plan.id}' contains negative budget/reserve amounts."
            }
            if (plan.parentPlanId != null && plan.parentPlanId !in planIds) {
                return "Scenario plan '${plan.id}' references missing parent plan '${plan.parentPlanId}'."
            }
        }

        val plannedItemIds = payload.plannedItems.map { it.id }.toSet()
        if (plannedItemIds.size != payload.plannedItems.size) return "Backup contains duplicate planned item IDs."
        for (item in payload.plannedItems) {
            if (item.planId !in planIds) return "Planned item '${item.id}' references missing plan '${item.planId}'."
            if (item.amount <= 0L) return "Planned item '${item.id}' has non-positive amount (${item.amount})."
            if (item.categoryId != null && item.categoryId !in categoryIds) {
                return "Planned item '${item.id}' references missing category '${item.categoryId}'."
            }
            if (item.status !in PlannedItemStatus.validFor(item.kind)) {
                return "Planned item '${item.id}' has status ${item.status} invalid for ${item.kind}."
            }
        }

        val sheetIds = payload.calculationSheets.map { it.id }.toSet()
        if (sheetIds.size != payload.calculationSheets.size) return "Backup contains duplicate calculation sheet IDs."
        for (sheet in payload.calculationSheets) {
            if (sheet.linkedPlanId != null && sheet.linkedPlanId !in planIds) {
                return "Calculation sheet '${sheet.id}' references missing plan '${sheet.linkedPlanId}'."
            }
        }

        val blockIds = payload.calculationBlocks.map { it.id }.toSet()
        if (blockIds.size != payload.calculationBlocks.size) return "Backup contains duplicate calculation block IDs."
        for (block in payload.calculationBlocks) {
            if (block.sheetId !in sheetIds) return "Calculation block '${block.id}' references missing sheet '${block.sheetId}'."
            if (block.sourceBlockId != null && block.sourceBlockId !in blockIds) {
                return "Calculation block '${block.id}' references missing sourceBlockId '${block.sourceBlockId}'."
            }
        }

        val lineIds = payload.calculationLines.map { it.id }.toSet()
        if (lineIds.size != payload.calculationLines.size) return "Backup contains duplicate calculation line IDs."
        for (line in payload.calculationLines) {
            if (line.blockId !in blockIds) return "Calculation line '${line.id}' references missing block '${line.blockId}'."
        }

        return null
    }

    // --- Encoders ---
    private fun encodeAccount(a: BackupAccountRecord) = buildJsonObject {
        put("id", a.id); put("name", a.name); put("type", a.type.name)
        put("openingBalance", a.openingBalance); put("openingBalanceDate", a.openingBalanceDate)
        put("currency", a.currency); put("isArchived", a.isArchived)
        put("balanceMode", a.balanceMode.name); put("manualBalance", a.manualBalance)
        put("lastConfirmedAt", a.lastConfirmedAt); put("createdAt", a.createdAt); put("updatedAt", a.updatedAt)
    }

    private fun encodeCategory(c: BackupCategoryRecord) = buildJsonObject {
        put("id", c.id); put("name", c.name); put("type", c.type.name)
        put("iconKey", c.iconKey); put("colorHex", c.colorHex)
        put("isArchived", c.isArchived); put("isDefault", c.isDefault); put("sortOrder", c.sortOrder)
    }

    private fun encodeCategoryRule(r: BackupCategoryRuleRecord) = buildJsonObject {
        put("id", r.id); put("name", r.name); put("pattern", r.pattern)
        put("sourcePackage", r.sourcePackage); put("transactionType", r.transactionType?.name)
        put("targetCategoryId", r.targetCategoryId); put("priority", r.priority)
        put("isEnabled", r.isEnabled); put("createdAt", r.createdAt); put("updatedAt", r.updatedAt)
    }

    private fun encodeTransaction(t: BackupTransactionRecord) = buildJsonObject {
        put("id", t.id); put("type", t.type.name); put("amount", t.amount)
        put("description", t.description); put("merchant", t.merchant)
        put("occurredAt", t.occurredAt); put("accountId", t.accountId)
        put("categoryId", t.categoryId); put("source", t.source.name)
        put("sourcePackage", t.sourcePackage); put("sourceFingerprint", t.sourceFingerprint)
        put("note", t.note); put("reviewStatus", t.reviewStatus.name)
        put("createdAt", t.createdAt); put("updatedAt", t.updatedAt)
        put("transferGroupId", t.transferGroupId)
        put("transferDirection", t.transferDirection?.name)
        put("linkedPlannedItemId", t.linkedPlannedItemId)
    }

    private fun encodeBalanceAdjustment(b: BackupBalanceAdjustmentRecord) = buildJsonObject {
        put("id", b.id); put("accountId", b.accountId); put("deltaAmount", b.deltaAmount)
        put("note", b.note); put("adjustedAt", b.adjustedAt); put("createdAt", b.createdAt)
    }

    private fun encodeNotificationSource(s: BackupNotificationSourceRecord) = buildJsonObject {
        put("packageName", s.packageName); put("displayName", s.displayName)
        put("institutionName", s.institutionName); put("isEnabled", s.isEnabled)
        put("isFormatVerified", s.isFormatVerified); put("defaultAccountId", s.defaultAccountId)
        put("updatedAt", s.updatedAt)
    }

    private fun encodeOwnership(o: BackupAccountOwnershipRecord) = buildJsonObject {
        put("id", o.id); put("accountId", o.accountId); put("institutionName", o.institutionName)
        put("packageName", o.packageName); put("ownerName", o.ownerName)
        put("accountIdentifier", o.accountIdentifier); put("maskedIdentifier", o.maskedIdentifier)
        put("alias", o.alias); put("isVerified", o.isVerified)
        put("createdAt", o.createdAt); put("updatedAt", o.updatedAt)
    }

    private fun encodeCandidate(c: BackupNotificationCandidateRecord) = buildJsonObject {
        put("id", c.id); put("sourcePackage", c.sourcePackage); put("sourceAppLabel", c.sourceAppLabel)
        put("classification", c.classification.name); put("proposedType", c.proposedType?.name)
        put("amount", c.amount); put("currency", c.currency); put("merchant", c.merchant)
        put("description", c.description); put("senderLabel", c.senderLabel)
        put("recipientName", c.recipientName); put("destinationInstitution", c.destinationInstitution)
        put("destinationIdentifier", c.destinationIdentifier); put("referenceNumber", c.referenceNumber)
        put("suggestedSourceAccountId", c.suggestedSourceAccountId)
        put("suggestedDestinationAccountId", c.suggestedDestinationAccountId)
        put("suggestedCategoryId", c.suggestedCategoryId)
        put("ownershipConfidence", c.ownershipConfidence.name); put("ownershipReason", c.ownershipReason)
        put("notificationPostedAt", c.notificationPostedAt); put("extractedOccurredAt", c.extractedOccurredAt)
        put("dedupFingerprint", c.dedupFingerprint); put("androidNotificationKey", c.androidNotificationKey)
        put("status", c.status.name); put("linkedTransactionId", c.linkedTransactionId)
        put("linkedTransferGroupId", c.linkedTransferGroupId); put("reviewReason", c.reviewReason)
        put("createdAt", c.createdAt); put("updatedAt", c.updatedAt)
    }

    private fun encodeDedup(d: BackupNotificationDedupRecord) = buildJsonObject {
        put("fingerprint", d.fingerprint); put("sourcePackage", d.sourcePackage)
        put("androidNotificationKey", d.androidNotificationKey); put("referenceNumber", d.referenceNumber)
        put("amount", d.amount); put("transactionOccurredAt", d.transactionOccurredAt)
        put("transferPairKey", d.transferPairKey); put("createdAt", d.createdAt)
    }

    private fun encodePlan(p: BackupFinancialPlanRecord) = buildJsonObject {
        put("id", p.id); put("name", p.name); put("periodYear", p.periodYear)
        put("periodMonth", p.periodMonth); put("startDateMillis", p.startDateMillis)
        put("endDateMillis", p.endDateMillis); put("startingFunds", p.startingFunds)
        put("status", p.status.name); put("isPrimary", p.isPrimary)
        put("parentPlanId", p.parentPlanId); put("livingBudgetAmount", p.livingBudgetAmount)
        put("emergencyReserveAmount", p.emergencyReserveAmount); put("rolloverEnabled", p.rolloverEnabled)
        put("rolloverAmount", p.rolloverAmount); put("livingBudgetCategoryIdsCsv", p.livingBudgetCategoryIdsCsv)
        put("note", p.note); put("createdAt", p.createdAt); put("updatedAt", p.updatedAt)
    }

    private fun encodePlannedItem(i: BackupPlannedItemRecord) = buildJsonObject {
        put("id", i.id); put("planId", i.planId); put("kind", i.kind.name)
        put("name", i.name); put("amount", i.amount); put("dueDateMillis", i.dueDateMillis)
        put("categoryId", i.categoryId); put("sourceOrPayee", i.sourceOrPayee)
        put("priority", i.priority.name); put("status", i.status.name)
        put("linkedTransactionId", i.linkedTransactionId); put("note", i.note)
        put("createdAt", i.createdAt); put("updatedAt", i.updatedAt)
    }

    private fun encodeSheet(s: BackupCalculationSheetRecord) = buildJsonObject {
        put("id", s.id); put("title", s.title); put("description", s.description)
        put("linkedPlanId", s.linkedPlanId); put("createdAt", s.createdAt); put("updatedAt", s.updatedAt)
    }

    private fun encodeBlock(b: BackupCalculationBlockRecord) = buildJsonObject {
        put("id", b.id); put("sheetId", b.sheetId); put("sortOrder", b.sortOrder)
        put("title", b.title); put("description", b.description); put("sourceBlockId", b.sourceBlockId)
        put("scheduledStartDateMillis", b.scheduledStartDateMillis)
        put("scheduledEndDateMillis", b.scheduledEndDateMillis)
        put("reminderEnabled", b.reminderEnabled); put("createdAt", b.createdAt); put("updatedAt", b.updatedAt)
    }

    private fun encodeLine(l: BackupCalculationLineRecord) = buildJsonObject {
        put("id", l.id); put("blockId", l.blockId); put("sortOrder", l.sortOrder)
        put("rawText", l.rawText); put("explicitMinAmount", l.explicitMinAmount)
        put("explicitMaxAmount", l.explicitMaxAmount)
        put("scheduledStartDateMillis", l.scheduledStartDateMillis)
        put("scheduledEndDateMillis", l.scheduledEndDateMillis)
        put("reminderEnabled", l.reminderEnabled); put("createdAt", l.createdAt); put("updatedAt", l.updatedAt)
    }

    // --- Decoders ---
    private fun decodeAccount(idx: Int, o: JsonObject) = BackupAccountRecord(
        id = o.requireNonBlankString("id", "accounts[$idx]"),
        name = o.requireNonBlankString("name", "accounts[$idx]"),
        type = o.requireEnum("type", "accounts[$idx]"),
        openingBalance = o.requireLong("openingBalance", "accounts[$idx]"),
        openingBalanceDate = o.requireLong("openingBalanceDate", "accounts[$idx]"),
        currency = o.requireNonBlankString("currency", "accounts[$idx]"),
        isArchived = o.optionalBoolean("isArchived") ?: false,
        balanceMode = o.requireEnum("balanceMode", "accounts[$idx]"),
        manualBalance = o.optionalLong("manualBalance", "accounts[$idx]"),
        lastConfirmedAt = o.optionalLong("lastConfirmedAt", "accounts[$idx]"),
        createdAt = o.requireLong("createdAt", "accounts[$idx]"),
        updatedAt = o.requireLong("updatedAt", "accounts[$idx]")
    )

    private fun decodeCategory(idx: Int, o: JsonObject) = BackupCategoryRecord(
        id = o.requireNonBlankString("id", "categories[$idx]"),
        name = o.requireNonBlankString("name", "categories[$idx]"),
        type = o.requireEnum("type", "categories[$idx]"),
        iconKey = o.requireNonBlankString("iconKey", "categories[$idx]"),
        colorHex = o.requireLong("colorHex", "categories[$idx]"),
        isArchived = o.optionalBoolean("isArchived") ?: false,
        isDefault = o.optionalBoolean("isDefault") ?: false,
        sortOrder = o.requireInt("sortOrder", "categories[$idx]")
    )

    private fun decodeCategoryRule(idx: Int, o: JsonObject) = BackupCategoryRuleRecord(
        id = o.requireNonBlankString("id", "categoryRules[$idx]"),
        name = o.requireNonBlankString("name", "categoryRules[$idx]"),
        pattern = o.requireNonBlankString("pattern", "categoryRules[$idx]"),
        sourcePackage = o.optionalString("sourcePackage", "categoryRules[$idx]"),
        transactionType = o.optionalEnum("transactionType", "categoryRules[$idx]"),
        targetCategoryId = o.requireNonBlankString("targetCategoryId", "categoryRules[$idx]"),
        priority = o.requireInt("priority", "categoryRules[$idx]"),
        isEnabled = o.optionalBoolean("isEnabled") ?: true,
        createdAt = o.requireLong("createdAt", "categoryRules[$idx]"),
        updatedAt = o.requireLong("updatedAt", "categoryRules[$idx]")
    )

    private fun decodeTransaction(idx: Int, o: JsonObject) = BackupTransactionRecord(
        id = o.requireNonBlankString("id", "transactions[$idx]"),
        type = o.requireEnum("type", "transactions[$idx]"),
        amount = o.requireLong("amount", "transactions[$idx]"),
        description = o.requireNonBlankString("description", "transactions[$idx]"),
        merchant = o.optionalString("merchant", "transactions[$idx]"),
        occurredAt = o.requireLong("occurredAt", "transactions[$idx]"),
        accountId = o.requireNonBlankString("accountId", "transactions[$idx]"),
        categoryId = o.optionalString("categoryId", "transactions[$idx]"),
        source = o.requireEnum("source", "transactions[$idx]"),
        sourcePackage = o.optionalString("sourcePackage", "transactions[$idx]"),
        sourceFingerprint = o.optionalString("sourceFingerprint", "transactions[$idx]"),
        note = o.optionalString("note", "transactions[$idx]"),
        reviewStatus = o.requireEnum("reviewStatus", "transactions[$idx]"),
        createdAt = o.requireLong("createdAt", "transactions[$idx]"),
        updatedAt = o.requireLong("updatedAt", "transactions[$idx]"),
        transferGroupId = o.optionalString("transferGroupId", "transactions[$idx]"),
        transferDirection = o.optionalEnum("transferDirection", "transactions[$idx]"),
        linkedPlannedItemId = o.optionalString("linkedPlannedItemId", "transactions[$idx]")
    )

    private fun decodeBalanceAdjustment(idx: Int, o: JsonObject) = BackupBalanceAdjustmentRecord(
        id = o.requireNonBlankString("id", "balanceAdjustments[$idx]"),
        accountId = o.requireNonBlankString("accountId", "balanceAdjustments[$idx]"),
        deltaAmount = o.requireLong("deltaAmount", "balanceAdjustments[$idx]"),
        note = o.optionalString("note", "balanceAdjustments[$idx]"),
        adjustedAt = o.requireLong("adjustedAt", "balanceAdjustments[$idx]"),
        createdAt = o.requireLong("createdAt", "balanceAdjustments[$idx]")
    )

    private fun decodeNotificationSource(idx: Int, o: JsonObject) = BackupNotificationSourceRecord(
        packageName = o.requireNonBlankString("packageName", "notificationSources[$idx]"),
        displayName = o.requireNonBlankString("displayName", "notificationSources[$idx]"),
        institutionName = o.requireNonBlankString("institutionName", "notificationSources[$idx]"),
        isEnabled = o.optionalBoolean("isEnabled") ?: true,
        isFormatVerified = o.optionalBoolean("isFormatVerified") ?: false,
        defaultAccountId = o.optionalString("defaultAccountId", "notificationSources[$idx]"),
        updatedAt = o.requireLong("updatedAt", "notificationSources[$idx]")
    )

    private fun decodeOwnership(idx: Int, o: JsonObject) = BackupAccountOwnershipRecord(
        id = o.requireNonBlankString("id", "accountOwnershipIdentifiers[$idx]"),
        accountId = o.requireNonBlankString("accountId", "accountOwnershipIdentifiers[$idx]"),
        institutionName = o.requireNonBlankString("institutionName", "accountOwnershipIdentifiers[$idx]"),
        packageName = o.optionalString("packageName", "accountOwnershipIdentifiers[$idx]"),
        ownerName = o.optionalString("ownerName", "accountOwnershipIdentifiers[$idx]"),
        accountIdentifier = o.optionalString("accountIdentifier", "accountOwnershipIdentifiers[$idx]"),
        maskedIdentifier = o.optionalString("maskedIdentifier", "accountOwnershipIdentifiers[$idx]"),
        alias = o.optionalString("alias", "accountOwnershipIdentifiers[$idx]"),
        isVerified = o.optionalBoolean("isVerified") ?: false,
        createdAt = o.requireLong("createdAt", "accountOwnershipIdentifiers[$idx]"),
        updatedAt = o.requireLong("updatedAt", "accountOwnershipIdentifiers[$idx]")
    )

    private fun decodeCandidate(idx: Int, o: JsonObject) = BackupNotificationCandidateRecord(
        id = o.requireNonBlankString("id", "notificationReviewCandidates[$idx]"),
        sourcePackage = o.requireNonBlankString("sourcePackage", "notificationReviewCandidates[$idx]"),
        sourceAppLabel = o.requireNonBlankString("sourceAppLabel", "notificationReviewCandidates[$idx]"),
        classification = o.requireEnum("classification", "notificationReviewCandidates[$idx]"),
        proposedType = o.optionalEnum("proposedType", "notificationReviewCandidates[$idx]"),
        amount = o.optionalLong("amount", "notificationReviewCandidates[$idx]"),
        currency = o.requireNonBlankString("currency", "notificationReviewCandidates[$idx]"),
        merchant = o.optionalString("merchant", "notificationReviewCandidates[$idx]"),
        description = o.requireNonBlankString("description", "notificationReviewCandidates[$idx]"),
        senderLabel = o.optionalString("senderLabel", "notificationReviewCandidates[$idx]"),
        recipientName = o.optionalString("recipientName", "notificationReviewCandidates[$idx]"),
        destinationInstitution = o.optionalString("destinationInstitution", "notificationReviewCandidates[$idx]"),
        destinationIdentifier = o.optionalString("destinationIdentifier", "notificationReviewCandidates[$idx]"),
        referenceNumber = o.optionalString("referenceNumber", "notificationReviewCandidates[$idx]"),
        suggestedSourceAccountId = o.optionalString("suggestedSourceAccountId", "notificationReviewCandidates[$idx]"),
        suggestedDestinationAccountId = o.optionalString("suggestedDestinationAccountId", "notificationReviewCandidates[$idx]"),
        suggestedCategoryId = o.optionalString("suggestedCategoryId", "notificationReviewCandidates[$idx]"),
        ownershipConfidence = o.requireEnum("ownershipConfidence", "notificationReviewCandidates[$idx]"),
        ownershipReason = o.optionalString("ownershipReason", "notificationReviewCandidates[$idx]"),
        notificationPostedAt = o.requireLong("notificationPostedAt", "notificationReviewCandidates[$idx]"),
        extractedOccurredAt = o.optionalLong("extractedOccurredAt", "notificationReviewCandidates[$idx]"),
        dedupFingerprint = o.requireNonBlankString("dedupFingerprint", "notificationReviewCandidates[$idx]"),
        androidNotificationKey = o.optionalString("androidNotificationKey", "notificationReviewCandidates[$idx]"),
        status = o.requireEnum("status", "notificationReviewCandidates[$idx]"),
        linkedTransactionId = o.optionalString("linkedTransactionId", "notificationReviewCandidates[$idx]"),
        linkedTransferGroupId = o.optionalString("linkedTransferGroupId", "notificationReviewCandidates[$idx]"),
        reviewReason = o.requireNonBlankString("reviewReason", "notificationReviewCandidates[$idx]"),
        createdAt = o.requireLong("createdAt", "notificationReviewCandidates[$idx]"),
        updatedAt = o.requireLong("updatedAt", "notificationReviewCandidates[$idx]")
    )

    private fun decodeDedup(idx: Int, o: JsonObject) = BackupNotificationDedupRecord(
        fingerprint = o.requireNonBlankString("fingerprint", "notificationDedupRecords[$idx]"),
        sourcePackage = o.requireNonBlankString("sourcePackage", "notificationDedupRecords[$idx]"),
        androidNotificationKey = o.optionalString("androidNotificationKey", "notificationDedupRecords[$idx]"),
        referenceNumber = o.optionalString("referenceNumber", "notificationDedupRecords[$idx]"),
        amount = o.optionalLong("amount", "notificationDedupRecords[$idx]"),
        transactionOccurredAt = o.requireLong("transactionOccurredAt", "notificationDedupRecords[$idx]"),
        transferPairKey = o.optionalString("transferPairKey", "notificationDedupRecords[$idx]"),
        createdAt = o.requireLong("createdAt", "notificationDedupRecords[$idx]")
    )

    private fun decodePlan(idx: Int, o: JsonObject) = BackupFinancialPlanRecord(
        id = o.requireNonBlankString("id", "financialPlans[$idx]"),
        name = o.requireNonBlankString("name", "financialPlans[$idx]"),
        periodYear = o.requireInt("periodYear", "financialPlans[$idx]"),
        periodMonth = o.requireInt("periodMonth", "financialPlans[$idx]"),
        startDateMillis = o.requireLong("startDateMillis", "financialPlans[$idx]"),
        endDateMillis = o.requireLong("endDateMillis", "financialPlans[$idx]"),
        startingFunds = o.requireLong("startingFunds", "financialPlans[$idx]"),
        status = o.requireEnum("status", "financialPlans[$idx]"),
        isPrimary = o.optionalBoolean("isPrimary") ?: true,
        parentPlanId = o.optionalString("parentPlanId", "financialPlans[$idx]"),
        livingBudgetAmount = o.optionalLong("livingBudgetAmount", "financialPlans[$idx]") ?: 0L,
        emergencyReserveAmount = o.optionalLong("emergencyReserveAmount", "financialPlans[$idx]") ?: 0L,
        rolloverEnabled = o.optionalBoolean("rolloverEnabled") ?: false,
        rolloverAmount = o.optionalLong("rolloverAmount", "financialPlans[$idx]") ?: 0L,
        livingBudgetCategoryIdsCsv = o.optionalString("livingBudgetCategoryIdsCsv", "financialPlans[$idx]") ?: "",
        note = o.optionalString("note", "financialPlans[$idx]"),
        createdAt = o.requireLong("createdAt", "financialPlans[$idx]"),
        updatedAt = o.requireLong("updatedAt", "financialPlans[$idx]")
    )

    private fun decodePlannedItem(idx: Int, o: JsonObject) = BackupPlannedItemRecord(
        id = o.requireNonBlankString("id", "plannedItems[$idx]"),
        planId = o.requireNonBlankString("planId", "plannedItems[$idx]"),
        kind = o.requireEnum("kind", "plannedItems[$idx]"),
        name = o.requireNonBlankString("name", "plannedItems[$idx]"),
        amount = o.requireLong("amount", "plannedItems[$idx]"),
        dueDateMillis = o.requireLong("dueDateMillis", "plannedItems[$idx]"),
        categoryId = o.optionalString("categoryId", "plannedItems[$idx]"),
        sourceOrPayee = o.optionalString("sourceOrPayee", "plannedItems[$idx]"),
        priority = o.requireEnum("priority", "plannedItems[$idx]"),
        status = o.requireEnum("status", "plannedItems[$idx]"),
        linkedTransactionId = o.optionalString("linkedTransactionId", "plannedItems[$idx]"),
        note = o.optionalString("note", "plannedItems[$idx]"),
        createdAt = o.requireLong("createdAt", "plannedItems[$idx]"),
        updatedAt = o.requireLong("updatedAt", "plannedItems[$idx]")
    )

    private fun decodeSheet(idx: Int, o: JsonObject) = BackupCalculationSheetRecord(
        id = o.requireNonBlankString("id", "calculationSheets[$idx]"),
        title = o.requireNonBlankString("title", "calculationSheets[$idx]"),
        description = o.optionalString("description", "calculationSheets[$idx]"),
        linkedPlanId = o.optionalString("linkedPlanId", "calculationSheets[$idx]"),
        createdAt = o.requireLong("createdAt", "calculationSheets[$idx]"),
        updatedAt = o.requireLong("updatedAt", "calculationSheets[$idx]")
    )

    private fun decodeBlock(idx: Int, o: JsonObject) = BackupCalculationBlockRecord(
        id = o.requireNonBlankString("id", "calculationBlocks[$idx]"),
        sheetId = o.requireNonBlankString("sheetId", "calculationBlocks[$idx]"),
        sortOrder = o.requireInt("sortOrder", "calculationBlocks[$idx]"),
        title = o.requireNonBlankString("title", "calculationBlocks[$idx]"),
        description = o.optionalString("description", "calculationBlocks[$idx]"),
        sourceBlockId = o.optionalString("sourceBlockId", "calculationBlocks[$idx]"),
        scheduledStartDateMillis = o.optionalLong("scheduledStartDateMillis", "calculationBlocks[$idx]"),
        scheduledEndDateMillis = o.optionalLong("scheduledEndDateMillis", "calculationBlocks[$idx]"),
        reminderEnabled = o.optionalBoolean("reminderEnabled") ?: false,
        createdAt = o.requireLong("createdAt", "calculationBlocks[$idx]"),
        updatedAt = o.requireLong("updatedAt", "calculationBlocks[$idx]")
    )

    private fun decodeLine(idx: Int, o: JsonObject) = BackupCalculationLineRecord(
        id = o.requireNonBlankString("id", "calculationLines[$idx]"),
        blockId = o.requireNonBlankString("blockId", "calculationLines[$idx]"),
        sortOrder = o.requireInt("sortOrder", "calculationLines[$idx]"),
        rawText = o.requireStringAllowEmpty("rawText", "calculationLines[$idx]"),
        explicitMinAmount = o.optionalLong("explicitMinAmount", "calculationLines[$idx]"),
        explicitMaxAmount = o.optionalLong("explicitMaxAmount", "calculationLines[$idx]"),
        scheduledStartDateMillis = o.optionalLong("scheduledStartDateMillis", "calculationLines[$idx]"),
        scheduledEndDateMillis = o.optionalLong("scheduledEndDateMillis", "calculationLines[$idx]"),
        reminderEnabled = o.optionalBoolean("reminderEnabled") ?: false,
        createdAt = o.requireLong("createdAt", "calculationLines[$idx]"),
        updatedAt = o.requireLong("updatedAt", "calculationLines[$idx]")
    )

    // --- Strict Primitive Helpers ---
    private class ValidationException(message: String) : IllegalArgumentException(message)

    private fun JsonObject.requireObject(key: String): JsonObject =
        this[key] as? JsonObject ?: throw ValidationException("Missing or invalid object '$key'.")

    private fun JsonObject.requireObjectList(key: String): List<JsonObject> {
        val arr = this[key] as? JsonArray
            ?: throw ValidationException("Missing or invalid array '$key'.")
        return arr.mapIndexed { idx, elem ->
            elem as? JsonObject ?: throw ValidationException("Entry '$key[$idx]' must be an object.")
        }
    }

    private fun JsonObject.optionalObjectList(key: String): List<JsonObject> {
        val raw = this[key] ?: return emptyList()
        if (raw is JsonNull) return emptyList()
        val arr = raw as? JsonArray
            ?: throw ValidationException("Field '$key' must be an array.")
        return arr.mapIndexed { idx, elem ->
            elem as? JsonObject ?: throw ValidationException("Entry '$key[$idx]' must be an object.")
        }
    }

    private fun JsonObject.requireNonBlankString(key: String, scope: String = "root"): String {
        val p = this[key] as? JsonPrimitive
            ?: throw ValidationException("Missing required string '$scope.$key'.")
        if (!p.isString || p.content.isBlank()) {
            throw ValidationException("Field '$scope.$key' must be a non-blank string.")
        }
        return p.content
    }

    private fun JsonObject.requireStringAllowEmpty(key: String, scope: String = "root"): String {
        val p = this[key] as? JsonPrimitive
            ?: throw ValidationException("Missing required string '$scope.$key'.")
        if (!p.isString) {
            throw ValidationException("Field '$scope.$key' must be a string.")
        }
        return p.content
    }

    private fun JsonObject.optionalString(key: String, scope: String = "root"): String? {
        val raw = this[key] ?: return null
        if (raw is JsonNull) return null
        val p = raw as? JsonPrimitive ?: throw ValidationException("Field '$scope.$key' must be string or null.")
        if (!p.isString) throw ValidationException("Field '$scope.$key' must be string or null.")
        return p.content
    }

    private fun JsonObject.requireLong(key: String, scope: String = "root"): Long {
        val p = this[key] as? JsonPrimitive
            ?: throw ValidationException("Missing required integer '$scope.$key'.")
        if (p.isString) throw ValidationException("Field '$scope.$key' must be integer, not string.")
        return p.longOrNull ?: throw ValidationException("Field '$scope.$key' must be a valid 64-bit integer.")
    }

    private fun JsonObject.optionalLong(key: String, scope: String = "root"): Long? {
        val raw = this[key] ?: return null
        if (raw is JsonNull) return null
        val p = raw as? JsonPrimitive ?: throw ValidationException("Field '$scope.$key' must be integer or null.")
        if (p.isString) throw ValidationException("Field '$scope.$key' must be integer or null, not string.")
        return p.longOrNull ?: throw ValidationException("Field '$scope.$key' must be a valid 64-bit integer.")
    }

    private fun JsonObject.requireInt(key: String, scope: String = "root"): Int {
        val p = this[key] as? JsonPrimitive
            ?: throw ValidationException("Missing required integer '$scope.$key'.")
        if (p.isString) throw ValidationException("Field '$scope.$key' must be integer, not string.")
        return p.intOrNull ?: throw ValidationException("Field '$scope.$key' must be a valid 32-bit integer.")
    }

    private fun JsonObject.optionalInt(key: String): Int? {
        val raw = this[key] ?: return null
        if (raw is JsonNull) return null
        val p = raw as? JsonPrimitive ?: throw ValidationException("Field '$key' must be integer.")
        if (p.isString) throw ValidationException("Field '$key' must be integer, not string.")
        return p.intOrNull ?: throw ValidationException("Field '$key' must be a valid 32-bit integer.")
    }

    private fun JsonObject.optionalBoolean(key: String): Boolean? {
        val raw = this[key] ?: return null
        if (raw is JsonNull) return null
        val p = raw as? JsonPrimitive ?: throw ValidationException("Field '$key' must be boolean.")
        if (p.isString) throw ValidationException("Field '$key' must be boolean, not string.")
        return p.booleanOrNull ?: throw ValidationException("Field '$key' must be a boolean.")
    }

    private inline fun <reified T : Enum<T>> JsonObject.requireEnum(key: String, scope: String): T {
        val name = requireNonBlankString(key, scope)
        return runCatching { enumValueOf<T>(name) }
            .getOrElse { throw ValidationException("Invalid ${T::class.simpleName} '$name' in '$scope.$key'.") }
    }

    private inline fun <reified T : Enum<T>> JsonObject.optionalEnum(key: String, scope: String): T? {
        val name = optionalString(key, scope) ?: return null
        return runCatching { enumValueOf<T>(name) }
            .getOrElse { throw ValidationException("Invalid ${T::class.simpleName} '$name' in '$scope.$key'.") }
    }
}
