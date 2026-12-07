package com.personalfinance.placeholder.domain.repository

import com.personalfinance.placeholder.core.model.AppResult
import com.personalfinance.placeholder.domain.backup.BackupRestoreMode
import com.personalfinance.placeholder.domain.backup.BackupRestoreResult
import com.personalfinance.placeholder.domain.backup.BackupValidationSummary
import com.personalfinance.placeholder.domain.backup.CsvExportResult
import java.io.InputStream
import java.io.OutputStream

interface BackupRepository {
    suspend fun buildBackupSummary(): BackupValidationSummary

    suspend fun exportJsonBackup(outputStream: OutputStream): AppResult<BackupValidationSummary>

    suspend fun exportTransactionsCsv(outputStream: OutputStream): AppResult<CsvExportResult>

    suspend fun validateBackupJson(inputStream: InputStream): AppResult<BackupValidationSummary>

    suspend fun restoreBackup(
        summary: BackupValidationSummary,
        mode: BackupRestoreMode
    ): AppResult<BackupRestoreResult>
}
