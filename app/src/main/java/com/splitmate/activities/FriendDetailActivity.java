package com.splitmate.activities;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.splitmate.R;
import com.splitmate.adapters.TransactionAdapter;
import com.splitmate.models.Friend;
import com.splitmate.models.FriendTransaction;
import com.splitmate.repositories.BalanceRepository;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

public class FriendDetailActivity extends AppCompatActivity {
    public static final String EXTRA_FRIEND_ID = "friend_id";
    public static final String EXTRA_FRIEND_NAME = "friend_name";
    private final android.os.Handler mainHandler = new android.os.Handler();
    private int friendId;
    private String friendName;
    private BalanceRepository repository;
    private TransactionAdapter adapter;
    private TextView balanceLabel, balanceAmount, empty;
    private RecyclerView transactionsList;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_friend_detail);
        friendId = getIntent().getIntExtra(EXTRA_FRIEND_ID, -1);
        friendName = getIntent().getStringExtra(EXTRA_FRIEND_NAME);
        if (friendId < 0 || friendName == null) { finish(); return; }
        repository = new BalanceRepository(getApplicationContext());
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(friendName);
        toolbar.setNavigationOnClickListener(v -> finish());
        balanceLabel = findViewById(R.id.balance_label);
        balanceAmount = findViewById(R.id.balance_amount);
        empty = findViewById(R.id.empty_transactions);
        transactionsList = findViewById(R.id.transactions_list);
        transactionsList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new TransactionAdapter(this, this::confirmDeleteTransaction);
        transactionsList.setAdapter(adapter);
        FloatingActionButton add = findViewById(R.id.add_transaction);
        add.setOnClickListener(v -> showAddTransactionDialog());
    }

    @Override protected void onResume() { super.onResume(); if (repository != null) loadData(); }

    private void loadData() {
        repository.getFriendTransactions(friendId, txs -> mainHandler.post(() -> {
            if (isFinishing()) return;
            adapter.submit(txs);
            empty.setVisibility(txs.isEmpty() ? View.VISIBLE : View.GONE);
            transactionsList.setVisibility(txs.isEmpty() ? View.INVISIBLE : View.VISIBLE);
        }));
        repository.getFriend(friendId, friend -> mainHandler.post(() -> {
                if (isFinishing() || friend == null) return;
                double balance = friend.totalBalance;
                int color = getColor(balance == 0 ? R.color.balance_neutral
                        : balance > 0 ? R.color.balance_positive : R.color.balance_negative);
                balanceLabel.setText(balance == 0 ? "Settled up" : balance > 0 ? friendName + " owes you" : "You owe " + friendName);
                balanceAmount.setText(String.format(Locale.getDefault(), "%.2f", Math.abs(balance)));
                balanceLabel.setTextColor(color);
                balanceAmount.setTextColor(color);
            }));
    }

    private void showAddTransactionDialog() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(4), dp(20), 0);
        TextInputLayout amountLayout = new TextInputLayout(this);
        amountLayout.setHint("Amount");
        amountLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        TextInputEditText amountInput = new TextInputEditText(amountLayout.getContext());
        amountInput.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amountInput.setSingleLine(true);
        amountLayout.addView(amountInput);
        TextInputLayout descriptionLayout = new TextInputLayout(this);
        descriptionLayout.setHint("Description (Optional)");
        descriptionLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        LinearLayout.LayoutParams descriptionParams = new LinearLayout.LayoutParams(-1, -2);
        descriptionParams.topMargin = dp(12);
        TextInputEditText descriptionInput = new TextInputEditText(descriptionLayout.getContext());
        descriptionInput.setSingleLine(true);
        descriptionLayout.addView(descriptionInput);
        RadioGroup typeGroup = new RadioGroup(this);
        typeGroup.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton given = new RadioButton(this); given.setText("Given"); given.setId(View.generateViewId());
        RadioButton received = new RadioButton(this); received.setText("Received"); received.setId(View.generateViewId());
        typeGroup.addView(given); typeGroup.addView(received); typeGroup.check(given.getId());
        form.addView(amountLayout); form.addView(descriptionLayout, descriptionParams);
        LinearLayout.LayoutParams typeParams = new LinearLayout.LayoutParams(-1, -2);
        typeParams.topMargin = dp(8); form.addView(typeGroup, typeParams);

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Add Transaction").setView(form).setNegativeButton("Cancel", null)
                .setPositiveButton("Save", null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String raw = amountInput.getText() == null ? "" : amountInput.getText().toString().trim();
            double amount;
            try { amount = Double.parseDouble(raw); }
            catch (NumberFormatException ex) { amountLayout.setError("Enter a valid amount"); return; }
            if (!Double.isFinite(amount) || amount <= 0) { amountLayout.setError("Amount must be greater than zero"); return; }
            amountLayout.setError(null);
            String description = descriptionInput.getText() == null ? "" : descriptionInput.getText().toString();
            int type = typeGroup.getCheckedRadioButtonId() == given.getId() ? FriendTransaction.GIVEN : FriendTransaction.RECEIVED;
            String date = LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            repository.addTransaction(new FriendTransaction(friendId, amount, description, date, type), () -> mainHandler.post(() -> {
                if (!isFinishing()) { dialog.dismiss(); loadData(); }
            }));
        }));
        dialog.show();
    }

    private void confirmDeleteTransaction(FriendTransaction transaction) {
        new MaterialAlertDialogBuilder(this).setTitle("Delete Transaction")
                .setMessage("Are you sure you want to delete this transaction?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> repository.deleteTransaction(transaction.id, friendId, () -> mainHandler.post(this::loadData)))
                .show();
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
