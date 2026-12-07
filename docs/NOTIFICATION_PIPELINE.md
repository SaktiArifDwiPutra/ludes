# Notification Detection Pipeline & Reliability Guide

## 1. Pipeline Stages & Metadata-Only Diagnostics (`LudesNotifPipeline`)

All diagnostic logs under tag `LudesNotifPipeline` emit **metadata only** (package name, listener flags/booleans, parser ID, classification, dedup reason code, persistence outcome) and **never** log raw titles, bodies, amounts, merchant names, account identifiers, or reference numbers.

| Stage Tag | Emitted By | Purpose |
| --- | --- | --- |
| `Stage=LISTENER_CONNECTED` / `Stage=LISTENER_DISCONNECTED` | `FinanceNotificationListenerService` | Tracks actual Android OS binding lifecycle in `NotificationListenerStateStore` |
| `Stage=LISTENER_REBIND_REQUESTED` / `Stage=LISTENER_REBIND_FAILED` | `NotificationAccessHelper` | Bounded `NotificationListenerService.requestRebind` attempts (`30s` auto cooldown, `3s` manual debounce) |
| `Stage=RECEIVED` | `FinanceNotificationListenerService` | Notification delivered to `onNotificationPosted` (`pkg`, `keyHash`, `groupSummary`, `hasTitle`, `hasBody`, `hasSubText`) |
| `Stage=FILTERED_LISTENER` | `FinanceNotificationListenerService` | Early drop at listener level (`null_notification`, `ongoing_event`, `null_extras`, `empty_group_summary`, `empty_content`) |
| `Stage=PROCESSOR_START` | `NotificationProcessor` | Hand-off accepted by domain processor |
| `Stage=FILTERED_GLOBAL` / `Stage=FILTERED_SOURCE` / `Stage=FILTERED_AUTH` | `NotificationProcessor` | Stopped by global switch, disabled/unlisted app source, or OTP/PIN/CVV guard |
| `Stage=PARSED` / `Stage=IGNORED_CLASS` | `NotificationProcessor` | Parser match, classification, type, `hasAmount`, `hasRef`, `verified`; records `FAILED`, `PENDING`, `PROMOTION`, or `BALANCE` drops |
| `Stage=DEDUP_SKIPPED` | `NotificationProcessor` | Records explicit `reasonCode` (`fingerprint_match`, `reference_match`, `notification_key_recent_update`, `transfer_pair_match`, `cross_app_transfer_pair`) |
| `Stage=AUTO_CONFIRMED_TRANSFER` / `Stage=AUTO_CONFIRMED_TX` / `Stage=AUTO_CONFIRM_FALLBACK` | `NotificationProcessor` | Auto-ledger persistence result (only when `isFormatVerified = true` + valid account rules) |
| `Stage=PERSISTED_REVIEW` | `NotificationProcessor` | Candidate inserted cleanly with `status = PENDING_REVIEW` for user review |

---

## 2. Permission Granted vs. Listener Connected

On Android (especially **Xiaomi HyperOS / MIUI** and after APK reinstalls/updates), `Settings.Secure.enabled_notification_listeners` can continue to list `FinanceNotificationListenerService` (`NotificationAccessHelper.isNotificationAccessGranted == true`) **even when the OS has unbound the service**.

- `NotificationListenerStateStore` tracks live binding (`isConnected`) directly via `onListenerConnected()` / `onListenerDisconnected()`.
- `MainActivity.onResume()`, `NotificationCenterScreen`, and `onListenerDisconnected()` request `NotificationListenerService.requestRebind(...)` when permission is granted but `isConnected == false`, gated by a cooldown to prevent retry storms.
- **Notification Center UI** distinguishes all four states:
  1. `ACCESS_NOT_GRANTED` — Notification Access not enabled in Android Settings.
  2. `ACCESS_GRANTED_DISCONNECTED` — Permission granted, but OS listener is unbound (displays warning + manual **Reconnect Listener** action).
  3. `ACCESS_GRANTED_CONNECTED_DISABLED` — Listener connected, but LUDES global detection switch is OFF.
  4. `ACTIVE_AND_CONNECTED` — Permission granted, listener bound, and global detection enabled.

---

## 3. HyperOS / POCO Troubleshooting Guidance

On Xiaomi HyperOS devices (e.g., POCO M7 / Android 15+):

1. **Autostart (`MIUIOP`):** Enable **Autostart** for LUDES in Security / App Info when available so HyperOS does not suppress background listener re-binding after updates or reboots.
2. **Battery Optimization:** Set Battery Saver for LUDES to **No restrictions** / allow background activity where available.
3. **Toggle Notification Access:** If status remains *"Permission granted, but listener service is disconnected"* after tapping **Reconnect Listener**, open **Android Notification Access** and toggle LUDES off and back on to force OS rebind.
4. **Android 15+ Sensitive Notifications:** Ensure Android has not restricted LUDES from receiving sensitive/restricted notification content when configuring Notification Access on sideloaded builds.

Note: No OEM settings or background flags guarantee permanent background survival across all system power policies; LUDES avoids wake locks, polling, or foreground-service abuse.

---

## 4. Deduplication & Classification Safety Rules

- **Deduplication (`NotificationDeduplicator`):**
  - **Permanent uniqueness signals:** SHA-256 `fingerprint` (`ref|pkg|amount|REF` or 1-minute `msg|pkg|amount|bucket|counterparty|destId`) and exact `(packageName, referenceNumber, amount)` lookup.
  - **Bounded `androidNotificationKey` (`sbn.key`) update guard:** Reused Android notification IDs only block redelivery within **`2 minutes` (`NOTIFICATION_KEY_UPDATE_WINDOW_MILLIS`)** when **`amount` matches** (and `description` matches if `amount` is `null`). Distinct amounts or later transactions sharing the same `sbn.key`—including after previous candidates are confirmed or dismissed—are never discarded.
  - **Cross-app transfer dedup:** Preserves 5-minute `transferPairKey` matching for internal transfers between owned accounts.
- **Keyword Classification (`NotificationTextParsingUtils`):**
  - Whole-word boundary regexes prevent partial-substring misfires.
  - Merchant clauses (`at Promo Coffee`, `ke Voucher Store`, `at Reward Bakery`) are stripped before promo/pending checks, and explicit completed transaction actions (`berhasil`, `spent`, `paid`, `credited`) prevent `"berhasil diproses"` or merchant names from being misclassified as `PROMOTION` or `PENDING`.
  - OTP/PIN/CVV/password content remains suppressed before parser classification.
