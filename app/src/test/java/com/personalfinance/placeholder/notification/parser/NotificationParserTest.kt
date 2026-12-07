package com.personalfinance.placeholder.notification.parser

import com.personalfinance.placeholder.domain.model.NotificationClassification
import com.personalfinance.placeholder.domain.model.TransactionType
import com.personalfinance.placeholder.notification.parser.parsers.BcaNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.BriNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.DanaNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.GoPayNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.MandiriNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.OvoNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.SeaBankNotificationParser
import com.personalfinance.placeholder.notification.parser.parsers.ShopeePayNotificationParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationParserTest {

    private val registry = NotificationParserRegistry(
        parsers = setOf(
            BcaNotificationParser(),
            SeaBankNotificationParser(),
            MandiriNotificationParser(),
            BriNotificationParser(),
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

    @Test
    fun `parses myBCA and BCA mobile QRIS, bill admin note, incoming m-Info, and trailing balance cleanly`() {
        // [DOCUMENTED] / [SYNTHETIC_FIXTURE] phrasing with trailing balance clause
        val qrisWithBalance = registry.parse(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "bca-qris-bal",
                postedAt = 1_780_000_001_000L,
                title = "Pembayaran QRIS Berhasil",
                body = "Pembayaran QRIS Berhasil ke MERCHANT ABC sebesar IDR 45.500,00. Saldo Anda saat ini Rp 1.000.000"
            )
        )
        assertEquals(NotificationClassification.SUCCESSFUL, qrisWithBalance.classification)
        assertEquals(TransactionType.EXPENSE, qrisWithBalance.proposedType)
        assertEquals(45_500L, qrisWithBalance.amount)
        assertEquals("MERCHANT ABC", qrisWithBalance.merchantOrCounterparty)

        // [REAL_DEVICE_VERIFIED] Spend phrasing even if balance appears afterwards
        val spentWithBalance = registry.parse(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "bca-spent-bal",
                postedAt = 1_780_000_002_000L,
                title = "myBCA",
                body = "Spent 10.000 at shoping. Saldo Anda: Rp 500.000"
            )
        )
        assertEquals(NotificationClassification.SUCCESSFUL, spentWithBalance.classification)
        assertEquals(TransactionType.EXPENSE, spentWithBalance.proposedType)
        assertEquals(10_000L, spentWithBalance.amount)

        // [COMMUNITY_EXAMPLE] Payment with parenthetical admin fee
        val billWithAdmin = registry.parse(
            NotificationInput(
                packageName = "com.bca",
                notificationKey = "bca-pln",
                postedAt = 1_780_000_003_000L,
                title = "Transaksi Berhasil",
                body = "Transaksi Berhasil. Pembayaran ke PLN PREPAID sebesar IDR 100.000,00 (Admin: Rp2.500,00)"
            )
        )
        assertEquals(NotificationClassification.SUCCESSFUL, billWithAdmin.classification)
        assertEquals(TransactionType.EXPENSE, billWithAdmin.proposedType)
        assertEquals(100_000L, billWithAdmin.amount)
        assertEquals("PLN PREPAID", billWithAdmin.merchantOrCounterparty)

        // [COMMUNITY_EXAMPLE] / [DOCUMENTED] Incoming transfer
        val incoming = registry.parse(
            NotificationInput(
                packageName = "com.bca",
                notificationKey = "bca-in",
                postedAt = 1_780_000_004_000L,
                title = "m-Info",
                body = "Ada dana masuk ke rek. *******123 sebesar IDR 1.500.000,00 dari AHMAD REF: TRF8821"
            )
        )
        assertEquals(NotificationClassification.SUCCESSFUL, incoming.classification)
        assertEquals(TransactionType.INCOME, incoming.proposedType)
        assertEquals(1_500_000L, incoming.amount)
        assertEquals("AHMAD", incoming.merchantOrCounterparty)
        assertEquals("TRF8821", incoming.referenceNumber)
    }

    @Test
    fun `parses SeaBank outgoing transfer, wallet top-up, QRIS, and interest credits`() {
        // [SYNTHETIC_FIXTURE] SeaBank outgoing transfer
        val transferOut = registry.parse(
            NotificationInput(
                packageName = "id.co.bankbkemobile.digitalbank",
                notificationKey = "sb-out",
                postedAt = 1_780_000_010_000L,
                title = "Transfer Berhasil",
                body = "Transfer Rp 300.000 ke BCA ****8899 a.n. Rina berhasil"
            )
        )
        assertEquals(NotificationClassification.SUCCESSFUL, transferOut.classification)
        assertEquals(TransactionType.TRANSFER, transferOut.proposedType)
        assertEquals(300_000L, transferOut.amount)
        assertEquals("BCA", transferOut.destinationInstitution)
        assertEquals("****8899", transferOut.destinationIdentifier)

        // [DOCUMENTED] / [COMMUNITY_EXAMPLE] SeaBank e-wallet top-up (outgoing from SeaBank)
        val topUpOut = registry.parse(
            NotificationInput(
                packageName = "id.co.bankbkemobile.digitalbank",
                notificationKey = "sb-topup",
                postedAt = 1_780_000_011_000L,
                title = "Top Up Berhasil!",
                body = "Top Up Berhasil! Pengisian saldo DANA sebesar Rp100.000 ke nomor 0812******** telah berhasil"
            )
        )
        assertEquals(NotificationClassification.SUCCESSFUL, topUpOut.classification)
        assertEquals(TransactionType.TRANSFER, topUpOut.proposedType)
        assertEquals(100_000L, topUpOut.amount)
        assertEquals("DANA", topUpOut.destinationInstitution)

        // [SYNTHETIC_FIXTURE] QRIS payment
        val qris = registry.parse(
            NotificationInput(
                packageName = "id.co.bankbkemobile.digitalbank",
                notificationKey = "sb-qris",
                postedAt = 1_780_000_012_000L,
                title = "Pembayaran QRIS Berhasil",
                body = "Pembayaran QRIS di Fore Coffee sebesar Rp 29.000 berhasil"
            )
        )
        assertEquals(TransactionType.EXPENSE, qris.proposedType)
        assertEquals(29_000L, qris.amount)
        assertEquals("Fore Coffee", qris.merchantOrCounterparty)

        // [SYNTHETIC_FIXTURE] Daily interest credit
        val interest = registry.parse(
            NotificationInput(
                packageName = "id.co.bankbkemobile.digitalbank",
                notificationKey = "sb-int",
                postedAt = 1_780_000_013_000L,
                title = "Bunga Cair",
                body = "Bunga cair Rp 1.250 telah dikreditkan ke rekening SeaBank"
            )
        )
        assertEquals(TransactionType.INCOME, interest.proposedType)
        assertEquals(1_250L, interest.amount)
    }

    @Test
    fun `parses Livin by Mandiri transactions across transfer, incoming, VA, QRIS, top-up, fee, and refund`() {
        val pkg = "id.bmri.livin"

        // [COMMUNITY_EXAMPLE] / [SYNTHETIC_FIXTURE] Outgoing transfer
        val transfer = registry.parse(
            NotificationInput(pkg, "mdr-1", 100L, "Transfer berhasil", "Transfer berhasil ke BRI ****5544 sebesar Rp 450.000. Ref: MDR1029")
        )
        assertEquals("mandiri", transfer.parserId)
        assertEquals(NotificationClassification.SUCCESSFUL, transfer.classification)
        assertEquals(TransactionType.TRANSFER, transfer.proposedType)
        assertEquals(450_000L, transfer.amount)
        assertEquals("BRI", transfer.destinationInstitution)
        assertEquals("****5544", transfer.destinationIdentifier)
        assertEquals("MDR1029", transfer.referenceNumber)
        assertFalse(transfer.isFormatVerified)

        // [DOCUMENTED] / [SYNTHETIC_FIXTURE] Incoming funds
        val incoming = registry.parse(
            NotificationInput(pkg, "mdr-2", 200L, "Dana Masuk", "Dana masuk sebesar Rp 2.000.000 dari PT Nusantara telah dikreditkan")
        )
        assertEquals(TransactionType.INCOME, incoming.proposedType)
        assertEquals(2_000_000L, incoming.amount)
        assertEquals("PT Nusantara", incoming.merchantOrCounterparty)

        // [COMMUNITY_EXAMPLE] / [SYNTHETIC_FIXTURE] VA & QRIS expenses
        val vaPayment = registry.parse(
            NotificationInput(pkg, "mdr-3", 300L, "Pembayaran Berhasil", "Pembayaran Virtual Account PLN sebesar Rp 215.000 berhasil")
        )
        assertEquals(TransactionType.EXPENSE, vaPayment.proposedType)
        assertEquals(215_000L, vaPayment.amount)

        val qris = registry.parse(
            NotificationInput(pkg, "mdr-4", 400L, "QRIS Livin'", "Pembayaran QRIS di Indomaret Rp 38.000 berhasil")
        )
        assertEquals(TransactionType.EXPENSE, qris.proposedType)
        assertEquals(38_000L, qris.amount)
        assertEquals("Indomaret", qris.merchantOrCounterparty)

        // [SYNTHETIC_FIXTURE] Wallet top-up, admin fee, refund, and failed
        val topUp = registry.parse(
            NotificationInput(pkg, "mdr-5", 500L, "Top Up Berhasil", "Top Up GoPay sebesar Rp 100.000 berhasil")
        )
        assertEquals(TransactionType.TRANSFER, topUp.proposedType)
        assertEquals("GoPay", topUp.destinationInstitution)
        assertEquals(100_000L, topUp.amount)

        val adminFee = registry.parse(
            NotificationInput(pkg, "mdr-6", 600L, "Biaya Admin", "Biaya admin bulanan Rp 12.500 berhasil didebit")
        )
        assertEquals(TransactionType.EXPENSE, adminFee.proposedType)
        assertEquals(12_500L, adminFee.amount)

        val refund = registry.parse(
            NotificationInput(pkg, "mdr-7", 700L, "Pengembalian Dana", "Pengembalian dana Rp 60.000 berhasil masuk ke rekening")
        )
        assertEquals(TransactionType.INCOME, refund.proposedType)
        assertEquals(60_000L, refund.amount)

        val failed = registry.parse(
            NotificationInput(pkg, "mdr-8", 800L, "Transaksi Gagal", "Pembayaran Rp 50.000 gagal diproses")
        )
        assertEquals(NotificationClassification.FAILED, failed.classification)
    }

    @Test
    fun `parses BRImo transactions across transfer, QRIS transfer, BRIVA, incoming, fee, and refund`() {
        val pkg = "id.co.bri.brimo"

        // [SYNTHETIC_FIXTURE] Bank transfer
        val transfer = registry.parse(
            NotificationInput(pkg, "bri-1", 100L, "Transfer Berhasil", "Transfer BI-FAST ke Mandiri ****1122 sebesar Rp 350.000 berhasil")
        )
        assertEquals("brimo", transfer.parserId)
        assertEquals(NotificationClassification.SUCCESSFUL, transfer.classification)
        assertEquals(TransactionType.TRANSFER, transfer.proposedType)
        assertEquals(350_000L, transfer.amount)
        assertEquals("Mandiri", transfer.destinationInstitution)
        assertEquals("****1122", transfer.destinationIdentifier)
        assertFalse(transfer.isFormatVerified)

        // [DOCUMENTED] feature / [SYNTHETIC_FIXTURE] QRIS Transfer vs Pembayaran QRIS / BRIVA
        val qrisTransfer = registry.parse(
            NotificationInput(pkg, "bri-2", 200L, "QRIS Transfer Berhasil", "QRIS Transfer ke DANA sebesar Rp 80.000 berhasil")
        )
        assertEquals(TransactionType.TRANSFER, qrisTransfer.proposedType)
        assertEquals("DANA", qrisTransfer.destinationInstitution)
        assertEquals(80_000L, qrisTransfer.amount)

        val briva = registry.parse(
            NotificationInput(pkg, "bri-3", 300L, "Pembayaran Berhasil", "Pembayaran BRIVA Tokopedia sebesar Rp 180.000 berhasil")
        )
        assertEquals(TransactionType.EXPENSE, briva.proposedType)
        assertEquals(180_000L, briva.amount)

        val qrisPay = registry.parse(
            NotificationInput(pkg, "bri-4", 400L, "Pembayaran QRIS", "Pembayaran QRIS di Warung Makan Rp 25.000 berhasil")
        )
        assertEquals(TransactionType.EXPENSE, qrisPay.proposedType)
        assertEquals(25_000L, qrisPay.amount)

        // [COMMUNITY_EXAMPLE] / [SYNTHETIC_FIXTURE] Incoming, admin fee, and refund
        val incoming = registry.parse(
            NotificationInput(pkg, "bri-5", 500L, "Uang Masuk", "Uang masuk sebesar Rp 1.250.000 dari Siti Rahma berhasil")
        )
        assertEquals(TransactionType.INCOME, incoming.proposedType)
        assertEquals(1_250_000L, incoming.amount)
        assertEquals("Siti Rahma", incoming.merchantOrCounterparty)

        val fee = registry.parse(
            NotificationInput(pkg, "bri-6", 600L, "Biaya Admin", "Biaya admin Rp 6.500 berhasil")
        )
        assertEquals(TransactionType.EXPENSE, fee.proposedType)
        assertEquals(6_500L, fee.amount)

        val refund = registry.parse(
            NotificationInput(pkg, "bri-7", 700L, "Refund Berhasil", "Refund transaksi Rp 40.000 diterima")
        )
        assertEquals(TransactionType.INCOME, refund.proposedType)
        assertEquals(40_000L, refund.amount)
    }

    @Test
    fun `parses e-wallet notifications across DANA, GoPay standalone, OVO, and ShopeePay including refund vs promo and points guard`() {
        // GoPay standalone package [SYNTHETIC_FIXTURE] & [COMMUNITY_EXAMPLE]
        val gopayStandaloneTransfer = registry.parse(
            NotificationInput("com.gojek.gopay", "gp-1", 100L, "Transfer Berhasil", "Transfer GoPay ke Mandiri ****3322 sebesar Rp 200.000 berhasil")
        )
        assertEquals("gopay", gopayStandaloneTransfer.parserId)
        assertEquals(NotificationClassification.SUCCESSFUL, gopayStandaloneTransfer.classification)
        assertEquals(TransactionType.TRANSFER, gopayStandaloneTransfer.proposedType)
        assertEquals("Mandiri", gopayStandaloneTransfer.destinationInstitution)
        assertEquals(200_000L, gopayStandaloneTransfer.amount)

        val gopayPoints = registry.parse(
            NotificationInput("com.gojek.gopay", "gp-pts", 101L, "GoPay Coins", "Selamat! Kamu mendapatkan 2.500 GoPay Coins")
        )
        assertEquals(NotificationClassification.UNKNOWN, gopayPoints.classification)
        assertNull(gopayPoints.amount)

        // DANA [COMMUNITY_EXAMPLE] / [SYNTHETIC_FIXTURE]
        val danaTopUp = registry.parse(
            NotificationInput("id.dana", "dn-1", 200L, "Top Up Berhasil!", "Saldo DANA kamu bertambah Rp150.000 dari SeaBank")
        )
        assertEquals(TransactionType.INCOME, danaTopUp.proposedType)
        assertEquals(150_000L, danaTopUp.amount)

        val danaWithdraw = registry.parse(
            NotificationInput("id.dana", "dn-2", 201L, "Tarik Saldo Berhasil", "Tarik saldo DANA ke BCA ****4321 sebesar Rp 500.000 berhasil")
        )
        assertEquals(TransactionType.TRANSFER, danaWithdraw.proposedType)
        assertEquals("BCA", danaWithdraw.destinationInstitution)
        assertEquals("****4321", danaWithdraw.destinationIdentifier)
        assertEquals(500_000L, danaWithdraw.amount)

        val danaCashbackCredit = registry.parse(
            NotificationInput("id.dana", "dn-3", 202L, "Cashback Diterima", "Cashback Rp 10.000 telah diterima di saldo DANA")
        )
        assertEquals(NotificationClassification.SUCCESSFUL, danaCashbackCredit.classification)
        assertEquals(TransactionType.INCOME, danaCashbackCredit.proposedType)
        assertEquals(10_000L, danaCashbackCredit.amount)

        // OVO [COMMUNITY_EXAMPLE] / [SYNTHETIC_FIXTURE]
        val ovoIn = registry.parse(
            NotificationInput("ovo.id", "ov-1", 300L, "Berhasil!", "OVO Cash sebesar Rp75.000 telah diterima dari pengiriman dana rekanmu")
        )
        assertEquals(TransactionType.INCOME, ovoIn.proposedType)
        assertEquals(75_000L, ovoIn.amount)

        val ovoPoints = registry.parse(
            NotificationInput("ovo.id", "ov-pts", 301L, "OVO Points", "Selamat, kamu mendapat 1.500 OVO Points dari transaksi ini")
        )
        assertEquals(NotificationClassification.UNKNOWN, ovoPoints.classification)
        assertNull(ovoPoints.amount)

        // ShopeePay standalone & Shopee [DOCUMENTED] / [SYNTHETIC_FIXTURE]
        val spTopUp = registry.parse(
            NotificationInput("com.shopeepay.id", "sp-1", 400L, "Isi Saldo Berhasil!", "Top Up ShopeePay sebesar Rp200.000 telah masuk ke akunmu")
        )
        assertEquals(TransactionType.INCOME, spTopUp.proposedType)
        assertEquals(200_000L, spTopUp.amount)

        val spRefund = registry.parse(
            NotificationInput("com.shopee.id", "sp-2", 401L, "Pengembalian Dana", "Pengembalian dana Rp 89.000 telah berhasil masuk ke saldo ShopeePay")
        )
        assertEquals(NotificationClassification.SUCCESSFUL, spRefund.classification)
        assertEquals(TransactionType.INCOME, spRefund.proposedType)
        assertEquals(89_000L, spRefund.amount)

        val shopeeOrderUpdate = registry.parse(
            NotificationInput("com.shopee.id", "sp-3", 402L, "Status Pesanan", "Pesananmu sedang dikirim oleh kurir")
        )
        assertEquals(NotificationClassification.UNKNOWN, shopeeOrderUpdate.classification)
        assertNull(shopeeOrderUpdate.amount)

        assertTrue(
            listOf(
                gopayStandaloneTransfer,
                danaWithdraw,
                danaCashbackCredit,
                ovoIn,
                spTopUp,
                spRefund
            ).none { it.isFormatVerified }
        )
    }

    @Test
    fun `all 8 parser implementations keep isFormatVerified false until real-device verification`() {
        val packages = listOf(
            "com.bca.mybca.omni.android",
            "com.bca",
            "id.co.bankbkemobile.digitalbank",
            "id.bmri.livin",
            "id.co.bri.brimo",
            "com.gojek.app",
            "com.gojek.gopay",
            "id.dana",
            "ovo.id",
            "com.shopeepay.id",
            "com.shopee.id"
        )
        packages.forEach { pkg ->
            val result = registry.parse(
                NotificationInput(pkg, "ver-$pkg", 100L, "Berhasil", "Pembayaran Rp 10.000 berhasil")
            )
            assertFalse("Expected unverified format flag for $pkg", result.isFormatVerified)
        }
    }

    @Test
    fun `merchant names containing Promo, Voucher, Reward and phrase berhasil diproses classify as successful expenses`() {
        val promoMerchant = registry.parse(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "bca-promo-merchant",
                postedAt = 1_780_000_100_000L,
                title = "myBCA",
                body = "Spent 35.000 at Promo Coffee"
            )
        )
        assertEquals(NotificationClassification.SUCCESSFUL, promoMerchant.classification)
        assertEquals(TransactionType.EXPENSE, promoMerchant.proposedType)
        assertEquals(35_000L, promoMerchant.amount)
        assertEquals("Promo Coffee", promoMerchant.merchantOrCounterparty)

        val voucherMerchant = registry.parse(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "bca-voucher-merchant",
                postedAt = 1_780_000_101_000L,
                title = "Pembayaran Berhasil",
                body = "Pembayaran QRIS berhasil ke Voucher Store Rp 25.000"
            )
        )
        assertEquals(NotificationClassification.SUCCESSFUL, voucherMerchant.classification)
        assertEquals(TransactionType.EXPENSE, voucherMerchant.proposedType)
        assertEquals(25_000L, voucherMerchant.amount)
        assertEquals("Voucher Store", voucherMerchant.merchantOrCounterparty)

        val rewardMerchant = registry.parse(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "bca-reward-merchant",
                postedAt = 1_780_000_102_000L,
                title = "myBCA",
                body = "Spent 50.000 at Reward Bakery"
            )
        )
        assertEquals(NotificationClassification.SUCCESSFUL, rewardMerchant.classification)
        assertEquals(TransactionType.EXPENSE, rewardMerchant.proposedType)
        assertEquals(50_000L, rewardMerchant.amount)

        val berhasilDiproses = registry.parse(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "bca-diproses",
                postedAt = 1_780_000_103_000L,
                title = "myBCA",
                body = "Pembayaran QRIS Rp 50.000 berhasil diproses"
            )
        )
        assertEquals(NotificationClassification.SUCCESSFUL, berhasilDiproses.classification)
        assertEquals(TransactionType.EXPENSE, berhasilDiproses.proposedType)
        assertEquals(50_000L, berhasilDiproses.amount)

        // Security guard stays intact even alongside spending words
        val pinGuarded = registry.parse(
            NotificationInput(
                packageName = "com.bca.mybca.omni.android",
                notificationKey = "bca-pin-guard",
                postedAt = 1_780_000_104_000L,
                title = "Keamanan myBCA",
                body = "Jangan berikan PIN atau kode OTP Rp 0 kepada siapapun"
            )
        )
        assertEquals(NotificationClassification.UNKNOWN, pinGuarded.classification)
        assertNull(pinGuarded.amount)
    }
}

