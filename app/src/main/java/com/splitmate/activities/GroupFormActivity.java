package com.splitmate.activities;

import android.os.Bundle;
import android.os.Handler;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.splitmate.R;
import com.splitmate.models.Friend;
import com.splitmate.repositories.GroupRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class GroupFormActivity extends AppCompatActivity {
    private final Handler mainHandler = new Handler();
    private final Set<Integer> selectedFriendIds = new HashSet<>();
    private final List<Friend> availableFriends = new ArrayList<>();
    private GroupRepository repository;
    private TextInputLayout nameLayout;
    private TextInputEditText nameInput;
    private TextInputEditText descriptionInput;
    private TextView selectedText;
    private MaterialButton selectButton;
    private MaterialButton saveButton;
    private boolean friendsLoaded;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_group_form);
        repository = new GroupRepository(getApplicationContext());
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        nameLayout = findViewById(R.id.group_name_layout);
        nameInput = findViewById(R.id.group_name);
        descriptionInput = findViewById(R.id.group_description);
        selectedText = findViewById(R.id.selected_members);
        selectButton = findViewById(R.id.select_members);
        saveButton = findViewById(R.id.save_group);
        selectButton.setOnClickListener(v -> showFriendPicker());
        saveButton.setOnClickListener(v -> createGroup());
        loadFriends();
    }

    private void loadFriends() {
        selectButton.setEnabled(false);
        repository.getFriends((friends, error) -> mainHandler.post(() -> {
            if (isFinishing()) return;
            if (error != null) {
                showError("Couldn't load friends", error);
                return;
            }
            availableFriends.clear();
            availableFriends.addAll(friends);
            friendsLoaded = true;
            selectButton.setEnabled(true);
            updateSelectedText();
        }));
    }

    private void showFriendPicker() {
        if (!friendsLoaded) return;
        if (availableFriends.isEmpty()) {
            new MaterialAlertDialogBuilder(this).setMessage("Add friends before creating a group.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        String[] names = new String[availableFriends.size()];
        boolean[] checked = new boolean[availableFriends.size()];
        for (int i = 0; i < availableFriends.size(); i++) {
            Friend friend = availableFriends.get(i);
            names[i] = friend.name;
            checked[i] = selectedFriendIds.contains(friend.id);
        }
        new MaterialAlertDialogBuilder(this).setTitle("Select group members")
                .setMultiChoiceItems(names, checked, (dialog, which, isChecked) -> {
                    int id = availableFriends.get(which).id;
                    if (isChecked) selectedFriendIds.add(id);
                    else selectedFriendIds.remove(id);
                    updateSelectedText();
                }).setPositiveButton("Done", null).show();
    }

    private void createGroup() {
        String name = nameInput.getText() == null ? "" : nameInput.getText().toString().trim();
        if (name.isEmpty()) {
            nameLayout.setError("Enter a group name.");
            return;
        }
        if (selectedFriendIds.isEmpty()) {
            new MaterialAlertDialogBuilder(this).setMessage("Select at least one group member.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        nameLayout.setError(null);
        saveButton.setEnabled(false);
        String description = descriptionInput.getText() == null ? "" : descriptionInput.getText().toString();
        repository.createGroup(name, description, new ArrayList<>(selectedFriendIds), (id, error) ->
                mainHandler.post(() -> {
                    if (isFinishing()) return;
                    saveButton.setEnabled(true);
                    if (error != null) {
                        showError("Couldn't create group", error);
                        return;
                    }
                    android.widget.Toast.makeText(this, "Group created", android.widget.Toast.LENGTH_SHORT).show();
                    finish();
                }));
    }

    private void updateSelectedText() {
        List<String> names = new ArrayList<>();
        for (Friend friend : availableFriends) {
            if (selectedFriendIds.contains(friend.id)) names.add(friend.name);
        }
        selectedText.setText(names.isEmpty() ? "No friends selected" : android.text.TextUtils.join(", ", names));
    }

    private void showError(String title, Exception error) {
        new MaterialAlertDialogBuilder(this).setTitle(title)
                .setMessage(error.getMessage() == null ? "Please try again." : error.getMessage())
                .setPositiveButton("OK", null).show();
    }
}
