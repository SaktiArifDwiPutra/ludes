package com.personalfinance.placeholder.presentation.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.Account
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.ReviewStatus
import com.personalfinance.placeholder.domain.model.Transaction
import com.personalfinance.placeholder.domain.model.TransactionFilter
import com.personalfinance.placeholder.domain.model.TransactionSource
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.model.TransferDirection
import com.personalfinance.placeholder.domain.repository.AccountRepository
import com.personalfinance.placeholder.domain.repository.CategoryRepository
import com.personalfinance.placeholder.domain.repository.CategoryRuleRepository
import com.personalfinance.placeholder.domain.repository.TransactionRepository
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
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

enum class DateRangePreset(val label: String) {
    ALL("All dates"),
    TODAY("Today"),
    LAST_7_DAYS("Last 7 days"),
    THIS_MONTH("This month")
}

data class TransactionItemUi(
    val transaction: Transaction,
    val accountName: String,
    val categoryName: String?,
    val categoryColorHex: Long?
)

data class TransactionDayGroup(
    val date: LocalDate,
    val formattedDate: String,
    val items: List<TransactionItemUi>
)

data class TransferEditPayload(
    val transferGroupId: String,
    val fromAccountId: String,
    val toAccountId: String,
    val amount: Long,
    val feeAmount: Long,
    val feeCategoryId: String?,
    val description: String,
    val occurredAt: Long,
    val note: String?
)

data class LearnRulePromptState(
    val keyword: String,
    val targetCategoryId: String,
    val targetCategoryName: String,
    val transactionType: TransactionType,
    val sourcePackage: String?
)

data class TransactionsUiState(
    val dayGroups: List<TransactionDayGroup> = emptyList(),
    val totalMatchedCount: Int = 0,
    val filter: TransactionFilter = TransactionFilter(),
    val datePreset: DateRangePreset = DateRangePreset.ALL,
    val activeAccounts: List<Account> = emptyList(),
    val allAccounts: List<Account> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val allCategories: List<Category> = emptyList(),
    val isLoading: Boolean = true,
    val formErrorMessage: String? = null,
    val snackbarMessage: String? = null,
    val learnRulePrompt: LearnRulePromptState? = null
)

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val categoryRuleRepository: CategoryRuleRepository,
    private val clock: Clock,
    private val zoneId: ZoneId
) : ViewModel() {

    private val filterFlow = MutableStateFlow(TransactionFilter())
    private val datePresetFlow = MutableStateFlow(DateRangePreset.ALL)
    private val formErrorFlow = MutableStateFlow<String?>(null)
    private val snackbarFlow = MutableStateFlow<String?>(null)
    private val learnRulePromptFlow = MutableStateFlow<LearnRulePromptState?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val transactionsFlow = filterFlow.flatMapLatest { filter ->
        transactionRepository.observeFilteredTransactions(filter)
    }

    private val accountsFlow = accountRepository.observeAccountBalances(includeArchived = true)
    private val categoriesFlow = categoryRepository.observeCategories(type = null, includeArchived = true)

    private val referenceDataFlow = combine(
        accountsFlow,
        categoriesFlow,
        formErrorFlow,
        snackbarFlow,
        learnRulePromptFlow
    ) { accountRows, categories, formError, snackbar, learnPrompt ->
        ReferenceState(
            allAccounts = accountRows.map { it.account },
            allCategories = categories,
            formError = formError,
            snackbar = snackbar,
            learnRulePrompt = learnPrompt
        )
    }

    val uiState: StateFlow<TransactionsUiState> = combine(
        transactionsFlow,
        filterFlow,
        datePresetFlow,
        referenceDataFlow
    ) { transactions, filter, datePreset, ref ->
        val accountMap = ref.allAccounts.associateBy { it.id }
        val categoryMap = ref.allCategories.associateBy { it.id }

        val uiItems = transactions.map { tx ->
            val category = tx.categoryId?.let { categoryMap[it] }
            TransactionItemUi(
                transaction = tx,
                accountName = accountMap[tx.accountId]?.name ?: "Unknown account",
                categoryName = category?.name,
                categoryColorHex = category?.colorHex
            )
        }

        val grouped = uiItems
            .groupBy { item ->
                Instant.ofEpochMilli(item.transaction.occurredAt).atZone(zoneId).toLocalDate()
            }
            .entries
            .sortedByDescending { it.key }
            .map { (date, items) ->
                TransactionDayGroup(
                    date = date,
                    formattedDate = DateFormatter.formatDate(date),
                    items = items
                )
            }

        TransactionsUiState(
            dayGroups = grouped,
            totalMatchedCount = transactions.size,
            filter = filter,
            datePreset = datePreset,
            activeAccounts = ref.allAccounts.filter { !it.isArchived },
            allAccounts = ref.allAccounts,
            incomeCategories = ref.allCategories.filter { !it.isArchived && it.type == CategoryType.INCOME },
            expenseCategories = ref.allCategories.filter { !it.isArchived && it.type == CategoryType.EXPENSE },
            allCategories = ref.allCategories,
            isLoading = false,
            formErrorMessage = ref.formError,
            snackbarMessage = ref.snackbar,
            learnRulePrompt = ref.learnRulePrompt
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = TransactionsUiState()
    )

    fun updateSearchQuery(query: String) {
        filterFlow.value = filterFlow.value.copy(searchQuery = query)
    }

    fun selectTypeFilter(type: TransactionType?) {
        filterFlow.value = filterFlow.value.copy(type = type)
    }

    fun selectAccountFilter(accountId: String?) {
        filterFlow.value = filterFlow.value.copy(accountId = accountId)
    }

    fun selectCategoryFilter(categoryId: String?) {
        filterFlow.value = filterFlow.value.copy(categoryId = categoryId)
    }

    fun selectSourceFilter(source: TransactionSource?) {
        filterFlow.value = filterFlow.value.copy(source = source)
    }

    fun toggleNeedsReviewFilter(onlyNeedsReview: Boolean) {
        filterFlow.value = filterFlow.value.copy(onlyNeedsReview = onlyNeedsReview)
    }

    fun selectDatePreset(preset: DateRangePreset) {
        datePresetFlow.value = preset
        val today = Instant.ofEpochMilli(clock.millis()).atZone(zoneId).toLocalDate()
        val (startMillis, endMillis) = when (preset) {
            DateRangePreset.ALL -> null to null
            DateRangePreset.TODAY -> {
                val start = today.atStartOfDay(zoneId).toInstant().toEpochMilli()
                val end = today.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
                start to end
            }
            DateRangePreset.LAST_7_DAYS -> {
                val start = today.minusDays(6).atStartOfDay(zoneId).toInstant().toEpochMilli()
                val end = today.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
                start to end
            }
            DateRangePreset.THIS_MONTH -> {
                val month = YearMonth.from(today)
                val start = month.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
                val end = month.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
                start to end
            }
        }
        filterFlow.value = filterFlow.value.copy(
            startEpochMillis = startMillis,
            endEpochMillis = endMillis
        )
    }

    fun clearAllFilters() {
        datePresetFlow.value = DateRangePreset.ALL
        filterFlow.value = TransactionFilter()
    }

    fun clearFormError() {
        formErrorFlow.value = null
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    fun saveIncomeOrExpense(
        editingId: String?,
        type: TransactionType,
        amountRaw: String,
        accountId: String?,
        categoryId: String?,
        description: String,
        merchant: String,
        occurredAt: Long,
        note: String,
        onSuccess: () -> Unit
    ) {
        val amount = IdrFormatter.parseWholeRupiah(amountRaw)
        if (amount == null || amount <= 0L) {
            formErrorFlow.value = "Enter a valid positive amount in IDR."
            return
        }
        if (accountId.isNullOrBlank()) {
            formErrorFlow.value = "Please select an account."
            return
        }
        if (description.isBlank()) {
            formErrorFlow.value = "Please enter a description."
            return
        }

        viewModelScope.launch {
            val previousTx = editingId?.let { transactionRepository.getTransactionById(it) }
            val result = if (editingId == null) {
                transactionRepository.createIncomeOrExpense(
                    type = type,
                    amount = amount,
                    accountId = accountId,
                    categoryId = categoryId,
                    description = description,
                    merchant = merchant,
                    occurredAt = occurredAt,
                    note = note
                )
            } else {
                transactionRepository.updateIncomeOrExpense(
                    id = editingId,
                    type = type,
                    amount = amount,
                    accountId = accountId,
                    categoryId = categoryId,
                    description = description,
                    merchant = merchant,
                    occurredAt = occurredAt,
                    note = note
                )
            }

            when (result) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    if (previousTx != null && previousTx.categoryId != categoryId && categoryId != null) {
                        val keyword = merchant.trim().ifEmpty { description.trim() }
                        val catName = uiState.value.allCategories
                            .firstOrNull { it.id == categoryId }?.name ?: "Selected category"
                        if (keyword.isNotEmpty()) {
                            learnRulePromptFlow.value = LearnRulePromptState(
                                keyword = keyword,
                                targetCategoryId = categoryId,
                                targetCategoryName = catName,
                                transactionType = type,
                                sourcePackage = previousTx.sourcePackage
                            )
                        }
                    }
                    onSuccess()
                }
                is AppResult.Error -> {
                    formErrorFlow.value = result.message
                }
            }
        }
    }

    fun saveTransfer(
        editingTransferGroupId: String?,
        fromAccountId: String?,
        toAccountId: String?,
        amountRaw: String,
        feeRaw: String,
        feeCategoryId: String?,
        description: String,
        occurredAt: Long,
        note: String,
        onSuccess: () -> Unit
    ) {
        val amount = IdrFormatter.parseWholeRupiah(amountRaw)
        if (amount == null || amount <= 0L) {
            formErrorFlow.value = "Enter a valid positive transfer amount."
            return
        }
        val fee = if (feeRaw.isBlank()) 0L else IdrFormatter.parseWholeRupiah(feeRaw)
        if (fee == null || fee < 0L) {
            formErrorFlow.value = "Enter a valid non-negative transfer fee."
            return
        }
        if (fromAccountId.isNullOrBlank() || toAccountId.isNullOrBlank()) {
            formErrorFlow.value = "Select both source and destination accounts."
            return
        }
        if (fromAccountId == toAccountId) {
            formErrorFlow.value = "Source and destination accounts must be different."
            return
        }

        viewModelScope.launch {
            val result = if (editingTransferGroupId == null) {
                when (
                    val createResult = transactionRepository.createTransfer(
                        fromAccountId = fromAccountId,
                        toAccountId = toAccountId,
                        amount = amount,
                        feeAmount = fee,
                        feeCategoryId = if (fee > 0L) feeCategoryId else null,
                        description = description,
                        occurredAt = occurredAt,
                        note = note
                    )
                ) {
                    is AppResult.Success -> AppResult.Success(Unit)
                    is AppResult.Error -> createResult
                }
            } else {
                transactionRepository.updateTransfer(
                    transferGroupId = editingTransferGroupId,
                    fromAccountId = fromAccountId,
                    toAccountId = toAccountId,
                    amount = amount,
                    feeAmount = fee,
                    feeCategoryId = if (fee > 0L) feeCategoryId else null,
                    description = description,
                    occurredAt = occurredAt,
                    note = note
                )
            }

            when (result) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    onSuccess()
                }
                is AppResult.Error -> {
                    formErrorFlow.value = result.message
                }
            }
        }
    }

    fun loadTransferForEdit(transferGroupId: String, onLoaded: (TransferEditPayload) -> Unit) {
        viewModelScope.launch {
            val groupRows = transactionRepository.getTransactionsByTransferGroup(transferGroupId)
            val outgoing = groupRows.firstOrNull {
                it.type == TransactionType.TRANSFER && it.transferDirection == TransferDirection.OUTGOING
            }
            val incoming = groupRows.firstOrNull {
                it.type == TransactionType.TRANSFER && it.transferDirection == TransferDirection.INCOMING
            }
            if (outgoing == null || incoming == null) {
                snackbarFlow.value = "Linked transfer pair could not be loaded."
                return@launch
            }
            val feeRow = groupRows.firstOrNull { it.type == TransactionType.EXPENSE }
            onLoaded(
                TransferEditPayload(
                    transferGroupId = transferGroupId,
                    fromAccountId = outgoing.accountId,
                    toAccountId = incoming.accountId,
                    amount = outgoing.amount,
                    feeAmount = feeRow?.amount ?: 0L,
                    feeCategoryId = feeRow?.categoryId,
                    description = outgoing.description,
                    occurredAt = outgoing.occurredAt,
                    note = outgoing.note
                )
            )
        }
    }

    fun toggleReviewStatus(transaction: Transaction) {
        val nextStatus = if (transaction.reviewStatus == ReviewStatus.NEEDS_REVIEW) {
            ReviewStatus.VERIFIED
        } else {
            ReviewStatus.NEEDS_REVIEW
        }
        viewModelScope.launch {
            val result = transactionRepository.setReviewStatus(transaction.id, nextStatus)
            if (result is AppResult.Error) {
                snackbarFlow.value = result.message
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            when (val result = transactionRepository.deleteTransaction(transactionId)) {
                is AppResult.Success -> snackbarFlow.value = "Transaction deleted."
                is AppResult.Error -> snackbarFlow.value = result.message
            }
        }
    }

    fun dismissLearnRulePrompt() {
        learnRulePromptFlow.value = null
    }

    fun confirmLearnRuleFromCorrection(pattern: String) {
        val prompt = learnRulePromptFlow.value ?: return
        viewModelScope.launch {
            when (
                val res = categoryRuleRepository.upsertRuleFromCorrection(
                    merchantOrKeyword = pattern,
                    targetCategoryId = prompt.targetCategoryId,
                    transactionType = prompt.transactionType,
                    sourcePackage = prompt.sourcePackage
                )
            ) {
                is AppResult.Success -> {
                    learnRulePromptFlow.value = null
                    snackbarFlow.value = "Saved future rule for \"${res.data.pattern}\"."
                }
                is AppResult.Error -> {
                    snackbarFlow.value = res.message
                }
            }
        }
    }

    private data class ReferenceState(
        val allAccounts: List<Account>,
        val allCategories: List<Category>,
        val formError: String?,
        val snackbar: String?,
        val learnRulePrompt: LearnRulePromptState?
    )
}

