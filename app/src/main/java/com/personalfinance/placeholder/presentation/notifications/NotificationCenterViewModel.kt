package com.personalfinance.placeholder.presentation.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.NotificationReviewCandidate
import com.personalfinance.placeholder.domain.model.NotificationSourceConfig
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.repository.AccountRepository
import com.personalfinance.placeholder.domain.repository.CategoryRepository
import com.personalfinance.placeholder.domain.repository.CategoryRuleRepository
import com.personalfinance.placeholder.domain.repository.NotificationRepository
import com.personalfinance.placeholder.notification.NotificationSettingsStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NotificationCenterUiState(
    val isDetectionEnabled: Boolean = false,
    val isPermissionGranted: Boolean = false,
    val sources: List<NotificationSourceConfig> = emptyList(),
    val pendingCandidates: List<NotificationReviewCandidate> = emptyList(),
    val activeAccounts: List<Account> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val isLoading: Boolean = true,
    val snackbarMessage: String? = null
)

@HiltViewModel
class NotificationCenterViewModel @Inject constructor(
    private val notificationRepository: NotificationRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val categoryRuleRepository: CategoryRuleRepository,
    private val settingsStore: NotificationSettingsStore
) : ViewModel() {

    private val permissionGrantedFlow = MutableStateFlow(false)
    private val snackbarFlow = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            notificationRepository.ensureDefaultSourcesSeeded()
        }
    }

    private val configStateFlow = combine(
        settingsStore.isDetectionEnabled,
        permissionGrantedFlow,
        notificationRepository.observeSources(),
        notificationRepository.observePendingReviewCandidates()
    ) { enabled, granted, sources, candidates ->
        ConfigTuple(enabled, granted, sources, candidates)
    }

    val uiState: StateFlow<NotificationCenterUiState> = combine(
        configStateFlow,
        accountRepository.observeAccountBalances(includeArchived = false),
        categoryRepository.observeCategories(type = null, includeArchived = false),
        snackbarFlow
    ) { config, accountRows, categories, snackbar ->
        NotificationCenterUiState(
            isDetectionEnabled = config.enabled,
            isPermissionGranted = config.granted,
            sources = config.sources,
            pendingCandidates = config.candidates,
            activeAccounts = accountRows.map { it.account },
            incomeCategories = categories.filter { it.type == CategoryType.INCOME },
            expenseCategories = categories.filter { it.type == CategoryType.EXPENSE },
            isLoading = false,
            snackbarMessage = snackbar
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = NotificationCenterUiState()
    )

    fun refreshPermissionStatus(granted: Boolean) {
        permissionGrantedFlow.value = granted
    }

    fun setDetectionEnabled(enabled: Boolean) {
        settingsStore.setDetectionEnabled(enabled)
    }

    fun setSourceEnabled(packageName: String, enabled: Boolean) {
        viewModelScope.launch {
            val res = notificationRepository.setSourceEnabled(packageName, enabled)
            if (res is AppResult.Error) snackbarFlow.value = res.message
        }
    }

    fun setSourceDefaultAccount(packageName: String, accountId: String?) {
        viewModelScope.launch {
            val res = notificationRepository.setSourceDefaultAccount(packageName, accountId)
            if (res is AppResult.Error) snackbarFlow.value = res.message
        }
    }

    fun confirmCandidateAsIncomeOrExpense(
        candidate: NotificationReviewCandidate,
        type: TransactionType,
        amountRaw: String,
        accountId: String?,
        categoryId: String?,
        description: String,
        merchant: String,
        note: String,
        rememberRule: Boolean = false,
        onSuccess: () -> Unit
    ) {
        val amount = IdrFormatter.parseWholeRupiah(amountRaw)
        if (amount == null || amount <= 0L) {
            snackbarFlow.value = "Enter a valid positive IDR amount."
            return
        }
        if (accountId.isNullOrBlank()) {
            snackbarFlow.value = "Select an account."
            return
        }
        if (description.isBlank()) {
            snackbarFlow.value = "Description cannot be empty."
            return
        }

        viewModelScope.launch {
            val result = notificationRepository.confirmCandidateAsIncomeOrExpense(
                candidateId = candidate.id,
                type = type,
                amount = amount,
                accountId = accountId,
                categoryId = categoryId,
                description = description,
                merchant = merchant,
                occurredAt = candidate.extractedOccurredAt ?: candidate.notificationPostedAt,
                note = note
            )
            when (result) {
                is AppResult.Success -> {
                    val ruleKeyword = merchant.trim().ifEmpty { description.trim() }
                    if (rememberRule && categoryId != null && ruleKeyword.isNotEmpty()) {
                        categoryRuleRepository.upsertRuleFromCorrection(
                            merchantOrKeyword = ruleKeyword,
                            targetCategoryId = categoryId,
                            transactionType = type,
                            sourcePackage = candidate.sourcePackage
                        )
                    }
                    snackbarFlow.value = "Confirmed and saved to transactions."
                    onSuccess()
                }
                is AppResult.Error -> snackbarFlow.value = result.message
            }
        }
    }

    fun confirmCandidateAsTransfer(
        candidate: NotificationReviewCandidate,
        fromAccountId: String?,
        toAccountId: String?,
        amountRaw: String,
        feeRaw: String,
        feeCategoryId: String?,
        description: String,
        note: String,
        onSuccess: () -> Unit
    ) {
        val amount = IdrFormatter.parseWholeRupiah(amountRaw)
        if (amount == null || amount <= 0L) {
            snackbarFlow.value = "Enter a valid positive transfer amount."
            return
        }
        val fee = if (feeRaw.isBlank()) 0L else IdrFormatter.parseWholeRupiah(feeRaw)
        if (fee == null || fee < 0L) {
            snackbarFlow.value = "Enter a valid non-negative transfer fee."
            return
        }
        if (fromAccountId.isNullOrBlank() || toAccountId.isNullOrBlank()) {
            snackbarFlow.value = "Select both source and destination accounts."
            return
        }
        if (fromAccountId == toAccountId) {
            snackbarFlow.value = "Source and destination accounts must be different."
            return
        }

        viewModelScope.launch {
            val result = notificationRepository.confirmCandidateAsTransfer(
                candidateId = candidate.id,
                fromAccountId = fromAccountId,
                toAccountId = toAccountId,
                amount = amount,
                feeAmount = fee,
                feeCategoryId = if (fee > 0L) feeCategoryId else null,
                description = description,
                occurredAt = candidate.extractedOccurredAt ?: candidate.notificationPostedAt,
                note = note
            )
            when (result) {
                is AppResult.Success -> {
                    snackbarFlow.value = "Confirmed as internal transfer."
                    onSuccess()
                }
                is AppResult.Error -> snackbarFlow.value = result.message
            }
        }
    }

    fun ignoreCandidate(candidateId: String) {
        viewModelScope.launch {
            when (val res = notificationRepository.ignoreCandidate(candidateId)) {
                is AppResult.Success -> snackbarFlow.value = "Notification candidate ignored."
                is AppResult.Error -> snackbarFlow.value = res.message
            }
        }
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    private data class ConfigTuple(
        val enabled: Boolean,
        val granted: Boolean,
        val sources: List<NotificationSourceConfig>,
        val candidates: List<NotificationReviewCandidate>
    )
}

