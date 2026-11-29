package com.splitmate.auth;

import android.content.Context;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;

@Database(entities = {UserAccount.class}, version = 1, exportSchema = true)
public abstract class AuthDatabase extends RoomDatabase {
    private static final String DATABASE_NAME = "splitmate_auth.db";
    private static volatile AuthDatabase INSTANCE;

    public abstract UserAccountDao userAccountDao();

    public static AuthDatabase getInstance(Context context) {
        if (INSTANCE == null) {
            synchronized (AuthDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                            context.getApplicationContext(),
                            AuthDatabase.class,
                            DATABASE_NAME
                    ).build();
                }
            }
        }
        return INSTANCE;
    }
}
