package com.splitmate.auth;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class AuthRepository {
    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final int ITERATIONS = 120_000;
    private static final int KEY_BITS = 256;
    private static final String PREFS = "local_accounts_v1";
    private static final String MIGRATION_FLAG = "migrated_to_room_v1";

    private final AuthDatabase authDatabase;
    private final UserAccountDao userDao;
    private final SharedPreferences sessionPrefs;

    public interface AuthCallback {
        void onResult(boolean success, String error);
    }

    public AuthRepository(Context context) {
        Context appContext = context.getApplicationContext();
        authDatabase = AuthDatabase.getInstance(appContext);
        userDao = authDatabase.userAccountDao();
        sessionPrefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        runLegacyMigrationIfNeeded(appContext);
    }

    private void runLegacyMigrationIfNeeded(Context context) {
        IO.execute(() -> {
            if (sessionPrefs.getBoolean(MIGRATION_FLAG, false)) return;
            try {
                Map<String, ?> allEntries = sessionPrefs.getAll();
                for (Map.Entry<String, ?> entry : allEntries.entrySet()) {
                    String key = entry.getKey();
                    if (key != null && key.endsWith("_email")) {
                        String email = (String) entry.getValue();
                        if (email != null && !email.isEmpty()) {
                            String prefix = key.substring(0, key.length() - 6);
                            String salt = sessionPrefs.getString(prefix + "salt", null);
                            String hash = sessionPrefs.getString(prefix + "hash", null);
                            if (salt != null && hash != null) {
                                String normalized = normalize(email);
                                if (userDao.findByEmail(normalized) == null) {
                                    userDao.insertAccount(new UserAccount(normalized, hash, salt, System.currentTimeMillis()));
                                }
                            }
                        }
                    }
                }
                sessionPrefs.edit().putBoolean(MIGRATION_FLAG, true).apply();
            } catch (Exception ignored) {
                // Safe handling of legacy migration
            }
        });
    }

    public void createAccount(String email, String password, AuthCallback callback) {
        IO.execute(() -> {
            String normalized = normalize(email);
            if (normalized.isEmpty() || password == null || password.length() < 6) {
                callback.onResult(false, "Invalid email or password (min 6 chars)");
                return;
            }
            if (userDao.countByEmail(normalized) > 0) {
                callback.onResult(false, "An account with this email already exists");
                return;
            }
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);
            String saltText = Base64.encodeToString(salt, Base64.NO_WRAP);
            String passwordHash = hash(password, salt);
            long id = userDao.insertAccount(new UserAccount(normalized, passwordHash, saltText, System.currentTimeMillis()));
            if (id != -1 || userDao.findByEmail(normalized) != null) {
                sessionPrefs.edit().putString("current_email", normalized).apply();
                callback.onResult(true, null);
            } else {
                callback.onResult(false, "Could not create account");
            }
        });
    }

    public void signIn(String email, String password, AuthCallback callback) {
        IO.execute(() -> {
            String normalized = normalize(email);
            UserAccount account = userDao.findByEmail(normalized);
            if (account == null || account.passwordSalt == null || account.passwordHash == null) {
                callback.onResult(false, "Email or password is incorrect");
                return;
            }
            try {
                byte[] salt = Base64.decode(account.passwordSalt, Base64.NO_WRAP);
                String computedHash = hash(password, salt);
                if (!MessageDigest.isEqual(account.passwordHash.getBytes(StandardCharsets.UTF_8), computedHash.getBytes(StandardCharsets.UTF_8))) {
                    callback.onResult(false, "Email or password is incorrect");
                    return;
                }
                sessionPrefs.edit().putString("current_email", normalized).apply();
                callback.onResult(true, null);
            } catch (Exception error) {
                callback.onResult(false, "Authentication error");
            }
        });
    }

    public static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String hash(String password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS);
        try {
            byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.encodeToString(key, Base64.NO_WRAP);
        } catch (Exception error) {
            throw new IllegalStateException("Password hashing unavailable", error);
        } finally {
            spec.clearPassword();
        }
    }
}
