package com.splitmate.auth;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Locale;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Device-local demo accounts. Nothing in this class communicates with a server. */
public final class LocalAccountStore {
    private static final String PREFS = "local_accounts_v1";
    private static final String SESSION = "current_email";
    private static final int ITERATIONS = 120_000;
    private static final int KEY_BITS = 256;
    private final SharedPreferences preferences;

    public LocalAccountStore(Context context) {
        preferences = context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public String currentEmail() { return preferences.getString(SESSION, null); }
    public boolean isSignedIn() { return currentEmail() != null; }
    public void signOut() { preferences.edit().remove(SESSION).apply(); }

    public boolean createAccount(String email, String password) {
        String normalized = normalize(email);
        if (normalized.isEmpty() || password == null || password.length() < 6 || hasAccount(normalized)) return false;
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String prefix = accountPrefix(normalized);
        preferences.edit().putString(prefix + "email", normalized)
                .putString(prefix + "salt", Base64.encodeToString(salt, Base64.NO_WRAP))
                .putString(prefix + "hash", hash(password, salt))
                .putString(SESSION, normalized).apply();
        return true;
    }

    public boolean signIn(String email, String password) {
        String normalized = normalize(email);
        String prefix = accountPrefix(normalized);
        String storedEmail = preferences.getString(prefix + "email", null);
        String saltText = preferences.getString(prefix + "salt", null);
        String expected = preferences.getString(prefix + "hash", null);
        if (storedEmail == null || !storedEmail.equals(normalized) || saltText == null || expected == null) return false;
        try {
            byte[] salt = Base64.decode(saltText, Base64.NO_WRAP);
            if (!MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), hash(password, salt).getBytes(StandardCharsets.UTF_8))) return false;
            preferences.edit().putString(SESSION, normalized).apply();
            return true;
        } catch (IllegalArgumentException error) { return false; }
    }

    private boolean hasAccount(String email) {
        return email.equals(preferences.getString(accountPrefix(email) + "email", null));
    }

    public String qrPath() {
        String email = currentEmail();
        return email == null ? null : preferences.getString(accountPrefix(email) + "qr_path", null);
    }

    public void setQrPath(String path) {
        String email = currentEmail();
        if (email != null) preferences.edit().putString(accountPrefix(email) + "qr_path", path).apply();
    }

    private static String normalize(String email) { return email == null ? "" : email.trim().toLowerCase(Locale.ROOT); }
    private static String accountPrefix(String email) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(email.getBytes(StandardCharsets.UTF_8));
            return "account_" + Base64.encodeToString(digest, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING) + "_";
        } catch (Exception error) { throw new IllegalStateException(error); }
    }

    private static String hash(String password, byte[] salt) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, KEY_BITS);
        try {
            byte[] key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
            return Base64.encodeToString(key, Base64.NO_WRAP);
        } catch (Exception error) { throw new IllegalStateException("Password hashing unavailable", error); }
        finally { spec.clearPassword(); }
    }
}
