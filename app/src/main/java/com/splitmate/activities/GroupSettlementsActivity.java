package com.splitmate.activities;

import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.MaterialAutoCompleteTextView;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.splitmate.R;
import com.splitmate.models.GroupMember;
import com.splitmate.models.GroupSettlement;
import com.splitmate.repositories.GroupMoney;
import com.splitmate.repositories.GroupRepository;
import com.splitmate.repositories.GroupSnapshot;
import com.splitmate.repositories.SettlementSuggestion;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class GroupSettlementsActivity extends AppCompatActivity {
    private final Handler mainHandler = new Handler();
    private long groupId;
    private GroupRepository repository;
    private LinearLayout suggestionsContainer;
    private LinearLayout settlementsContainer;
    private TextView noSuggestions;
    private MaterialButton recordPayment;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        groupId = getIntent().getLongExtra(GroupDetailActivity.EXTRA_GROUP_ID, -1);
        if (groupId < 1) {
            finish();
            return;
        }
        setContentView(R.layout.activity_group_settlements);
        repository = new GroupRepository(getApplicationContext());
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        suggestionsContainer = findViewById(R.id.suggestions_container);
        settlementsContainer = findViewById(R.id.settlements_container);
        noSuggestions = findViewById(R.id.no_suggestions);
        recordPayment = findViewById(R.id.record_payment);
        recordPayment.setOnClickListener(v -> {
            if (snapshot != null) showManualRecordDialog(snapshot);
        });
    }

    @Override protected void onResume() {
        super.onResume();
        load();
    }

    private void load() {
        repository.loadSnapshot(groupId, (snapshot, error) -> mainHandler.post(() -> {
            if (isFinishing()) return;
            if (error != null) {
                showError("Couldn't load settlements", error);
                return;
            }
            this.snapshot = snapshot;
            render(snapshot);
        }));
    }

    private GroupSnapshot snapshot;

    private void render(GroupSnapshot snapshot) {
        suggestionsContainer.removeAllViews();
        settlementsContainer.removeAllViews();
        recordPayment.setEnabled(!snapshot.suggestions.isEmpty());
        noSuggestions.setVisibility(snapshot.suggestions.isEmpty() ? android.view.View.VISIBLE : android.view.View.GONE);
        for (SettlementSuggestion suggestion : snapshot.suggestions) {
            MaterialCardView card = card();
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(8), dp(8), dp(8));
            TextView detail = new TextView(this);
            detail.setText(name(snapshot, suggestion.fromMemberId) + " pays "
                    + name(snapshot, suggestion.toMemberId) + "\n" + money(suggestion.amountPaise));
            detail.setTextSize(15);
            detail.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            row.addView(detail);
            Button record = new Button(this);
            record.setText("Record");
            record.setOnClickListener(v -> showRecordDialog(snapshot, suggestion));
            row.addView(record);
            card.addView(row);
            suggestionsContainer.addView(card);
        }

        Set<Long> reversedIds = new HashSet<>();
        for (GroupSettlement settlement : snapshot.settlements) {
            if (settlement.reversesSettlementId != null) reversedIds.add(settlement.reversesSettlementId);
        }
        for (GroupSettlement settlement : snapshot.settlements) {
            MaterialCardView card = card();
            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(12), dp(8), dp(12), dp(8));
            String heading;
            if (settlement.isReversal()) {
                heading = "Reversal of payment #" + settlement.reversesSettlementId;
            } else {
                heading = name(snapshot, settlement.fromMemberId) + " paid "
                        + name(snapshot, settlement.toMemberId);
                if (reversedIds.contains(settlement.id)) heading += " · Reversed";
            }
            TextView text = new TextView(this);
            text.setText(heading + "\n" + money(settlement.amountPaise) + " · "
                    + new java.text.SimpleDateFormat("MMM d, yyyy HH:mm", java.util.Locale.getDefault())
                    .format(settlement.completedAt == 0 ? new java.util.Date() : new java.util.Date(settlement.completedAt)));
            content.addView(text);
            if (!settlement.isReversal() && !reversedIds.contains(settlement.id)) {
                Button reverse = new Button(this);
                reverse.setText("Reverse");
                reverse.setOnClickListener(v -> confirmReversal(settlement));
                content.addView(reverse);
            }
            card.addView(content);
            settlementsContainer.addView(card);
        }
        if (snapshot.settlements.isEmpty()) {
            settlementsContainer.addView(message("No completed settlements yet."));
        }
    }

    private void showManualRecordDialog(GroupSnapshot snapshot) {
        List<GroupMember> members = snapshot.members;
        if (members.size() < 2) {
            new MaterialAlertDialogBuilder(this).setMessage("Add at least two members before recording a payment.")
                    .setPositiveButton("OK", null).show();
            return;
        }

        String[] memberNames = new String[members.size()];
        long[] memberIds = new long[members.size()];
        for (int i = 0; i < members.size(); i++) {
            GroupMember member = members.get(i);
            memberIds[i] = member.id;
            memberNames[i] = name(snapshot, member.id) + (member.isActive() ? "" : " · Left");
        }

        int[] selectedPayer = {0};
        int[] selectedReceiver = {1};
        SettlementSuggestion firstSuggestion = snapshot.suggestions.get(0);
        for (int i = 0; i < memberIds.length; i++) {
            if (memberIds[i] == firstSuggestion.fromMemberId) selectedPayer[0] = i;
            if (memberIds[i] == firstSuggestion.toMemberId) selectedReceiver[0] = i;
        }

        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), 0);

        TextInputLayout payerLayout = dropdownLayout("Paid by");
        dropdownInput(payerLayout, memberNames, selectedPayer);
        form.addView(payerLayout);

        TextInputLayout receiverLayout = dropdownLayout("Received by");
        dropdownInput(receiverLayout, memberNames, selectedReceiver);
        form.addView(receiverLayout);

        TextInputLayout amountLayout = new TextInputLayout(this);
        amountLayout.setHint("Amount (₹)");
        amountLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        amountLayout.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        TextInputEditText amountInput = new TextInputEditText(amountLayout.getContext());
        amountInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER |
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amountInput.setSingleLine(true);
        amountLayout.addView(amountInput);
        form.addView(amountLayout);

        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Record payment")
                .setMessage("Choose who paid and who received it. Either person can enter the payment.")
                .setView(form).setNegativeButton("Cancel", null)
                .setPositiveButton("Save payment", null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    if (selectedPayer[0] == selectedReceiver[0]) {
                        receiverLayout.setError("Choose a different member.");
                        return;
                    }
                    receiverLayout.setError(null);
                    long amount;
                    try {
                        amount = GroupMoney.parsePaise(amountInput.getText() == null
                                ? "" : amountInput.getText().toString());
                        if (amount <= 0) throw new IllegalArgumentException("Amount must be greater than zero.");
                    } catch (IllegalArgumentException error) {
                        amountLayout.setError(error.getMessage());
                        return;
                    }
                    amountLayout.setError(null);
                    dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    repository.recordSettlement(groupId, memberIds[selectedPayer[0]], memberIds[selectedReceiver[0]],
                            amount, UUID.randomUUID().toString(), (id, error) -> mainHandler.post(() -> {
                                if (isFinishing()) return;
                                if (error != null) {
                                    dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                    amountLayout.setError(error.getMessage() == null
                                            ? "Payment could not be recorded." : error.getMessage());
                                    return;
                                }
                                dialog.dismiss();
                                load();
                            }));
                }));
        dialog.show();
    }

    private TextInputLayout dropdownLayout(String hint) {
        TextInputLayout layout = new TextInputLayout(this);
        layout.setHint(hint);
        layout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        layout.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        return layout;
    }

    private MaterialAutoCompleteTextView dropdownInput(TextInputLayout layout, String[] names, int[] selected) {
        MaterialAutoCompleteTextView input = new MaterialAutoCompleteTextView(layout.getContext());
        input.setSimpleItems(names);
        input.setText(names[selected[0]], false);
        input.setKeyListener(null);
        input.setOnClickListener(v -> input.showDropDown());
        input.setOnItemClickListener((parent, view, position, id) -> selected[0] = position);
        layout.addView(input);
        return input;
    }

    private void showRecordDialog(GroupSnapshot snapshot, SettlementSuggestion suggestion) {
        TextInputLayout inputLayout = new TextInputLayout(this);
        inputLayout.setHint("Payment amount (₹)");
        inputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        inputLayout.setPadding(dp(20), dp(8), dp(20), 0);
        TextInputEditText input = new TextInputEditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER |
                android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setSingleLine(true);
        input.setText(GroupMoney.formatRupees(suggestion.amountPaise));
        inputLayout.addView(input);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(name(snapshot, suggestion.fromMemberId) + " pays "
                        + name(snapshot, suggestion.toMemberId))
                .setView(inputLayout).setNegativeButton("Cancel", null)
                .setPositiveButton("Record payment", null).create();
        dialog.setOnShowListener(unused -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    long amount;
                    try {
                        amount = GroupMoney.parsePaise(input.getText() == null ? "" : input.getText().toString());
                        if (amount <= 0) throw new IllegalArgumentException("Amount must be greater than zero.");
                    } catch (IllegalArgumentException error) {
                        inputLayout.setError(error.getMessage());
                        return;
                    }
                    dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    repository.recordSettlement(groupId, suggestion.fromMemberId, suggestion.toMemberId,
                            amount, UUID.randomUUID().toString(), (id, error) -> mainHandler.post(() -> {
                                if (isFinishing()) return;
                                if (error != null) {
                                    dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                    inputLayout.setError(error.getMessage());
                                    return;
                                }
                                dialog.dismiss();
                                load();
                            }));
                }));
        dialog.show();
    }

    private void confirmReversal(GroupSettlement settlement) {
        new MaterialAlertDialogBuilder(this).setTitle("Reverse settlement")
                .setMessage("This adds an immutable reversal record and restores the original balance impact.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Reverse", (dialog, which) -> repository.reverseSettlement(groupId,
                        settlement.id, UUID.randomUUID().toString(), (id, error) -> mainHandler.post(() -> {
                            if (error != null) showError("Couldn't reverse settlement", error);
                            else load();
                        }))).show();
    }

    private String name(GroupSnapshot snapshot, long memberId) {
        String value = snapshot.memberNames.get(memberId);
        return value == null ? "Former member" : value;
    }

    private String money(long paise) {
        return "₹" + GroupMoney.formatRupees(paise);
    }

    private MaterialCardView card() {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(dp(12), dp(4), dp(12), dp(4));
        card.setLayoutParams(params);
        card.setUseCompatPadding(true);
        return card;
    }

    private TextView message(String value) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setPadding(dp(16), dp(8), dp(16), dp(8));
        return text;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void showError(String title, Exception error) {
        new MaterialAlertDialogBuilder(this).setTitle(title)
                .setMessage(error.getMessage() == null ? "Please try again." : error.getMessage())
                .setPositiveButton("OK", null).show();
    }
}
