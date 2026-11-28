package com.splitmate.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.splitmate.R;
import com.splitmate.adapters.HomeAdapter;
import com.splitmate.auth.LocalAccountStore;
import com.splitmate.models.Friend;
import com.splitmate.repositories.BalanceCalculator;
import com.splitmate.repositories.BalanceRepository;
import com.splitmate.repositories.GroupRepository;
import com.splitmate.repositories.GroupSummary;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {
    private final android.os.Handler mainHandler = new android.os.Handler();
    private BalanceRepository repository;
    private GroupRepository groupRepository;
    private HomeAdapter adapter;
    private TextView owedTotal, oweTotal;
    private RecyclerView friendsList;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!new LocalAccountStore(this).isSignedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);
        repository = new BalanceRepository(getApplicationContext());
        groupRepository = new GroupRepository(getApplicationContext());
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        findViewById(R.id.profile_button).setOnClickListener(v ->
                startActivity(new Intent(this, ProfileActivity.class)));
        owedTotal = findViewById(R.id.owed_total);
        oweTotal = findViewById(R.id.owe_total);
        friendsList = findViewById(R.id.friends_list);
        friendsList.setLayoutManager(new LinearLayoutManager(this));
        adapter = new HomeAdapter(this, new HomeAdapter.Listener() {
            @Override public void onOpenFriend(Friend friend) {
                Intent intent = new Intent(MainActivity.this, FriendDetailActivity.class);
                intent.putExtra(FriendDetailActivity.EXTRA_FRIEND_ID, friend.id);
                intent.putExtra(FriendDetailActivity.EXTRA_FRIEND_NAME, friend.name);
                startActivity(intent);
            }
            @Override public void onLongPressFriend(Friend friend) { confirmDeleteFriend(friend); }
            @Override public void onOpenGroup(GroupSummary summary) {
                Intent intent = new Intent(MainActivity.this, GroupDetailActivity.class);
                intent.putExtra(GroupDetailActivity.EXTRA_GROUP_ID, summary.group.id);
                startActivity(intent);
            }
        });
        friendsList.setAdapter(adapter);
        FloatingActionButton add = findViewById(R.id.add_friend);
        add.setOnClickListener(v -> showAddOptions(add));
    }

    @Override protected void onResume() {
        super.onResume();
        loadFriends();
        loadGroups();
    }

    private void loadFriends() {
        repository.getFriends(friends -> mainHandler.post(() -> {
            adapter.submitFriends(friends);
            owedTotal.setText(String.format(Locale.getDefault(), "%.2f", BalanceCalculator.totalOwedToMe(friends)));
            oweTotal.setText(String.format(Locale.getDefault(), "%.2f", BalanceCalculator.totalIOwe(friends)));
        }));
    }

    private void loadGroups() {
        groupRepository.getGroupSummaries((groups, error) -> mainHandler.post(() -> {
            if (isFinishing()) return;
            if (error != null) {
                new MaterialAlertDialogBuilder(this).setTitle("Couldn't load groups")
                        .setMessage(error.getMessage() == null ? "Please try again." : error.getMessage())
                        .setPositiveButton("OK", null).show();
                return;
            }
            adapter.submitGroups(groups);
        }));
    }

    private void showAddFriendDialog() {
        TextInputLayout inputLayout = new TextInputLayout(this);
        inputLayout.setHint("Friend Name");
        inputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        inputLayout.setPadding(dp(4), dp(8), dp(4), 0);
        TextInputEditText input = new TextInputEditText(inputLayout.getContext());
        input.setSingleLine(true);
        inputLayout.addView(input);
        android.widget.FrameLayout container = new android.widget.FrameLayout(this);
        container.setPadding(dp(20), 0, dp(20), 0);
        container.addView(inputLayout);
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("Add Friend").setView(container).setNegativeButton("Cancel", null)
                .setPositiveButton("Add", null).create();
        dialog.setOnShowListener(unused -> {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                String name = input.getText() == null ? "" : input.getText().toString().trim();
                if (name.isEmpty()) { inputLayout.setError("Enter a name"); return; }
                dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                repository.addFriend(name, () -> mainHandler.post(() -> { if (!isFinishing()) { dialog.dismiss(); loadFriends(); } }));
            });
            input.requestFocus();
        });
        dialog.show();
    }

    private void showAddOptions(FloatingActionButton anchor) {
        PopupMenu menu = new PopupMenu(this, anchor);
        MenuItem addFriend = menu.getMenu().add("Add friend");
        addFriend.setOnMenuItemClickListener(item -> {
            showAddFriendDialog();
            return true;
        });
        MenuItem createGroup = menu.getMenu().add("Create group");
        createGroup.setOnMenuItemClickListener(item -> {
            startActivity(new Intent(this, GroupFormActivity.class));
            return true;
        });
        menu.show();
    }

    private void confirmDeleteFriend(Friend friend) {
        new MaterialAlertDialogBuilder(this).setTitle("Delete Friend")
                .setMessage("Are you sure you want to delete " + friend.name + "? All transaction history will be lost.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> repository.deleteFriend(friend.id,
                        (deleted, error) -> mainHandler.post(() -> {
                            if (deleted) loadFriends();
                            else new MaterialAlertDialogBuilder(this).setTitle("Couldn't delete friend")
                                    .setMessage(error == null ? "Friend could not be deleted." : error)
                                    .setPositiveButton("OK", null).show();
                        })))
                .show();
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
