package com.personalfinance.placeholder.presentation.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.AccountOwnershipIdentifier
import com.personalfinance.placeholder.domain.model.AccountType
import com.personalfinance.placeholder.domain.model.AccountWithBalance
import com.personalfinance.placeholder.domain.model.BalanceMode
import com.personalfinance.placeholder.domain.repository.AccountRepository
import com.personalfinance.placeholder.domain.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

data class AccountsUiState(
    val accounts: List<AccountWithBalance> = emptyList(),
    val ownershipIdentifiersByAccount: Map<String, List<AccountOwnershipIdentifier>> = emptyMap(),
    val totalActiveBalance: Long = 0L,
    val activeAccountCount: Int = 0,
    val showArchived: Boolean = false,
    val isLoading: Boolean = true,
    val errorMessage: String? = null
)

@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val notificationRepository: NotificationRepository,
    private val clock: Clock
) : ViewModel() {

    private val showArchivedFlow = MutableStateFlow(false)
    private val errorMessageFlow = MutableStateFlow<String?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val accountsFlow = showArchivedFlow.flatMapLatest { includeArchived ->
        accountRepository.observeAccountBalances(includeArchived = includeArchived)
    }

    private val ownershipFlow = notificationRepository.observeOwnershipIdentifiers()

    val uiState: StateFlow<AccountsUiState> = combine(
        accountsFlow,
        ownershipFlow,
        showArchivedFlow,
        errorMessageFlow
    ) { accounts, ownerships, showArchived, error ->
        val activeAccounts = accounts.filter { !it.account.isArchived }
        AccountsUiState(
            accounts = accounts,
            ownershipIdentifiersByAccount = ownerships.groupBy { it.accountId },
            totalActiveBalance = activeAccounts.sumOf { it.displayBalance },
            activeAccountCount = activeAccounts.size,
            showArchived = showArchived,
            isLoading = false,
            errorMessage = error
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = AccountsUiState()
    )

    fun toggleShowArchived(show: Boolean) {
        showArchivedFlow.value = show
    }

    fun clearError() {
        errorMessageFlow.value = null
    }

    fun createAccount(
        name: String,
        type: AccountType,
        openingBalanceRaw: String,
        balanceMode: BalanceMode,
        onSuccess: () -> Unit
    ) {
        val parsedBalance = if (openingBalanceRaw.isBlank()) {
            0L
        } else {
            IdrFormatter.parseWholeRupiah(openingBalanceRaw)
        }
        if (parsedBalance == null) {
            errorMessageFlow.value = "Enter a valid non-negative whole rupiah amount."
            return
        }

        viewModelScope.launch {
            when (
                val result = accountRepository.createAccount(
                    name = name,
                    type = type,
                    openingBalance = parsedBalance,
                    openingBalanceDate = clock.millis(),
                    balanceMode = balanceMode
                )
            ) {
                is AppResult.Success -> {
                    errorMessageFlow.value = null
                    onSuccess()
                }
                is AppResult.Error -> {
                    errorMessageFlow.value = result.message
                }
            }
        }
    }

    fun updateAccount(
        id: String,
        name: String,
        type: AccountType,
        balanceMode: BalanceMode,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            when (val result = accountRepository.updateAccount(id, name, type, balanceMode)) {
                is AppResult.Success -> {
                    errorMessageFlow.value = null
                    onSuccess()
                }
                is AppResult.Error -> {
                    errorMessageFlow.value = result.message
                }
            }
        }
    }

    fun updateBalance(
        account: AccountWithBalance,
        targetBalanceRaw: String,
        note: String,
        onSuccess: () -> Unit
    ) {
        val parsedBalance = IdrFormatter.parseWholeRupiah(targetBalanceRaw)
        if (parsedBalance == null) {
            errorMessageFlow.value = "Enter a valid non-negative whole rupiah amount."
            return
        }

        viewModelScope.launch {
            val now = clock.millis()
            val result = when (account.account.balanceMode) {
                BalanceMode.MANUAL -> accountRepository.updateManualBalance(
                    accountId = account.account.id,
                    confirmedBalance = parsedBalance,
                    confirmedAt = now
                )
                BalanceMode.HYBRID -> accountRepository.recordBalanceAdjustment(
                    accountId = account.account.id,
                    targetBalance = parsedBalance,
                    note = note,
                    adjustedAt = now
                )
                BalanceMode.CALCULATED -> AppResult.Error(
                    "Calculated accounts derive balances from transactions. Switch to Hybrid or Manual to adjust directly."
                )
            }

            when (result) {
                is AppResult.Success -> {
                    errorMessageFlow.value = null
                    onSuccess()
                }
                is AppResult.Error -> {
                    errorMessageFlow.value = result.message
                }
            }
        }
    }

    fun setArchived(accountId: String, archived: Boolean) {
        viewModelScope.launch {
            val result = accountRepository.setAccountArchived(accountId, archived)
            if (result is AppResult.Error) {
                errorMessageFlow.value = result.message
            }
        }
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch {
            val result = accountRepository.deleteAccountIfUnused(accountId)
            if (result is AppResult.Error) {
                errorMessageFlow.value = result.message
            }
        }
    }

    fun saveOwnershipIdentifier(
        id: String?,
        accountId: String,
        institutionName: String,
        ownerName: String,
        accountIdentifier: String,
        maskedIdentifier: String,
        alias: String,
        isVerified: Boolean,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val res = notificationRepository.upsertOwnershipIdentifier(
                id = id,
                accountId = accountId,
                institutionName = institutionName,
                packageName = null,
                ownerName = ownerName,
                accountIdentifier = accountIdentifier,
                maskedIdentifier = maskedIdentifier,
                alias = alias,
                isVerified = isVerified
            )
            when (res) {
                is AppResult.Success -> {
                    errorMessageFlow.value = null
                    onSuccess()
                }
                is AppResult.Error -> errorMessageFlow.value = res.message
            }
        }
    }

    fun setOwnershipVerified(identifierId: String, verified: Boolean) {
        viewModelScope.launch {
            val res = notificationRepository.setOwnershipVerified(identifierId, verified)
            if (res is AppResult.Error) {
                errorMessageFlow.value = res.message
            }
        }
    }

    fun deleteOwnershipIdentifier(identifierId: String) {
        viewModelScope.launch {
            val res = notificationRepository.deleteOwnershipIdentifier(identifierId)
            if (res is AppResult.Error) {
                errorMessageFlow.value = res.message
            }
        }
    }
}

