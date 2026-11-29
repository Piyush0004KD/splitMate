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
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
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
    private LocalAccountStore accountStore;
    private HomeAdapter adapter;
    private TextView owedTotal, oweTotal, netTotal, netSubtitle, userNameText;
    private RecyclerView friendsList;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        accountStore = new LocalAccountStore(this);
        if (!accountStore.isSignedIn()) {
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

        findViewById(R.id.notification_button).setOnClickListener(v ->
                new MaterialAlertDialogBuilder(this)
                        .setTitle("Notifications")
                        .setMessage("You are all caught up! No pending payment requests.")
                        .setPositiveButton("OK", null)
                        .show());

        userNameText = findViewById(R.id.user_name_text);
        String email = accountStore.currentEmail();
        if (email != null && !email.isEmpty()) {
            String username = email.contains("@") ? email.substring(0, email.indexOf('@')) : email;
            userNameText.setText(username.substring(0, 1).toUpperCase(Locale.ROOT) + username.substring(1));
        }

        owedTotal = findViewById(R.id.owed_total);
        oweTotal = findViewById(R.id.owe_total);
        netTotal = findViewById(R.id.net_total);
        netSubtitle = findViewById(R.id.net_subtitle);

        // Quick Actions
        findViewById(R.id.action_add_expense).setOnClickListener(v -> showAddOptions(findViewById(R.id.action_add_expense)));
        findViewById(R.id.action_create_group).setOnClickListener(v -> startActivity(new Intent(this, GroupFormActivity.class)));
        findViewById(R.id.action_add_friend).setOnClickListener(v -> showAddFriendDialog());
        findViewById(R.id.action_settle_up).setOnClickListener(v -> startActivity(new Intent(this, GroupsActivity.class)));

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

        // Bottom Navigation
        BottomNavigationView bottomNav = findViewById(R.id.bottom_navigation);
        bottomNav.setSelectedItemId(R.id.nav_home);
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) {
                return true;
            } else if (id == R.id.nav_groups) {
                startActivity(new Intent(this, GroupsActivity.class));
                return true;
            } else if (id == R.id.nav_friends) {
                showAddFriendDialog();
                return true;
            } else if (id == R.id.nav_profile) {
                startActivity(new Intent(this, ProfileActivity.class));
                return true;
            }
            return false;
        });
    }

    @Override protected void onResume() {
        super.onResume();
        loadFriends();
        loadGroups();
        BottomNavigationView bottomNav = findViewById(R.id.bottom_navigation);
        if (bottomNav != null) bottomNav.setSelectedItemId(R.id.nav_home);
    }

    private void loadFriends() {
        repository.getFriends(friends -> mainHandler.post(() -> {
            adapter.submitFriends(friends);
            double owed = BalanceCalculator.totalOwedToMe(friends);
            double owe = BalanceCalculator.totalIOwe(friends);
            double net = owed - owe;
            owedTotal.setText(String.format(Locale.getDefault(), "%.2f", owed));
            oweTotal.setText(String.format(Locale.getDefault(), "%.2f", owe));
            netTotal.setText(String.format(Locale.getDefault(), "₹%.2f", net));
            if (net > 0) {
                netSubtitle.setText(String.format(Locale.getDefault(), "Overall you are owed ₹%.2f", net));
            } else if (net < 0) {
                netSubtitle.setText(String.format(Locale.getDefault(), "Overall you owe ₹%.2f", Math.abs(net)));
            } else {
                netSubtitle.setText("All balances settled up");
            }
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

    private void showAddOptions(android.view.View anchor) {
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
