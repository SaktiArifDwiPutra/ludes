package com.personalfinance.placeholder.core.format

import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

class DateFormatterTest {

    private val jakartaZone: ZoneId = ZoneId.of("Asia/Jakarta")

    @Test
    fun `formatDate and formatDateTime render expected Indonesian tokens`() {
        val epochMillis = ZonedDateTime.of(2026, 5, 14, 9, 30, 0, 0, jakartaZone)
            .toInstant()
            .toEpochMilli()

        val formattedDate = DateFormatter.formatDate(epochMillis, jakartaZone)
        val formattedDateTime = DateFormatter.formatDateTime(epochMillis, jakartaZone)
        val formattedTime = DateFormatter.formatTime(epochMillis, jakartaZone)

        assertTrue(formattedDate.contains("14"))
        assertTrue(formattedDate.contains("2026"))
        assertTrue(formattedDateTime.contains("09:30") || formattedDateTime.contains("09.30"))
        assertTrue(formattedTime == "09:30" || formattedTime == "09.30")
    }

    @Test
    fun `formatMonthYear and LocalDate format non-empty strings`() {
        val monthYear = DateFormatter.formatMonthYear(YearMonth.of(2026, 8))
        val localDate = DateFormatter.formatDate(LocalDate.of(2026, 8, 17))

        assertTrue(monthYear.contains("2026"))
        assertTrue(localDate.contains("17"))
    }
}

