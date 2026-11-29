package com.splitmate.auth;

import android.content.Context;
import android.content.SharedPreferences;

/** Manages active session and device-local preferences (like QR paths) backed by SharedPreferences, while accounts are stored in Room via AuthRepository. */
public final class LocalAccountStore {
    private static final String PREFS = "local_accounts_v1";
    private static final String SESSION = "current_email";
    private final SharedPreferences preferences;
    private final AuthRepository authRepository;

    public LocalAccountStore(Context context) {
        Context appContext = context.getApplicationContext();
        preferences = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        authRepository = new AuthRepository(appContext);
    }

    public String currentEmail() { return preferences.getString(SESSION, null); }
    public boolean isSignedIn() { return currentEmail() != null; }
    public void signOut() { preferences.edit().remove(SESSION).apply(); }

    public AuthRepository getAuthRepository() {
        return authRepository;
    }

    public String qrPath() {
        String email = currentEmail();
        return email == null ? null : preferences.getString(accountPrefix(email) + "qr_path", null);
    }

    public void setQrPath(String path) {
        String email = currentEmail();
        if (email != null) preferences.edit().putString(accountPrefix(email) + "qr_path", path).apply();
    }

    private static String accountPrefix(String email) {
        try {
            byte[] digest = java.security.MessageDigest.getInstance("SHA-256").digest(email.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return "account_" + android.util.Base64.encodeToString(digest, android.util.Base64.URL_SAFE | android.util.Base64.NO_WRAP | android.util.Base64.NO_PADDING) + "_";
        } catch (Exception error) { throw new IllegalStateException(error); }
    }
}
