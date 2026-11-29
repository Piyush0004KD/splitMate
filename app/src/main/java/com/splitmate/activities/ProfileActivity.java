package com.splitmate.activities;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import com.google.android.material.appbar.MaterialToolbar;
import com.splitmate.R;
import com.splitmate.auth.LocalAccountStore;
import java.io.File;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

public class ProfileActivity extends AppCompatActivity {
    private LocalAccountStore accounts;
    private ImageView qrImage;
    private TextView empty;
    private ActivityResultLauncher<String> imagePicker;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        accounts = new LocalAccountStore(this);
        imagePicker = registerForActivityResult(new ActivityResultContracts.GetContent(), this::saveQr);
        buildScreen();
        loadQr();
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(getColor(R.color.app_background));

        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle("My account");
        toolbar.setBackgroundColor(getColor(R.color.app_background));
        toolbar.setNavigationIcon(R.drawable.ic_arrow_back);
        toolbar.setNavigationOnClickListener(v -> finish());
        root.addView(toolbar);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(24), dp(16), dp(24), dp(24));

        TextView email = new TextView(this);
        email.setText(accounts.currentEmail());
        email.setTextSize(18);
        email.setTypeface(null, android.graphics.Typeface.BOLD);
        email.setTextColor(getColor(R.color.primary_text));
        content.addView(email);

        empty = new TextView(this);
        empty.setText("Add your UPI QR so others can scan it when paying you.");
        empty.setGravity(Gravity.CENTER);
        empty.setTextColor(getColor(R.color.secondary_text));
        empty.setPadding(0, dp(24), 0, dp(16));
        content.addView(empty);

        qrImage = new ImageView(this);
        qrImage.setAdjustViewBounds(true);
        qrImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams imageParams = new LinearLayout.LayoutParams(-1, 0, 1);
        content.addView(qrImage, imageParams);

        Button choose = new Button(this);
        choose.setText("Add or change UPI QR");
        choose.setBackgroundColor(getColor(R.color.primary_purple));
        choose.setTextColor(getColor(R.color.white));
        choose.setOnClickListener(v -> imagePicker.launch("image/*"));
        content.addView(choose, new LinearLayout.LayoutParams(-1, dp(48)));

        Button share = new Button(this);
        share.setText("Share QR");
        share.setBackgroundColor(getColor(R.color.dark_purple));
        share.setTextColor(getColor(R.color.white));
        share.setOnClickListener(v -> shareQr());
        LinearLayout.LayoutParams shareParams = new LinearLayout.LayoutParams(-1, dp(48));
        shareParams.topMargin = dp(12);
        content.addView(share, shareParams);

        Button logout = new Button(this);
        logout.setText("Log out");
        logout.setBackgroundColor(getColor(R.color.expense_red));
        logout.setTextColor(getColor(R.color.white));
        logout.setOnClickListener(v -> {
            accounts.signOut();
            startActivity(new Intent(this, LoginActivity.class));
            finish();
        });
        LinearLayout.LayoutParams logoutParams = new LinearLayout.LayoutParams(-1, dp(48));
        logoutParams.topMargin = dp(12);
        content.addView(logout, logoutParams);

        root.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
    }

    private void loadQr() {
        String path = accounts.qrPath();
        if (path == null) { qrImage.setVisibility(ImageView.GONE); empty.setVisibility(TextView.VISIBLE); return; }
        File image = new File(path);
        if (!image.exists()) { accounts.setQrPath(null); qrImage.setVisibility(ImageView.GONE); empty.setVisibility(TextView.VISIBLE); return; }
        qrImage.setImageURI(Uri.fromFile(image));
        qrImage.setVisibility(ImageView.VISIBLE);
        empty.setVisibility(TextView.GONE);
    }

    private void saveQr(Uri source) {
        if (source == null) return;
        File directory = new File(getFilesDir(), "upi_qr");
        if (!directory.exists() && !directory.mkdirs()) { toast("Couldn't save QR image"); return; }
        File destination = new File(directory, UUID.randomUUID() + ".img");
        try (InputStream input = getContentResolver().openInputStream(source); OutputStream output = new java.io.FileOutputStream(destination)) {
            if (input == null) throw new IllegalStateException("Image unavailable");
            byte[] buffer = new byte[8192]; int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            accounts.setQrPath(destination.getAbsolutePath());
            loadQr();
        } catch (Exception error) {
            destination.delete();
            toast("Couldn't save QR image");
        }
    }

    private void shareQr() {
        String path = accounts.qrPath();
        if (path == null) { toast("Add a QR image first"); return; }
        try {
            Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".files", new File(path));
            Intent share = new Intent(Intent.ACTION_SEND);
            share.setType("image/*");
            share.putExtra(Intent.EXTRA_STREAM, uri);
            share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share, "Share UPI QR"));
        } catch (Exception error) { toast("Couldn't share QR image"); }
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
