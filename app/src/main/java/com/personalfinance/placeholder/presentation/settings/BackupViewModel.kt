package com.personalfinance.placeholder.presentation.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.backup.BackupRestoreMode
import com.personalfinance.placeholder.domain.backup.BackupRestoreResult
import com.personalfinance.placeholder.domain.backup.BackupValidationSummary
import com.personalfinance.placeholder.domain.repository.BackupRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject

data class BackupUiState(
    val localSummary: BackupValidationSummary? = null,
    val isBusy: Boolean = false,
    val busyLabel: String? = null,
    val pendingPreview: BackupValidationSummary? = null,
    val recommendedRestoreMode: BackupRestoreMode = BackupRestoreMode.MERGE,
    val selectedRestoreMode: BackupRestoreMode = BackupRestoreMode.MERGE,
    val fullReplaceAcknowledged: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

@HiltViewModel
class BackupViewModel @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val backupRepository: BackupRepository,
    private val clock: Clock,
    private val zoneId: ZoneId
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    init {
        refreshLocalSummary()
    }

    fun refreshLocalSummary() {
        viewModelScope.launch {
            runCatching { backupRepository.buildBackupSummary() }
                .onSuccess { summary ->
                    _uiState.update { it.copy(localSummary = summary) }
                }
        }
    }

    fun suggestedJsonFilename(): String {
        val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")
            .format(Instant.ofEpochMilli(clock.millis()).atZone(zoneId))
        return "ludes-backup-$stamp.json"
    }

    fun suggestedCsvFilename(): String {
        val stamp = DateTimeFormatter.ofPattern("yyyy-MM-dd")
            .format(Instant.ofEpochMilli(clock.millis()).atZone(zoneId))
        return "ludes-transactions-$stamp.csv"
    }

    fun exportJsonToUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    busyLabel = "Writing JSON backup...",
                    statusMessage = null,
                    errorMessage = null
                )
            }
            val result = withContext(Dispatchers.IO) {
                try {
                    val stream = appContext.contentResolver.openOutputStream(uri)
                        ?: return@withContext AppResult.Error("Unable to open destination file for writing.")
                    stream.use { output ->
                        backupRepository.exportJsonBackup(output)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    AppResult.Error("Failed to write JSON backup: ${t.message ?: "I/O error"}", t)
                }
            }

            when (result) {
                is AppResult.Success -> {
                    val s = result.data
                    _uiState.update {
                        it.copy(
                            localSummary = s,
                            isBusy = false,
                            busyLabel = null,
                            statusMessage = "JSON backup saved (${s.accountCount} accounts, " +
                                "${s.transactionCount} transactions, ${s.calculationSheetCount} sheets, " +
                                "${s.planCount} plans)."
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            busyLabel = null,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun exportCsvToUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    busyLabel = "Exporting CSV transactions...",
                    statusMessage = null,
                    errorMessage = null
                )
            }
            val result = withContext(Dispatchers.IO) {
                try {
                    val stream = appContext.contentResolver.openOutputStream(uri)
                        ?: return@withContext AppResult.Error("Unable to open CSV destination file for writing.")
                    stream.use { output ->
                        backupRepository.exportTransactionsCsv(output)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    AppResult.Error("Failed to write CSV export: ${t.message ?: "I/O error"}", t)
                }
            }

            when (result) {
                is AppResult.Success -> {
                    val csv = result.data
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            busyLabel = null,
                            statusMessage = "CSV exported: ${csv.rowCount} transactions (${csv.byteCount} bytes)."
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            busyLabel = null,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun inspectBackupUri(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    busyLabel = "Validating backup file...",
                    statusMessage = null,
                    errorMessage = null
                )
            }
            val result = withContext(Dispatchers.IO) {
                try {
                    val stream = appContext.contentResolver.openInputStream(uri)
                        ?: return@withContext AppResult.Error("Unable to open selected backup file.")
                    stream.use { input ->
                        backupRepository.validateBackupJson(input)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    AppResult.Error("Failed to read backup file: ${t.message ?: "I/O error"}", t)
                }
            }

            when (result) {
                is AppResult.Success -> {
                    val freshLocalSummary = runCatching { backupRepository.buildBackupSummary() }.getOrNull()
                    val recommended = determineDefaultRestoreMode(freshLocalSummary ?: _uiState.value.localSummary)
                    _uiState.update {
                        it.copy(
                            localSummary = freshLocalSummary ?: it.localSummary,
                            isBusy = false,
                            busyLabel = null,
                            pendingPreview = result.data,
                            recommendedRestoreMode = recommended,
                            selectedRestoreMode = recommended,
                            fullReplaceAcknowledged = false
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            busyLabel = null,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun selectRestoreMode(mode: BackupRestoreMode) {
        _uiState.update {
            it.copy(
                selectedRestoreMode = mode,
                fullReplaceAcknowledged = false
            )
        }
    }

    fun setFullReplaceAcknowledged(acknowledged: Boolean) {
        _uiState.update { it.copy(fullReplaceAcknowledged = acknowledged) }
    }

    fun dismissRestorePreview() {
        _uiState.update {
            it.copy(
                pendingPreview = null,
                recommendedRestoreMode = BackupRestoreMode.MERGE,
                selectedRestoreMode = BackupRestoreMode.MERGE,
                fullReplaceAcknowledged = false
            )
        }
    }

    fun confirmRestore() {
        val state = _uiState.value
        val summary = state.pendingPreview ?: return
        val mode = state.selectedRestoreMode
        if (mode == BackupRestoreMode.FULL_REPLACE && !state.fullReplaceAcknowledged) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isBusy = true,
                    busyLabel = if (mode == BackupRestoreMode.FULL_REPLACE) {
                        "Replacing local database..."
                    } else {
                        "Merging backup records..."
                    },
                    statusMessage = null,
                    errorMessage = null
                )
            }
            when (val result = backupRepository.restoreBackup(summary, mode)) {
                is AppResult.Success -> {
                    val refreshed = runCatching { backupRepository.buildBackupSummary() }.getOrNull()
                    _uiState.update {
                        it.copy(
                            localSummary = refreshed ?: it.localSummary,
                            isBusy = false,
                            busyLabel = null,
                            pendingPreview = null,
                            selectedRestoreMode = BackupRestoreMode.MERGE,
                            fullReplaceAcknowledged = false,
                            statusMessage = formatRestoreSuccess(result.data)
                        )
                    }
                }
                is AppResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isBusy = false,
                            busyLabel = null,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    private fun determineDefaultRestoreMode(localSummary: BackupValidationSummary?): BackupRestoreMode {
        // Ignore seeded default categories, rules, and notification sources; only treat
        // user accounts or recorded transactions as active local financial data.
        return if (localSummary != null && localSummary.accountCount == 0 && localSummary.transactionCount == 0) {
            BackupRestoreMode.FULL_REPLACE
        } else {
            BackupRestoreMode.MERGE
        }
    }

    private fun formatRestoreSuccess(result: BackupRestoreResult): String = when (result.mode) {
        BackupRestoreMode.FULL_REPLACE ->
            "Full restore complete: ${result.accountsImported} accounts, " +
                "${result.transactionsImported} transactions, ${result.calculationSheetsImported} sheets, " +
                "${result.plansImported} plans."
        BackupRestoreMode.MERGE ->
            "Merge complete: added ${result.accountsImported} accounts, " +
                "${result.transactionsImported} transactions " +
                "(${result.transactionsSkippedDuplicateOrExisting} duplicates skipped), " +
                "${result.calculationSheetsImported} sheets, ${result.plansImported} plans."
    }
}
