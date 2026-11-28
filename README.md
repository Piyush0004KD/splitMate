# SplitMate Native Android

A native Android Studio implementation of the SplitMate Flutter app. The original Flutter source remains in the repository root and is not modified by this project.

## Migration plan

See [MIGRATION_PLAN.md](MIGRATION_PLAN.md) for the source analysis, migration plan, and validation checklist.

## Requirements

- Android Studio (recent version with Android Gradle Plugin 8.11 support)
- JDK 21
- Android SDK Platform 35 (or newer)

This project uses Java 21, Android Gradle Plugin 8.11.1, Gradle 8.13, Room 2.7.2, Material Components 1.12.0, and RecyclerView 1.4.0. Application code is Java; layouts and themes are XML. There is no Kotlin or Compose code in this project.

## Open and run in Android Studio

1. Open the `android-native` directory as a project.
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
- Local SQLite persistence through Room
- System-following light and dark themes
- Material dialogs, XML layouts, and RecyclerView lists

## Data and balance rules

The Room schema retains the original `friends` and `transactions` table names and transaction column names. Transaction type `0` is Given and adds to a friend's balance; type `1` is Received and subtracts from it. The balance is recalculated inside a database transaction after inserts and deletes. The dashboard adds positive friend balances to **Owed to Me** and absolute negative balances to **I Owe**.
