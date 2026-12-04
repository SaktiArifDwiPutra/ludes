package com.personalfinance.placeholder.presentation.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.CategoryRule
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.NotificationSourceConfig
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.domain.repository.CategoryRepository
import com.personalfinance.placeholder.domain.repository.CategoryRuleRepository
import com.personalfinance.placeholder.domain.repository.NotificationRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CategoriesAndRulesUiState(
    val categories: List<Category> = emptyList(),
    val rules: List<CategoryRule> = emptyList(),
    val sources: List<NotificationSourceConfig> = emptyList(),
    val showArchivedCategories: Boolean = false,
    val isLoading: Boolean = true,
    val snackbarMessage: String? = null
)

@HiltViewModel
class CategoriesAndRulesViewModel @Inject constructor(
    private val categoryRepository: CategoryRepository,
    private val categoryRuleRepository: CategoryRuleRepository,
    private val notificationRepository: NotificationRepository
) : ViewModel() {

    private val showArchivedFlow = MutableStateFlow(false)
    private val snackbarFlow = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            categoryRepository.ensureDefaultCategoriesSeeded()
            categoryRuleRepository.ensureDefaultRulesSeeded()
            notificationRepository.ensureDefaultSourcesSeeded()
        }
    }

    val uiState: StateFlow<CategoriesAndRulesUiState> = combine(
        categoryRepository.observeCategories(type = null, includeArchived = true),
        categoryRuleRepository.observeRules(),
        notificationRepository.observeSources(),
        showArchivedFlow,
        snackbarFlow
    ) { allCategories, rules, sources, showArchived, snackbar ->
        val visibleCategories = if (showArchived) {
            allCategories
        } else {
            allCategories.filter { !it.isArchived }
        }
        CategoriesAndRulesUiState(
            categories = visibleCategories,
            rules = rules,
            sources = sources,
            showArchivedCategories = showArchived,
            isLoading = false,
            snackbarMessage = snackbar
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CategoriesAndRulesUiState()
    )

    fun toggleShowArchived(show: Boolean) {
        showArchivedFlow.value = show
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    fun saveCategory(
        editingId: String?,
        name: String,
        type: CategoryType,
        colorHex: Long,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val result = if (editingId == null) {
                categoryRepository.createCategory(
                    name = name,
                    type = type,
                    iconKey = "category",
                    colorHex = colorHex
                )
            } else {
                categoryRepository.updateCategory(
                    id = editingId,
                    name = name,
                    iconKey = "category",
                    colorHex = colorHex
                )
            }
            when (result) {
                is AppResult.Success -> onSuccess()
                is AppResult.Error -> snackbarFlow.value = result.message
            }
        }
    }

    fun setCategoryArchived(id: String, archived: Boolean) {
        viewModelScope.launch {
            val res = categoryRepository.setCategoryArchived(id, archived)
            if (res is AppResult.Error) snackbarFlow.value = res.message
        }
    }

    fun saveRule(
        editingId: String?,
        name: String,
        pattern: String,
        sourcePackage: String?,
        transactionType: TransactionType?,
        targetCategoryId: String?,
        priorityRaw: String,
        isEnabled: Boolean,
        onSuccess: () -> Unit
    ) {
        if (targetCategoryId.isNullOrBlank()) {
            snackbarFlow.value = "Select a target category."
            return
        }
        val priority = priorityRaw.toIntOrNull() ?: 100

        viewModelScope.launch {
            val result = categoryRuleRepository.createOrUpdateRule(
                id = editingId,
                name = name,
                pattern = pattern,
                sourcePackage = sourcePackage,
                transactionType = transactionType,
                targetCategoryId = targetCategoryId,
                priority = priority,
                isEnabled = isEnabled
            )
            when (result) {
                is AppResult.Success -> onSuccess()
                is AppResult.Error -> snackbarFlow.value = result.message
            }
        }
    }

    fun setRuleEnabled(id: String, enabled: Boolean) {
        viewModelScope.launch {
            val res = categoryRuleRepository.setRuleEnabled(id, enabled)
            if (res is AppResult.Error) snackbarFlow.value = res.message
        }
    }

    fun deleteRule(id: String) {
        viewModelScope.launch {
            val res = categoryRuleRepository.deleteRule(id)
            if (res is AppResult.Error) snackbarFlow.value = res.message
        }
    }
}

