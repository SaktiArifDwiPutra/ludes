# Notification Detection & Account Ownership Mapping

> **Milestone:** M3
> **Privacy Model:** 100% local on-device processing. No notification text, account identifiers, or transaction payloads are ever transmitted over the network or logged in production.

## 1. Architecture Separation

1. **Android Service (`FinanceNotificationListenerService`)**:
   - Registered in `AndroidManifest.xml` with `BIND_NOTIFICATION_LISTENER_SERVICE`.
   - Ignores ongoing/group-summary notifications and self-notifications.
   - Extracts only `packageName`, `key`, `postTime`, `EXTRA_TITLE`, `EXTRA_TEXT` / `EXTRA_BIG_TEXT`, and `EXTRA_SUB_TEXT`.
   - Delegates asynchronously to `NotificationProcessor` without blocking the main thread or crashing on malformed payloads.
2. **Modular Parser Registry (`NotificationParser`, `NotificationParserRegistry`)**:
   - Each financial app implements `NotificationParser` and is bound into `Set<NotificationParser>` via Hilt (`NotificationParserModule`).
   - Adding a new institution parser requires only binding a new `NotificationParser` implementation.
   - Classification outputs: `SUCCESSFUL`, `FAILED`, `PENDING`, `BALANCE`, `PROMOTION`, `UNKNOWN`.
   - Only verified `SUCCESSFUL` candidates may auto-create transactions; `FAILED`, `PENDING`, `PROMOTION`, and `BALANCE` never create income/expense transactions.

## 2. Format Verification Status & Default Sources

All initial parsers (`myBCA`, `BCA mobile`, `SeaBank`, `GoPay`, `DANA`, `OVO`) start enabled for monitored detection once Android Notification Access is granted (and can be paused globally or per-app anytime), while remaining `isFormatVerified = false` until tested against captured real-device notifications:
- Unverified formats **always route to the Review Queue** (`notification_review_candidates`) rather than silently modifying account balances.
- Outgoing spending phrases (e.g., `"Spent 10.000 at shoping"`) are classified as potential `EXPENSE` candidates, never assumed to be internal transfers.
- Unrecognized non-OTP text returns `UNKNOWN` and still enters the Review Queue when coming from an enabled financial app; OTP/PIN/verification-code notifications are ignored and never stored.

## 3. Account Ownership Mapping

Users register identifying details on each LUDES account (`AccountOwnershipEntity`):
- Institution / app name (`BCA`, `SeaBank`, `DANA`, `GoPay`, `OVO`, etc.)
- Account or phone number
- Masked identifier (`****1234`)
- Account owner name
- Custom alias
- Explicit `isVerified` confirmation (never auto-verified by incoming notifications)

`AccountOwnershipMatcher` returns three confidence levels:
- **HIGH:** Unique match against a **user-verified** exact account identifier (or exact registered masked identifier with matching institution).
- **MEDIUM:** Owner name match only, partial/suffix match, unverified identifier match, or multiple matching owned accounts. Routed to the Review Queue.
- **LOW:** Different identifier at matching institution (likely external recipient), missing destination details, or institution name alone. Never auto-classified as an internal transfer.

## 4. Duplicate Detection Strategy & Limitations

`NotificationDeduplicator` combines four signals:
1. Deterministic SHA-256 fingerprint (`sourcePackage`, `amount`, `referenceNumber` or 1-minute bucket + counterparty + destination identifier).
2. `(sourcePackage, referenceNumber, amount)` lookup for repeated notifications with different Android keys.
3. Active `androidNotificationKey` lookup to catch notification updates/re-deliveries.
4. `transferPairKey` (`sorted(accountA, accountB)`, `amount`) within a ±5-minute window to suppress duplicate records when both sender and receiver bank apps notify for the same internal transfer.

**Known limitations:**
- Two legitimate separate transactions with identical amount, merchant, and no reference number within the same 60-second window could collide.
- Two separate internal transfers of the exact same amount between the same two accounts within 5 minutes will treat the second counterparty credit notification as a duplicate of the first.
- Delivery still depends on Android OEM background/notification settings.

