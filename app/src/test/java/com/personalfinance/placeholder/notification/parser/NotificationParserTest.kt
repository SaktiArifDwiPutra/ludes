package com.personalfinance.placeholder.notification.parser

import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.notification.parser.parsers.BcaNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.DanaNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.GoPayNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.OvoNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.SeaBankNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.ShopeePayNotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationParserTest {

    private val registry = NotificationParserRegistry(
        parsers = setOf(
            BcaNotificationParser(),
            SeaBankNotificationParser(),
            GoPayNotificationParser(),
            DanaNotificationParser(),
            OvoNotificationParser(),
            ShopeePayNotificationParser()
        )
    )

    @Test
    fun `classifies successful BCA transfer and extracts Long IDR amount and destination`() {
        val result = registry.parse(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "k1",
                postedAt = 1_780_000_000_000L,
                title = "Transfer Berhasil",
                body = "Transfer BI-FAST Rp 250.000,00 ke SeaBank ****4321 Budi Santoso berhasil. Ref: TRX99881"
            )
        )

        assertEquals(NotificationClassification.SUCCESSFUL, result.classification)
        assertEquals(TransactionType.TRANSFER, result.proposedType)
        assertEquals(250_000L, result.amount)
        assertEquals("SeaBank", result.destinationInstitution)
        assertEquals("****4321", result.destinationIdentifier)
        assertEquals("TRX99881", result.referenceNumber)
    }

    @Test
    fun `classifies SeaBank incoming transfer and GoPay expense`() {
        val seabankIn = registry.parse(
            NotificationInput(
                packageName = "id.co.bankbkemobile.digitalbank",
                notificationKey = "k2",
                postedAt = 1_780_000_000_000L,
                title = "Transfer Masuk",
                body = "Dana masuk Rp 1.500.000 dari BCA berhasil diterima"
            )
        )
        assertEquals(NotificationClassification.SUCCESSFUL, seabankIn.classification)
        assertEquals(TransactionType.INCOME, seabankIn.proposedType)
        assertEquals(1_500_000L, seabankIn.amount)

        val gopayExpense = registry.parse(
            NotificationInput(
                packageName = "com.gojek.app",
                notificationKey = "k3",
                postedAt = 1_780_000_000_000L,
                title = "Pembayaran GoPay berhasil",
                body = "Pembayaran di Kopi Kenangan sebesar Rp32.000 berhasil"
            )
        )
        assertEquals(NotificationClassification.SUCCESSFUL, gopayExpense.classification)
        assertEquals(TransactionType.EXPENSE, gopayExpense.proposedType)
        assertEquals(32_000L, gopayExpense.amount)
    }

    @Test
    fun `classifies failed, pending, balance, promotion, and unknown notifications safely`() {
        val failed = registry.parse(
            NotificationInput("com.bca", "1", 100L, "Transfer Gagal", "Transaksi Rp 100.000 gagal diproses")
        )
        assertEquals(NotificationClassification.FAILED, failed.classification)

        val pending = registry.parse(
            NotificationInput("id.dana", "2", 100L, "Sedang Diproses", "Transfer Rp 50.000 sedang diproses")
        )
        assertEquals(NotificationClassification.PENDING, pending.classification)

        val balance = registry.parse(
            NotificationInput("ovo.id", "3", 100L, "Info Saldo", "Saldo Anda saat ini Rp 750.000")
        )
        assertEquals(NotificationClassification.BALANCE, balance.classification)

        val promo = registry.parse(
            NotificationInput("id.dana", "4", 100L, "Promo Spesial", "Cashback 50% voucher untukmu hari ini!")
        )
        assertEquals(NotificationClassification.PROMOTION, promo.classification)

        val unknown = registry.parse(
            NotificationInput("com.bca", "5", 100L, "Pembaruan Kebijakan", "Syarat dan ketentuan layanan telah diperbarui")
        )
        assertEquals(NotificationClassification.UNKNOWN, unknown.classification)
    }

    @Test
    fun `parses myBCA Spent notification without Rp prefix as potential expense and never assumes transfer`() {
        val result = registry.parse(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "mybca-spent-1",
                postedAt = 1_780_000_000_000L,
                title = "myBCA",
                body = "Spent 10.000 at shoping"
            )
        )

        assertEquals(NotificationClassification.SUCCESSFUL, result.classification)
        assertEquals(TransactionType.EXPENSE, result.proposedType)
        assertEquals(10_000L, result.amount)
        assertEquals("shoping", result.merchantOrCounterparty)
        assertNull(result.destinationInstitution)
    }

    @Test
    fun `never parses OTP or PIN numbers as transaction amounts`() {
        val otpResult = registry.parse(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "mybca-otp-1",
                postedAt = 1_780_000_000_000L,
                title = "Kode OTP myBCA",
                body = "Kode OTP 456789 jangan berikan kepada siapa pun"
            )
        )

        assertEquals(NotificationClassification.UNKNOWN, otpResult.classification)
        assertNull(otpResult.amount)
    }

    @Test
    fun `handles missing title, missing body, malformed amount, and unsupported package without crashing`() {
        val missingTitle = registry.parse(
            NotificationInput("com.bca", "1", 100L, null, "Pembayaran QRIS berhasil Rp 45.000")
        )
        assertEquals(NotificationClassification.SUCCESSFUL, missingTitle.classification)
        assertEquals(45_000L, missingTitle.amount)

        val missingBody = registry.parse(
            NotificationInput("com.bca", "2", 100L, "Notifikasi BCA", null)
        )
        assertEquals(NotificationClassification.UNKNOWN, missingBody.classification)
        assertNull(missingBody.amount)

        val malformedAmount = registry.parse(
            NotificationInput("com.bca", "3", 100L, "Transaksi Berhasil", "Pembayaran Rp abc berhasil")
        )
        assertEquals(NotificationClassification.UNKNOWN, malformedAmount.classification)
        assertNull(malformedAmount.amount)

        val unsupportedApp = registry.parse(
            NotificationInput("com.example.chat", "4", 100L, "Chat", "Transfer berhasil Rp 100.000")
        )
        assertEquals(NotificationClassification.UNKNOWN, unsupportedApp.classification)
    }
}

