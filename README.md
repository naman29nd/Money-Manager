# Money Manager

A fast, ad-free Android personal finance tracker built with Kotlin, Jetpack Compose, and Room.

## Features
- **Double-entry Ledger & Accounts:** Daily, Calendar, Monthly, Total budgets, Notes, Transfer tracking, and multi-account balances (`Cash`, `Bank`, `Card`, `Savings`, `Investment`).
- **Analytics:** Income/Expense breakdown pie charts and 12-month category trend line charts.
- **On-device Bank/UPI SMS Detection:** Automatic full-screen transaction overlay with repeat-merchant auto-fill (`isConfirmed = true`), pending SMS review queue, and ignore rules — all processed 100% offline.
- **Home-Screen Widgets:** Resizable Quick-Add (`1×1` / `4×1`), Monthly & Today Pulse Summary, Accounts Snapshot, and Recent Cash/Entries Feed with Light/Dark/Transparency/Privacy config.
- **Backup & Restore:** Supports Excel CSV export, JSON backup, and `.mmbak` SQLite restore.
- **Manual In-App Updates:** Stays 100% offline until you open **More → App Update** and tap **Check for Updates**.

## Build
Release builds require your private Android keystore at `app/moneymanager-release.jks` (excluded from source control).

```bash
./gradlew testDebugUnitTest assembleRelease
```
