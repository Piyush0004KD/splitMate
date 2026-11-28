package com.splitmate.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.splitmate.R;
import com.splitmate.models.ExpenseGroup;
import com.splitmate.models.ExpenseAllocation;
import com.splitmate.models.Friend;
import com.splitmate.models.GroupExpense;
import com.splitmate.models.GroupMember;
import com.splitmate.repositories.GroupMemberBalance;
import com.splitmate.repositories.GroupRepository;
import com.splitmate.repositories.GroupSnapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GroupDetailActivity extends AppCompatActivity {
    public static final String EXTRA_GROUP_ID = "group_id";
    private final Handler mainHandler = new Handler();
    private long groupId;
    private GroupRepository repository;
    private GroupSnapshot snapshot;
    private TextView description;
    private TextView total;
    private LinearLayout membersContainer;
    private LinearLayout expensesContainer;
    private Button addMember;
    private Button addExpense;
    private Button archiveGroup;
    private Button settlements;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        groupId = getIntent().getLongExtra(EXTRA_GROUP_ID, -1);
        if (groupId < 1) {
            finish();
            return;
        }
        setContentView(R.layout.activity_group_detail);
        repository = new GroupRepository(getApplicationContext());
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        description = findViewById(R.id.group_description);
        total = findViewById(R.id.group_total);
        membersContainer = findViewById(R.id.members_container);
        expensesContainer = findViewById(R.id.expenses_container);
        addMember = findViewById(R.id.add_member);
        addExpense = findViewById(R.id.add_expense);
        archiveGroup = findViewById(R.id.archive_group);
        settlements = findViewById(R.id.open_settlements);
        addMember.setOnClickListener(v -> showAddMember());
        addExpense.setOnClickListener(v -> openExpense(0));
        archiveGroup.setOnClickListener(v -> confirmArchive());
        settlements.setOnClickListener(v -> {
            Intent intent = new Intent(this, GroupSettlementsActivity.class);
            intent.putExtra(EXTRA_GROUP_ID, groupId);
            startActivity(intent);
        });
    }

    @Override protected void onResume() {
        super.onResume();
        loadGroup();
    }

    private void loadGroup() {
        repository.loadSnapshot(groupId, (value, error) -> mainHandler.post(() -> {
            if (isFinishing()) return;
            if (error != null) {
                showError("Couldn't load group", error);
                return;
            }
            snapshot = value;
            render();
        }));
    }

    private void render() {
        ExpenseGroup group = snapshot.group;
        ((MaterialToolbar) findViewById(R.id.toolbar)).setTitle(group.name);
        description.setText(group.description == null ? "" : group.description);
        long totalPaise = 0;
        int activeCount = 0;
        for (GroupExpense expense : snapshot.expenses) {
            if (expense.deletedAt == null && expense.finalized) {
                totalPaise = com.splitmate.repositories.GroupMoney.add(totalPaise, expense.totalPaise);
            }
        }
        for (GroupMember member : snapshot.members) if (member.isActive()) activeCount++;
        total.setText(activeCount + (activeCount == 1 ? " member · " : " members · ")
                + money(totalPaise) + " current expenses");
        ((TextView) findViewById(R.id.members_title)).setText("Members · " + activeCount + " active");
        boolean editable = !group.archived;
        addMember.setEnabled(editable);
        addExpense.setEnabled(editable);
        archiveGroup.setEnabled(editable);
        archiveGroup.setText(group.archived ? "Group archived" : "Archive group");
        settlements.setEnabled(true);
        if (group.archived) {
            description.append(description.length() == 0 ? "Archived" : " · Archived");
        }
        renderMembers();
        renderExpenses();
    }

    private void renderMembers() {
        membersContainer.removeAllViews();
        for (GroupMember member : snapshot.members) {
            String name = snapshot.memberNames.get(member.id);
            GroupMemberBalance balance = snapshot.balances.get(member.id);
            MaterialCardView card = card();
            LinearLayout row = new LinearLayout(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(16), dp(12), dp(8), dp(12));
            LinearLayout details = new LinearLayout(this);
            details.setOrientation(LinearLayout.VERTICAL);
            details.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            TextView nameText = new TextView(this);
            nameText.setText(name + (member.isActive() ? "" : " · Left"));
            nameText.setTextSize(16);
            nameText.setTypeface(null, android.graphics.Typeface.BOLD);
            details.addView(nameText);
            TextView paidAndShare = new TextView(this);
            paidAndShare.setText("Paid " + money(balance.totalPaidPaise) + " · Share "
                    + money(balance.totalSharePaise));
            paidAndShare.setTextSize(13);
            paidAndShare.setTextColor(getColor(R.color.balance_neutral));
            details.addView(paidAndShare);
            TextView netBalance = new TextView(this);
            netBalance.setText(balanceDescription(balance));
            netBalance.setTextSize(14);
            netBalance.setTypeface(null, android.graphics.Typeface.BOLD);
            netBalance.setTextColor(getColor(balance.netBalancePaise > 0
                    ? R.color.balance_positive
                    : balance.netBalancePaise < 0 ? R.color.balance_negative : R.color.balance_neutral));
            details.addView(netBalance);
            details.setOnClickListener(v -> openMemberBalance(member.id));
            row.addView(details);
            if (member.isActive() && !snapshot.group.archived) {
                Button leave = new com.google.android.material.button.MaterialButton(this, null,
                        com.google.android.material.R.attr.materialButtonOutlinedStyle);
                leave.setText("Remove");
                leave.setOnClickListener(v -> confirmLeave(member, name));
                row.addView(leave);
            }
            card.addView(row);
            membersContainer.addView(card);
        }
        if (snapshot.members.isEmpty()) membersContainer.addView(message("No members."));
    }

    private void renderExpenses() {
        expensesContainer.removeAllViews();
        boolean locked = !snapshot.settlements.isEmpty();
        for (GroupExpense expense : snapshot.expenses) {
            if (!expense.finalized) continue;
            String payer = snapshot.memberNames.get(expense.payerMemberId);
            MaterialCardView card = card();
            LinearLayout content = new LinearLayout(this);
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(16), dp(12), dp(12), dp(8));
            TextView title = new TextView(this);
            title.setText(expense.title + (expense.deletedAt == null ? "" : " · Deleted"));
            title.setTextSize(16);
            title.setTypeface(null, android.graphics.Typeface.BOLD);
            content.addView(title);
            TextView metadata = new TextView(this);
            metadata.setText(money(expense.totalPaise) + " · Paid by " + payer + "\n"
                    + expense.expenseDate + " · " + (expense.category == null ? "Other" : expense.category)
                    + " · " + (expense.splitMethod.equals("EQUAL") ? "Equal split" : "Custom split"));
            metadata.setTextSize(13);
            metadata.setTextColor(getColor(R.color.balance_neutral));
            content.addView(metadata);
            LinearLayout actions = new LinearLayout(this);
            if (expense.deletedAt == null && !locked && !snapshot.group.archived) {
                Button edit = new Button(this);
                edit.setText("Edit");
                edit.setOnClickListener(v -> openExpense(expense.id));
                actions.addView(edit);
                Button delete = new Button(this);
                delete.setText("Delete");
                delete.setOnClickListener(v -> confirmDeleteExpense(expense));
                actions.addView(delete);
            }
            content.addView(actions);
            card.addView(content);
            card.setOnClickListener(v -> showExpenseDetails(expense));
            expensesContainer.addView(card);
        }
        if (snapshot.expenses.isEmpty()) expensesContainer.addView(message("No expenses yet."));
        if (locked) {
            TextView lockNotice = message("Expenses are locked because this group has completed settlement history.");
            expensesContainer.addView(lockNotice, 0);
        }
    }

    private void showExpenseDetails(GroupExpense expense) {
        StringBuilder text = new StringBuilder();
        text.append("Paid by: ").append(snapshot.memberNames.get(expense.payerMemberId)).append('\n')
                .append("Participants and shares:\n");
        for (ExpenseAllocation allocation : snapshot.allocations) {
            if (allocation.expenseId == expense.id) {
                text.append("• ").append(snapshot.memberNames.get(allocation.memberId)).append(": ")
                        .append(money(allocation.amountPaise)).append('\n');
            }
        }
        if (expense.description != null) text.append("\n").append(expense.description);
        new MaterialAlertDialogBuilder(this).setTitle(expense.title).setMessage(text.toString())
                .setPositiveButton("Close", null).show();
    }

    private void showAddMember() {
        repository.getFriends((friends, error) -> mainHandler.post(() -> {
            if (isFinishing()) return;
            if (error != null) {
                showError("Couldn't load friends", error);
                return;
            }
            List<Friend> choices = new ArrayList<>();
            for (Friend friend : friends) {
                GroupMember existing = null;
                for (GroupMember member : snapshot.members) {
                    if (member.friendId == friend.id) {
                        existing = member;
                        break;
                    }
                }
                if (existing == null || !existing.isActive()) choices.add(friend);
            }
            if (choices.isEmpty()) {
                new MaterialAlertDialogBuilder(this).setMessage("All existing friends are already active in this group.")
                        .setPositiveButton("OK", null).show();
                return;
            }
            String[] names = new String[choices.size()];
            for (int i = 0; i < choices.size(); i++) names[i] = choices.get(i).name;
            new MaterialAlertDialogBuilder(this).setTitle("Add a friend")
                    .setItems(names, (dialog, which) -> repository.addMember(groupId, choices.get(which).id,
                            (id, addError) -> mainHandler.post(() -> {
                                if (addError != null) showError("Couldn't add member", addError);
                                else loadGroup();
                            }))).show();
        }));
    }

    private void confirmLeave(GroupMember member, String name) {
        new MaterialAlertDialogBuilder(this).setTitle("Remove member")
                .setMessage(name + " will no longer be able to join new expenses. Their history and balance will remain.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> repository.leaveMember(groupId, member.id,
                        (success, error) -> mainHandler.post(() -> {
                            if (error != null) showError("Couldn't remove member", error);
                            else loadGroup();
                        }))).show();
    }

    private void confirmArchive() {
        new MaterialAlertDialogBuilder(this).setTitle("Archive group")
                .setMessage("The group and its financial history will be preserved. It will no longer appear in the active groups list.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Archive", (dialog, which) -> repository.archiveGroup(groupId,
                        (success, error) -> mainHandler.post(() -> {
                            if (error != null) showError("Couldn't archive group", error);
                            else finish();
                        }))).show();
    }

    private void confirmDeleteExpense(GroupExpense expense) {
        new MaterialAlertDialogBuilder(this).setTitle("Delete expense")
                .setMessage("This expense will be hidden from current balances but retained in history.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> repository.softDeleteExpense(groupId, expense.id,
                        (success, error) -> mainHandler.post(() -> {
                            if (error != null) showError("Couldn't delete expense", error);
                            else loadGroup();
                        }))).show();
    }

    private void openExpense(long expenseId) {
        Intent intent = new Intent(this, GroupExpenseActivity.class);
        intent.putExtra(EXTRA_GROUP_ID, groupId);
        if (expenseId > 0) intent.putExtra(GroupExpenseActivity.EXTRA_EXPENSE_ID, expenseId);
        startActivity(intent);
    }

    private void openMemberBalance(long memberId) {
        Intent intent = new Intent(this, GroupMemberBalanceActivity.class);
        intent.putExtra(EXTRA_GROUP_ID, groupId);
        intent.putExtra(GroupMemberBalanceActivity.EXTRA_MEMBER_ID, memberId);
        startActivity(intent);
    }

    private String balanceDescription(GroupMemberBalance balance) {
        if (balance.netBalancePaise > 0) return "Should receive " + money(balance.amountReceivablePaise());
        if (balance.netBalancePaise < 0) return "Owes " + money(balance.amountOwedPaise());
        return "Settled";
    }

    private String money(long paise) {
        return "₹" + com.splitmate.repositories.GroupMoney.formatRupees(paise);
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
