package com.splitmate.activities;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.splitmate.R;
import com.splitmate.adapters.GroupAdapter;
import com.splitmate.repositories.GroupRepository;
import com.splitmate.repositories.GroupSummary;
import java.util.List;

public class GroupsActivity extends AppCompatActivity {
    private final Handler mainHandler = new Handler();
    private GroupRepository repository;
    private GroupAdapter adapter;
    private TextView empty;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_groups);
        repository = new GroupRepository(getApplicationContext());
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        empty = findViewById(R.id.empty_groups);
        RecyclerView list = findViewById(R.id.groups_list);
        list.setLayoutManager(new LinearLayoutManager(this));
        adapter = new GroupAdapter(summary -> {
            Intent intent = new Intent(this, GroupDetailActivity.class);
            intent.putExtra(GroupDetailActivity.EXTRA_GROUP_ID, summary.group.id);
            startActivity(intent);
        });
        list.setAdapter(adapter);
        FloatingActionButton create = findViewById(R.id.create_group);
        create.setOnClickListener(v -> startActivity(new Intent(this, GroupFormActivity.class)));
    }

    @Override protected void onResume() {
        super.onResume();
        loadGroups();
    }

    private void loadGroups() {
        repository.getGroupSummaries((groups, error) -> mainHandler.post(() -> {
            if (isFinishing()) return;
            if (error != null) {
                showError(error);
                return;
            }
            adapter.submit(groups);
            empty.setVisibility(groups.isEmpty() ? View.VISIBLE : View.GONE);
        }));
    }

    private void showError(Exception error) {
        new MaterialAlertDialogBuilder(this).setTitle("Couldn't load groups")
                .setMessage(error.getMessage() == null ? "Please try again." : error.getMessage())
                .setPositiveButton("OK", null).show();
    }
}
