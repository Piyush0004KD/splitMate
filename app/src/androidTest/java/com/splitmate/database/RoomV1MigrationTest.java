package com.splitmate.database;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import android.content.ContentValues;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import android.content.Context;
import com.splitmate.models.ExpenseGroup;
import com.splitmate.models.Friend;
import com.splitmate.models.FriendTransaction;
import java.util.UUID;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class RoomV1MigrationTest {
    @Test public void actualRoomV1DatabaseMigratesAndPreservesDirectLedger() {
        Context context = ApplicationProvider.getApplicationContext();
        String databaseName = "migration-test-" + UUID.randomUUID() + ".db";
        try {
            SQLiteOpenHelper oldDatabase = new SQLiteOpenHelper(context, databaseName, null, 1) {
                @Override public void onCreate(SQLiteDatabase db) {
                    db.execSQL("CREATE TABLE `friends` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`name` TEXT, `totalBalance` REAL NOT NULL)");
                    db.execSQL("CREATE TABLE `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                            "`friend_id` INTEGER NOT NULL, `amount` REAL NOT NULL, `description` TEXT, " +
                            "`date` TEXT, `type` INTEGER NOT NULL, FOREIGN KEY(`friend_id`) REFERENCES `friends`(`id`) " +
                            "ON UPDATE NO ACTION ON DELETE CASCADE)");
                    db.execSQL("CREATE INDEX `index_transactions_friend_id` ON `transactions` (`friend_id`)");
                }

                @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
                    throw new IllegalStateException("Unexpected legacy database upgrade");
                }
            };
            SQLiteDatabase oldDb = oldDatabase.getWritableDatabase();
            ContentValues friendValues = new ContentValues();
            friendValues.put("name", "Migration Test Friend");
            friendValues.put("totalBalance", 25.75);
            long friendId = oldDb.insertOrThrow("friends", null, friendValues);
            ContentValues transactionValues = new ContentValues();
            transactionValues.put("friend_id", friendId);
            transactionValues.put("amount", 25.75);
            transactionValues.put("description", "old record");
            transactionValues.put("date", "2026-01-02T10:00:00");
            transactionValues.put("type", FriendTransaction.GIVEN);
            long transactionId = oldDb.insertOrThrow("transactions", null, transactionValues);
            oldDb.close();
            oldDatabase.close();

            SplitMateDatabase migrated = Room.databaseBuilder(context, SplitMateDatabase.class, databaseName)
                    .addMigrations(GroupDatabaseMigration.MIGRATION_1_2)
                    .addMigrations(GroupDatabaseMigration.MIGRATION_2_3)
                    .allowMainThreadQueries().build();
            try {
                Friend preservedFriend = migrated.dao().getFriend((int) friendId);
                assertNotNull(preservedFriend);
                assertEquals(25.75, preservedFriend.totalBalance, 0.0);
                assertEquals(transactionId, migrated.dao().getTransactionsByFriend((int) friendId).get(0).id);
                assertEquals(0, migrated.groupDao().getActiveGroups().size());

                long groupId = migrated.groupDao().insertGroup(new ExpenseGroup("Migrated", null, 1));
                assertNotNull(migrated.groupDao().getGroup(groupId));
            } finally {
                migrated.close();
            }
        } finally {
            context.deleteDatabase(databaseName);
        }
    }
}
