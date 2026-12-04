package com.personalfinance.placeholder.domain.model

enum class AccountType {
    BANK,
    EWALLET,
    CASH,
    CUSTOM
}

enum class BalanceMode {
    MANUAL,
    CALCULATED,
    HYBRID
}

data class Account(
    val id: String,
    val name: String,
    val type: AccountType,
    val openingBalance: Long,
    val openingBalanceDate: Long,
    val currency: String = "IDR",
    val isArchived: Boolean = false,
    val balanceMode: BalanceMode = BalanceMode.CALCULATED,
    val manualBalance: Long? = null,
    val lastConfirmedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long
)

/**
 * Combines an [Account] with its computed ledger balance and effective display balance,
 * keeping calculated and manually confirmed values explicitly separated.
 */
data class AccountWithBalance(
    val account: Account,
    val computedBalance: Long
) {
    val displayBalance: Long
        get() = when (account.balanceMode) {
            BalanceMode.MANUAL -> account.manualBalance ?: account.openingBalance
            BalanceMode.CALCULATED,
            BalanceMode.HYBRID -> computedBalance
        }
}

data class BalanceAdjustment(
    val id: String,
    val accountId: String,
    val deltaAmount: Long,
    val note: String?,
    val adjustedAt: Long,
    val createdAt: Long
)

