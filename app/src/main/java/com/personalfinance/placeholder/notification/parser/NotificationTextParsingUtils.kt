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
        """(?:ref|no\.?\s*ref|id\s*transaksi|trx\s*id|referensi)[:#\s-]*([A-Z0-9-]{4,32})""",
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

    private val failedKeywords = listOf(
        "gagal", "failed", "ditolak", "declined", "dibatalkan", "cancelled", "canceled",
        "tidak berhasil", "unsuccessful", "expired", "kadaluarsa", "kedaluwarsa", "timeout"
    )

    private val pendingKeywords = listOf(
        "sedang diproses", "menunggu", "pending", "in progress", "processing", "diproses",
        "awaiting payment", "menunggu pembayaran"
    )

    private val promoKeywords = listOf(
        "promo", "diskon", "discount", "voucher", "kupon", "penawaran", "spesial untukmu",
        "bonus menanti", "gratis ongkir", "reward", "dapatkan cashback", "cashback hingga",
        "cashback s.d", "cashback up to"
    )

    private val promoOfferSignalKeywords = listOf(
        "%", "hingga", "s.d", "up to", "klaim", "claim", "penawaran", "spesial untukmu",
        "bonus menanti", "voucher", "kupon", "promo"
    )

    private val settledCreditKeywords = listOf(
        "masuk", "diterima", "telah dikreditkan", "berhasil dikreditkan", "dikembalikan",
        "added to", "credited", "received", "refund berhasil", "pengembalian dana berhasil"
    )

    private val balanceKeywords = listOf(
        "saldo anda", "info saldo", "cek saldo", "sisa saldo", "current balance", "balance inquiry",
        "saldo saat ini", "saldo akhir", "saldo tersedia", "available balance"
    )

    private val transactionActionKeywords = listOf(
        "transfer", "pembayaran", "bayar", "berhasil", "sukses", "spent", "paid", "purchase",
        "debit", "debited", "charged", "top up", "top-up", "isi saldo", "dana masuk", "uang masuk",
        "diterima", "terkirim", "received", "refund", "pengembalian dana", "biaya admin", "admin fee"
    )

    private val refundOrCashbackKeywords = listOf(
        "refund", "pengembalian dana", "dana dikembalikan", "cashback masuk", "cashback diterima",
        "menerima cashback"
    )

    private val adminFeeKeywords = listOf(
        "biaya admin", "biaya administrasi", "admin fee", "biaya layanan", "service fee",
        "biaya transfer", "biaya bulanan", "monthly fee"
    )

    fun containsSensitiveAuthContent(combinedLower: String): Boolean =
        sensitiveAuthKeywords.any { keyword ->
            Regex("""\b${Regex.escape(keyword)}\b""").containsMatchIn(combinedLower)
        }

    fun isRefundOrCashbackCredit(combinedLower: String): Boolean {
        if (promoOfferSignalKeywords.any { combinedLower.contains(it) }) return false
        if (refundOrCashbackKeywords.any { combinedLower.contains(it) }) return true
        return combinedLower.contains("cashback") &&
            settledCreditKeywords.any { combinedLower.contains(it) }
    }

    fun isAdminFeeDebit(combinedLower: String): Boolean =
        adminFeeKeywords.any { combinedLower.contains(it) }

    fun classifyNonSuccessOrNull(combinedLower: String): NotificationClassification? {
        val isPromoText = !isRefundOrCashbackCredit(combinedLower) && (
            promoKeywords.any { combinedLower.contains(it) } ||
                (combinedLower.contains("cashback") && !settledCreditKeywords.any { combinedLower.contains(it) })
            )
        return when {
            containsSensitiveAuthContent(combinedLower) -> NotificationClassification.UNKNOWN
            failedKeywords.any { combinedLower.contains(it) } -> NotificationClassification.FAILED
            pendingKeywords.any { combinedLower.contains(it) } -> NotificationClassification.PENDING
            isPromoText -> NotificationClassification.PROMOTION
            balanceKeywords.any { combinedLower.contains(it) } &&
                transactionActionKeywords.none { combinedLower.contains(it) } -> NotificationClassification.BALANCE
            else -> null
        }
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

