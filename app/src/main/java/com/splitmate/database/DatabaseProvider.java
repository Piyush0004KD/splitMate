package com.splitmate.database;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.sqlite.db.SupportSQLiteDatabase;

public final class DatabaseProvider {
    private static volatile SplitMateDatabase instance;

    private DatabaseProvider() {}

    public static SplitMateDatabase get(Context context) {
        if (instance == null) {
            synchronized (DatabaseProvider.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(context.getApplicationContext(), SplitMateDatabase.class,
                            "balance_manager.db")
                            .addMigrations(GroupDatabaseMigration.MIGRATION_1_2)
                            .addCallback(new RoomDatabase.Callback() {
                                @Override
                                public void onCreate(@NonNull SupportSQLiteDatabase database) {
                                    GroupDatabaseMigration.installIntegrityGuards(database);
                                }
                            })
                            .build();
                }
            }
        }
        return instance;
    }
}
