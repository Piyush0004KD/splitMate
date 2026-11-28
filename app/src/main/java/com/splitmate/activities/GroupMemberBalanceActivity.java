package com.splitmate.activities;

import android.os.Bundle;
import android.os.Handler;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.splitmate.R;
import com.splitmate.models.ExpenseAllocation;
import com.splitmate.models.GroupExpense;
import com.splitmate.repositories.GroupMemberBalance;
import com.splitmate.repositories.GroupMoney;
import com.splitmate.repositories.GroupRepository;
import com.splitmate.repositories.GroupSnapshot;

public class GroupMemberBalanceActivity extends AppCompatActivity {
    public static final String EXTRA_MEMBER_ID = "member_id";
    private final Handler mainHandler = new Handler();
    private long groupId;
    private long memberId;
    private GroupRepository repository;
    private TextView summary;
    private TextView expenses;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        groupId = getIntent().getLongExtra(GroupDetailActivity.EXTRA_GROUP_ID, -1);
        memberId = getIntent().getLongExtra(EXTRA_MEMBER_ID, -1);
        if (groupId < 1 || memberId < 1) {
            finish();
            return;
        }
        setContentView(R.layout.activity_group_member_balance);
        repository = new GroupRepository(getApplicationContext());
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        summary = findViewById(R.id.balance_summary);
        expenses = findViewById(R.id.relevant_expenses);
    }

    @Override protected void onResume() {
        super.onResume();
        repository.loadSnapshot(groupId, (snapshot, error) -> mainHandler.post(() -> {
            if (isFinishing()) return;
            if (error != null) {
                showError(error);
                return;
            }
            render(snapshot);
        }));
    }

    private void render(GroupSnapshot snapshot) {
        GroupMemberBalance balance = snapshot.balances.get(memberId);
        String name = snapshot.memberNames.get(memberId);
        if (balance == null || name == null) {
            finish();
            return;
        }
        ((MaterialToolbar) findViewById(R.id.toolbar)).setTitle(name);
        String position = balance.netBalancePaise > 0 ? "Should receive " + money(balance.netBalancePaise)
                : balance.netBalancePaise < 0 ? "Owes " + money(balance.amountOwedPaise())
                : "Settled up";
        summary.setText("Paid: " + money(balance.totalPaidPaise) + "\nShare: "
                + money(balance.totalSharePaise) + "\nNet: " + position);
        StringBuilder lines = new StringBuilder();
        for (GroupExpense expense : snapshot.expenses) {
            if (expense.deletedAt != null || !expense.finalized) continue;
            boolean involved = expense.payerMemberId == memberId;
            long share = 0;
            for (ExpenseAllocation allocation : snapshot.allocations) {
                if (allocation.expenseId == expense.id && allocation.memberId == memberId) {
                    involved = true;
                    share = allocation.amountPaise;
                }
            }
            if (involved) {
                lines.append(expense.title).append(" · ").append(expense.expenseDate)
                        .append("\nPaid ").append(expense.payerMemberId == memberId ? money(expense.totalPaise) : "₹0.00")
                        .append(" · Share ").append(money(share)).append("\n\n");
            }
        }
        expenses.setText(lines.length() == 0 ? "No current expenses involve this member." : lines.toString().trim());
    }

    private String money(long paise) {
        return "₹" + GroupMoney.formatRupees(paise);
    }

    private void showError(Exception error) {
        new MaterialAlertDialogBuilder(this).setTitle("Couldn't load balance")
                .setMessage(error.getMessage() == null ? "Please try again." : error.getMessage())
                .setPositiveButton("OK", null).show();
    }
}
