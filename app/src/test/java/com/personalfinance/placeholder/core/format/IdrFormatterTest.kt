package com.personalfinance.placeholder.core.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IdrFormatterTest {

    @Test
    fun `format zero and small positive amounts`() {
        assertEquals("Rp0", IdrFormatter.format(0L))
        assertEquals("Rp500", IdrFormatter.format(500L))
        assertEquals("Rp1.000", IdrFormatter.format(1_000L))
        assertEquals("Rp1.250.000", IdrFormatter.format(1_250_000L))
    }

    @Test
    fun `format negative amounts and plus sign option`() {
        assertEquals("-Rp50.000", IdrFormatter.format(-50_000L))
        assertEquals("+Rp250.000", IdrFormatter.format(250_000L, includePlusSign = true))
        assertEquals("Rp0", IdrFormatter.format(0L, includePlusSign = true))
    }

    @Test
    fun `format very large Long amounts without overflow`() {
        assertEquals("Rp1.000.000.000.000", IdrFormatter.format(1_000_000_000_000L))
        assertEquals("Rp9.223.372.036.854.775.807", IdrFormatter.format(Long.MAX_VALUE))
        assertEquals("-Rp9.223.372.036.854.775.808", IdrFormatter.format(Long.MIN_VALUE))
    }

    @Test
    fun `parseWholeRupiah parses formatted and plain input cleanly`() {
        assertEquals(1_250_000L, IdrFormatter.parseWholeRupiah("Rp1.250.000"))
        assertEquals(50_000L, IdrFormatter.parseWholeRupiah("50000"))
        assertNull(IdrFormatter.parseWholeRupiah(""))
        assertNull(IdrFormatter.parseWholeRupiah("-500"))
        assertNull(IdrFormatter.parseWholeRupiah("12.50abc"))
    }
}

