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
import com.personalfinance.placeholder.notification.service.ListenerConnectionSnapshot
import com.personalfinance.placeholder.notification.service.NotificationListenerStateStore
import com.personalfinance.placeholder.notification.service.RebindAttemptResult
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ListenerUiStatus {
    ACCESS_NOT_GRANTED,
    ACCESS_GRANTED_DISCONNECTED,
    ACCESS_GRANTED_CONNECTED_DISABLED,
    ACTIVE_AND_CONNECTED
}

data class NotificationCenterUiState(
    val isDetectionEnabled: Boolean = false,
    val isPermissionGranted: Boolean = false,
    val isListenerConnected: Boolean = false,
    val listenerSnapshot: ListenerConnectionSnapshot = ListenerConnectionSnapshot(),
    val listenerUiStatus: ListenerUiStatus = ListenerUiStatus.ACCESS_NOT_GRANTED,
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
    private val settingsStore: NotificationSettingsStore,
    private val listenerStateStore: NotificationListenerStateStore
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
        listenerStateStore.state,
        notificationRepository.observeSources(),
        notificationRepository.observePendingReviewCandidates()
    ) { enabled, granted, listenerSnapshot, sources, candidates ->
        ConfigTuple(enabled, granted, listenerSnapshot, sources, candidates)
    }

    val uiState: StateFlow<NotificationCenterUiState> = combine(
        configStateFlow,
        accountRepository.observeAccountBalances(includeArchived = false),
        categoryRepository.observeCategories(type = null, includeArchived = false),
        snackbarFlow
    ) { config, accountRows, categories, snackbar ->
        val listenerStatus = when {
            !config.granted -> ListenerUiStatus.ACCESS_NOT_GRANTED
            !config.listenerSnapshot.isConnected -> ListenerUiStatus.ACCESS_GRANTED_DISCONNECTED
            !config.enabled -> ListenerUiStatus.ACCESS_GRANTED_CONNECTED_DISABLED
            else -> ListenerUiStatus.ACTIVE_AND_CONNECTED
        }
        NotificationCenterUiState(
            isDetectionEnabled = config.enabled,
            isPermissionGranted = config.granted,
            isListenerConnected = config.listenerSnapshot.isConnected,
            listenerSnapshot = config.listenerSnapshot,
            listenerUiStatus = listenerStatus,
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

    fun attemptRebind(
        silent: Boolean = false,
        action: (NotificationListenerStateStore) -> RebindAttemptResult
    ) {
        val result = action(listenerStateStore)
        if (!silent || result == RebindAttemptResult.REBIND_FAILED) {
            onRebindAttempted(result)
        }
    }

    fun onRebindAttempted(result: RebindAttemptResult) {
        snackbarFlow.value = when (result) {
            RebindAttemptResult.PERMISSION_NOT_GRANTED ->
                "Grant Android Notification Access in system settings first."
            RebindAttemptResult.ALREADY_CONNECTED ->
                "Notification listener is already connected."
            RebindAttemptResult.COOLDOWN_SKIPPED ->
                "Reconnect requested recently. Please wait a moment or toggle Notification Access in Android Settings."
            RebindAttemptResult.REBIND_REQUESTED ->
                "Requested Android to reconnect LUDES notification listener."
            RebindAttemptResult.REBIND_FAILED ->
                "Could not request automatic rebind. Please re-enable Notification Access in Android Settings."
        }
    }

    fun onSettingsLaunchFailed(fallbackMessage: String) {
        snackbarFlow.value = fallbackMessage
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
        val listenerSnapshot: ListenerConnectionSnapshot,
        val sources: List<NotificationSourceConfig>,
        val candidates: List<NotificationReviewCandidate>
    )
}

