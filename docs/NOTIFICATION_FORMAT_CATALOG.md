# LUDES Notification Format Catalog

This catalog documents Android package identifiers, researched notification patterns, parser behavior, fixture coverage, and real-device verification status across all **8 target Indonesian banking and e-wallet applications**.

> [!IMPORTANT]
> Passing fixture tests (`FIXTURE_TESTED`) does **not** promote a parser to `REAL_DEVICE_VERIFIED`.
> All parsers remain configured with `isFormatVerified = false` until diverse live push notifications from real Android devices have been captured and verified end-to-end. Unverified or ambiguous notifications safely route to the local **Review Queue** without altering balances.

---

## Status Legend

- `RESEARCHED`: Publicly documented app features, notification capabilities, or Android package IDs identified from official/public sources.
- `IMPLEMENTED`: Modular `NotificationParser` implemented, bound in Hilt `NotificationParserModule`, and seeded in `DefaultNotificationSourceSeeder`.
- `FIXTURE_TESTED`: Covered by unit and/or pipeline tests with explicitly labeled evidence fixtures (`[DOCUMENTED]`, `[COMMUNITY_EXAMPLE]`, or `[SYNTHETIC_FIXTURE]`).
- `REAL_DEVICE_VERIFIED`: Observed and verified verbatim in live device `NotificationListenerService` / `Logcat` logs on Android hardware.
- `UNKNOWN / NEEDS_EXAMPLE`: Specific notification payload format has not yet been publicly confirmed with a verbatim Android push notification string; requires live capture on a real device before promoting confidence.

## Evidence Origin Labels

- **`[REAL_DEVICE_VERIFIED]`**: Captured directly from a physical Android device during testing (POCO M7).
- **`[DOCUMENTED]`**: Derived from official provider help pages / bank documentation (e.g., BCA, BRI, Bank Mandiri, SeaBank, GoPay, Shopee official pages). Note: Official bank pages often document alerts, SMS/email bodies, or notification settings rather than exact Android `StatusBarNotification` push strings.
- **`[COMMUNITY_EXAMPLE]`**: Representative wording reported in public Indonesian fintech discussions, help articles, or developer automation references.
- **`[SYNTHETIC_FIXTURE]`**: Clean fixture constructed in tests to validate parser extraction, safety guards, and classification boundaries where exact vendor push phrasing is not guaranteed across app versions/locales.

---

## Summary Matrix

| Target App | Institution | Android Package ID(s) | Parser Class (`parserId`) | Implementation | Verification |
|---|---|---|---|---|---|
| **myBCA / BCA mobile** | BCA | `com.bca.mybca.omni.android`, `com.bca` | `BcaNotificationParser` (`bca`) | `IMPLEMENTED` | Partial `REAL_DEVICE_VERIFIED` (`Spent` pattern) + `FIXTURE_TESTED` (`isFormatVerified = false`) |
| **SeaBank** | SeaBank | `id.co.bankbkemobile.digitalbank` | `SeaBankNotificationParser` (`seabank`) | `IMPLEMENTED` | `RESEARCHED` + `FIXTURE_TESTED` (`isFormatVerified = false`) |
| **DANA** | DANA | `id.dana` | `DanaNotificationParser` (`dana`) | `IMPLEMENTED` | `RESEARCHED` + `FIXTURE_TESTED` (`isFormatVerified = false`) |
| **GoPay / Gojek** | GoPay | `com.gojek.app`, `com.gojek.gopay` | `GoPayNotificationParser` (`gopay`) | `IMPLEMENTED` | `RESEARCHED` + `FIXTURE_TESTED` (`isFormatVerified = false`) |
| **OVO** | OVO | `ovo.id` | `OvoNotificationParser` (`ovo`) | `IMPLEMENTED` | `RESEARCHED` + `FIXTURE_TESTED` (`isFormatVerified = false`) |
| **ShopeePay / Shopee** | ShopeePay | `com.shopeepay.id`, `com.shopee.id` | `ShopeePayNotificationParser` (`shopeepay`) | `IMPLEMENTED` | `RESEARCHED` + `FIXTURE_TESTED` (`isFormatVerified = false`) |
| **Livin' by Mandiri** | Mandiri | `id.bmri.livin` | `MandiriNotificationParser` (`mandiri`) | `IMPLEMENTED` | `RESEARCHED` + `FIXTURE_TESTED` (`isFormatVerified = false`) |
| **BRImo** | BRI | `id.co.bri.brimo` | `BriNotificationParser` (`brimo`) | `IMPLEMENTED` | `RESEARCHED` + `FIXTURE_TESTED` (`isFormatVerified = false`) |

---

## 1. myBCA / BCA mobile (`BcaNotificationParser`)

- **Packages:** `com.bca.mybca.omni.android` (myBCA), `com.bca` (BCA mobile)
- **Sources:** Official BCA myBCA Notification docs (`bca.co.id`), POCO M7 live Logcat (`LudesNotifPipeline`), APKMirror / Google Play listing checks.
- **Known Limitations:** Exact English vs Indonesian push phrasing differs between myBCA email notifications, myBCA push alerts, and BCA mobile alerts; trailing `Saldo Anda: Rp...` strings must not override primary transaction amounts; parenthetical `(Admin: Rp...)` should not be extracted instead of main payment amount.

| Transaction Type | Pattern / Example (Origin) | Expected Extracted Fields | Implementation | Verification |
|---|---|---|---|---|
| Outgoing Spent (EN) | `Spent 10.000 at shoping` (`[REAL_DEVICE_VERIFIED]` on POCO M7) | `SUCCESSFUL`, `EXPENSE`, amount=`10_000L`, merchant=`shoping`, destInst=`null` | `IMPLEMENTED` | `REAL_DEVICE_VERIFIED` |
| Bank Transfer (BI-FAST / BCA) | `Transfer BI-FAST Rp 250.000,00 ke SeaBank ****4321 Budi Santoso berhasil. Ref: TRX99881` (`[SYNTHETIC_FIXTURE]` / `[DOCUMENTED]` phrasing) | `SUCCESSFUL`, `TRANSFER`, amount=`250_000L`, destInst=`SeaBank`, destId=`****4321`, ref=`TRX99881` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Incoming Funds | `m-Info: Ada dana masuk ke rek. *******123 sebesar IDR 1.500.000,00 dari AHMAD REF: TRF8821` (`[COMMUNITY_EXAMPLE]` / `[DOCUMENTED]`) | `SUCCESSFUL`, `INCOME`, amount=`1_500_000L`, counterparty=`AHMAD`, ref=`TRF8821` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| QRIS Payment | `Pembayaran QRIS Berhasil ke MERCHANT ABC sebesar IDR 45.500,00. Saldo Anda saat ini Rp 1.000.000` (`[DOCUMENTED]` / `[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `EXPENSE`, amount=`45_500L`, merchant=`MERCHANT ABC` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Merchant / Bill Payment (+ Admin Fee note) | `Transaksi Berhasil. Pembayaran ke PLN PREPAID sebesar IDR 100.000,00 (Admin: Rp2.500,00)` (`[COMMUNITY_EXAMPLE]`) | `SUCCESSFUL`, `EXPENSE`, amount=`100_000L`, merchant=`PLN PREPAID` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Top-Up to E-Wallet | `Top Up OVO sebesar Rp 150.000 ke ****5678 berhasil` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `TRANSFER`, amount=`150_000L`, destInst=`OVO`, destId=`****5678` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Refund / Cashback Credit | `Pengembalian dana sebesar Rp 75.000 berhasil masuk ke rekening Anda` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `INCOME`, amount=`75_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Admin Fee Debit | `Biaya admin bulanan sebesar Rp 15.000 berhasil didebit` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `EXPENSE`, amount=`15_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Failed / Pending / Balance / Promo / OTP | `Transfer Gagal Rp 100.000` / `Info Saldo: Saldo Anda Rp 500.000` / `Kode OTP 456789` (`[SYNTHETIC_FIXTURE]`) | `FAILED` / `PENDING` / `BALANCE` / `PROMOTION` / `UNKNOWN` (OTP suppressed) | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Native push variations across app updates | Regional & locale push variants (`[UNKNOWN / NEEDS_EXAMPLE]`) | Routed to Review Queue safely when partial | `IMPLEMENTED` | `UNKNOWN / NEEDS_EXAMPLE` |

---

## 2. SeaBank (`SeaBankNotificationParser`)

- **Package:** `id.co.bankbkemobile.digitalbank`
- **Sources:** Official SeaBank Indonesia docs (`seabank.co.id` transfer & top-up help articles) + fintech notification format references.
- **Known Limitations:** Live Android notification payloads from `id.co.bankbkemobile.digitalbank` have not yet been captured on a physical device; `Bunga cair` / interest wording is modeled conservatively as `[SYNTHETIC_FIXTURE]` and remains unverified.

| Transaction Type | Pattern / Example (Origin) | Expected Extracted Fields | Implementation | Verification |
|---|---|---|---|---|
| Incoming Transfer | `Transfer Masuk Berhasil! Kamu telah menerima dana sebesar Rp500.000 dari BEYOND AHMAD melalui BI-FAST` (`[DOCUMENTED]` / `[COMMUNITY_EXAMPLE]`) | `SUCCESSFUL`, `INCOME`, amount=`500_000L`, counterparty=`BEYOND AHMAD` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Outgoing Bank Transfer | `Transfer Rp 300.000 ke BCA ****8899 a.n. Rina berhasil` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `TRANSFER`, amount=`300_000L`, destInst=`BCA`, destId=`****8899` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| E-Wallet Top-Up from SeaBank | `Top Up Berhasil! Pengisian saldo DANA sebesar Rp100.000 ke nomor 0812******** telah berhasil` (`[DOCUMENTED]` / `[COMMUNITY_EXAMPLE]`) | `SUCCESSFUL`, `TRANSFER`, amount=`100_000L`, destInst=`DANA` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Merchant / QRIS Payment | `Pembayaran QRIS di Fore Coffee sebesar Rp 29.000 berhasil` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `EXPENSE`, amount=`29_000L`, merchant=`Fore Coffee` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Daily Interest / Refund / Cashback | `Bunga cair Rp 1.250 telah dikreditkan ke rekening SeaBank` / `Refund Rp 50.000 berhasil masuk` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `INCOME`, amount=`1_250L` / `50_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Failed / Pending / Balance / Promo | Standard Indonesian & English keywords (`[SYNTHETIC_FIXTURE]`) | Non-transaction / non-success classifications | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Live SeaBank device capture | Exact production push title/body layout (`[UNKNOWN / NEEDS_EXAMPLE]`) | Safely queued when unrecognized | `IMPLEMENTED` | `UNKNOWN / NEEDS_EXAMPLE` |

---

## 3. Livin' by Mandiri (`MandiriNotificationParser`)

- **Package:** `id.bmri.livin`
- **Sources:** Official Bank Mandiri push notification settings documentation (`bankmandiri.co.id`), APKMirror (`id.bmri.livin`), Indonesian banking receipt & transaction alert guides.
- **Known Limitations:** Bank Mandiri allows users to configure minimum push notification thresholds (default or `Rp0`) inside app settings; exact verbatim Android push titles/bodies are not publicly documented by Mandiri and await physical-device capture.

| Transaction Type | Pattern / Example (Origin) | Expected Extracted Fields | Implementation | Verification |
|---|---|---|---|---|
| Outgoing Bank Transfer | `Transfer berhasil ke BRI ****5544 sebesar Rp 450.000. Ref: MDR1029` (`[COMMUNITY_EXAMPLE]` / `[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `TRANSFER`, amount=`450_000L`, destInst=`BRI`, destId=`****5544`, ref=`MDR1029` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Incoming Funds | `Dana masuk sebesar Rp 2.000.000 dari PT Nusantara telah dikreditkan` (`[DOCUMENTED]` / `[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `INCOME`, amount=`2_000_000L`, counterparty=`PT Nusantara` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Virtual Account / Merchant / QRIS | `Pembayaran Virtual Account PLN sebesar Rp 215.000 berhasil` / `Pembayaran QRIS di Indomaret Rp 38.000 berhasil` (`[COMMUNITY_EXAMPLE]` / `[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `EXPENSE`, amount=`215_000L` / `38_000L`, merchant=`Indomaret` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| E-Wallet Top-Up | `Top Up GoPay sebesar Rp 100.000 berhasil` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `TRANSFER`, amount=`100_000L`, destInst=`GoPay` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Admin Fee Debit | `Biaya admin bulanan Rp 12.500 berhasil didebit` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `EXPENSE`, amount=`12_500L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Refund / Cashback Credit | `Pengembalian dana Rp 60.000 berhasil masuk ke rekening` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `INCOME`, amount=`60_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Live Livin' device capture | Exact production push notification wording (`[UNKNOWN / NEEDS_EXAMPLE]`) | Requires real device log verification | `IMPLEMENTED` | `UNKNOWN / NEEDS_EXAMPLE` |

---

## 4. BRImo (`BriNotificationParser`)

- **Package:** `id.co.bri.brimo`
- **Sources:** Official BRI (`bri.co.id`) BRImo transaction notification / QRIS Transfer / BI-FAST / BRIVA docs + Android package reference (`id.co.bri.brimo`).
- **Known Limitations:** BRI transaction alerts can also be configured via WhatsApp/SMS externally; LUDES intentionally monitors only push notifications from `id.co.bri.brimo` (never personal messaging apps). Note the distinction between **Pembayaran QRIS** (`EXPENSE`) vs **QRIS Transfer** (`TRANSFER`). Live push wording from `id.co.bri.brimo` still needs real-device capture.

| Transaction Type | Pattern / Example (Origin) | Expected Extracted Fields | Implementation | Verification |
|---|---|---|---|---|
| Outgoing Transfer / QRIS Transfer | `Transfer BI-FAST ke Mandiri ****1122 sebesar Rp 350.000 berhasil` / `QRIS Transfer ke DANA sebesar Rp 80.000 berhasil` (`[DOCUMENTED]` feature / `[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `TRANSFER`, amount=`350_000L` / `80_000L`, destInst=`Mandiri` / `DANA` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Incoming Transfer | `Uang masuk sebesar Rp 1.250.000 dari Siti Rahma berhasil` (`[COMMUNITY_EXAMPLE]` / `[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `INCOME`, amount=`1_250_000L`, counterparty=`Siti Rahma` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| QRIS / BRIVA / Merchant Payment | `Pembayaran BRIVA Tokopedia sebesar Rp 180.000 berhasil` / `Pembayaran QRIS di Warung Makan Rp 25.000 berhasil` (`[DOCUMENTED]` feature / `[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `EXPENSE`, amount=`180_000L` / `25_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| E-Wallet Top-Up | `Top Up ShopeePay sebesar Rp 75.000 berhasil` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `TRANSFER`, amount=`75_000L`, destInst=`ShopeePay` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Admin Fee / Refund | `Biaya admin Rp 6.500 berhasil` / `Refund transaksi Rp 40.000 diterima` (`[SYNTHETIC_FIXTURE]`) | `EXPENSE` / `INCOME`, exact `Long` amounts | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Live BRImo device capture | Exact production push notification wording (`[UNKNOWN / NEEDS_EXAMPLE]`) | Requires real device log verification | `IMPLEMENTED` | `UNKNOWN / NEEDS_EXAMPLE` |

---

## 5. DANA (`DanaNotificationParser`)

- **Package:** `id.dana`
- **Sources:** Public Indonesian e-wallet notification patterns & Google Play package `id.dana`.
- **Known Limitations:** Real-device notifications from `id.dana` have not yet been captured; promotional notifications mentioning cashback percentages (`Cashback 50% voucher`) are treated as `PROMOTION` whereas settled credits (`Cashback Rp 10.000 telah diterima`) are parsed as `INCOME`.

| Transaction Type | Pattern / Example (Origin) | Expected Extracted Fields | Implementation | Verification |
|---|---|---|---|---|
| Top-Up Received | `Top Up Berhasil! Saldo DANA kamu bertambah Rp150.000 dari SeaBank` (`[COMMUNITY_EXAMPLE]`) | `SUCCESSFUL`, `INCOME`, amount=`150_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| P2P Incoming | `Yeay, Uang Diterima! Kamu berhasil menerima saldo sebesar Rp75.000 dari Siska Amelia` (`[COMMUNITY_EXAMPLE]`) | `SUCCESSFUL`, `INCOME`, amount=`75_000L`, counterparty=`Siska Amelia` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Outgoing Bank Transfer / Withdraw | `Tarik saldo DANA ke BCA ****4321 sebesar Rp 500.000 berhasil` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `TRANSFER`, amount=`500_000L`, destInst=`BCA`, destId=`****4321` (queued to review unless `HIGH` ownership confirmed!) | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Merchant / QRIS Payment | `Pembayaran QRIS di Alfamart sebesar Rp 42.000 berhasil` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `EXPENSE`, amount=`42_000L`, merchant=`Alfamart` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Refund / Cashback Credit | `Refund Rp 25.000 telah masuk ke saldo DANA` / `Cashback Rp 5.000 diterima` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `INCOME`, amount=`25_000L` / `5_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Pending / Promo | `Transfer Rp 50.000 sedang diproses` / `Cashback 50% voucher untukmu` (`[SYNTHETIC_FIXTURE]`) | `PENDING` / `PROMOTION` | `IMPLEMENTED` | `FIXTURE_TESTED` |

---

## 6. GoPay (`GoPayNotificationParser`)

- **Packages:** `com.gojek.app` (Gojek), `com.gojek.gopay` (standalone GoPay app — verified via Google Play / Uptodown package references).
- **Sources:** Official GoPay support documentation (`gopay.co.id`), standalone app listing (`com.gojek.gopay`), and Indonesian transaction notification examples.
- **Known Limitations:** Loyalty points (`GoPay Coins` without `Rp`/`IDR`) must not be parsed as rupiah; external bank transfers must only become internal transfers with `HIGH` `AccountOwnershipMatcher` match.

| Transaction Type | Pattern / Example (Origin) | Expected Extracted Fields | Implementation | Verification |
|---|---|---|---|---|
| Merchant / GoFood / QRIS Payment | `Pembayaran di Kopi Kenangan sebesar Rp32.000 berhasil` (`[COMMUNITY_EXAMPLE]`) | `SUCCESSFUL`, `EXPENSE`, amount=`32_000L`, merchant=`Kopi Kenangan` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Top-Up Received | `Top Up GoPay Rp50.000 via Bank Transfer berhasil` (`[COMMUNITY_EXAMPLE]`) | `SUCCESSFUL`, `INCOME`, amount=`50_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Incoming Transfer | `Asik, saldo masuk! Kamu berhasil menerima transfer sebesar Rp250.000 dari GoPay User` (`[COMMUNITY_EXAMPLE]`) | `SUCCESSFUL`, `INCOME`, amount=`250_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Outgoing Bank Transfer (`com.gojek.gopay`) | `Transfer GoPay ke Mandiri ****3322 sebesar Rp 200.000 berhasil` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `TRANSFER`, amount=`200_000L`, destInst=`Mandiri`, destId=`****3322` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Refund / Cashback Credit | `Pengembalian dana (Refund) Rp 18.000 berhasil masuk ke saldo GoPay` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `INCOME`, amount=`18_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| GoPay Coins (non-IDR) | `Selamat! Kamu mendapatkan 2.500 GoPay Coins` (`[SYNTHETIC_FIXTURE]`) | `UNKNOWN` (amount=`null`, loyalty points ignored) | `IMPLEMENTED` | `FIXTURE_TESTED` |

---

## 7. OVO (`OvoNotificationParser`)

- **Package:** `ovo.id`
- **Sources:** Public Indonesian OVO notification patterns and Android package reference `ovo.id`.
- **Known Limitations:** Distinguish `OVO Cash` (`Rp...`) from `OVO Points` (no `Rp`/`IDR` currency indicator); live push notifications await physical-device capture.

| Transaction Type | Pattern / Example (Origin) | Expected Extracted Fields | Implementation | Verification |
|---|---|---|---|---|
| Top-Up Received | `Top Up OVO senilai Rp100.000 berhasil. Saldo OVO Cash kamu kini telah diperbarui` (`[COMMUNITY_EXAMPLE]`) | `SUCCESSFUL`, `INCOME`, amount=`100_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Incoming Transfer | `Berhasil! OVO Cash sebesar Rp75.000 telah diterima dari pengiriman dana rekanmu` (`[COMMUNITY_EXAMPLE]`) | `SUCCESSFUL`, `INCOME`, amount=`75_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Merchant / QRIS Payment | `Pembayaran di Grab sebesar Rp 48.000 berhasil` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `EXPENSE`, amount=`48_000L`, merchant=`Grab` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Outgoing Bank Transfer | `Transfer OVO ke BCA ****7788 sebesar Rp 120.000 berhasil` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `TRANSFER`, amount=`120_000L`, destInst=`BCA`, destId=`****7788` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Balance Inquiry | `Info Saldo: Saldo Anda saat ini Rp 750.000` (`[SYNTHETIC_FIXTURE]`) | `BALANCE`, amount=`750_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| OVO Points (non-IDR) | `Selamat, kamu mendapat 1.500 OVO Points dari transaksi ini` (`[SYNTHETIC_FIXTURE]`) | `UNKNOWN` (amount=`null`, loyalty points ignored) | `IMPLEMENTED` | `FIXTURE_TESTED` |

---

## 8. ShopeePay / Shopee (`ShopeePayNotificationParser`)

- **Packages:** `com.shopeepay.id` (standalone ShopeePay app), `com.shopee.id` (Shopee Indonesia super app — verified via Google Play / Aptoide / APKPure references).
- **Sources:** Official Shopee Help Center (`shopee.co.id` ShopeePay top-up, transfer, and refund guides).
- **Known Limitations:** Both `com.shopee.id` (commerce promos/shipping updates) and `com.shopeepay.id` can emit notifications; non-financial e-commerce notifications from `com.shopee.id` cleanly classify as `PROMOTION` or `UNKNOWN` so they never create financial transactions. Live device verification pending.

| Transaction Type | Pattern / Example (Origin) | Expected Extracted Fields | Implementation | Verification |
|---|---|---|---|---|
| Top-Up / Isi Saldo | `Isi Saldo Berhasil! Top Up ShopeePay sebesar Rp200.000 telah masuk ke akunmu` (`[DOCUMENTED]` / `[COMMUNITY_EXAMPLE]`) | `SUCCESSFUL`, `INCOME`, amount=`200_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Incoming Transfer | `Dana Masuk! Kamu telah menerima transfer saldo ShopeePay sebesar Rp120.000` (`[DOCUMENTED]` / `[COMMUNITY_EXAMPLE]`) | `SUCCESSFUL`, `INCOME`, amount=`120_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Merchant / QRIS / Shopee Checkout | `Pembayaran QRIS ShopeePay di Mixue sebesar Rp 24.000 berhasil` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `EXPENSE`, amount=`24_000L`, merchant=`Mixue` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Outgoing Bank Transfer | `Transfer ShopeePay ke SeaBank ****4321 sebesar Rp 150.000 berhasil` (`[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `TRANSFER`, amount=`150_000L`, destInst=`SeaBank`, destId=`****4321` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Order Refund | `Pengembalian dana Rp 89.000 telah berhasil masuk ke saldo ShopeePay` (`[DOCUMENTED]` feature / `[SYNTHETIC_FIXTURE]`) | `SUCCESSFUL`, `INCOME`, amount=`89_000L` | `IMPLEMENTED` | `FIXTURE_TESTED` |
| Non-financial Shopee Order Update | `Pesananmu sedang dikirim oleh kurir` (`[SYNTHETIC_FIXTURE]`) | `UNKNOWN` (ignored safely, no transaction created) | `IMPLEMENTED` | `FIXTURE_TESTED` |

---

## Unknown Formats & Privacy Guarantees

1. **Zero network egress:** No researched catalog data, notifications, parsed fields, or diagnostic counters ever leave the device.
2. **Auth/OTP guard:** Notifications containing OTP/PIN/verification codes (`otp`, `kode verifikasi`, `jangan berikan`, `pin`, `cvv`) immediately return `NotificationClassification.UNKNOWN` with `amount = null` before entering Review Queue persistence.
3. **Unknown format safety:** If an enabled source sends an unfamiliar notification lacking clear transaction markers or a valid IDR amount, `NotificationParser` returns `NotificationClassification.UNKNOWN` (or `QueuedForReview` with empty guessed fields if partially matched). Account balances are **never** mutated from unverified or ambiguous notifications.
4. **External vs Internal Transfer Safety:** Outgoing bank/wallet transfer candidates only auto-create linked internal transfers when `isFormatVerified = true` AND `AccountOwnershipMatcher` resolves `OwnershipConfidence.HIGH` on explicitly user-verified account identifiers. Unverified formats or unmapped external destinations always route safely to the Review Queue.
5. **Context-Aware Promo / Status Guard:** Word-boundary and merchant-clause filtering prevent merchant names containing words like `Promo`, `Voucher`, or `Reward`, or settled phrases like `berhasil diproses`, from being misclassified as `PROMOTION` or `PENDING` and dropped.

