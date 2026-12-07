package com.personalfinance.placeholder.notification.parser

import com.personalfinance.placeholder.domain.model.NotificationClassification

internal object NotificationTextParsingUtils {

    private val currencyRegex = Regex(
        """(?:Rp\.?|IDR)\s*([0-9]{1,3}(?:[.,][0-9]{3})+|[0-9]+)(?:[.,]00)?\b""",
        RegexOption.IGNORE_CASE
    )

    private val contextualAmountRegex = Regex(
        """(?:spent|paid|purchase|debited|debit|charged|bayar|pembayaran|sebesar|senilai|nominal|amount|total)\s+(?:(?:Rp\.?|IDR)\s*)?([0-9]{1,3}(?:\.[0-9]{3})+|[0-9]{4,15})(?:,00)?\b""",
        RegexOption.IGNORE_CASE
    )

    private val groupedIdrAmountRegex = Regex(
        """\b([1-9][0-9]{0,2}(?:\.[0-9]{3})+)(?:,00)?\b"""
    )

    private val trailingBalanceClauseRegex = Regex(
        """(?:saldo\s+(?:anda|saat\s+ini|akhir|tersedia)|sisa\s+saldo|(?:current|available)\s+balance)\b.*$""",
        RegexOption.IGNORE_CASE
    )

    private val parentheticalFeeClauseRegex = Regex(
        """\(\s*(?:biaya\s+)?admin(?:istrasi)?\s*[:\-]?[^)]*\)""",
        RegexOption.IGNORE_CASE
    )

    private val loyaltyPointRegex = Regex(
        """\b(?:ovo\s+points|gopay\s+coins|koin\s+shopee|shopee\s+coins|poin|points|coins)\b""",
        RegexOption.IGNORE_CASE
    )

    private val sensitiveAuthKeywords = listOf(
        "otp", "kode verifikasi", "verification code", "kode keamanan", "security code",
        "jangan berikan", "do not share", "pin", "password", "cvv"
    )

    private val referenceRegex = Regex(
        """\b(?:ref|no\.?\s*ref|id\s*transaksi|trx\s*id|referensi)[:#\s-]*([A-Z0-9-]{4,32})\b""",
        RegexOption.IGNORE_CASE
    )

    private val maskedOrAccountIdRegex = Regex(
        """(?:ke\s+(?:rek(?:ening)?|no\.?|akun)?|tujuan|rek\.?|rekening|to)\s*[:\-]?\s*(?:[A-Za-z]+\s+)?(\*{2,}[0-9]{2,6}|[0-9]{2,4}\*{2,}[0-9]{2,4}|[0-9]{6,18})""",
        RegexOption.IGNORE_CASE
    )

    private val standaloneMaskedRegex = Regex("""(\*{2,}[0-9]{2,6}|[0-9]{2,4}\*{2,}[0-9]{2,4})""")

    private val knownInstitutions = listOf(
        "SeaBank" to listOf("seabank", "sea bank"),
        "BCA" to listOf("bca", "mybca", "bca mobile"),
        "DANA" to listOf("dana"),
        "GoPay" to listOf("gopay", "gojek"),
        "OVO" to listOf("ovo"),
        "ShopeePay" to listOf("shopeepay", "shopee pay"),
        "Mandiri" to listOf("mandiri", "livin"),
        "BRI" to listOf("bri", "brimo"),
        "BNI" to listOf("bni", "wondr")
    )

    private val explicitFailureRegexes = compileWholeTermRegexes(
        listOf(
            "gagal", "failed", "ditolak", "declined", "dibatalkan", "cancelled", "canceled",
            "tidak berhasil", "belum berhasil", "unsuccessful", "kadaluarsa", "kedaluwarsa"
        )
    )

    private val contextualFailureRegexes = compileWholeTermRegexes(
        listOf("expired", "timeout")
    )

    private val strictPendingRegexes = compileWholeTermRegexes(
        listOf("sedang diproses", "menunggu", "in progress", "awaiting payment", "menunggu pembayaran")
    )

    private val ambiguousPendingRegexes = compileWholeTermRegexes(
        listOf("pending", "processing", "diproses")
    )

    private val completedTransactionRegexes = compileWholeTermRegexes(
        listOf(
            "berhasil", "sukses", "terkirim", "spent", "paid", "debited", "credited", "charged",
            "successful", "success", "dana masuk", "transfer masuk", "uang masuk",
            "telah dikreditkan", "berhasil dikreditkan", "pengembalian dana", "cr [dana masuk]"
        )
    )

    private val promoKeywordRegexes = compileWholeTermRegexes(
        listOf(
            "promo", "diskon", "discount", "voucher", "kupon", "penawaran", "spesial untukmu",
            "bonus menanti", "gratis ongkir", "reward", "dapatkan cashback", "cashback hingga",
            "cashback s.d", "cashback up to"
        )
    )

    private val promoOfferSignalKeywords = listOf(
        "%", "hingga", "s.d", "up to", "klaim", "claim", "penawaran", "spesial untukmu",
        "bonus menanti", "kupon", "gratis ongkir", "dapatkan"
    )

    private val promoOfferWordRegexes = compileWholeTermRegexes(
        listOf("promo", "voucher")
    )

    private val settledCreditRegexes = compileWholeTermRegexes(
        listOf(
            "masuk", "diterima", "telah dikreditkan", "berhasil dikreditkan", "dikembalikan",
            "added to", "credited", "received", "refund berhasil", "pengembalian dana berhasil"
        )
    )

    private val balanceRegexes = compileWholeTermRegexes(
        listOf(
            "saldo anda", "info saldo", "cek saldo", "sisa saldo", "current balance", "balance inquiry",
            "saldo saat ini", "saldo akhir", "saldo tersedia", "available balance"
        )
    )

    private val transactionActionRegexes = compileWholeTermRegexes(
        listOf(
            "transfer", "pembayaran", "bayar", "berhasil", "sukses", "spent", "paid", "purchase",
            "debit", "debited", "charged", "top up", "top-up", "isi saldo", "dana masuk", "uang masuk",
            "diterima", "terkirim", "received", "refund", "pengembalian dana", "biaya admin", "admin fee"
        )
    )

    private val refundOrCashbackRegexes = compileWholeTermRegexes(
        listOf(
            "refund", "pengembalian dana", "dana dikembalikan", "cashback masuk", "cashback diterima",
            "menerima cashback"
        )
    )

    private val adminFeeRegexes = compileWholeTermRegexes(
        listOf(
            "biaya admin", "biaya administrasi", "admin fee", "biaya layanan", "service fee",
            "biaya transfer", "biaya bulanan", "monthly fee"
        )
    )

    private val merchantClausePattern = Regex(
        """\b(?:at|di|kepada|ke|to|merchant|penerima)\s+[a-z0-9][a-z0-9 .,&'_-]{1,40}?(?=\s+(?:sebesar|senilai|seharga|rp\.?|idr|pada|melalui|via|menggunakan|untuk|dengan|telah|sudah|dikreditkan|didebit|debited|credited|ref|berhasil|sukses|successfully|success|\*|\d{4,}|$)|[.,;\n]|$)""",
        RegexOption.IGNORE_CASE
    )

    private fun compileWholeTermRegexes(terms: List<String>): List<Regex> =
        terms.map { term ->
            val escaped = Regex.escape(term)
            val prefix = if (term.firstOrNull()?.isLetterOrDigit() == true) """\b""" else ""
            val suffix = if (term.lastOrNull()?.isLetterOrDigit() == true) """\b""" else ""
            Regex("""$prefix$escaped$suffix""", RegexOption.IGNORE_CASE)
        }

    private fun stripMerchantClauses(combinedLower: String): String =
        combinedLower.replace(merchantClausePattern, " ").replace(Regex("""\s+"""), " ").trim()

    fun containsSensitiveAuthContent(combinedLower: String): Boolean =
        sensitiveAuthKeywords.any { keyword ->
            Regex("""\b${Regex.escape(keyword)}\b""").containsMatchIn(combinedLower)
        }

    fun isRefundOrCashbackCredit(combinedLower: String): Boolean {
        val contextLower = stripMerchantClauses(combinedLower)
        val hasHardOfferCue = promoOfferSignalKeywords.any { cue ->
            if (cue == "%") contextLower.contains("%")
            else Regex("""\b${Regex.escape(cue)}\b""").containsMatchIn(contextLower)
        } || promoOfferWordRegexes.any { it.containsMatchIn(contextLower) }
        if (hasHardOfferCue) return false

        if (refundOrCashbackRegexes.any { it.containsMatchIn(combinedLower) }) return true
        return Regex("""\bcashback\b""").containsMatchIn(combinedLower) &&
            settledCreditRegexes.any { it.containsMatchIn(combinedLower) }
    }

    fun isAdminFeeDebit(combinedLower: String): Boolean =
        adminFeeRegexes.any { it.containsMatchIn(combinedLower) }

    fun classifyNonSuccessOrNull(combinedLower: String): NotificationClassification? {
        if (containsSensitiveAuthContent(combinedLower)) {
            return NotificationClassification.UNKNOWN
        }

        if (explicitFailureRegexes.any { it.containsMatchIn(combinedLower) }) {
            return NotificationClassification.FAILED
        }

        val withoutMerchant = stripMerchantClauses(combinedLower)
        val hasCompletedSuccess = completedTransactionRegexes.any { it.containsMatchIn(combinedLower) }

        if (contextualFailureRegexes.any { it.containsMatchIn(withoutMerchant) } && !hasCompletedSuccess) {
            return NotificationClassification.FAILED
        }

        val isPendingStrict = strictPendingRegexes.any { it.containsMatchIn(withoutMerchant) }
        val isPendingAmbiguous = ambiguousPendingRegexes.any { it.containsMatchIn(withoutMerchant) }
        if (isPendingStrict || (isPendingAmbiguous && !hasCompletedSuccess)) {
            return NotificationClassification.PENDING
        }

        val hasHardOfferCue = promoOfferSignalKeywords.any { cue ->
            if (cue == "%") withoutMerchant.contains("%")
            else Regex("""\b${Regex.escape(cue)}\b""").containsMatchIn(withoutMerchant)
        }
        val hasPromoTermOutsideMerchant = promoKeywordRegexes.any { it.containsMatchIn(withoutMerchant) }
        val isUnsettledCashback = Regex("""\bcashback\b""").containsMatchIn(withoutMerchant) &&
            !settledCreditRegexes.any { it.containsMatchIn(combinedLower) }

        val isPromoText = !isRefundOrCashbackCredit(combinedLower) && (
            isUnsettledCashback ||
                (hasPromoTermOutsideMerchant && (!hasCompletedSuccess || hasHardOfferCue))
            )
        if (isPromoText) {
            return NotificationClassification.PROMOTION
        }

        if (balanceRegexes.any { it.containsMatchIn(combinedLower) } &&
            transactionActionRegexes.none { it.containsMatchIn(combinedLower) }
        ) {
            return NotificationClassification.BALANCE
        }

        return null
    }

    /**
     * Parses IDR whole rupiah amounts as [Long] without floating-point conversion.
     * Supports currency-prefixed formats (`Rp 10.000`, `Rp. 10.000`, `IDR 250.000`), contextual spending
     * phrasing (`Spent 10.000`), and dot-grouped IDR integers (`10.000`), while prioritizing primary
     * transaction text over trailing balance or parenthetical fee clauses.
     */
    fun extractPositiveIdrAmount(text: String): Long? {
        if (containsSensitiveAuthContent(text.lowercase())) return null

        val primaryText = text
            .replace(trailingBalanceClauseRegex, " ")
            .replace(parentheticalFeeClauseRegex, " ")
            .trim()
        val hasPrimaryLoyaltyPoints = loyaltyPointRegex.containsMatchIn(primaryText)

        extractAmountFromText(primaryText, allowNonCurrency = !hasPrimaryLoyaltyPoints)?.let { return it }
        return extractAmountFromText(text, allowNonCurrency = !loyaltyPointRegex.containsMatchIn(text))
    }

    private fun extractAmountFromText(text: String, allowNonCurrency: Boolean): Long? {
        if (text.isBlank()) return null
        val match = currencyRegex.find(text)
            ?: if (allowNonCurrency) {
                contextualAmountRegex.find(text) ?: groupedIdrAmountRegex.find(text)
            } else {
                null
            }
            ?: return null

        val rawDigits = match.groupValues[1]
            .replace(".", "")
            .replace(",", "")
        val value = rawDigits.toLongOrNull() ?: return null
        return value.takeIf { it > 0L }
    }

    fun extractReferenceNumber(text: String): String? =
        referenceRegex.find(text)?.groupValues?.getOrNull(1)?.trim()

    fun extractDestinationIdentifier(text: String): String? {
        val direct = maskedOrAccountIdRegex.find(text)?.groupValues?.getOrNull(1)?.trim()
        if (!direct.isNullOrEmpty()) return direct
        return standaloneMaskedRegex.find(text)?.groupValues?.getOrNull(1)?.trim()
    }

    fun extractDestinationInstitution(text: String, excludeInstitution: String? = null): String? {
        val lower = text.lowercase()
        val afterToIndex = listOf(" ke ", " to ", " tujuan ").mapNotNull { marker ->
            val idx = lower.indexOf(marker)
            if (idx >= 0) idx else null
        }.minOrNull()

        if (afterToIndex != null) {
            findInstitutionInSlice(lower.substring(afterToIndex), excludeInstitution = null)?.let { return it }
        }
        return findInstitutionInSlice(lower, excludeInstitution = excludeInstitution)
    }

    private fun findInstitutionInSlice(sliceLower: String, excludeInstitution: String?): String? {
        for ((canonical, aliases) in knownInstitutions) {
            if (!canonical.equals(excludeInstitution, ignoreCase = true) &&
                aliases.any { alias -> Regex("""\b${Regex.escape(alias)}\b""").containsMatchIn(sliceLower) }
            ) {
                return canonical
            }
        }
        return null
    }

    fun extractCounterpartyOrMerchant(text: String): String? {
        val pattern = Regex(
            """(?:kepada|ke|to|di|at|merchant|penerima|dari|from)\s+([A-Za-z0-9][A-Za-z0-9 .,&'_-]{1,40}?)(?=\s+(?:sebesar|senilai|seharga|rp\.?|idr|pada|melalui|via|menggunakan|untuk|dengan|telah|sudah|dikreditkan|didebit|debited|credited|ref|berhasil|sukses|successfully|success|\*|\d{4,}|$)|[.,;\n]|$)""",
            RegexOption.IGNORE_CASE
        )
        val ignoredPlaceholders = setOf(
            "rek", "rekening", "rekeningmu", "akun", "akunmu", "nomor", "no", "saldo", "account", "wallet"
        )
        for (match in pattern.findAll(text)) {
            val candidate = match.groupValues.getOrNull(1)?.trim() ?: continue
            val cleaned = candidate
                .removePrefix("rekening ")
                .removePrefix("Rekening ")
                .removePrefix("rek. ")
                .removePrefix("rek ")
                .trim()
            if (cleaned.isNotEmpty() &&
                !cleaned.all { it.isDigit() || it == '*' } &&
                cleaned.lowercase() !in ignoredPlaceholders
            ) {
                return cleaned
            }
        }
        return null
    }

    fun buildSafeSummary(title: String?, body: String?, fallback: String): String {
        val joined = listOfNotNull(
            title?.trim()?.takeIf { it.isNotEmpty() },
            body?.trim()?.takeIf { it.isNotEmpty() }
        ).joinToString(" — ")
        return (joined.ifEmpty { fallback }).replace(Regex("""\s+"""), " ").take(140)
    }
}

