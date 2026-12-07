# Architecture

## Overview

The application follows a clean, offline-first **MVVM + Repository** architecture using Jetpack Compose and Material 3. All data resides locally on the device.

## Planned Layer Separation

1. `presentation`: Compose screens, reusable UI components, Material 3 theme, Navigation Compose routes, ViewModels, immutable UI states.
2. `domain`: Pure Kotlin financial domain models, validation rules, use cases, and balance/planner calculation contracts.
3. `data`: Room database, entities, DAOs, migrations, mappers, DataStore preferences, and repository implementations (introduced in M1+).
4. `notification`: Android `NotificationListenerService`, `NotificationListenerStateStore`, source allowlist, modular local parsers, classification, and bounded deduplication (M3–M4.1; reliability & HyperOS lifecycle documented in [NOTIFICATION_PIPELINE.md](NOTIFICATION_PIPELINE.md)).
5. `planner`: Monthly planning calculations, living budget allowances, scenario isolation, and plan-vs-actual reconciliation (M6–M7).
6. `backup`: Storage Access Framework export/import, `BackupJsonCodec` strict schema & referential validation, atomic `withTransaction` `FULL_REPLACE` / `MERGE` restore across all 14 Room tables (preserving multi-leg transfer groups, shared `sourceFingerprint` fee expenses, and smart empty-DB `FULL_REPLACE` recommendation), and sanitized RFC 4180 `TransactionCsvExporter` (M8–M8.1).
7. `core`: Integer-only IDR formatting (`Long`), `java.time` Indonesian locale formatting, and common result types.

## Core Financial Invariants

- **Monetary Amounts:** Always stored and computed as `Long` whole rupiah (never `Float` or `Double`).
- **Transfers:** Represented distinctly so internal account transfers update account balances without inflating income or expense totals.
- **Actual vs. Planned Separation:** Planned items, scenarios, and budgets never leak into actual transaction totals or analytics.
- **No Cloud / Network:** `android:allowBackup="false"` is configured in `AndroidManifest.xml`, and no network permissions or cloud SDKs are included.

## Toolchain & Compatibility Notes

- **AGP:** `9.1.0` (built-in Kotlin support; legacy `org.jetbrains.kotlin.android` and `kapt` are intentionally omitted).
- **DI & Annotation Processing:** Hilt `2.60.1` with KSP (`2.3.14`).
- **SDK & Release Config:** `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`, permanent `applicationId = "com.archdragonstudio.ludes"`, internal Kotlin `namespace = "com.personalfinance.placeholder"`, app version `1.0.0`, Light/Dark Material 3 palettes (`Theme.kt` + `values-night/themes.xml`).

