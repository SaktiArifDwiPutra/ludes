# Personal Finance Manager --- Project Brief & Agent Instructions

> Primary working document for Antigravity. Read this document before
> making code changes. Treat it as the source of truth for product
> requirements, technical constraints, and implementation order.
>
> **Status:** Product definition / implementation brief\
> **Target:** Native Android, personal use\
> **Platform:** Kotlin\
> **Data:** 100% local/offline, no backend or account system\
> **App name:** Not decided. Do not hard-code a final product name into
> the UI or package metadata; use a temporary placeholder.

------------------------------------------------------------------------

## 1. Instructions for Antigravity

You are acting as a senior Android engineer and implementation agent.
Build the Personal Finance Manager described in this document.

### Working process

1.  **Audit the project first.** Inspect the repository structure,
    Gradle configuration, Kotlin and Android Gradle Plugin versions,
    package name, modules, and existing code. Do not delete or overwrite
    useful existing work.
2.  If the repository is empty, create a clean native Android project
    using Kotlin and Jetpack Compose.
3.  Create or update technical documentation such as `README.md`,
    `docs/ARCHITECTURE.md`, `docs/DATABASE.md`, and `docs/ROADMAP.md`
    when useful.
4.  Implement incrementally according to the milestones. Do not attempt
    to build every feature in one large change.
5.  Before each milestone, provide a concise plan, files expected to
    change, and acceptance criteria.
6.  After implementation, run the available build and tests. Fix
    regressions caused by your changes before moving forward.
7.  Never claim a feature is complete if it is only a dummy UI, mock
    data, a button without an action, or logic that is not connected to
    the database.
8.  For small unspecified decisions, choose a simple, stable,
    maintainable Android solution consistent with offline-first
    principles. Document the decision.
9.  For major decisions affecting financial data integrity, database
    schema, or transaction behavior, explain the options and request
    confirmation before making a difficult-to-reverse choice.
10. Keep the app usable without internet. Do not add cloud services,
    third-party analytics, login, ads, or online synchronization.
11. Do not ask the user to repeat information already included in this
    document.
12. Do not stop after producing a plan. After the audit and a reasonable
    plan, proceed with the current milestone unless a major decision
    requires confirmation.

### Quality principles

-   Prioritize financial data correctness over animations or decoration.
-   Prevent duplicate transactions.
-   Never count an internal transfer as income or expense.
-   Keep actual data separate from planned data.
-   Store monetary amounts as integer minor units (for IDR, whole
    rupiah) using `Long`, never `Float` or `Double`.
-   Use consistent date/time handling and clearly define transaction
    timestamps.
-   Use Room migrations for schema changes. Never use destructive
    migration for user data.
-   Provide empty, loading, and error states, and confirmations for
    destructive actions.
-   Make the UI responsive across Android screen sizes and support
    Indonesian Rupiah formatting.

------------------------------------------------------------------------

## 2. Product overview

This app is a **Personal Finance Manager** for tracking and planning
personal finances in one place.

It has two major domains:

1.  **Financial Tracking** --- records transactions that actually
    happened, either automatically from notifications or through manual
    entry.
2.  **Financial Planning** --- plans future income and expenses,
    estimates remaining money, creates a living budget, and simulates
    financial decisions.

The app is intended for personal use by the device owner. All data is
stored locally. Users can export backups to files and import them later
if the app is uninstalled, the device is replaced, or data needs to be
restored.

### Confirmed product decisions

  -----------------------------------------------------------------------
  Area                                Decision
  ----------------------------------- -----------------------------------
  Target users                        Personal use

  Platform                            Native Android

  Main language                       Kotlin

  UI                                  Jetpack Compose + Material 3

  Storage                             100% offline/local-first

  Database                            Room (SQLite)

  Backup                              Manual file export and import

  Transaction sources                 Notifications + manual entry

  Financial accounts                  Support manual balance tracking and
                                      transaction-based balance updates

  Categorization                      Hybrid: local rules + learning from
                                      user corrections

  Visual direction                    Modern, minimal, clean,
                                      fintech-inspired

  Backend                             None

  Login/account system                None

  Cloud sync                          None
  -----------------------------------------------------------------------

### Main goals

-   Reduce the need to enter every transaction manually.
-   Combine records from bank accounts, e-wallets, and cash.
-   Help users understand spending patterns.
-   Help users calculate next month's needs and remaining money.
-   Make data portable and recoverable through backups.

### Non-goals

-   This is not a mobile banking app.
-   It does not initiate transfers or payments.
-   It does not directly access bank accounts.
-   It must never request bank usernames, passwords, PINs, or OTPs.
-   It cannot guarantee detection of transactions for which no
    notification is delivered.
-   It must not send notification content or financial data to a server.

------------------------------------------------------------------------

## 3. Navigation and main screens

Use a bottom navigation bar for five main areas. Settings can be
accessed from the Home screen or toolbar menu.

### 3.1 Home

Show a summary for the selected period:

-   Actual income this month.
-   Actual expenses this month.
-   Net difference.
-   Recorded balances across accounts.
-   Budget usage.
-   Recent transactions.
-   Largest expense category.
-   A summary of the current/next month's financial plan.
-   Quick action to add a manual transaction.

Combined balances must be clearly labeled and should only include
accounts with known balances. Do not imply that calculated balances are
guaranteed to match the bank or e-wallet provider if notifications may
have been missed.

### 3.2 Transactions

Features:

-   List all actual transactions.
-   Add manual income or expense.
-   Edit and delete transactions.
-   Filter by date, account, category, source, and type.
-   Search merchant or description.
-   Filter automatic and manual transactions.
-   Mark transactions for review.
-   Transaction details, including notification source when available.
-   Detect and handle possible duplicates.

Each transaction should contain at least:

-   Type: income, expense, or transfer.
-   Amount.
-   Description/merchant.
-   Date and time.
-   Source account.
-   Category (optional for transfers).
-   Note.
-   Input source: manual or notification.
-   Review/verification status.
-   Safe and minimal source metadata.

### 3.3 Analytics

Show:

-   Income vs. expense chart.
-   Expenses by category chart.
-   Category percentages.
-   Daily, weekly, and monthly trends.
-   Largest spending categories.
-   Most frequent merchants.
-   Comparison with previous periods.
-   Period and account filters.

Use actual data only, not planned items. Internal transfers must not be
included in income or expense totals.

### 3.4 Accounts

Users can create accounts/wallets such as:

-   BCA / myBCA
-   SeaBank
-   DANA
-   GoPay
-   OVO
-   ShopeePay
-   Cash
-   Custom accounts

Each account has:

-   Name.
-   Account type: bank, e-wallet, cash, or custom.
-   Opening balance.
-   Opening balance date.
-   Currency (MVP can support IDR only, but avoid a schema that prevents
    future expansion).
-   Active/archived status.
-   Balance management mode.

Balance management modes:

-   **Manual:** user updates the balance.
-   **Calculated:** balance is calculated from the opening balance and
    recorded transactions.
-   **Hybrid:** calculated balance can be corrected through explicit
    balance adjustments, rather than silently editing historical
    transactions.

Do not claim that an account balance is the provider's official live
balance. It is an estimate based on entered or detected data.

### 3.5 Planner

See Section 7 for the Financial Planner requirements.

### 3.6 Settings

Include:

-   Notification access settings.
-   List of notification source apps being monitored.
-   Categories and category rules.
-   Backup and restore.
-   Format and theme preferences.
-   Privacy settings.
-   App information and database version.

------------------------------------------------------------------------

## 4. Automatic Transaction Detection

### 4.1 Technology

Use Android `NotificationListenerService`.

Register the service correctly in Android Manifest. The user must
explicitly grant Notification Access through Android Settings. Explain
why the permission is needed before opening the system settings page.

### 4.2 Processing flow

1.  Android delivers a notification event.
2.  Check the source app package name.
3.  Confirm that the user has enabled monitoring for that source.
4.  Extract only the text required for parsing.
5.  Run a source-specific local parser.
6.  Determine whether the notification represents a successful
    transaction.
7.  Extract amount, merchant/description, time, transaction type, and
    account information when available.
8.  Run duplicate detection.
9.  Run category rules.
10. Save the transaction to Room.
11. Update the recorded account balance if the account's balance mode
    supports it.
12. If parsing is uncertain, send the item to pending review or ignore
    it according to confidence. Never invent missing information.

### 4.3 Notification sources

Potential initial sources include myBCA/BCA Mobile, SeaBank, DANA,
GoPay, OVO, ShopeePay, Livin' by Mandiri, and BRImo.

**Important:** Notification formats can change and may differ by app
version, language, device, and transaction type. Baseline modular
parsers are implemented across all 8 target sources (`BcaNotificationParser`,
`SeaBankNotificationParser`, `DanaNotificationParser`, `GoPayNotificationParser`,
`OvoNotificationParser`, `ShopeePayNotificationParser`, `MandiriNotificationParser`,
and `BriNotificationParser`), while real-device format verification progresses
incrementally per application (`isFormatVerified` stays `false` until real-device
notification captures are verified; see `docs/NOTIFICATION_FORMAT_CATALOG.md`).

Do not invent parser formats when no examples are available. Keep
modular parser interfaces cleanly separated by source institution and route
uncertain or unverified notifications safely to the Review Queue.

### 4.4 Notification classification

Distinguish:

-   Successful transaction.
-   Failed transaction.
-   Pending transaction.
-   Balance notification.
-   Promotional/marketing notification.
-   Non-transaction notification.

Only confirmed successful transactions may automatically become actual
transactions. Unclear notifications must be marked for review or
ignored.

### 4.5 Duplicate detection

A transaction may trigger multiple notifications, or a notification may
be delivered again. Build a fingerprint/deduplication key from available
fields such as source, account, amount, time, merchant, and transaction
type.

Do not rely on a single field. Allow for formatting differences. Two
separate transactions may have the same amount and merchant, so do not
merge them solely because they look similar.

Store deduplication metadata locally.

### 4.6 Notification privacy

-   Process notification data locally.
-   Never send notification text over the internet.
-   Do not store the full raw notification if it is not needed.
-   Never read or request login credentials, PINs, passwords, or OTPs.
-   Do not log sensitive notification payloads in production.
-   Let users enable or disable each source.
-   Clearly explain what is read and stored.

### 4.7 Android limitations

A notification listener can only read notifications that Android
delivers and makes available. Detection cannot be guaranteed when:

-   Notifications are disabled by the source app or user.
-   A notification does not contain enough transaction information.
-   The system restricts or removes a notification.
-   The source app changes its notification format.
-   Device conditions prevent the event from being received.

Never claim 100% detection.

------------------------------------------------------------------------

## 5. Smart Categorization

Use a hybrid approach that runs entirely on-device.

### 5.1 Default categories

Provide editable starter categories.

**Expenses** - Food & Drinks - Snacks - Shopping - Transportation -
Fuel - Internet & Mobile - Bills - Health - Entertainment - Education -
Vehicle - Family - Cigarettes - Savings - Other

**Income** - Salary - Freelance - Bonus - Gift - Sales - Other Income

Categories must be addable, editable, archivable, and support an
icon/color and an income/expense type.

### 5.2 Category rules

A rule can contain:

-   Rule name.
-   Keyword or merchant pattern.
-   Optional source app.
-   Optional transaction type.
-   Target category.
-   Priority.
-   Enabled/disabled status.

Examples:

-   Merchant contains `IOH` → Internet & Mobile.
-   Merchant contains `PLN` → Bills.
-   Merchant contains `Alfamart` → Shopping.
-   Merchant contains `Grab` → Transportation.

Do not assume merchant names always determine categories perfectly. A
minimarket or marketplace may sell many types of goods.

### 5.3 Learn from user corrections

When a user changes a transaction category:

-   Ask whether the change applies only to this transaction or should
    create a rule for future transactions from the same merchant.
-   If approved, create or update the rule.
-   Higher-priority rules must be able to override general rules.
-   Never bulk-change historical transaction categories without consent.

### 5.4 Review queue

Provide a list of transactions that:

-   Could not be fully parsed.
-   Have no category.
-   Have an unknown merchant.
-   May be duplicates.
-   Need transaction-type confirmation.

------------------------------------------------------------------------

## 6. Manual Transactions and Transfers

### 6.1 Manual entry

Transaction form:

-   Income / Expense / Transfer.
-   Amount.
-   Account.
-   Category.
-   Merchant/description.
-   Date and time.
-   Note.
-   Save.

Validate that amounts are positive. Income/expense transactions must
have an account, or the user may select a configurable default cash
account.

### 6.2 Transfers between accounts

A transfer must be represented as a dedicated entity or as a linked pair
of account entries.

Example: - BCA → DANA, IDR 100,000.

Effects:

-   BCA balance decreases by IDR 100,000.
-   DANA balance increases by IDR 100,000.
-   Combined wealth across accounts does not change.
-   It is not counted as income or expense.
-   Any transfer fee may be recorded as a separate expense or a clearly
    represented fee component.

Use a dedicated transfer type so transfers cannot accidentally enter
income/expense analytics.

------------------------------------------------------------------------

## 7. Financial Planner

This is a major feature alongside automatic transaction detection.

The Planner is used to plan future finances, not to record events that
have already happened.

### 7.1 Monthly plan

Users can create a plan for each month:

-   Plan name/period.
-   Start and end dates.
-   Optional starting funds.
-   Notes.
-   Status: draft/active/closed.

A month may have one primary plan and multiple alternative scenarios.

### 7.2 Planned income

Examples:

-   Main salary.
-   Overtime.
-   Freelance work.
-   Bonus.
-   Additional income.

Each planned income item has:

-   Name.
-   Amount.
-   Expected date.
-   Source.
-   Status: expected, received, cancelled, or uncertain.
-   Note.
-   Optional linked actual transaction.

### 7.3 Planned expenses

Examples:

-   Bills.
-   Installments.
-   Internet package.
-   Monthly groceries.
-   Transportation.
-   Planned purchases.
-   Savings.
-   Emergency fund.

Each planned expense item has:

-   Name.
-   Amount.
-   Due/expected date.
-   Category.
-   Priority: mandatory, needs, wants, savings.
-   Status: planned, paid, cancelled, or skipped.
-   Optional linked actual transaction.
-   Note.

Savings should be treated as an allocation, not necessarily a
consumption expense, but it must still reduce the money available for
everyday spending. Distinguish "consumption expenses" from "savings
allocation" in the metrics.

### 7.4 Planner calculations

Show at least:

-   Total expected income.
-   Total confirmed income.
-   Total uncertain income.
-   Total mandatory expenses.
-   Total needs.
-   Total wants.
-   Total savings allocation.
-   Projected remaining.
-   Available living budget.

Base formula:

`Projected Remaining = Starting Funds + Expected Income - Planned Outflows`

`Planned Outflows = Mandatory + Needs + Wants + Savings Allocation`

Provide a conservative projection that excludes uncertain income.

Never mix planned items into actual transaction reports.

### 7.5 Living Budget

After obligations and allocations are accounted for, users can define
the money available for daily living.

Show:

-   Total living budget.
-   Amount already spent (based on actual transactions in eligible
    categories/accounts).
-   Remaining living budget.
-   Number of days remaining in the period.
-   Suggested average daily limit.
-   Weekly limit.
-   Emergency reserve excluded from spendable money.

Base formulas:

`Remaining Living Budget = Living Budget - Actual Eligible Spending`

`Daily Allowance = Remaining Living Budget / Remaining Days`

Handle plan start/end dates and division by zero correctly. Let users
choose which categories count against the living budget.

Rollover can be an option: unused budget from a previous period may
carry into the next period when enabled.

### 7.6 Scenario simulation

Users can duplicate a plan into an alternative scenario, such as:

-   What if additional income does not arrive?
-   What if an unexpected expense occurs?
-   What if a specific item is purchased?
-   What if savings are increased?
-   What if living costs increase?

Scenarios must be isolated from the primary plan. Editing a scenario
must not change actual transactions or the primary monthly plan.

Show scenario comparisons and projected remaining balances. Applying a
scenario to the primary plan must require an explicit user action and
confirmation.

### 7.7 Plan vs. Actual reconciliation

When an actual transaction appears to match a planned item:

-   Offer to link the transaction to the planned item.
-   Mark the item as received/paid after user confirmation or a safe
    explicit rule.
-   Store the relationship so one transaction is not linked to multiple
    items unless an intentional split mechanism exists.
-   Never create a second transaction just because a planned item is
    marked complete.
-   If the actual amount differs, show the difference without changing
    the actual transaction amount.

### 7.8 Calendar

Show expected income dates and expense due dates. Visually distinguish:

-   Planned income.
-   Planned expense.
-   Actual transaction.
-   Overdue item.

------------------------------------------------------------------------

## 8. Budgets and Savings Goals

### Budgets

Users can create category budgets by period:

-   Limit amount.
-   Category.
-   Period.
-   Optional account.
-   Alerts at thresholds such as 80% and 100%.

Calculate usage from actual transactions, not planned expenses. If users
want to include planned commitments, show them separately.

### Savings goals

-   Goal name.
-   Target amount.
-   Target date.
-   Optional linked account.
-   Progress.
-   Manual contributions or linked planned allocations.

Do not treat a planned savings allocation as a real bank transaction
unless the user records it as one.

------------------------------------------------------------------------

## 9. Backup and Restore

Backup is essential because the app has no cloud synchronization.

### 9.1 Formats

-   **JSON:** full backup that can be restored.
-   **CSV:** transaction export for spreadsheets; not a full restore
    format.

### 9.2 JSON backup contents

Include:

-   App metadata and backup format version.
-   Accounts.
-   Transactions.
-   Categories.
-   Category rules.
-   Budgets.
-   Financial plans.
-   Planned items.
-   Scenarios.
-   Savings goals.
-   Important non-sensitive app settings.

Conceptual structure:

``` json
{
  "app": "PersonalFinanceManager",
  "backupFormatVersion": 1,
  "createdAt": "ISO-8601 timestamp",
  "data": {
    "accounts": [],
    "transactions": [],
    "categories": [],
    "categoryRules": [],
    "budgets": [],
    "financialPlans": [],
    "plannedItems": [],
    "scenarios": [],
    "savingsGoals": []
  }
}
```

### 9.3 Export

Use Android Storage Access Framework, such as `ACTION_CREATE_DOCUMENT`,
so users choose where to save the file.

Provide:

-   Full JSON backup export.
-   Transaction CSV export.
-   Backup timestamp and format version information.

### 9.4 Import / Restore

Use Storage Access Framework, such as `ACTION_OPEN_DOCUMENT`.

Before restoring:

-   Validate the file and format.
-   Validate the backup version.
-   Validate required fields and data types.
-   Show a summary of records to be restored.
-   Offer full restore or merge if merge is implemented.
-   Warn that full restore may replace local data.
-   Perform restoration inside a database transaction.
-   Roll back if restoration fails, preventing a partially restored
    database.
-   Never delete existing data before the backup is validated.
-   Handle ID collisions during merge.
-   Prevent duplicate transactions.

Never report a successful backup before the file has actually been
written.

------------------------------------------------------------------------

## 10. UI/UX Design

Visual direction: **modern, minimal, clean, fintech-inspired**.

### Design principles

-   Use Material 3 and Compose.
-   Maintain clear information hierarchy.
-   Make balances and amounts easy to read.
-   Avoid excessive decorative colors.
-   Use semantic colors consistently for income, expense, warning, and
    neutral states.
-   Use cards selectively; do not put every element inside a card.
-   Provide dark and light themes if they do not delay the MVP.
-   Format Indonesian currency as `Rp1.250.000`.
-   Use Indonesian locale date formatting.
-   Empty states should explain the next useful action.
-   Amount input should use a numeric keyboard.
-   Support accessibility: text sizing, contrast, content descriptions,
    and touch targets.

### Screen design guidance

**Home** - Most important financial summary. - Small chart or spending
breakdown. - Recent transactions. - Quick add action.

**Transactions** - Filter chips. - Group by date. - Merchant, category,
account, amount. - Automatic/manual source indicator.

**Planner** - Projected remaining summary. - Planned income and
expenses. - Living budget. - Scenario simulation. - Plan vs. actual.

Do not copy the exact branding or design of another finance app.

------------------------------------------------------------------------

## 11. Recommended Technical Architecture

Use a simple, modular, testable architecture.

### Stack

  Concern                  Choice
  ------------------------ ------------------------------------------------------
  Language                 Kotlin
  UI                       Jetpack Compose
  Design system            Material 3
  Local database           Room / SQLite
  Preferences              DataStore
  Architecture             MVVM + Repository
  Dependency injection     Hilt
  Serialization            Kotlinx Serialization
  Background tasks         WorkManager only when needed
  Notification detection   NotificationListenerService
  Charts                   Vico or a currently maintained Compose chart library
  Navigation               Navigation Compose
  Testing                  JUnit, coroutine tests, Room tests, Compose UI tests

Choose dependency versions compatible with the project's existing
Android toolchain. Do not upgrade the entire toolchain without a reason.

### Layers

-   `presentation`: Compose screens, components, ViewModels, UI state.
-   `domain`: models, use cases, business rules.
-   `data`: Room entities, DAOs, repositories, mappers.
-   `notification`: listener service, source filters, parsers,
    deduplication.
-   `backup`: serialization, export/import, validation.
-   `planner`: calculations, scenarios, reconciliation.
-   `core`: formatting, date/time, result/error types.

The final folder structure may adapt to project size, but keep UI,
business logic, and data access separated.

### Database

Use Room with appropriate entities and relationships. Initial conceptual
entities:

-   `AccountEntity`
-   `TransactionEntity`
-   `CategoryEntity`
-   `CategoryRuleEntity`
-   `NotificationSourceEntity` or source configuration
-   `BudgetEntity`
-   `FinancialPlanEntity`
-   `PlannedItemEntity`
-   `ScenarioEntity`
-   `SavingsGoalEntity`
-   `BalanceAdjustmentEntity` if needed

Use foreign keys and indexes for frequently filtered fields such as
date, accountId, categoryId, type, and status.

Use `Long` for IDR amounts. Never use floating point for money
calculations.

Store time consistently, for example as epoch milliseconds or `Instant`,
and convert to local timezone for display. Clearly distinguish the
notification time from the transaction time extracted from notification
text.

### Required tests

-   Unit tests for planner calculations.
-   Unit tests for category rules and priority.
-   Unit tests for parsers using real example notification fixtures.
-   Unit tests for duplicate detection.
-   DAO/database tests.
-   Test that transfers are excluded from income/expense analytics.
-   Test that planned items are excluded from actual analytics.
-   Backup serialization and validation tests.
-   Restore rollback tests for invalid data.
-   Tests for large amounts and invalid zero/negative values.

------------------------------------------------------------------------

## 12. Data Model and Important Business Rules

Before finalizing entities, document the relationships and decisions
below.

### Transaction

Conceptual fields:

-   id
-   type: INCOME / EXPENSE / TRANSFER
-   amount: Long
-   description
-   merchant
-   occurredAt
-   accountId
-   categoryId nullable
-   source: MANUAL / NOTIFICATION / IMPORT
-   sourcePackage nullable
-   sourceFingerprint nullable
-   note nullable
-   reviewStatus
-   createdAt
-   updatedAt
-   transferGroupId nullable
-   linkedPlannedItemId nullable

Do not store the entire raw notification payload unless necessary.

### PlannedItem

Conceptual fields:

-   id
-   planId
-   type: INCOME / EXPENSE / SAVINGS_ALLOCATION
-   title
-   amount: Long
-   expectedDate
-   categoryId nullable
-   priority
-   status
-   certainty
-   linkedTransactionId nullable
-   note nullable
-   scenarioId nullable

### Account balance

Define a single source of truth for account balances. Do not store
calculated and manual balances without distinguishing their meanings.

Suggested model:

-   Opening balance.
-   Actual transactions affecting the account.
-   Balance adjustments.
-   Computed balance.
-   Optional manually confirmed balance.

Show when the balance was last confirmed. If notifications may have been
missed, provide a way to reconcile the balance.

### IDs and imports

Use stable IDs such as UUIDs for data that must be exported/imported. Do
not rely on local auto-increment IDs as cross-device identities.

------------------------------------------------------------------------

## 13. Implementation Milestones

Implement sequentially. Each milestone must include a build/test run and
a summary of changes.

### M0 --- Project audit and foundation

-   Audit repository.
-   Set up Kotlin, Compose, Material 3, and Navigation.
-   Set up package structure.
-   Set up theme and IDR formatting.
-   Set up dependency injection if needed.
-   Set up lint, tests, and build.
-   Create initial architecture documentation.

**Acceptance criteria** - App builds and launches. - Basic navigation
exists. - No unnecessary dependencies.

### M1 --- Room database and core domain

-   Set up Room.
-   Create entities, DAOs, and database.
-   Create repositories.
-   Seed default categories.
-   Account CRUD.
-   Transaction domain model.

**Acceptance criteria** - Data persists after closing and reopening the
app. - DAO tests pass. - Amounts use `Long`. - Migration strategy
exists.

### M2 --- Manual transaction management

-   CRUD income/expense.
-   Transfers between accounts.
-   Transaction history.
-   Filters and search.
-   Account balance calculation.

**Acceptance criteria** - Transactions can be saved, edited, and
deleted. - Transfers affect account balances but are excluded from
income/expense. - Form validation works.

### M3 --- Notification detection foundation

-   Permission/onboarding explanation.
-   NotificationListenerService.
-   Source allowlist/settings.
-   Parser interface.
-   Generic parser only for tested formats.
-   Pending review flow.
-   Deduplication.

**Acceptance criteria** - Service receives notifications after access is
granted. - Notifications from disabled sources are ignored. -
Non-transaction notifications do not become transactions. - Parser never
invents amounts or merchants. - Unknown notification examples are safely
sent to review or ignored.

### M4 --- Source parsers and categorization

-   Add and expand modular parsers across all 8 target apps (`M4.1`), backed by documented/synthetic fixtures and incremental real-device verification (`docs/NOTIFICATION_FORMAT_CATALOG.md`).
-   Category rules.
-   Rule priority.
-   Learn-from-correction flow.
-   Review queue.

**Acceptance criteria** - Parsers across all 8 target apps are tested with explicitly labeled fixtures without falsely claiming real-device verification. - Users can
edit categories. - Users can choose to create rules from corrections. -
Rules do not alter history without consent.

### M5 --- Dashboard and analytics

-   Monthly summary.
-   Income/expense chart.
-   Category breakdown.
-   Period filters.
-   Recent transactions.
-   Merchant summary.

**Acceptance criteria** - All figures come from actual database
records. - Transfers and planned items are excluded from income/expense
totals. - Calculations match test fixtures.

### M6 --- Financial Planner and Living Budget

-   Monthly plans.
-   Planned income/expenses.
-   Planned savings allocations.
-   Projected remaining.
-   Conservative projection excluding uncertain income.
-   Living budget.
-   Daily/weekly allowance.
-   Bill calendar.

**Acceptance criteria** - Planned data is not mixed with actual
transactions. - Calculations are tested. - Plan changes update
projections. - No division-by-zero errors.

### M7 --- Scenario simulation and reconciliation

-   Clone plan into scenario.
-   Simulate income/expense changes.
-   Compare scenarios.
-   Link actual transaction to planned item.
-   Plan vs. actual.

**Acceptance criteria** - Scenarios do not alter the primary plan. - A
transaction is not counted twice. - Planned vs. actual differences are
visible.

### M8 --- Backup and restore

-   Full JSON export.
-   CSV transaction export.
-   JSON validation.
-   Full restore.
-   Merge import if safe.
-   Backup format versioning.

**Acceptance criteria** - Backup exports through the system document
picker. - Restore recovers data and relationships. - Invalid backups do
not corrupt the database. - Restore rollback works. - No data is
silently deleted.

### M9 --- Polish and reliability

-   Empty/error/loading states.
-   Dark mode.
-   Accessibility.
-   Performance.
-   Migration tests.
-   End-to-end smoke tests.
-   README and user guide.
-   Testing on a real Android device.

------------------------------------------------------------------------

## 14. Risks and Constraints

1.  **Notification formats change:** parsers must be modular and backed
    by test fixtures.
2.  **Incomplete notifications:** never guess; use the review queue.
3.  **Duplicate notifications:** use fingerprints and review mechanisms.
4.  **Balance mismatch:** display recorded/estimated balances, not
    official bank balances.
5.  **Android background restrictions:** test the service on real
    devices and different Android versions.
6.  **Corrupted backups:** validate files and use transactional restore.
7.  **Sensitive data:** never log financial payloads or send them over a
    network.
8.  **Schema changes:** use migrations, never destructive migration.
9.  **Planned vs. actual:** keep domains and queries separate.
10. **Transfers:** never count them as income/expense.

------------------------------------------------------------------------

## 15. Definition of Done

A feature is complete only when:

-   The real implementation is connected to the data layer.
-   UI states are implemented.
-   Validation and error handling exist.
-   Relevant unit/integration tests pass.
-   The project builds successfully.
-   No mock data is presented as production data.
-   Existing functionality is not broken.
-   Documentation is updated when behavior or architecture changes.

At the end of each milestone, report:

1.  Features completed.
2.  Main files created/modified.
3.  Technical decisions.
4.  Build/tests run and results.
5.  Remaining limitations.
6.  Next milestone.

------------------------------------------------------------------------

## 16. Initial Prompt for Antigravity

After saving this document in the repository root as `PROJECT_BRIEF.md`,
give Antigravity this instruction:

> Read the entire `PROJECT_BRIEF.md` first and use it as the primary
> source of project requirements. Audit the repository and the current
> implementation. Do not attempt to build the entire app at once.
> Provide a concise audit report, identify gaps against the brief,
> propose a concrete project structure and M0 plan, then begin
> implementing M0 if no major decision needs confirmation. Do not delete
> existing useful work. Run builds and tests, then report the results
> and changed files. After M0, continue through the milestones
> incrementally using the quality principles and acceptance criteria in
> the brief. Do not create fake features or claim notification
> integration works without real testing.

------------------------------------------------------------------------

## 17. Decisions Still Open

Do not invent final decisions for the following. Use temporary
placeholders or documented recommendations:

-   Final app name and applicationId.
-   Minimum Android SDK.
-   Target Android SDK based on current Play Store/toolchain
    requirements.
-   Whether account balances are manual, calculated, or hybrid per
    account.
-   Which notification sources have actually been tested.
-   Whether both full restore and merge import are included in the MVP.
-   Final visual design and app icon.

For unspecified technical choices, select the simplest stable option. Do
not add complexity just because it is possible.
