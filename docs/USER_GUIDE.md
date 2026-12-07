# LUDES User Guide

**LUDES** stores all financial records, rules, plans, calculation sheets, and notification review data strictly on your device. There is no account login, telemetry, or cloud sync.

---

## 1. Accounts & Opening Balances

Open the **Accounts** tab to add your bank accounts, e-wallets, or cash wallets:

- **Calculated Mode:** Balance equals `Opening Balance + Confirmed Income/Transfers In − Confirmed Expenses/Transfers Out + Balance Adjustments`.
- **Manual Mode:** Tracks your manually confirmed balance independently.
- **Hybrid Mode:** Tracks recorded entries while remembering your last confirmed bank balance reference.
- **Account Identifiers (for Auto-Detection):** Under an account's **Identifiers**, link masked account suffixes, account holder name, or aliases so LUDES can automatically match transfer destinations with **HIGH** confidence.

---

## 2. Transactions & Internal Transfers

- Tap **+** on **Home** or **Transactions** to log **Income**, **Expense**, or **Transfer**.
- **Transfers between accounts:** Automatically create paired `OUTGOING` and `INCOMING` rows sharing a `transferGroupId` (with an optional fee `EXPENSE` row). Transfers adjust account balances without inflating monthly income or expense totals.
- Use search and filters (Type, Date Preset, Account, Category, Source, Needs Review) on the **Transactions** tab to inspect or edit records.

---

## 3. Notification Detection & Review Queue

Go to **Settings → Notification detection & review queue**:

1. Grant **Notification Access** for **LUDES Notification Reader** in Android system settings.
2. Enable global detection and toggle supported apps (myBCA/BCA mobile, SeaBank, DANA, GoPay, OVO, ShopeePay, Livin' by Mandiri, BRImo), assigning a default account per source.
3. On HyperOS / Xiaomi / POCO devices: enable **Autostart** and set Battery Saver to **No restrictions** for LUDES so Android keeps `FinanceNotificationListenerService` bound. If status says *Permission granted, but listener service is disconnected*, tap **Reconnect Listener**.
4. Unverified or ambiguous notifications stay safely in the **Review Queue** for confirmation before entering actual ledgers.

---

## 4. Categories & Auto-Categorization Rules

Go to **Settings → Categories & auto-categorization rules**:

- Add, edit, or archive custom Expense/Income categories.
- Create keyword/merchant rules (with optional source package and transaction-type filters). Higher-priority rules match first and only affect new transactions—never altering historical transactions silently.
- When you recategorize a transaction, LUDES offers an optional one-tap prompt to save a future rule.

---

## 5. Dashboard & Analytics

- **Home** summarizes total active balance, current month income/expense/net cashflow, 6-month trend bars, top expense categories, account snapshots, and recent entries.
- **Analytics** lets you slice actual history by period (`This month`, `Last month`, `Last 7 days`, `Last 30 days`, `Last 3 months`, `All time`) and account, inspect cashflow bar tooltips, view Expense vs. Income category shares, and review top merchants.

---

## 6. Financial Calculation Sheet & Monthly Planner

Open the **Planner** tab and switch across three isolated modes (never affecting real account balances):

1. **Sheets (Financial Calculation Sheet):**
   - Write or paste calculation blocks in a fast notebook style (e.g., opening amount `700000` followed by `-250000 (Abang)` or ranges `100000..150000`), see live running balances per line, link prior block totals, assign schedule dates, use Undo/Redo, or edit structured lines.
   - See [CALCULATION_SHEET_SYNTAX.md](CALCULATION_SHEET_SYNTAX.md) for all supported line formats.
2. **Calendar:** Combined chronological timeline of dated calculation blocks/lines and scheduled monthly plan items.
3. **Living Budget, Scenarios & Reconciliation:**
   - Configure monthly starting funds, emergency reserve, optional rollover, and Living Budget categories to view daily/weekly spending allowances plus **Projected** vs. **Conservative** (excluding uncertain income) end-of-month balances.
   - Create isolated **Scenarios** (`Clone Primary Plan` or presets) to compare deltas side by side before optionally applying changes to the primary plan.
   - **Reconcile** planned items 1-to-1 with actual recorded transactions to track Plan vs. Actual progress without double-counting.

---

## 7. Backup & Restore (JSON + CSV)

Go to **Settings → Backup & Restore**:

- **Export full JSON backup:** Saves a versioned `.json` snapshot (`backupFormatVersion = 1`) of all 14 local Room tables and your notification detection toggle via Android's system file picker.
- **Restore from JSON backup:** Validates JSON schema, data types, enums, positive bounds, and internal references before showing a record-count preview:
  - **Full Replace:** Recommended when restoring onto a newly cleared or fresh install (`0` accounts / `0` transactions). Requires checking the destructive confirmation box; replaces all 14 tables atomically inside a single database transaction.
  - **Safe Merge:** Keeps existing local records untouched and adds missing accounts, categories, plans, calculation sheets, and non-duplicate transactions (preserving multi-leg transfers and transfer fees as complete groups while skipping conflicting/duplicate groups).
- **Export transactions to CSV:** Exports active (non-dismissed) recorded transactions as RFC 4180 CSV with integer IDR amounts and formula-prefix sanitization (`=`, `+`, `-`, `@`, tab, CR) for safe spreadsheet import.

---

## 8. Migrating from Legacy Placeholder Package (`com.personalfinance.placeholder`)

Because Android identifies apps by `applicationId`, **LUDES** (`com.archdragonstudio.ludes`) installs alongside any legacy `com.personalfinance.placeholder` build as a separate app:

1. In the old installation, go to **Settings → Backup & Restore → Export full JSON backup** and save the `.json` file.
2. Install the new `com.archdragonstudio.ludes` build without uninstalling the old app yet.
3. In the new installation, go to **Settings → Backup & Restore → Restore from JSON backup**, select the exported `.json` file, review the summary, select **Full Replace (Recommended for empty database)**, check the confirmation box, and confirm.
4. Go to **Settings → Notification detection & review queue** and re-grant **Notification Access** (and HyperOS Autostart/battery permissions if applicable) for the new `com.archdragonstudio.ludes` app, because Android scopes listener permissions per `applicationId`.
5. Once you have verified your balances, transactions, plans, and calculation sheets in the new app, you may safely uninstall the old `com.personalfinance.placeholder` installation.
