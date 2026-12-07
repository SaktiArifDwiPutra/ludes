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
import com.personalfinance.placeholder.domain.planner.PlanReconciliationCalculator
import com.personalfinance.placeholder.domain.planner.PlanReconciliationSummary
import com.personalfinance.placeholder.domain.planner.PlannerProjectionCalculator
import com.personalfinance.placeholder.domain.planner.ScenarioComparison
import com.personalfinance.placeholder.domain.planner.ScenarioPreset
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
    ITEMS("Items"),
    SCENARIOS("Scenarios"),
    RECONCILE("Reconcile"),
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
    val scenarios: List<FinancialPlan> = emptyList(),
    val selectedScenario: FinancialPlan? = null,
    val scenarioItems: List<PlannerItemUi> = emptyList(),
    val scenarioComparison: ScenarioComparison? = null,
    val reconciliation: PlanReconciliationSummary = PlanReconciliationSummary(),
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
    private val reconciliationCalculator: PlanReconciliationCalculator,
    private val clock: Clock,
    private val zoneId: ZoneId
) : ViewModel() {

    private val selectedPlanIdFlow = MutableStateFlow<String?>(null)
    private val selectedScenarioIdFlow = MutableStateFlow<String?>(null)
    private val selectedSectionFlow = MutableStateFlow(PlannerSectionTab.OVERVIEW)
    private val includeActualCalendarFlow = MutableStateFlow(true)
    private val formErrorFlow = MutableStateFlow<String?>(null)
    private val snackbarFlow = MutableStateFlow<String?>(null)

    private val plansFlow = plannerRepository.observePrimaryPlans()

    private val selectedPlanBundleFlow = combine(plansFlow, selectedPlanIdFlow) { plans, requestedId ->
        val selectedPlan = plans.firstOrNull { it.id == requestedId }
            ?: plans.firstOrNull { it.status == PlanStatus.ACTIVE }
            ?: plans.firstOrNull()
        plans to selectedPlan
    }.flatMapLatest { (plans, selectedPlan) ->
        if (selectedPlan == null) {
            flowOf(PlanAndScenarioBundle(plans, null, emptyList(), emptyList(), null, emptyList()))
        } else {
            val primaryItemsFlow = plannerRepository.observePlannedItems(selectedPlan.id)
            val scenarioItemsFlow = combine(
                plannerRepository.observeScenarios(selectedPlan.id),
                selectedScenarioIdFlow
            ) { scenarios, requestedScenarioId ->
                val activeScenario = scenarios.firstOrNull { it.id == requestedScenarioId }
                    ?: scenarios.firstOrNull()
                scenarios to activeScenario
            }.flatMapLatest { (scenarios, activeScenario) ->
                if (activeScenario == null) {
                    flowOf(Triple(scenarios, null, emptyList<PlannedItem>()))
                } else {
                    plannerRepository.observePlannedItems(activeScenario.id).combine(flowOf(scenarios to activeScenario)) { sItems, (list, sc) ->
                        Triple(list, sc, sItems)
                    }
                }
            }

            combine(primaryItemsFlow, scenarioItemsFlow) { primaryItems, (scenarios, activeScenario, scenarioItems) ->
                PlanAndScenarioBundle(
                    plans = plans,
                    selectedPlan = selectedPlan,
                    primaryItems = primaryItems,
                    scenarios = scenarios,
                    selectedScenario = activeScenario,
                    scenarioItems = scenarioItems
                )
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
        selectedPlanBundleFlow,
        transactionRepository.observeAllTransactions(),
        accountRepository.observeAccountBalances(includeArchived = false),
        categoryRepository.observeCategories(includeArchived = true),
        uiControlsFlow
    ) { bundle, allTransactions, activeAccounts, allCategories, controls ->
        val referenceDate = Instant.ofEpochMilli(clock.millis()).atZone(zoneId).toLocalDate()
        val categoriesById = allCategories.associateBy { it.id }
        val activeCategories = allCategories.filter { !it.isArchived }
        val netWorth = activeAccounts.sumOf { it.displayBalance }
        val selectedPlan = bundle.selectedPlan

        if (selectedPlan == null) {
            PlannerUiState(
                isLoading = false,
                plans = bundle.plans,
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
            val rawItems = bundle.primaryItems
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
            val uiItems = rawItems.map { toItemUi(it, categoriesById, referenceDate) }
            val scenarioUiItems = bundle.scenarioItems.map { toItemUi(it, categoriesById, referenceDate) }
            val scenarioComparison = bundle.selectedScenario?.let { scenario ->
                reconciliationCalculator.compareScenario(
                    baselinePlan = selectedPlan,
                    baselineItems = rawItems,
                    scenarioPlan = scenario,
                    scenarioItems = bundle.scenarioItems
                )
            }
            val reconciliation = reconciliationCalculator.computeReconciliation(
                plan = selectedPlan,
                plannedItems = rawItems,
                allTransactions = allTransactions,
                zoneId = zoneId
            )

            PlannerUiState(
                isLoading = false,
                plans = bundle.plans,
                selectedPlan = selectedPlan,
                selectedSection = controls.section,
                includeActualOnCalendar = controls.includeActual,
                items = uiItems,
                projection = projection,
                livingBudget = livingBudget,
                calendarEntries = calendar,
                scenarios = bundle.scenarios,
                selectedScenario = bundle.selectedScenario,
                scenarioItems = scenarioUiItems,
                scenarioComparison = scenarioComparison,
                reconciliation = reconciliation,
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

    private fun toItemUi(
        item: PlannedItem,
        categoriesById: Map<String, Category>,
        referenceDate: java.time.LocalDate
    ): PlannerItemUi {
        val cat = item.categoryId?.let { categoriesById[it] }
        val dueDate = Instant.ofEpochMilli(item.dueDateMillis).atZone(zoneId).toLocalDate()
        val pending = item.status == PlannedItemStatus.EXPECTED ||
            item.status == PlannedItemStatus.PLANNED ||
            item.status == PlannedItemStatus.UNCERTAIN
        return PlannerItemUi(
            item = item,
            categoryName = cat?.name,
            categoryColorHex = cat?.colorHex,
            isOverdue = pending && dueDate.isBefore(referenceDate)
        )
    }

    fun selectPlan(planId: String) {
        selectedPlanIdFlow.value = planId
    }

    fun selectScenario(scenarioId: String) {
        selectedScenarioIdFlow.value = scenarioId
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

    fun clonePlanAsScenario(
        sourcePlanId: String,
        name: String,
        preset: ScenarioPreset,
        note: String,
        onSuccess: () -> Unit
    ) {
        if (name.isBlank()) {
            formErrorFlow.value = "Please enter a scenario name."
            return
        }
        viewModelScope.launch {
            when (
                val result = plannerRepository.clonePlanAsScenario(
                    sourcePlanId = sourcePlanId,
                    scenarioName = name,
                    preset = preset,
                    note = note
                )
            ) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    selectedScenarioIdFlow.value = result.data.id
                    selectedSectionFlow.value = PlannerSectionTab.SCENARIOS
                    snackbarFlow.value = "Scenario \"${result.data.name}\" created."
                    onSuccess()
                }
                is AppResult.Error -> formErrorFlow.value = result.message
            }
        }
    }

    fun saveScenarioAssumptions(
        scenario: FinancialPlan,
        name: String,
        startingFundsRaw: String,
        livingBudgetRaw: String,
        emergencyReserveRaw: String,
        note: String,
        onSuccess: () -> Unit
    ) {
        if (name.isBlank()) {
            formErrorFlow.value = "Please enter a scenario name."
            return
        }
        val startingFunds = if (startingFundsRaw.isBlank()) 0L else IdrFormatter.parseWholeRupiah(startingFundsRaw)
        if (startingFunds == null || startingFunds < 0L) {
            formErrorFlow.value = "Enter valid non-negative starting funds."
            return
        }
        val living = if (livingBudgetRaw.isBlank()) 0L else IdrFormatter.parseWholeRupiah(livingBudgetRaw)
        if (living == null || living < 0L) {
            formErrorFlow.value = "Enter valid non-negative living budget."
            return
        }
        val reserve = if (emergencyReserveRaw.isBlank()) 0L else IdrFormatter.parseWholeRupiah(emergencyReserveRaw)
        if (reserve == null || reserve < 0L) {
            formErrorFlow.value = "Enter valid non-negative emergency reserve."
            return
        }

        viewModelScope.launch {
            val planResult = plannerRepository.updatePlan(
                planId = scenario.id,
                name = name,
                startDateMillis = scenario.startDateMillis,
                endDateMillis = scenario.endDateMillis,
                startingFunds = startingFunds,
                status = scenario.status,
                note = note
            )
            if (planResult is AppResult.Error) {
                formErrorFlow.value = planResult.message
                return@launch
            }
            when (
                val budgetResult = plannerRepository.updateLivingBudgetConfig(
                    planId = scenario.id,
                    livingBudgetAmount = living,
                    emergencyReserveAmount = reserve,
                    rolloverEnabled = scenario.rolloverEnabled,
                    rolloverAmount = scenario.rolloverAmount,
                    livingBudgetCategoryIds = scenario.livingBudgetCategoryIds
                )
            ) {
                is AppResult.Success -> {
                    formErrorFlow.value = null
                    snackbarFlow.value = "Scenario assumptions updated."
                    onSuccess()
                }
                is AppResult.Error -> formErrorFlow.value = budgetResult.message
            }
        }
    }

    fun applyScenarioToPrimaryPlan(scenarioId: String) {
        viewModelScope.launch {
            when (val result = plannerRepository.applyScenarioToPrimaryPlan(scenarioId)) {
                is AppResult.Success -> snackbarFlow.value = "Scenario applied to \"${result.data.name}\"."
                is AppResult.Error -> snackbarFlow.value = result.message
            }
        }
    }

    fun deleteScenario(scenarioId: String) {
        viewModelScope.launch {
            when (val result = plannerRepository.deletePlan(scenarioId)) {
                is AppResult.Success -> {
                    if (selectedScenarioIdFlow.value == scenarioId) {
                        selectedScenarioIdFlow.value = null
                    }
                    snackbarFlow.value = "Scenario deleted."
                }
                is AppResult.Error -> snackbarFlow.value = result.message
            }
        }
    }

    fun linkTransactionToPlannedItem(plannedItemId: String, transactionId: String) {
        viewModelScope.launch {
            when (val result = plannerRepository.linkTransactionToPlannedItem(plannedItemId, transactionId)) {
                is AppResult.Success -> snackbarFlow.value = "Transaction linked and item updated."
                is AppResult.Error -> snackbarFlow.value = result.message
            }
        }
    }

    fun unlinkTransactionFromPlannedItem(plannedItemId: String) {
        viewModelScope.launch {
            when (val result = plannerRepository.unlinkTransactionFromPlannedItem(plannedItemId)) {
                is AppResult.Success -> snackbarFlow.value = "Transaction unlinked from planned item."
                is AppResult.Error -> snackbarFlow.value = result.message
            }
        }
    }

    private data class PlanAndScenarioBundle(
        val plans: List<FinancialPlan>,
        val selectedPlan: FinancialPlan?,
        val primaryItems: List<PlannedItem>,
        val scenarios: List<FinancialPlan>,
        val selectedScenario: FinancialPlan?,
        val scenarioItems: List<PlannedItem>
    )

    private data class PlannerUiControls(
        val section: PlannerSectionTab,
        val includeActual: Boolean,
        val formError: String?,
        val snackbar: String?
    )
}

