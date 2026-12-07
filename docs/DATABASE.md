# Database Design

> **Status:** Milestone M6.1 implemented (`AppDatabase` v7 with `MIGRATION_1_2` through `MIGRATION_6_7`; schema exported under `app/schemas/`).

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
5. `NotificationSourceEntity` (`notification_sources`, v2; expanded in v5 via `MIGRATION_4_5`) — Monitored app allowlist (`packageName`, `displayName`, `institutionName`, `isEnabled`, `isFormatVerified`, optional `defaultAccountId` FK `SET_NULL` -> `accounts.id`) covering all 8 target banking & e-wallet apps across 11 verified package IDs.
6. `AccountOwnershipEntity` (`account_ownership_identifiers`, v2) — User-registered ownership identifiers (`institutionName`, `packageName`, `ownerName`, `accountIdentifier`, `maskedIdentifier`, `alias`, explicit `isVerified`, FK `CASCADE` -> `accounts.id`).
7. `NotificationCandidateEntity` (`notification_review_candidates`, v2) — Isolated review queue keeping uncertain/unverified notifications separate from confirmed transactions and balances.
8. `NotificationDedupEntity` (`notification_dedup_records`, v2) — SHA-256 fingerprints, reference numbers, Android notification keys, and cross-app `transferPairKey` timestamps.
9. `CategoryRuleEntity` (`category_rules`, v4) — Local keyword/merchant auto-categorization rules with `priority`, optional `sourcePackage` / `transactionType`, `isEnabled`, and FK `CASCADE` -> `categories.id`.
10. `FinancialPlanEntity` (`financial_plans`, v6; expanded scenario usage in M7) — Monthly financial plan periods (`periodYear`, `periodMonth`, `startDateMillis`, `endDateMillis`, `startingFunds`, `status`, `isPrimary`, `parentPlanId`, `livingBudgetAmount`, `emergencyReserveAmount`, `rolloverEnabled`, `rolloverAmount`, `livingBudgetCategoryIdsCsv`) strictly isolated from the actual transaction ledger. `isPrimary = true` identifies active monthly plans, while `isPrimary = false` with `parentPlanId` stores isolated what-if scenario clones without changing any schema columns.
11. `PlannedItemEntity` (`planned_items`, v6; reconciliation linking in M7) — Planned future income (`EXPECTED`/`RECEIVED`/`UNCERTAIN`/`CANCELLED`), consumption expenses (`MANDATORY`/`NEEDS`/`WANTS`), and savings allocations (`SAVINGS`) belonging to a plan (`FK CASCADE` -> `financial_plans.id`). `linkedTransactionId` stores the paired actual `TransactionEntity.id` for 1-to-1 Plan-vs-Actual reconciliation (paired with `transactions.linkedPlannedItemId`).
12. `CalculationSheetEntity` (`calculation_sheets`, v7) — User financial calculation notebook (`id`, `title`, `description`, nullable `linkedPlanId` FK `SET_NULL` -> `financial_plans.id`, timestamps) strictly isolated from real transactions and balances.
13. `CalculationBlockEntity` (`calculation_blocks`, v7) — Ordered calculation sections (`sheetId` FK `CASCADE` -> `calculation_sheets.id`, `sortOrder`, `title`, `description`, nullable `sourceBlockId` for sequential balance linking, optional `scheduledStartDateMillis`/`scheduledEndDateMillis`, `reminderEnabled`).
14. `CalculationLineEntity` (`calculation_lines`, v7) — Individual hybrid calculation lines preserving verbatim `rawText`, optional `explicitMinAmount`/`explicitMaxAmount` range bounds, `sortOrder`, optional line-level schedule/reminder fields, and `FK CASCADE` -> `calculation_blocks.id`.

## Planned Entities (M7–M8)
15. `BudgetEntity` (M7/M8) — Category budget limits per period with optional account scope.
16. `ScenarioEntity` (M7) — Cloned alternative what-if scenarios referencing a primary plan.
17. `SavingsGoalEntity` (M7–M8) — Savings targets and progress links.

