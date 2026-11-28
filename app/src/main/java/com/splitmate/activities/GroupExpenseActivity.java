package com.splitmate.activities;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.os.Handler;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.splitmate.R;
import com.splitmate.models.ExpenseAllocation;
import com.splitmate.models.ExpenseGroup;
import com.splitmate.models.GroupExpense;
import com.splitmate.models.GroupMember;
import com.splitmate.repositories.ExpenseAllocationCalculator;
import com.splitmate.repositories.GroupMoney;
import com.splitmate.repositories.GroupRepository;
import com.splitmate.repositories.GroupSnapshot;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public class GroupExpenseActivity extends AppCompatActivity {
    public static final String EXTRA_EXPENSE_ID = "expense_id";
    private static final String[] CATEGORIES = {
            "Food", "Travel", "Stay", "Transport", "Entertainment", "Other"
    };
    private static final String[] SPLIT_LABELS = {"Equal", "Custom"};
    private static final String[] SPLIT_VALUES = {
            ExpenseAllocationCalculator.EQUAL, ExpenseAllocationCalculator.CUSTOM
    };

    private final Handler mainHandler = new Handler();
    private final Set<Long> selectedMemberIds = new HashSet<>();
    private final Map<Long, String> customValues = new HashMap<>();
    private final Map<Long, TextInputEditText> customInputs = new HashMap<>();
    private final List<GroupMember> activeMembers = new ArrayList<>();
    private long groupId;
    private long expenseId;
    private GroupRepository repository;
    private GroupSnapshot snapshot;
    private GroupExpense originalExpense;
    private TextInputLayout titleLayout;
    private TextInputEditText titleInput;
    private TextInputEditText descriptionInput;
    private TextInputLayout amountLayout;
    private TextInputEditText amountInput;
    private TextInputEditText dateInput;
    private Spinner payerSpinner;
    private Spinner categorySpinner;
    private Spinner splitSpinner;
    private LinearLayout participantsContainer;
    private TextView allocationStatus;
    private MaterialButton saveButton;
    private boolean renderingParticipants;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        groupId = getIntent().getLongExtra(GroupDetailActivity.EXTRA_GROUP_ID, -1);
        expenseId = getIntent().getLongExtra(EXTRA_EXPENSE_ID, 0);
        if (groupId < 1) {
            finish();
            return;
        }
        setContentView(R.layout.activity_group_expense);
        repository = new GroupRepository(getApplicationContext());
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(expenseId > 0 ? "Edit expense" : "Add expense");
        toolbar.setNavigationOnClickListener(v -> finish());
        titleLayout = findViewById(R.id.title_layout);
        titleInput = findViewById(R.id.title);
        descriptionInput = findViewById(R.id.description);
        amountLayout = findViewById(R.id.amount_layout);
        amountInput = findViewById(R.id.amount);
        dateInput = findViewById(R.id.date);
        payerSpinner = findViewById(R.id.payer);
        categorySpinner = findViewById(R.id.category);
        splitSpinner = findViewById(R.id.split_method);
        participantsContainer = findViewById(R.id.participants);
        allocationStatus = findViewById(R.id.allocation_status);
        saveButton = findViewById(R.id.save_expense);
        saveButton.setOnClickListener(v -> saveExpense());
        dateInput.setOnClickListener(v -> showDatePicker());
        installSpinner(categorySpinner, CATEGORIES);
        installSpinner(splitSpinner, SPLIT_LABELS);
        splitSpinner.setOnItemSelectedListener(new SimpleItemSelectedListener(() -> renderParticipants()));
        amountInput.addTextChangedListener(watcher(this::updateAllocationStatus));
        repository.loadSnapshot(groupId, (value, error) -> mainHandler.post(() -> {
            if (isFinishing()) return;
            if (error != null) {
                showError("Couldn't load group", error);
                return;
            }
            initialize(value);
        }));
    }

    private void initialize(GroupSnapshot value) {
        snapshot = value;
        if (snapshot.group.archived) {
            showError("Group is archived", new IllegalStateException("Archived groups cannot receive new expenses."));
            finish();
            return;
        }
        activeMembers.clear();
        for (GroupMember member : snapshot.members) if (member.isActive()) activeMembers.add(member);
        if (activeMembers.isEmpty()) {
            showError("No active members", new IllegalStateException("Add an active group member before creating an expense."));
            finish();
            return;
        }
        configurePayerSpinner();
        configureDate();
        if (expenseId > 0) loadExistingExpense();
        else renderParticipants();
    }

    private void configurePayerSpinner() {
        List<String> names = new ArrayList<>();
        for (GroupMember member : activeMembers) names.add(snapshot.memberNames.get(member.id));
        payerSpinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, names));
    }

    private void configureDate() {
        dateInput.setText(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().getTime()));
    }

    private void loadExistingExpense() {
        for (GroupExpense expense : snapshot.expenses) {
            if (expense.id == expenseId && expense.deletedAt == null && expense.finalized) {
                originalExpense = expense;
                break;
            }
        }
        if (originalExpense == null) {
            showError("Expense unavailable", new IllegalArgumentException("This expense is deleted or unavailable."));
            finish();
            return;
        }
        if (!snapshot.settlements.isEmpty()) {
            showError("Expenses are locked", new IllegalStateException(
                    "Expenses cannot be edited after a group settlement."));
            finish();
            return;
        }
        for (ExpenseAllocation allocation : snapshot.allocations) {
            if (allocation.expenseId == expenseId) {
                GroupMember member = findMember(allocation.memberId);
                if (member == null || !member.isActive()) {
                    showError("Former member involved", new IllegalStateException(
                            "This expense includes a former member and cannot be edited. Its history is preserved."));
                    finish();
                    return;
                }
                selectedMemberIds.add(allocation.memberId);
                customValues.put(allocation.memberId, GroupMoney.formatRupees(allocation.amountPaise));
            }
        }
        titleInput.setText(originalExpense.title);
        descriptionInput.setText(originalExpense.description);
        amountInput.setText(GroupMoney.formatRupees(originalExpense.totalPaise));
        dateInput.setText(originalExpense.expenseDate);
        int payerIndex = indexOfMember(originalExpense.payerMemberId);
        if (payerIndex >= 0) payerSpinner.setSelection(payerIndex);
        categorySpinner.setSelection(indexOf(CATEGORIES,
                originalExpense.category == null ? "Other" : originalExpense.category));
        splitSpinner.setSelection(ExpenseAllocationCalculator.CUSTOM.equals(originalExpense.splitMethod) ? 1 : 0);
        renderParticipants();
    }

    private void renderParticipants() {
        if (snapshot == null || renderingParticipants) return;
        renderingParticipants = true;
        participantsContainer.removeAllViews();
        customInputs.clear();
        boolean custom = currentSplitMethod().equals(ExpenseAllocationCalculator.CUSTOM);
        for (GroupMember member : activeMembers) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            CheckBox checkBox = new CheckBox(this);
            checkBox.setText(snapshot.memberNames.get(member.id));
            checkBox.setChecked(selectedMemberIds.contains(member.id));
            row.addView(checkBox);
            if (custom && checkBox.isChecked()) {
                TextInputLayout shareLayout = new TextInputLayout(this);
                shareLayout.setHint(snapshot.memberNames.get(member.id) + " share (₹)");
                shareLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
                TextInputEditText shareInput = new TextInputEditText(this);
                shareInput.setInputType(android.text.InputType.TYPE_CLASS_NUMBER |
                        android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
                shareInput.setSingleLine(true);
                shareInput.setText(customValues.get(member.id));
                shareLayout.addView(shareInput);
                row.addView(shareLayout);
                customInputs.put(member.id, shareInput);
                shareInput.addTextChangedListener(watcher(() -> {
                    customValues.put(member.id, valueOf(shareInput));
                    updateAllocationStatus();
                }));
            }
            checkBox.setOnCheckedChangeListener((button, checked) -> {
                if (checked) selectedMemberIds.add(member.id);
                else {
                    selectedMemberIds.remove(member.id);
                    customValues.remove(member.id);
                }
                renderParticipants();
            });
            participantsContainer.addView(row);
        }
        renderingParticipants = false;
        updateAllocationStatus();
    }

    private void saveExpense() {
        String title = valueOf(titleInput).trim();
        if (title.isEmpty()) {
            titleLayout.setError("Enter an expense title.");
            return;
        }
        titleLayout.setError(null);
        long amount;
        try {
            amount = GroupMoney.parsePaise(valueOf(amountInput));
            if (amount <= 0) throw new IllegalArgumentException("Amount must be greater than zero.");
        } catch (IllegalArgumentException error) {
            amountLayout.setError(error.getMessage());
            return;
        }
        amountLayout.setError(null);
        if (selectedMemberIds.isEmpty()) {
            showError("Select participants", new IllegalArgumentException("Select at least one participant."));
            return;
        }
        String date = valueOf(dateInput).trim();
        if (!isValidDate(date)) {
            showError("Invalid date", new IllegalArgumentException("Use a valid date in YYYY-MM-DD format."));
            return;
        }
        Map<Long, Long> allocations = new HashMap<>();
        try {
            if (currentSplitMethod().equals(ExpenseAllocationCalculator.EQUAL)) {
                allocations.putAll(ExpenseAllocationCalculator.equalSplit(
                        amount, new ArrayList<>(selectedMemberIds)));
            } else {
                for (Long memberId : selectedMemberIds) {
                    TextInputEditText input = customInputs.get(memberId);
                    String raw = input == null ? customValues.get(memberId) : valueOf(input);
                    if (raw == null || raw.trim().isEmpty()) {
                        throw new IllegalArgumentException("Enter a share for every selected participant.");
                    }
                    allocations.put(memberId, GroupMoney.parsePaise(raw));
                }
                allocations = ExpenseAllocationCalculator.customSplit(amount, allocations);
            }
        } catch (IllegalArgumentException error) {
            updateAllocationStatus();
            showError("Invalid split", error);
            return;
        }
        GroupMember payer = activeMembers.get(payerSpinner.getSelectedItemPosition());
        GroupExpense expense = new GroupExpense(groupId, title, valueOf(descriptionInput), amount,
                payer.id, date, String.valueOf(categorySpinner.getSelectedItem()), currentSplitMethod(),
                originalExpense == null ? System.currentTimeMillis() : originalExpense.createdAt);
        if (originalExpense != null) expense.id = originalExpense.id;
        saveButton.setEnabled(false);
        GroupRepository.Callback<Long> callback = (savedId, error) -> mainHandler.post(() -> {
            if (isFinishing()) return;
            saveButton.setEnabled(true);
            if (error != null) {
                showError("Couldn't save expense", error);
                return;
            }
            android.widget.Toast.makeText(this, "Expense saved", android.widget.Toast.LENGTH_SHORT).show();
            finish();
        });
        if (originalExpense == null) repository.createExpense(expense, allocations, callback);
        else repository.updateExpense(expense, allocations, callback);
    }

    private void updateAllocationStatus() {
        if (allocationStatus == null || selectedMemberIds.isEmpty()) {
            if (allocationStatus != null) allocationStatus.setText("Select one or more participants.");
            return;
        }
        try {
            long total = GroupMoney.parsePaise(valueOf(amountInput));
            if (currentSplitMethod().equals(ExpenseAllocationCalculator.EQUAL)) {
                Map<Long, Long> shares = ExpenseAllocationCalculator.equalSplit(total,
                        new ArrayList<>(selectedMemberIds));
                StringBuilder preview = new StringBuilder("Shares: ");
                for (Map.Entry<Long, Long> share : shares.entrySet()) {
                    preview.append(snapshot.memberNames.get(share.getKey())).append(" ")
                            .append(money(share.getValue())).append(" · ");
                }
                allocationStatus.setText(preview.substring(0, preview.length() - 3));
                return;
            }
            long allocated = 0;
            for (Long memberId : selectedMemberIds) {
                String value = customValues.get(memberId);
                if (value == null || value.trim().isEmpty()) {
                    allocationStatus.setText("Enter every custom share. Remaining: " + money(total - allocated));
                    return;
                }
                allocated = GroupMoney.add(allocated, GroupMoney.parsePaise(value));
            }
            long remaining = GroupMoney.subtract(total, allocated);
            allocationStatus.setText(remaining == 0 ? "Custom shares match the total."
                    : "Remaining: " + money(remaining));
        } catch (RuntimeException error) {
            allocationStatus.setText("Enter a valid amount and shares.");
        }
    }

    private void showDatePicker() {
        Calendar calendar = Calendar.getInstance();
        new DatePickerDialog(this, (view, year, month, day) -> {
            Calendar selected = Calendar.getInstance();
            selected.set(year, month, day);
            dateInput.setText(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(selected.getTime()));
        }, calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void installSpinner(Spinner spinner, String[] values) {
        spinner.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, values));
    }

    private int indexOfMember(long memberId) {
        for (int i = 0; i < activeMembers.size(); i++) if (activeMembers.get(i).id == memberId) return i;
        return -1;
    }

    private GroupMember findMember(long memberId) {
        for (GroupMember member : snapshot.members) if (member.id == memberId) return member;
        return null;
    }

    private int indexOf(String[] values, String value) {
        for (int i = 0; i < values.length; i++) if (values[i].equals(value)) return i;
        return values.length - 1;
    }

    private String currentSplitMethod() {
        int position = splitSpinner == null ? 0 : splitSpinner.getSelectedItemPosition();
        return SPLIT_VALUES[Math.max(0, Math.min(position, SPLIT_VALUES.length - 1))];
    }

    private boolean isValidDate(String value) {
        if (value == null) return false;
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        format.setLenient(false);
        try {
            java.text.ParsePosition position = new java.text.ParsePosition(0);
            java.util.Date parsed = format.parse(value, position);
            return parsed != null && position.getIndex() == value.length();
        } catch (RuntimeException error) {
            return false;
        }
    }

    private String money(long paise) {
        return "₹" + GroupMoney.formatRupees(paise);
    }

    private static String valueOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }

    private TextWatcher watcher(Runnable changed) {
        return new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence value, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence value, int start, int before, int count) { changed.run(); }
            @Override public void afterTextChanged(Editable value) {}
        };
    }

    private void showError(String title, Exception error) {
        new MaterialAlertDialogBuilder(this).setTitle(title)
                .setMessage(error.getMessage() == null ? "Please try again." : error.getMessage())
                .setPositiveButton("OK", null).show();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private static final class SimpleItemSelectedListener implements android.widget.AdapterView.OnItemSelectedListener {
        private final Runnable changed;
        SimpleItemSelectedListener(Runnable changed) { this.changed = changed; }
        @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
            changed.run();
        }
        @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
    }
}
