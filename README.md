# LUDES — Offline Personal Finance Manager

> **Status:** Milestone M9 Complete (Polish & Reliability — `v1.0.0`)
> **Platform:** Native Android (Kotlin, Jetpack Compose, Material 3, Room, Hilt, Coroutines)
> **Data Storage:** 100% offline / local-first (`android:allowBackup="false"`, zero network permissions, zero cloud sync)

**LUDES** is an offline-first Android personal finance application built for Indonesian Rupiah (`IDR` integer `Long` minor units), Indonesian date formatting, automatic local notification parsing, isolated financial planning & calculation sheets, and encrypted-free transparent local JSON/CSV backup & restore.

## Implemented Capabilities

- **Accounts & Balances (M1):** Manual, Calculated, and Hybrid account modes for Banks (BCA, SeaBank, Mandiri, BRI), E-Wallets (DANA, GoPay, OVO, ShopeePay), Cash, and Custom ledgers with non-destructive balance adjustments.
- **Transactions & Transfers (M2):** Income/expense CRUD, atomic 2-leg internal transfers (excluded from income/expense analytics) with optional transfer fee expenses, date-grouped ledger, search, multi-filters, and form validation.
- **Notification Detection & Review Queue (M3–M4.1 + Reliability Fix):** `NotificationListenerService` with live binding status tracking (`NotificationListenerStateStore`), HyperOS/Android background & Autostart guidance + manual `requestRebind`, modular parsers for 8 Indonesian banking/e-wallet apps, multi-signal + bounded `androidNotificationKey` deduplication, ownership confidence matching, category auto-rules (`CategoryRuleMatcher`), and learn-from-correction prompts.
- **Dashboard & Analytics (M5–M5.1):** Responsive Overview dashboard, period filters, Compose `Canvas` cashflow trend charts, category breakdown with basis-point precision, and top merchant summaries strictly from actual non-dismissed records.
- **Financial Calculation Sheet & Planner (M6–M7):** Hybrid multiline Financial Calculation Sheet (`CalculationSheetEngine` supporting `+`/`-`, explicit ranges, linked blocks, calendar scheduling, undo/redo), Monthly Living Budget with emergency reserve separation and daily/weekly allowances, isolated Scenario cloning & side-by-side comparison, and 1-to-1 Plan-vs-Actual reconciliation.
- **Backup & Restore (M8–M8.1):** Versioned JSON full backup/restore across all 14 Room tables and local settings via Android Storage Access Framework (`CreateDocument` / `OpenDocument`), strict schema & FK validation (`BackupJsonCodec`), atomic `withTransaction` `FULL_REPLACE` and `MERGE` (safe whole-transfer-group deduplication), and RFC 4180 formula-sanitized `TransactionCsvExporter`.
- **Polish & Accessibility (M9):** `LUDES` launcher branding, Light & Dark Material 3 palettes (`values` + `values-night` splash/window themes, semantic contrast tokens), loading/empty/error states, TalkBack heading/live-region semantics, `v1 -> v7` migration coverage, and E2E Compose smoke tests.

## App Metadata

- **App Name:** `LUDES`
- **Application ID:** `com.archdragonstudio.ludes` (permanent Android package ID; legacy installs using `com.personalfinance.placeholder` migrate via JSON Backup & Restore and must re-grant Notification Listener permission)
- **Internal Kotlin Namespace:** `com.personalfinance.placeholder`
- **Version:** `1.0.0` (`versionCode = 1`)
- **Min / Target / Compile SDK:** `26` / `36` / `36`
- **Database Schema:** Room SQLite v7 (`DATABASE_VERSION = 7`, non-destructive `MIGRATION_1_2`..`MIGRATION_6_7`)

## Documentation

- [User Guide](docs/USER_GUIDE.md)
- [Architecture](docs/ARCHITECTURE.md)
- [Database Schema & Migrations](docs/DATABASE.md)
- [Implementation Roadmap](docs/ROADMAP.md)
- [Calculation Sheet Syntax](docs/CALCULATION_SHEET_SYNTAX.md)
- [Notification Detection & Ownership](docs/NOTIFICATIONS_AND_OWNERSHIP.md)
- [Notification Format Catalog](docs/NOTIFICATION_FORMAT_CATALOG.md)
- [Notification Pipeline & HyperOS Guide](docs/NOTIFICATION_PIPELINE.md)

## Build & Verification

Ensure `JAVA_HOME` points to JDK 17–25 (for example `D:\Android Studio\jbr`) and `local.properties` sets `sdk.dir`:

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug compileDebugAndroidTestKotlin --max-workers=2 --console=plain
```
