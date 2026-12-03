package com.personalfinance.placeholder.core.format

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Formats [Instant], [LocalDate], and [YearMonth] values using Indonesian locale conventions.
 */
object DateFormatter {

    val indonesianLocale: Locale = Locale.forLanguageTag("id-ID")

    private val dateFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy", indonesianLocale)

    private val dateTimeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", indonesianLocale)

    private val timeFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", indonesianLocale)

    private val monthYearFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMMM yyyy", indonesianLocale)

    fun formatDate(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val localDate = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
        return dateFormatter.format(localDate)
    }

    fun formatDate(date: LocalDate): String = dateFormatter.format(date)

    fun formatDateTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val zonedDateTime = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        return dateTimeFormatter.format(zonedDateTime)
    }

    fun formatTime(epochMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val zonedDateTime = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        return timeFormatter.format(zonedDateTime)
    }

    fun formatMonthYear(yearMonth: YearMonth): String = monthYearFormatter.format(yearMonth)
}

