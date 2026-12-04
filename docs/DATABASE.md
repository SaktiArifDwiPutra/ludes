# Database Design

> **Status:** Milestone M1 implemented (`AppDatabase` v1, schema exported under `app/schemas/`).

## Core Principles

- **Engine:** Room (SQLite), 100% local (`personal_finance.db`).
- **IDs:** Stable UUID strings (`String`) for exportable/importable entities so backup & restore never depend on auto-increment local row IDs.
- **Money:** All monetary fields use `Long` (whole rupiah for IDR).
- **Timestamps:** Epoch milliseconds (`Long`) in UTC, converted via `ZoneId` for UI display.
- **Migrations:** Explicit Room migrations only via `DatabaseMigrations.ALL_MIGRATIONS`; destructive migration (`fallbackToDestructiveMigration`) is forbidden for user data.

## Implemented Entities (v1)

1. `AccountEntity` (`accounts`) — UUID `id`, `name`, `type` (`BANK`, `EWALLET`, `CASH`, `CUSTOM`), `openingBalance` (`Long`), `openingBalanceDate`, `currency` (`"IDR"`), `isArchived`, `balanceMode` (`MANUAL`, `CALCULATED`, `HYBRID`), nullable `manualBalance`, nullable `lastConfirmedAt`, `createdAt`, `updatedAt`.
2. `CategoryEntity` (`categories`) — Deterministic starter UUIDs (15 Expense + 6 Income seeded on DB creation via `DefaultCategorySeeder`) plus custom UUIDs, `name`, `type` (`INCOME`, `EXPENSE`), `iconKey`, `colorHex`, `isArchived`, `isDefault`, `sortOrder`.
3. `TransactionEntity` (`transactions`) — UUID `id`, `type` (`INCOME`, `EXPENSE`, `TRANSFER`), positive `amount` (`Long`), `description`, nullable `merchant`, `occurredAt`, `accountId` (FK `RESTRICT` -> `accounts.id`), nullable `categoryId` (FK `SET_NULL` -> `categories.id`), `source` (`MANUAL`, `NOTIFICATION`, `IMPORT`), nullable `sourcePackage`, nullable `sourceFingerprint`, nullable `note`, `reviewStatus` (`VERIFIED`, `NEEDS_REVIEW`, `DISMISSED`), `createdAt`, `updatedAt`, nullable `transferGroupId`, nullable `transferDirection` (`OUTGOING`, `INCOMING`), nullable `linkedPlannedItemId`. Transfers are persisted atomically as a linked pair (`OUTGOING` + `INCOMING`) sharing `transferGroupId`; an optional transfer fee is stored as a separate `EXPENSE` row sharing `transferGroupId` so fees appear in expense totals while principal transfers never do.
4. `BalanceAdjustmentEntity` (`balance_adjustments`) — Explicit balance reconciliation deltas (`deltaAmount: Long`) for `HYBRID` accounts (FK `CASCADE` -> `accounts.id`), keeping historical transactions untouched.

## Planned Entities (M3–M8)
5. `CategoryRuleEntity` (M4) — Rule name, keyword/merchant pattern, optional source app, optional transaction type, target `categoryId`, priority, enabled flag.
6. `NotificationSourceEntity` (M3) — Package name, display label, enabled/disabled toggle.
7. `BudgetEntity` (M5/M6) — Category budget limits per period with optional account scope.
8. `FinancialPlanEntity`, `PlannedItemEntity`, `ScenarioEntity` (M6–M7) — Monthly plans, planned income/expense/savings allocations, and isolated what-if scenarios.
9. `SavingsGoalEntity` (M6–M8) — Savings targets and progress links.

