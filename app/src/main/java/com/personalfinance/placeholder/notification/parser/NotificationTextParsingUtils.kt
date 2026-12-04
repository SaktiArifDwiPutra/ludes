package com.personalfinance.placeholder.notification.parser

import com.personalfinance.placeholder.domain.model.NotificationClassification

internal object NotificationTextParsingUtils {

    private val currencyRegex = Regex(
        """(?:Rp|IDR)\s*([0-9]{1,3}(?:[.,][0-9]{3})+|[0-9]+)(?:[.,]00)?\b""",
        RegexOption.IGNORE_CASE
    )

    private val contextualAmountRegex = Regex(
        """(?:spent|paid|purchase|debited|debit|charged|bayar|pembayaran|sebesar|senilai|nominal|amount|total)\s+(?:(?:Rp|IDR)\s*)?([0-9]{1,3}(?:\.[0-9]{3})+|[0-9]{4,15})(?:,00)?\b""",
        RegexOption.IGNORE_CASE
    )

    private val groupedIdrAmountRegex = Regex(
        """\b([1-9][0-9]{0,2}(?:\.[0-9]{3})+)(?:,00)?\b"""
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
        "gagal", "failed", "ditolak", "declined", "dibatalkan", "cancelled", "canceled", "tidak berhasil"
    )

    private val pendingKeywords = listOf(
        "sedang diproses", "menunggu", "pending", "in progress", "processing", "diproses"
    )

    private val promoKeywords = listOf(
        "promo", "cashback", "diskon", "discount", "voucher", "kupon", "penawaran", "spesial untukmu",
        "bonus menanti", "gratis ongkir", "reward"
    )

    private val balanceKeywords = listOf(
        "saldo anda", "info saldo", "cek saldo", "sisa saldo", "current balance", "balance inquiry",
        "saldo saat ini"
    )

    fun containsSensitiveAuthContent(combinedLower: String): Boolean =
        sensitiveAuthKeywords.any { keyword ->
            Regex("""\b${Regex.escape(keyword)}\b""").containsMatchIn(combinedLower)
        }

    fun classifyNonSuccessOrNull(combinedLower: String): NotificationClassification? {
        return when {
            containsSensitiveAuthContent(combinedLower) -> NotificationClassification.UNKNOWN
            failedKeywords.any { combinedLower.contains(it) } -> NotificationClassification.FAILED
            pendingKeywords.any { combinedLower.contains(it) } -> NotificationClassification.PENDING
            promoKeywords.any { combinedLower.contains(it) } -> NotificationClassification.PROMOTION
            balanceKeywords.any { combinedLower.contains(it) } &&
                !combinedLower.contains("transfer") &&
                !combinedLower.contains("pembayaran") &&
                !combinedLower.contains("berhasil") -> NotificationClassification.BALANCE
            else -> null
        }
    }

    /**
     * Parses IDR whole rupiah amounts as [Long] without floating-point conversion.
     * Supports currency-prefixed formats (`Rp 10.000`, `IDR 250.000`), contextual spending
     * phrasing (`Spent 10.000`), and dot-grouped IDR integers (`10.000`).
     */
    fun extractPositiveIdrAmount(text: String): Long? {
        if (containsSensitiveAuthContent(text.lowercase())) return null

        val match = currencyRegex.find(text)
            ?: contextualAmountRegex.find(text)
            ?: groupedIdrAmountRegex.find(text)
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

        val searchSlice = if (afterToIndex != null) lower.substring(afterToIndex) else lower
        for ((canonical, aliases) in knownInstitutions) {
            if (aliases.any { alias -> Regex("""\b${Regex.escape(alias)}\b""").containsMatchIn(searchSlice) }) {
                if (afterToIndex != null || !canonical.equals(excludeInstitution, ignoreCase = true)) {
                    return canonical
                }
            }
        }
        return null
    }

    fun extractCounterpartyOrMerchant(text: String): String? {
        val patterns = listOf(
            Regex("""(?:ke|to|di|at|merchant|penerima|dari|from)\s+([A-Za-z0-9][A-Za-z0-9 .,&'_-]{1,40}?)(?=\s+(?:sebesar|senilai|rp|idr|pada|ref|berhasil|sukses|\*|\d{4,}|$)|[.,;\n]|$)""", RegexOption.IGNORE_CASE)
        )
        for (pattern in patterns) {
            val candidate = pattern.find(text)?.groupValues?.getOrNull(1)?.trim()
            if (!candidate.isNullOrBlank()) {
                val cleaned = candidate
                    .removePrefix("rekening ")
                    .removePrefix("Rekening ")
                    .removePrefix("rek ")
                    .trim()
                if (cleaned.isNotEmpty() && !cleaned.all { it.isDigit() || it == '*' }) {
                    return cleaned
                }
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

