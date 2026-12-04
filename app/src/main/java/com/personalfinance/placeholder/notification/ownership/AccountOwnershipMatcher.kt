package com.personalfinance.placeholder.notification.ownership

import com.personalfinance.placeholder.domain.model.AccountOwnershipIdentifier
import com.personalfinance.placeholder.domain.model.OwnershipConfidence
import com.personalfinance.placeholder.domain.model.OwnershipMatchResult
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure-Kotlin matcher that compares extracted destination details from a notification
 * against the user's locally registered [AccountOwnershipIdentifier] records.
 *
 * Rules:
 * - Never classifies a transfer as internal ([OwnershipConfidence.HIGH]) based solely on
 *   institution name, owner name, ambiguous/multiple matches, or unverified identifiers.
 */
@Singleton
class AccountOwnershipMatcher @Inject constructor() {

    fun match(
        destinationInstitution: String?,
        destinationIdentifier: String?,
        recipientName: String?,
        ownedIdentifiers: List<AccountOwnershipIdentifier>,
        excludeAccountId: String? = null
    ): OwnershipMatchResult {
        val candidates = ownedIdentifiers.filter { it.accountId != excludeAccountId }
        val normalizedDestId = normalizeIdentifier(destinationIdentifier)
        val normalizedRecipient = normalizeName(recipientName)
        val normalizedDestInst = normalizeInstitution(destinationInstitution)

        if (normalizedDestId == null && normalizedRecipient == null) {
            return OwnershipMatchResult(
                confidence = OwnershipConfidence.LOW,
                reason = if (normalizedDestInst != null) {
                    "Institution name ($destinationInstitution) alone is insufficient to establish ownership."
                } else {
                    "Missing destination account identifier and recipient details."
                }
            )
        }

        val institutionCompatible = candidates.filter { record ->
            normalizedDestInst == null || normalizeInstitution(record.institutionName) == normalizedDestInst
        }

        if (normalizedDestId != null) {
            val isMaskedInput = destinationIdentifier?.contains('*') == true

            // 1. Exact full identifier match (non-masked input vs full registered identifier)
            if (!isMaskedInput) {
                val exactFullMatches = institutionCompatible.filter { record ->
                    val regFull = normalizeDigitsOrText(record.accountIdentifier)
                    regFull != null && regFull == normalizedDestId
                }
                if (exactFullMatches.isNotEmpty()) {
                    return evaluateIdentifierMatches(
                        matches = exactFullMatches,
                        exactReliableMatch = true
                    )
                }
            }

            // 2. Exact registered masked identifier match (when notification uses masked format)
            val exactMaskedMatches = institutionCompatible.filter { record ->
                val regMasked = normalizeMaskedPattern(record.maskedIdentifier)
                val inputMasked = normalizeMaskedPattern(destinationIdentifier)
                regMasked != null && inputMasked != null && regMasked == inputMasked &&
                    normalizedDestInst != null
            }
            if (exactMaskedMatches.isNotEmpty()) {
                return evaluateIdentifierMatches(
                    matches = exactMaskedMatches,
                    exactReliableMatch = true
                )
            }

            // 3. Partial / masked suffix match against a full account identifier -> at most MEDIUM
            val partialMatches = institutionCompatible.filter { record ->
                matchesMaskedOrSuffix(
                    inputRaw = destinationIdentifier.orEmpty(),
                    registeredFull = record.accountIdentifier,
                    registeredMasked = record.maskedIdentifier
                )
            }
            if (partialMatches.isNotEmpty()) {
                return OwnershipMatchResult(
                    confidence = OwnershipConfidence.MEDIUM,
                    matchedAccountId = if (partialMatches.distinctBy { it.accountId }.size == 1) {
                        partialMatches.first().accountId
                    } else {
                        null
                    },
                    matchedIdentifierId = if (partialMatches.size == 1) partialMatches.first().id else null,
                    reason = if (partialMatches.distinctBy { it.accountId }.size > 1) {
                        "Multiple owned accounts partially match this identifier; confirmation required."
                    } else {
                        "Partial or masked identifier match; confirm whether this account is yours."
                    }
                )
            }

            // Destination identifier was present, but matched none of the user's accounts
            return OwnershipMatchResult(
                confidence = OwnershipConfidence.LOW,
                reason = if (institutionCompatible.isNotEmpty() && destinationInstitution != null) {
                    "Destination identifier does not match your registered $destinationInstitution account."
                } else {
                    "Destination identifier does not match any registered account."
                }
            )
        }

        // 4. Owner name match only (no destination identifier available) -> always MEDIUM
        if (normalizedRecipient != null) {
            val nameMatches = institutionCompatible.filter { record ->
                val regOwner = normalizeName(record.ownerName)
                regOwner != null && regOwner == normalizedRecipient
            }
            if (nameMatches.isNotEmpty()) {
                val distinctAccounts = nameMatches.distinctBy { it.accountId }
                return OwnershipMatchResult(
                    confidence = OwnershipConfidence.MEDIUM,
                    matchedAccountId = if (distinctAccounts.size == 1) distinctAccounts.first().accountId else null,
                    matchedIdentifierId = if (nameMatches.size == 1) nameMatches.first().id else null,
                    reason = "Recipient name matches an owned account, but no account identifier was provided."
                )
            }
        }

        return OwnershipMatchResult(
            confidence = OwnershipConfidence.LOW,
            reason = "Insufficient information to establish destination ownership."
        )
    }

    private fun evaluateIdentifierMatches(
        matches: List<AccountOwnershipIdentifier>,
        exactReliableMatch: Boolean
    ): OwnershipMatchResult {
        val distinctAccounts = matches.distinctBy { it.accountId }
        if (distinctAccounts.size > 1) {
            return OwnershipMatchResult(
                confidence = OwnershipConfidence.MEDIUM,
                matchedAccountId = null,
                matchedIdentifierId = null,
                reason = "Multiple owned accounts match this identifier; manual confirmation required."
            )
        }

        val verifiedMatch = matches.firstOrNull { it.isVerified }
        return if (verifiedMatch != null && exactReliableMatch) {
            OwnershipMatchResult(
                confidence = OwnershipConfidence.HIGH,
                matchedAccountId = verifiedMatch.accountId,
                matchedIdentifierId = verifiedMatch.id,
                reason = "Exact match with user-verified account identifier."
            )
        } else {
            val candidate = matches.first()
            OwnershipMatchResult(
                confidence = OwnershipConfidence.MEDIUM,
                matchedAccountId = candidate.accountId,
                matchedIdentifierId = candidate.id,
                reason = "Matched an unverified account identifier; explicit user verification required."
            )
        }
    }

    private fun matchesMaskedOrSuffix(
        inputRaw: String,
        registeredFull: String?,
        registeredMasked: String?
    ): Boolean {
        val inputSuffix = extractTrailingDigits(inputRaw) ?: return false
        if (inputSuffix.length < 4) return false

        val fullDigits = registeredFull?.filter { it.isDigit() }
        if (fullDigits != null && fullDigits.endsWith(inputSuffix)) {
            val inputPrefix = extractLeadingDigits(inputRaw)
            return inputPrefix == null || fullDigits.startsWith(inputPrefix)
        }

        val maskedSuffix = registeredMasked?.let { extractTrailingDigits(it) }
        return maskedSuffix != null && maskedSuffix == inputSuffix
    }

    private fun extractTrailingDigits(raw: String): String? {
        val trimmed = raw.trim()
        val match = Regex("""([0-9]{4,})$""").find(trimmed)
        return match?.groupValues?.getOrNull(1)
    }

    private fun extractLeadingDigits(raw: String): String? {
        val trimmed = raw.trim()
        if (!trimmed.contains('*')) return null
        val match = Regex("""^([0-9]{2,})\*""").find(trimmed)
        return match?.groupValues?.getOrNull(1)
    }

    private fun normalizeIdentifier(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return if (trimmed.contains('*')) {
            normalizeMaskedPattern(trimmed)
        } else {
            normalizeDigitsOrText(trimmed)
        }
    }

    private fun normalizeDigitsOrText(raw: String?): String? {
        val cleaned = raw?.trim()?.replace(Regex("""[\s\-_.]"""), "")?.lowercase()
        return cleaned?.takeIf { it.isNotEmpty() }
    }

    private fun normalizeMaskedPattern(raw: String?): String? {
        val cleaned = raw?.trim()?.replace(Regex("""[\s\-]"""), "")?.replace(Regex("""\*+"""), "*")?.lowercase()
        return cleaned?.takeIf { it.contains('*') && it.any { ch -> ch.isDigit() } }
    }

    private fun normalizeName(raw: String?): String? =
        raw?.trim()?.replace(Regex("""\s+"""), " ")?.lowercase()?.takeIf { it.isNotEmpty() }

    private fun normalizeInstitution(raw: String?): String? {
        val lower = raw?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        return when {
            lower.contains("bca") -> "bca"
            lower.contains("seabank") || lower.contains("sea bank") -> "seabank"
            lower.contains("gopay") || lower.contains("gojek") -> "gopay"
            lower.contains("dana") -> "dana"
            lower.contains("ovo") -> "ovo"
            lower.contains("shopeepay") -> "shopeepay"
            lower.contains("mandiri") || lower.contains("livin") -> "mandiri"
            lower.contains("bri") -> "bri"
            lower.contains("bni") -> "bni"
            else -> lower
        }
    }
}

