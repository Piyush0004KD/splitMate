# SplitMate native Android migration plan

## Source analysis

The Flutter app has two screens. The home screen shows totals owed to the user and owed by the user, a name-sorted friend list, add-friend dialog, friend navigation, and long-press friend deletion. The detail screen shows a friend's signed balance, reverse-chronological transactions, an add-transaction dialog with Given/Received selection, and transaction deletion. Both screens use the device light/dark theme.

The source data model stores friends (`id`, `name`, `totalBalance`) and transactions (`id`, `friend_id`, `amount`, `description`, ISO date, integer type). Type `given` is 0 and increases the balance; `received` is 1 and decreases it. Dashboard totals sum positive balances and the absolute value of negative balances separately. Deleting a friend cascades to their transactions.

## Migration plan

1. Create a standalone Android Studio Gradle project in `android-native/`, leaving Flutter source untouched.
2. Use Java 21, Android Gradle Plugin/Gradle versions compatible with Java 21, Material Components, Room, and RecyclerView.
3. Separate Java packages into activities, adapters, database, models, and repositories.
4. Mirror the source schema and enum values in Room; update transaction inserts/deletes and friend balance recalculation atomically.
5. Rebuild the home and friend-detail screens with XML layouts, Material controls, RecyclerViews, and functional dialogs/navigation.
6. Follow system light/dark mode and retain the existing balance labels, colors, amounts, and date format.
7. Build the debug APK and run available validation/build checks; document Android Studio and command-line run instructions.

## Validation checklist

- Java 21 compile options and Android Studio project structure.
- Room entities/DAO/database/repository compile and preserve the balance algorithm.
- Friend and transaction RecyclerViews, empty states, dialogs, navigation, cascade deletion.
- Light and dark resource themes.
- Gradle debug build and app launch where an emulator/device is available.
