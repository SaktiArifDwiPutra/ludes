# Personal Finance Manager (Placeholder Name)

> **Status:** Milestone M0 (Project Audit & Foundation)
> **Platform:** Native Android (Kotlin, Jetpack Compose, Material 3)
> **Data Storage:** 100% offline / local-first (no backend, no login, no cloud sync)

This repository implements the Personal Finance Manager defined in [PROJECT_BRIEF_EN.md](PROJECT_BRIEF_EN.md).

## Current Placeholder Decisions

- **App name:** `Personal Finance` (temporary placeholder; final name undecided)
- **Application ID:** `com.personalfinance.placeholder` (temporary placeholder)
- **Minimum SDK:** `26` (Android 8.0, native `java.time` support)
- **Target / Compile SDK:** `36`

## Project Structure

- `app/src/main/java/com/personalfinance/placeholder/core/` — IDR formatting (`Long` minor units), Indonesian locale date formatting, result wrappers.
- `app/src/main/java/com/personalfinance/placeholder/di/` — Hilt dependency injection modules.
- `app/src/main/java/com/personalfinance/placeholder/presentation/` — Material 3 theme, navigation scaffold (5 bottom tabs + Settings), and screens.
- `docs/` — Architecture, planned database design, and milestone roadmap.

## Build & Verification

Ensure `JAVA_HOME` points to JDK 17–25 (e.g., Android Studio's bundled JBR at `D:\Android Studio\jbr`) and `local.properties` sets `sdk.dir`:

```powershell
.\gradlew.bat assembleDebug testDebugUnitTest lintDebug
```

