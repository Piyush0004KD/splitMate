
package com.splitmate.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Patterns;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.splitmate.R;
import com.splitmate.auth.AuthRepository;
import com.splitmate.auth.LocalAccountStore;

public class LoginActivity extends AppCompatActivity {

    private LocalAccountStore accounts;
    private AuthRepository authRepository;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private TextInputEditText emailInput, passwordInput;
    private TextInputLayout emailLayout, passwordLayout;
    private boolean creating;
    private TextView switchMode, heading;
    private Button submit;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        accounts = new LocalAccountStore(this);
        authRepository = accounts.getAuthRepository();

        if (accounts.isSignedIn()) {
            openApp();
            return;
        }

        buildScreen();
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_VERTICAL);
        root.setPadding(dp(28), dp(24), dp(28), dp(24));
        root.setBackgroundColor(getColor(R.color.app_background));

        heading = new TextView(this);
        heading.setTextSize(26);
        heading.setTypeface(null, android.graphics.Typeface.BOLD);
        heading.setTextColor(getColor(R.color.primary_text));
        heading.setText("Welcome to SplitMate");
        root.addView(heading, new LinearLayout.LayoutParams(-1, -2));

        TextView note = new TextView(this);
        note.setText("Your Room-backed account stays securely on this device.");
        note.setTextColor(getColor(R.color.secondary_text));
        note.setTextSize(14);

        LinearLayout.LayoutParams noteParams =
                new LinearLayout.LayoutParams(-1, -2);
        noteParams.topMargin = dp(4);
        noteParams.bottomMargin = dp(24);
        root.addView(note, noteParams);

        emailLayout = field("Email");
        emailInput = new TextInputEditText(this);
        emailInput.setSingleLine(true);
        emailInput.setInputType(
                InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        );
        emailLayout.addView(emailInput);
        root.addView(emailLayout);

        passwordLayout = field("Password");
        passwordInput = new TextInputEditText(this);
        passwordInput.setSingleLine(true);
        passwordInput.setInputType(
                InputType.TYPE_CLASS_TEXT |
                InputType.TYPE_TEXT_VARIATION_PASSWORD
        );
        passwordLayout.addView(passwordInput);

        LinearLayout.LayoutParams passwordParams =
                new LinearLayout.LayoutParams(-1, -2);
        passwordParams.topMargin = dp(16);
        root.addView(passwordLayout, passwordParams);

        submit = new Button(this);
        submit.setBackgroundColor(getColor(R.color.primary_purple));
        submit.setTextColor(getColor(R.color.white));
        submit.setOnClickListener(v -> submit());

        LinearLayout.LayoutParams submitParams =
                new LinearLayout.LayoutParams(-1, dp(50));
        submitParams.topMargin = dp(24);
        root.addView(submit, submitParams);

        switchMode = new TextView(this);
        switchMode.setGravity(Gravity.CENTER);
        switchMode.setPadding(0, dp(20), 0, dp(16));
        switchMode.setTextColor(getColor(R.color.primary_purple));
        switchMode.setTypeface(null, android.graphics.Typeface.BOLD);
        switchMode.setOnClickListener(v -> {
            creating = !creating;
            updateMode();
        });
        root.addView(switchMode);

        setContentView(root);
        updateMode();
    }

    private TextInputLayout field(String hint) {
        TextInputLayout layout = new TextInputLayout(this);
        layout.setHint(hint);
        layout.setBoxBackgroundMode(
                TextInputLayout.BOX_BACKGROUND_OUTLINE
        );
        return layout;
    }

    private void updateMode() {
        heading.setText(
                creating ? "Create local account" : "Welcome to SplitMate"
        );
        submit.setText(creating ? "Sign up" : "Log in");
        switchMode.setText(
                creating
                        ? "Already have an account? Log in"
                        : "New here? Create an account"
        );
    }

    private void submit() {
        emailLayout.setError(null);
        passwordLayout.setError(null);

        String email = emailInput.getText() == null
                ? ""
                : emailInput.getText().toString().trim();

        String password = passwordInput.getText() == null
                ? ""
                : passwordInput.getText().toString();

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailLayout.setError("Enter a valid email");
            return;
        }

        if (creating && password.length() < 6) {
            passwordLayout.setError("Use at least 6 characters");
            return;
        }

        submit.setEnabled(false);

        AuthRepository.AuthCallback callback = (success, error) ->
                mainHandler.post(() -> {
                    if (isFinishing() || isDestroyed()) return;

                    submit.setEnabled(true);

                    if (!success) {
                        if (creating) {
                            emailLayout.setError(
                                    error != null ? error :
                                    "An account with this email already exists"
                            );
                        } else {
                            passwordLayout.setError(
                                    error != null ? error :
                                    "Email or password is incorrect"
                            );
                        }
                        return;
                    }

                    openApp();
                });

        if (creating) {
            authRepository.createAccount(email, password, callback);
        } else {
            authRepository.signIn(email, password, callback);
        }
    }

    private void openApp() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private int dp(int value) {
        return Math.round(
                value * getResources().getDisplayMetrics().density
        );
    }
}
