package com.splitmate.database;

import android.content.Context;
import androidx.room.Room;

public final class DatabaseProvider {
    private static volatile SplitMateDatabase instance;

    private DatabaseProvider() {}

    public static SplitMateDatabase get(Context context) {
        if (instance == null) {
            synchronized (DatabaseProvider.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(context.getApplicationContext(), SplitMateDatabase.class,
                            "balance_manager.db").build();
                }
            }
        }
        return instance;
    }
}
