package com.personalfinance.placeholder.data.local

import androidx.room.migration.Migration

/**
 * Registry of explicit, non-destructive Room schema migrations.
 * Destructive fallback migrations are strictly prohibited for user financial data.
 */
object DatabaseMigrations {
    val ALL_MIGRATIONS: Array<Migration> = emptyArray()
}

