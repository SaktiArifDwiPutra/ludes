# Database Design (Planned for M1+)

> **Status:** Design blueprint ahead of Milestone M1 implementation.

## Core Principles

- **Engine:** Room (SQLite), 100% local.
- **IDs:** Stable UUID strings (`String`) for exportable/importable entities so backup & restore never depend on auto-increment local row IDs.
- **Money:** All monetary fields use `Long` (whole rupiah for IDR).
- **Timestamps:** Epoch milliseconds (`Long`) in UTC, converted via `ZoneId` for UI display. Notification delivery time and extracted transaction time are stored separately when applicable.
- **Migrations:** Explicit Room migrations only; destructive migration (`fallbackToDestructiveMigration`) is forbidden for user data.

## Planned Entities

1. `AccountEntity` — Name, type (`BANK`, `EWALLET`, `CASH`, `CUSTOM`), opening balance (`Long`), opening balance date, currency (`"IDR"`), active/archived flag, balance mode (`MANUAL`, `CALCULATED`, `HYBRID`), optional manual confirmed balance + timestamp.
2. `CategoryEntity` — UUID, name, type (`INCOME`, `EXPENSE`), icon key, color token, archived flag, starter/custom flag.
3. `TransactionEntity` — UUID, type (`INCOME`, `EXPENSE`, `TRANSFER`), amount (`Long`), description, merchant, `occurredAt`, `accountId`, nullable `categoryId`, source (`MANUAL`, `NOTIFICATION`, `IMPORT`), nullable `sourcePackage`, nullable `sourceFingerprint`, nullable `note`, `reviewStatus`, `createdAt`, `updatedAt`, nullable `transferGroupId`, nullable `linkedPlannedItemId`.
4. `BalanceAdjustmentEntity` — Explicit balance correction records for `HYBRID` accounts instead of mutating historical transactions.
5. `CategoryRuleEntity` (M4) — Rule name, keyword/merchant pattern, optional source app, optional transaction type, target `categoryId`, priority, enabled flag.
6. `NotificationSourceEntity` (M3) — Package name, display label, enabled/disabled toggle.
7. `BudgetEntity` (M5/M6) — Category budget limits per period with optional account scope.
8. `FinancialPlanEntity`, `PlannedItemEntity`, `ScenarioEntity` (M6–M7) — Monthly plans, planned income/expense/savings allocations, and isolated what-if scenarios.
9. `SavingsGoalEntity` (M6–M8) — Savings targets and progress links.

