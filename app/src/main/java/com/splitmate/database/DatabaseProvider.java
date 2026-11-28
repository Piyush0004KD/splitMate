package com.splitmate.database;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import androidx.annotation.NonNull;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.sqlite.db.SupportSQLiteDatabase;
import com.splitmate.auth.LocalAccountStore;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;

public final class DatabaseProvider {
    private static final String LEGACY_DATABASE = "balance_manager.db";
    private static final Map<String, SplitMateDatabase> INSTANCES = new HashMap<>();
    private static final String PREFS = "local_accounts_v1";
    private static final String LEGACY_OWNER = "legacy_database_owner";

    private DatabaseProvider() {}

    public static synchronized SplitMateDatabase get(Context context) {
        Context appContext = context.getApplicationContext();
        String email = new LocalAccountStore(appContext).currentEmail();
        if (email == null) throw new IllegalStateException("Sign in before opening local app data");

        SharedPreferences preferences = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String legacyOwner = preferences.getString(LEGACY_OWNER, null);
        if (legacyOwner == null && appContext.getDatabasePath(LEGACY_DATABASE).exists()) {
            preferences.edit().putString(LEGACY_OWNER, email).apply();
            legacyOwner = email;
        }
        String databaseName = email.equals(legacyOwner) ? LEGACY_DATABASE : accountDatabaseName(email);
        SplitMateDatabase instance = INSTANCES.get(databaseName);
        if (instance == null) {
            instance = Room.databaseBuilder(appContext, SplitMateDatabase.class, databaseName)
                    .addMigrations(GroupDatabaseMigration.MIGRATION_1_2, GroupDatabaseMigration.MIGRATION_2_3)
                    .addCallback(new RoomDatabase.Callback() {
                        @Override
                        public void onCreate(@NonNull SupportSQLiteDatabase database) {
                            GroupDatabaseMigration.installIntegrityGuards(database);
                        }
                    })
                    .build();
            INSTANCES.put(databaseName, instance);
        }
        return instance;
    }

    private static String accountDatabaseName(String email) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(email.getBytes(StandardCharsets.UTF_8));
            return "balance_" + Base64.encodeToString(digest, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING) + ".db";
        } catch (Exception error) {
            throw new IllegalStateException("Couldn't identify local account database", error);
        }
    }
}
