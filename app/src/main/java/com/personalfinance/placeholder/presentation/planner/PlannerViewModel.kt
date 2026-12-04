package com.personalfinance.placeholder.presentation.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalfinance.placeholder.core.format.DateFormatter
import com.personalfinance.placeholder.core.format.IdrFormatter
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.FinancialPlan
import com.personalfinance.placeholder.domain.model.LivingBudgetSummary
import com.personalfinance.placeholder.domain.model.PlanStatus
import com.personalfinance.placeholder.domain.model.PlannedItem
import com.personalfinance.placeholder.domain.model.PlannedItemKind
import com.personalfinance.placeholder.domain.model.PlannedItemStatus
import com.personalfinance.placeholder.domain.model.PlannedPriority
import com.personalfinance.placeholder.domain.model.PlannerCalendarEntry
import com.personalfinance.placeholder.domain.model.PlannerProjectionSummary
import com.personalfinance.placeholder.domain.planner.PlannerProjectionCalculator
import com.personalfinance.placeholder.domain.repository.AccountRepository
import com.personalfinance.placeholder.domain.repository.CategoryRepository
import com.personalfinance.placeholder.domain.repository.PlannerRepository
import com.personalfinance.placeholder.domain.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject

enum class PlannerSectionTab(val label: String) {
    OVERVIEW("Overview"),
    ITEMS("Planned Items"),
    CALENDAR("Calendar")
}

data class PlannerItemUi(
    val item: PlannedItem,
    val categoryName: String?,
    val categoryColorHex: Long?,
    val isOverdue: Boolean
)

data class PlannerUiState(
    val isLoading: Boolean = true,
    val plans: List<FinancialPlan> = emptyList(),
    val selectedPlan: FinancialPlan? = null,
    val selectedSection: PlannerSectionTab = PlannerSectionTab.OVERVIEW,
    val includeActualOnCalendar: Boolean = true,
    val items: List<PlannerItemUi> = emptyList(),
    val projection: PlannerProjectionSummary = PlannerProjectionSummary(),
    val livingBudget: LivingBudgetSummary = LivingBudgetSummary(),
    val calendarEntries: List<PlannerCalendarEntry> = emptyList(),
    val currentNetWorthSuggestion: Long = 0L,
    val incomeCategories: List<Category> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val allCategoriesById: Map<String, Category> = emptyMap(),
    val formErrorMessage: String? = null,
    val snackbarMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class PlannerViewModel @Inject constructor(
    private val plannerRepository: PlannerRepository,
    transactionRepository: TransactionRepository,
    accountRepository: AccountRepository,
    categoryRepository: CategoryRepository,
    private val projectionCalculator: PlannerProjectionCalculator,
    private val clock: Clock,
    private val zoneId: ZoneId
) : ViewModel() {

    private val selectedPlanIdFlow = MutableStateFlow<String?>(null)
    private val selectedSectionFlow = MutableStateFlow(PlannerSectionTab.OVERVIEW)
    private val includeActualCalendarFlow = MutableStateFlow(true)
    private val formErrorFlow = MutableStateFlow<String?>(null)
    private val snackbarFlow = MutableStateFlow<String?>(null)

    private val plansFlow = plannerRepository.observePrimaryPlans()

    private val selectedPlanAndItemsFlow = combine(plansFlow, selectedPlanIdFlow) { plans, requestedId ->
        val selectedPlan = plans.firstOrNull { it.id == requestedId }
            ?: plans.firstOrNull { it.status == PlanStatus.ACTIVE }
            ?: plans.firstOrNull()
        plans to selectedPlan
    }.flatMapLatest { (plans, selectedPlan) ->
        if (selectedPlan == null) {
            flowOf(Triple(plans, null, emptyList<PlannedItem>()))
        } else {
            plannerRepository.observePlannedItems(selectedPlan.id).combine(flowOf(selectedPlan)) { items, plan ->
                Triple(plans, plan, items)
            }
        }
    }

    private val uiControlsFlow = combine(
        selectedSectionFlow,
        includeActualCalendarFlow,
        formErrorFlow,
        snackbarFlow
    ) { section, includeActual, formError, snackbar ->
        PlannerUiControls(section, includeActual, formError, snackbar)
    }

    val uiState: StateFlow<PlannerUiState> = combine(
        selectedPlanAndItemsFlow,
        transactionRepository.observeAllTransactions(),
        accountRepository.observeAccountBalances(includeArchived = false),
        categoryRepository.observeCategories(includeArchived = true),
        uiControlsFlow
    ) { (plans, selectedPlan, rawItems), allTransactions, activeAccounts, allCategories, controls ->
        val referenceDate = Instant.ofEpochMilli(clock.millis()).atZone(zoneId).toLocalDate()
        val categoriesById = allCategories.associateBy { it.id }
        val activeCategories = allCategories.filter { !it.isArchived }
        val netWorth = activeAccounts.sumOf { it.displayBalance }

        if (selectedPlan == null) {
            PlannerUiState(
                isLoading = false,
                plans = plans,
                selectedPlan = null,
                selectedSection = controls.section,
                includeActualOnCalendar = controls.includeActual,
                currentNetWorthSuggestion = netWorth,
                incomeCategories = activeCategories.filter { it.type == CategoryType.INCOME },
                expenseCategories = activeCategories.filter { it.type == CategoryType.EXPENSE },
                allCategoriesById = categoriesById,
                formErrorMessage = controls.formError,
                snackbarMessage = controls.snackbar
            )
        } else {
            val projection = projectionCalculator.computeProjection(selectedPlan, rawItems)
            val livingBudget = projectionCalculator.computeLivingBudgetSummary(
                plan = selectedPlan,
                actualTransactions = allTransactions,
                referenceDate = referenceDate,
                zoneId = zoneId
            )
            val calendar = projectionCalculator.buildCalendarEntries(
                plan = selectedPlan,
                plannedItems = rawItems,
                actualTransactions = allTransactions,
                referenceDate = referenceDate,
                zoneId = zoneId,
                includeActualTransactions = controls.includeActual
            )
            val uiItems = rawItems.map { item ->
                val cat = item.categoryId?.let { categoriesById[it] }
                val dueDate = Instant.ofEpochMilli(item.dueDateMillis).atZone(zoneId).toLocalDate()
                val pending = item.status == PlannedItemStatus.EXPECTED ||
                    item.status == PlannedItemStatus.PLANNED ||
                    item.status == PlannedItemStatus.UNCERTAIN
                PlannerItemUi(
                    item = item,
                    categoryName = cat?.name,
                    categoryColorHex = cat?.colorHex,
                    isOverdue = pending && dueDate.isBefore(referenceDate)
                )
            }

            PlannerUiState(
                isLoading = false,
                plans = plans,
                selectedPlan = selectedPlan,
                selectedSection = controls.section,
                includeActualOnCalendar = controls.includeActual,
                items = uiItems,
                projection = projection,
                livingBudget = livingBudget,
                calendarEntries = calendar,
                currentNetWorthSuggestion = netWorth,
                incomeCategories = activeCategories.filter { it.type == CategoryType.INCOME },
                expenseCategories = activeCategories.filter { it.type == CategoryType.EXPENSE },
                allCategoriesById = categoriesById,
                formErrorMessage = controls.formError,
                snackbarMessage = controls.snackbar
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = PlannerUiState()
    )

    fun selectPlan(planId: String) {
        selectedPlanIdFlow.value = planId
    }

    fun selectSection(section: PlannerSectionTab) {
        selectedSectionFlow.value = section
    }

    fun toggleIncludeActualCalendar(include: Boolean) {
        includeActualCalendarFlow.value = include
    }

    fun clearFormError() {
        formErrorFlow.value = null
    }

    fun clearSnackbar() {
        snackbarFlow.value = null
    }

    fun defaultNewPlanDates(): Pair<Long, Long> {
        val today = Instant.ofEpochMilli(clock.millis()).atZone(zoneId).toLocalDate()
        val month = YearMonth.from(today)
        val start = month.atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
        return start to end
    }

    fun defaultNewPlanTitle(): String {
        val month = YearMonth.from(Instant.ofEpochMilli(clock.millis()).atZone(zoneId).toLocalDate())
        return DateFormatter.formatMonthYear(month)
    }

    fun savePlan(
        editingPlanId: String?,
        name: String,
        startDateMillis: Long,
        endDateMillis: Long,
        startingFundsRaw: String,
        status: PlanStatus,
        note: String,
        onSuccess: () -> Unit
    ) {
        if (name.isBlank()) {
            formErrorFlow.value = "Please enter a plan name."
            return
        }
        val startingFunds = if (startingFundsRaw.isBlank()) 0L else IdrFormatter.parseWholeRupiah(startingFundsRaw)
        if (startingFunds == null || startingFunds < 0L) {
            formErrorFlow.value = "Enter valid non-negative starting funds."
            return
        }
        if (endDateMillis < startDateMillis) {
            formErrorFlow.value = "End date must not precede start date."
            return
        }

        val startMonth = YearMonth.from(Instant.ofEpochMilli(startDateMillis).atZone(zoneId).toLocalDate())
        viewModelScope.launch {
            val result = if (editingPlanId == null) {
                plannerRepository.createPlan(
                    name = name,
                    periodYear = startMonth.year,
                    periodMonth = startMonth.monthValue,
                    startDateMillis = startDateMillis,
                    endDateMillis = endDateMillis,
                    startingFunds = startingFunds,
                    note = note
                )
            } else {
                plannerRepository.updatePlan(
                    planId = editingPlanId,
                    name = name,
                    startDateMillis = startDateMillis,
                    endDateMillis = endDateMillis,
                    startingFunds = startingFunds,
                    status = status,
                    note = note
                )
            }

            when (result) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    selectedPlanIdFlow.value = result.data.id
                    snackbarFlow.value = if (editingPlanId == null) "Monthly plan created." else "Plan updated."
                    onSuccess()
                }
                is AppResult.Error -> {
                    formErrorFlow.value = result.message
                }
            }
        }
    }

    fun saveLivingBudgetConfig(
        planId: String,
        livingBudgetRaw: String,
        emergencyReserveRaw: String,
        rolloverEnabled: Boolean,
        rolloverRaw: String,
        selectedCategoryIds: Set<String>,
        onSuccess: () -> Unit
    ) {
        val living = if (livingBudgetRaw.isBlank()) 0L else IdrFormatter.parseWholeRupiah(livingBudgetRaw)
        if (living == null || living < 0L) {
            formErrorFlow.value = "Enter a valid non-negative living budget."
            return
        }
        val reserve = if (emergencyReserveRaw.isBlank()) 0L else IdrFormatter.parseWholeRupiah(emergencyReserveRaw)
        if (reserve == null || reserve < 0L) {
            formErrorFlow.value = "Enter a valid non-negative emergency reserve."
            return
        }
        val rollover = if (!rolloverEnabled || rolloverRaw.isBlank()) 0L else IdrFormatter.parseWholeRupiah(rolloverRaw)
        if (rollover == null || rollover < 0L) {
            formErrorFlow.value = "Enter a valid non-negative rollover amount."
            return
        }

        viewModelScope.launch {
            when (
                val result = plannerRepository.updateLivingBudgetConfig(
                    planId = planId,
                    livingBudgetAmount = living,
                    emergencyReserveAmount = reserve,
                    rolloverEnabled = rolloverEnabled,
                    rolloverAmount = rollover,
                    livingBudgetCategoryIds = selectedCategoryIds
                )
            ) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    snackbarFlow.value = "Living budget updated."
                    onSuccess()
                }
                is AppResult.Error -> {
                    formErrorFlow.value = result.message
                }
            }
        }
    }

    fun savePlannedItem(
        editingItemId: String?,
        planId: String,
        kind: PlannedItemKind,
        name: String,
        amountRaw: String,
        dueDateMillis: Long,
        categoryId: String?,
        sourceOrPayee: String,
        priority: PlannedPriority,
        status: PlannedItemStatus,
        note: String,
        onSuccess: () -> Unit
    ) {
        if (name.isBlank()) {
            formErrorFlow.value = "Please enter an item name."
            return
        }
        val amount = IdrFormatter.parseWholeRupiah(amountRaw)
        if (amount == null || amount <= 0L) {
            formErrorFlow.value = "Enter a valid positive amount."
            return
        }

        viewModelScope.launch {
            when (
                val result = plannerRepository.upsertPlannedItem(
                    id = editingItemId,
                    planId = planId,
                    kind = kind,
                    name = name,
                    amount = amount,
                    dueDateMillis = dueDateMillis,
                    categoryId = categoryId,
                    sourceOrPayee = sourceOrPayee,
                    priority = priority,
                    status = status,
                    note = note
                )
            ) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    snackbarFlow.value = if (editingItemId == null) "Planned item added." else "Planned item updated."
                    onSuccess()
                }
                is AppResult.Error -> {
                    formErrorFlow.value = result.message
                }
            }
        }
    }

    fun updatePlannedItemStatus(itemId: String, status: PlannedItemStatus) {
        viewModelScope.launch {
            when (val result = plannerRepository.updatePlannedItemStatus(itemId, status)) {
                is AppResult.Success -> snackbarFlow.value = "Status updated to ${status.name.lowercase()}."
                is AppResult.Error -> snackbarFlow.value = result.message
            }
        }
    }

    fun deletePlannedItem(itemId: String) {
        viewModelScope.launch {
            when (val result = plannerRepository.deletePlannedItem(itemId)) {
                is AppResult.Success -> snackbarFlow.value = "Planned item deleted."
                is AppResult.Error -> snackbarFlow.value = result.message
            }
        }
    }

    fun deletePlan(planId: String) {
        viewModelScope.launch {
            when (val result = plannerRepository.deletePlan(planId)) {
                is AppResult.Success -> {
                    if (selectedPlanIdFlow.value == planId) {
                        selectedPlanIdFlow.value = null
                    }
                    snackbarFlow.value = "Monthly plan deleted."
                }
                is AppResult.Error -> snackbarFlow.value = result.message
            }
        }
    }

    private data class PlannerUiControls(
        val section: PlannerSectionTab,
        val includeActual: Boolean,
        val formError: String?,
        val snackbar: String?
    )
}

