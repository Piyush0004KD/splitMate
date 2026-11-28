# SplitMate Android

Native Android application built with Java, XML layouts, Material Components, and Room.

## Requirements

- Android Studio (recent version with Android Gradle Plugin 8.11 support)
- JDK 21
- Android SDK Platform 35 (or newer)

This project uses Java 21, Android Gradle Plugin 8.11.1, Gradle 8.13, Room 2.7.2, Material Components 1.12.0, and RecyclerView 1.4.0. Application code is Java; layouts and themes are XML. There is no Kotlin or Compose code in this project.

## Open and run in Android Studio

1. Open this project directory in Android Studio.
2. Set the Gradle JDK to Java 21 in **Settings > Build, Execution, Deployment > Build Tools > Gradle**.
3. Install Android SDK Platform 35 if Android Studio requests it.
4. Select an emulator or connected Android device and press **Run**.

`local.properties` is machine-specific and ignored by Git. Android Studio creates it as needed.

## Build and test from the command line

From this directory in PowerShell:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

Install on a connected device/emulator with:

```powershell
.\gradlew.bat installDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Features

- Friend management, sorted by name, with confirmation on long-press deletion
- Per-friend balances and transaction history
- Given/Received transactions with optional descriptions and dates
- Positive and negative dashboard totals matching the original calculation rules
- Confirmation before deleting transactions; deleting a friend cascades to history
- Groups with existing friends, independent expense participants, equal/custom splits, member balances, and settlement history
- Group expenses and settlements stored separately from direct friend transactions
- Paise-precision group calculations, soft-deleted expense history, and settlement-locked group expenses
- Local SQLite persistence through Room
- System-following light and dark themes
- Material dialogs, XML layouts, and RecyclerView lists

## Data and balance rules

The Room schema retains the original `friends` and `transactions` table names and transaction column names. Transaction type `0` is Given and adds to a friend's balance; type `1` is Received and subtracts from it. The balance is recalculated inside a database transaction after inserts and deletes. The dashboard adds positive friend balances to **Owed to Me** and absolute negative balances to **I Owe**.

Group records use separate Room entities and a version 1-to-2 migration. Group amounts are stored as integer paise. Group balances are calculated from expenses, allocations, and immutable completed settlement records; they are not combined with the existing friend dashboard totals. Groups are archived rather than deleted, membership history is retained, and expense editing/deletion is blocked after a group has settlement history.

Room schema snapshots are exported under `app/schemas/`. Run unit and instrumented migration tests from PowerShell with:

```powershell
.\gradlew.bat testDebugUnitTest connectedDebugAndroidTest assembleDebug
```
