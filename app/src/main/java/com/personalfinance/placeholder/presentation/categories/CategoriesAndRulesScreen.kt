package com.personalfinance.placeholder.presentation.categories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.personalfinance.placeholder.domain.model.Category
import com.personalfinance.placeholder.domain.model.CategoryRule
import com.personalfinance.placeholder.domain.model.CategoryType
import com.personalfinance.placeholder.domain.model.NotificationSourceConfig
import com.personalfinance.placeholder.domain.model.TransactionType

private val categoryColorChoices = listOf(
    0xFFE07A5FL,
    0xFF81B29AL,
    0xFF277DA1L,
    0xFF4D908EL,
    0xFF7209B7L,
    0xFFD62828L,
    0xFF157F4DL,
    0xFF6C757DL
)

@Composable
fun CategoriesAndRulesScreen(
    modifier: Modifier = Modifier,
    viewModel: CategoriesAndRulesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Categories, 1 = Rules
    var categoryTypeFilter by remember { mutableStateOf(CategoryType.EXPENSE) }

    var showCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }

    var showRuleDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<CategoryRule?>(null) }
    var deletingRule by remember { mutableStateOf<CategoryRule?>(null) }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val categoryMap = remember(uiState.categories) {
        uiState.categories.associateBy { it.id }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                if (selectedTab == 0) {
                    editingCategory = null
                    showCategoryDialog = true
                } else {
                    editingRule = null
                    showRuleDialog = true
                }
            }) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = if (selectedTab == 0) "Add category" else "Add rule"
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                listOf("Categories", "Auto Rules (${uiState.rules.size})").forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                    ) {
                        Text(label)
                    }
                }
            }

            if (selectedTab == 0) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = categoryTypeFilter == CategoryType.EXPENSE,
                            onClick = { categoryTypeFilter = CategoryType.EXPENSE },
                            label = { Text("Expense") }
                        )
                        FilterChip(
                            selected = categoryTypeFilter == CategoryType.INCOME,
                            onClick = { categoryTypeFilter = CategoryType.INCOME },
                            label = { Text("Income") }
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Archived", style = MaterialTheme.typography.bodySmall)
                        Spacer(modifier = Modifier.width(6.dp))
                        Switch(
                            checked = uiState.showArchivedCategories,
                            onCheckedChange = viewModel::toggleShowArchived
                        )
                    }
                }

                val filteredCategories = uiState.categories.filter { it.type == categoryTypeFilter }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(items = filteredCategories, key = { it.id }) { category ->
                        CategoryRowCard(
                            category = category,
                            onEdit = {
                                editingCategory = category
                                showCategoryDialog = true
                            },
                            onToggleArchive = {
                                viewModel.setCategoryArchived(category.id, !category.isArchived)
                            }
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text(
                            text = "Higher-priority rules override general rules. Rules only suggest or apply to new transactions—never bulk-altering past records.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    items(items = uiState.rules, key = { it.id }) { rule ->
                        RuleRowCard(
                            rule = rule,
                            targetCategoryName = categoryMap[rule.targetCategoryId]?.name ?: "Unknown category",
                            onToggleEnabled = { enabled -> viewModel.setRuleEnabled(rule.id, enabled) },
                            onEdit = {
                                editingRule = rule
                                showRuleDialog = true
                            },
                            onDelete = { deletingRule = rule }
                        )
                    }
                }
            }
        }
    }

    if (showCategoryDialog) {
        CategoryEditorDialog(
            initial = editingCategory,
            defaultType = categoryTypeFilter,
            onDismiss = { showCategoryDialog = false },
            onSave = { name, type, colorHex ->
                viewModel.saveCategory(
                    editingId = editingCategory?.id,
                    name = name,
                    type = type,
                    colorHex = colorHex,
                    onSuccess = { showCategoryDialog = false }
                )
            }
        )
    }

    if (showRuleDialog) {
        RuleEditorDialog(
            initial = editingRule,
            categories = uiState.categories.filter { !it.isArchived },
            sources = uiState.sources,
            onDismiss = { showRuleDialog = false },
            onSave = { name, pattern, sourcePkg, txType, targetCatId, priorityRaw, enabled ->
                viewModel.saveRule(
                    editingId = editingRule?.id,
                    name = name,
                    pattern = pattern,
                    sourcePackage = sourcePkg,
                    transactionType = txType,
                    targetCategoryId = targetCatId,
                    priorityRaw = priorityRaw,
                    isEnabled = enabled,
                    onSuccess = { showRuleDialog = false }
                )
            }
        )
    }

    deletingRule?.let { rule ->
        AlertDialog(
            onDismissRequest = { deletingRule = null },
            title = { Text("Delete rule?") },
            text = { Text("Delete auto-categorization rule \"${rule.name}\"? Existing transaction categories will not change.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteRule(rule.id)
                    deletingRule = null
                }) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingRule = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun CategoryRowCard(
    category: Category,
    onEdit: () -> Unit,
    onToggleArchive: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(Color(category.colorHex))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = category.name,
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = listOfNotNull(
                        if (category.isDefault) "Starter" else "Custom",
                        if (category.isArchived) "Archived" else null
                    ).joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onEdit) {
                Icon(imageVector = Icons.Outlined.Edit, contentDescription = "Edit ${category.name}")
            }
            TextButton(onClick = onToggleArchive) {
                Text(if (category.isArchived) "Restore" else "Archive")
            }
        }
    }
}

@Composable
private fun RuleRowCard(
    rule: CategoryRule,
    targetCategoryName: String,
    onToggleEnabled: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.name,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Contains \"${rule.pattern}\" → $targetCategoryName",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = rule.isEnabled,
                    onCheckedChange = onToggleEnabled
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val scopeParts = buildList {
                    add("Priority ${rule.priority}")
                    rule.transactionType?.let { add(it.name) }
                    rule.sourcePackage?.let { add(it) }
                }
                Text(
                    text = scopeParts.joinToString(" • "),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(imageVector = Icons.Outlined.Edit, contentDescription = "Edit rule ${rule.name}")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(imageVector = Icons.Outlined.Delete, contentDescription = "Delete rule ${rule.name}")
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryEditorDialog(
    initial: Category?,
    defaultType: CategoryType,
    onDismiss: () -> Unit,
    onSave: (name: String, type: CategoryType, colorHex: Long) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var type by remember { mutableStateOf(initial?.type ?: defaultType) }
    var colorHex by remember { mutableLongStateOf(initial?.colorHex ?: categoryColorChoices.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Category" else "Edit Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (initial == null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CategoryType.entries.forEach { catType ->
                            FilterChip(
                                selected = type == catType,
                                onClick = { type = catType },
                                label = { Text(if (catType == CategoryType.EXPENSE) "Expense" else "Income") }
                            )
                        }
                    }
                }
                Text("Color", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    categoryColorChoices.forEach { hex ->
                        val selected = colorHex == hex
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .then(
                                    if (selected) {
                                        Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    } else {
                                        Modifier
                                    }
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name, type, colorHex) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun RuleEditorDialog(
    initial: CategoryRule?,
    categories: List<Category>,
    sources: List<NotificationSourceConfig>,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        pattern: String,
        sourcePackage: String?,
        transactionType: TransactionType?,
        targetCategoryId: String?,
        priorityRaw: String,
        isEnabled: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var pattern by remember { mutableStateOf(initial?.pattern.orEmpty()) }
    var transactionType by remember { mutableStateOf(initial?.transactionType) }
    var sourcePackage by remember { mutableStateOf(initial?.sourcePackage) }
    var targetCategoryId by remember {
        mutableStateOf(initial?.targetCategoryId ?: categories.firstOrNull()?.id)
    }
    var priorityRaw by remember { mutableStateOf((initial?.priority ?: 100).toString()) }
    var showCategoryMenu by remember { mutableStateOf(false) }
    var showSourceMenu by remember { mutableStateOf(false) }

    val matchingCategories = categories.filter { cat ->
        when (transactionType) {
            TransactionType.INCOME -> cat.type == CategoryType.INCOME
            TransactionType.EXPENSE -> cat.type == CategoryType.EXPENSE
            else -> true
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Category Rule" else "Edit Category Rule") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Rule name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("Merchant / keyword pattern") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Transaction type (optional)", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        null to "Any",
                        TransactionType.EXPENSE to "Expense",
                        TransactionType.INCOME to "Income"
                    ).forEach { (typeOpt, label) ->
                        FilterChip(
                            selected = transactionType == typeOpt,
                            onClick = { transactionType = typeOpt },
                            label = { Text(label) }
                        )
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    val catName = categories.firstOrNull { it.id == targetCategoryId }?.name ?: "Select category"
                    OutlinedButton(
                        onClick = { showCategoryMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Target category: $catName")
                    }
                    DropdownMenu(
                        expanded = showCategoryMenu,
                        onDismissRequest = { showCategoryMenu = false }
                    ) {
                        matchingCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text("${cat.name} (${cat.type.name})") },
                                onClick = {
                                    showCategoryMenu = false
                                    targetCategoryId = cat.id
                                }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    val srcLabel = sources.firstOrNull { it.packageName == sourcePackage }?.displayName
                        ?: sourcePackage ?: "Any app"
                    OutlinedButton(
                        onClick = { showSourceMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Source app: $srcLabel")
                    }
                    DropdownMenu(
                        expanded = showSourceMenu,
                        onDismissRequest = { showSourceMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Any app") },
                            onClick = {
                                showSourceMenu = false
                                sourcePackage = null
                            }
                        )
                        sources.forEach { src ->
                            DropdownMenuItem(
                                text = { Text(src.displayName) },
                                onClick = {
                                    showSourceMenu = false
                                    sourcePackage = src.packageName
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = priorityRaw,
                    onValueChange = { input -> priorityRaw = input.filter { it.isDigit() } },
                    label = { Text("Priority (higher wins)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    name,
                    pattern,
                    sourcePackage,
                    transactionType,
                    targetCategoryId,
                    priorityRaw,
                    initial?.isEnabled ?: true
                )
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

