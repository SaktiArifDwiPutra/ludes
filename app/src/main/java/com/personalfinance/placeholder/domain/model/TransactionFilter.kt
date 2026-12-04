package com.personalfinance.placeholder.domain.model

/**
 * Filter criteria for querying actual transactions.
 */
data class TransactionFilter(
    val searchQuery: String = "",
    val type: TransactionType? = null,
    val accountId: String? = null,
    val categoryId: String? = null,
    val source: TransactionSource? = null,
    val startEpochMillis: Long? = null,
    val endEpochMillis: Long? = null,
    val onlyNeedsReview: Boolean = false
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            type != null ||
            accountId != null ||
            categoryId != null ||
            source != null ||
            startEpochMillis != null ||
            endEpochMillis != null ||
            onlyNeedsReview
}

