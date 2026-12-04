# Implementation Roadmap

Tracks progress against [PROJECT_BRIEF_EN.md](../PROJECT_BRIEF_EN.md).

- [x] **M0 — Project audit and foundation** (Completed: Gradle 9.3.1, AGP 9.1.0, Compose + Material 3, Hilt, 5-tab + Settings navigation, IDR & Indonesian date formatting, core unit tests, lint, docs)
- [x] **M1 — Room database and core domain** (Implemented: Room v1 entities, DAOs, non-destructive migration registry, seeded starter categories, Account CRUD with Manual/Calculated/Hybrid modes, Transaction domain model, Robolectric SQLite DAO & repository tests)
- [x] **M2 — Manual transaction management** (Implemented: Manual income/expense CRUD, atomic account-to-account transfers with optional fee expense, date-grouped history, search & multi-filter bar, form validation, repository & ViewModel tests, lint security/icon cleanup)
- [x] **M3 — Notification detection foundation** (Implemented: Room v2 + `MIGRATION_1_2`, `NotificationListenerService`, modular `NotificationParser` architecture, 6-class notification classifier, `AccountOwnershipMatcher` with HIGH/MEDIUM/LOW confidence, multi-signal + cross-app transfer deduplication, isolated Review Queue, and M3 UI & test suite)
- [x] **M4 — Source parsers and categorization** (Implemented: Room v4 + `MIGRATION_3_4` `category_rules`, `CategoryRuleMatcher` with priority/specificity override, starter rules for IOH/PLN/Alfamart/Grab, `CategoriesAndRulesScreen` CRUD UI, `ShopeePayNotificationParser`, learn-from-correction prompt without historical mutation, and unit/repository tests)
- [ ] **M5 — Dashboard and analytics**
- [ ] **M6 — Financial Planner and Living Budget**
- [ ] **M7 — Scenario simulation and reconciliation**
- [ ] **M8 — Backup and restore**
- [ ] **M9 — Polish and reliability**

## Open Decisions Deferred Until Relevant Milestones

- Final product name and `applicationId` (using `Personal Finance` / `com.personalfinance.placeholder`).
- Specific supported notification formats (will only be marked supported in M3/M4 once real notification fixtures are verified).
- Final app icon and visual refinements (M9).

