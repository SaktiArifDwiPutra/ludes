# Implementation Roadmap

Tracks progress against [PROJECT_BRIEF_EN.md](../PROJECT_BRIEF_EN.md).

- [x] **M0 — Project audit and foundation** (Completed: Gradle 9.3.1, AGP 9.1.0, Compose + Material 3, Hilt, 5-tab + Settings navigation, IDR & Indonesian date formatting, core unit tests, lint, docs)
- [x] **M1 — Room database and core domain** (Implemented: Room v1 entities, DAOs, non-destructive migration registry, seeded starter categories, Account CRUD with Manual/Calculated/Hybrid modes, Transaction domain model, Robolectric SQLite DAO & repository tests)
- [x] **M2 — Manual transaction management** (Implemented: Manual income/expense CRUD, atomic account-to-account transfers with optional fee expense, date-grouped history, search & multi-filter bar, form validation, repository & ViewModel tests, lint security/icon cleanup)
- [x] **M3 — Notification detection foundation** (Implemented: Room v2 + `MIGRATION_1_2`, `NotificationListenerService`, modular `NotificationParser` architecture, 6-class notification classifier, `AccountOwnershipMatcher` with HIGH/MEDIUM/LOW confidence, multi-signal + cross-app transfer deduplication, isolated Review Queue, and M3 UI & test suite)
- [x] **M4 — Source parsers and categorization** (Implemented: Room v4 + `MIGRATION_3_4` `category_rules`, `CategoryRuleMatcher` with priority/specificity override, starter rules for IOH/PLN/Alfamart/Grab, `CategoriesAndRulesScreen` CRUD UI, `ShopeePayNotificationParser`, learn-from-correction prompt without historical mutation, and unit/repository tests)
- [x] **M4.1 — Notification parser coverage expansion** (Implemented: Expanded modular parser architecture across all 8 target apps — myBCA/BCA mobile, SeaBank, DANA, GoPay/standalone GoPay, OVO, ShopeePay/Shopee, Livin' by Mandiri, BRImo — shared `BaseBankNotificationParser` & `NotificationTextParsingUtils` with IDR/EN wording, refund/cashback credit vs promo offer distinction, admin fees, standalone balance clause stripping, Room v5 + `MIGRATION_4_5` seeding all 11 package IDs, [NOTIFICATION_FORMAT_CATALOG.md](NOTIFICATION_FORMAT_CATALOG.md), and regression fixtures; real-device format verification remains incremental with `isFormatVerified = false` safety preserved)
- [x] **M5 — Dashboard and analytics** (Implemented: Pure `FinanceAnalyticsCalculator` with strict exclusion of `TRANSFER` legs and `DISMISSED` records, period filters `THIS_MONTH`/`LAST_MONTH`/`LAST_7_DAYS`/`LAST_30_DAYS`/`LAST_3_MONTHS`/`ALL_TIME`, account-scoped filtering, custom Compose `Canvas` grouped bar charts with bucket tap inspection, Expense/Income category breakdown with basis-point precision and zero-division guards, merchant summary, `HomeViewModel` + `HomeScreen` with Quick Add and review banner, `AnalyticsViewModel` + `AnalyticsScreen`, and calculator + Robolectric ViewModel tests)
- [x] **M5.1 — Home Dashboard responsive UI refinement** (Implemented: Equal-width centered 5-tab `FinanceBottomNavigationBar` with `TextAutoSize` preventing wrapping/clipping, responsive `TopExpensesHeader` with single-line `Details` and icon-only narrow fallback, `PeriodSummaryMetricsRow` adaptive 2+1 mobile layout, `CashflowBarChartCard` Y-axis scale + empty/small-value stubs + spacious selected-period readout, multi-width Compose `@Preview`s and Robolectric 360dp/320dp layout tests)
- [x] **M6 — Financial Planner and Living Budget** (Implemented: Room v6 + `MIGRATION_5_6` adding `financial_plans` and `planned_items` strictly isolated from `transactions`, `PlannerRepositoryImpl`, `PlannerProjectionCalculator` distinguishing consumption expenses vs savings allocations, conservative projection excluding uncertain income, Living Budget with emergency reserve exclusion, optional rollover, eligible category filters, daily/weekly allowances with zero-division guards, chronological bill/actual calendar, `PlannerViewModel` + `PlannerScreen` UI, and calculator/repository/ViewModel/migration tests)
- [ ] **M7 — Scenario simulation and reconciliation**
- [ ] **M8 — Backup and restore**
- [ ] **M9 — Polish and reliability**

## Open Decisions Deferred Until Relevant Milestones

- Final product name and `applicationId` (using `Personal Finance` / `com.personalfinance.placeholder`).
- Specific supported notification formats (baseline modular parsers cover all 8 target apps with synthetic/documented fixtures in [NOTIFICATION_FORMAT_CATALOG.md](NOTIFICATION_FORMAT_CATALOG.md), while `isFormatVerified` remains `false` incrementally per app until real-device notification captures are verified).
- Final app icon and visual refinements (M9).

