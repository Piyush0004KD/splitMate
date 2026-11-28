package com.splitmate.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.splitmate.R;
import com.splitmate.repositories.GroupSummary;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class GroupAdapter extends RecyclerView.Adapter<GroupAdapter.GroupHolder> {
    public interface Listener {
        void onOpen(GroupSummary summary);
    }

    private final Listener listener;
    private final List<GroupSummary> groups = new ArrayList<>();

    public GroupAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<GroupSummary> values) {
        groups.clear();
        groups.addAll(values);
        notifyDataSetChanged();
    }

    @NonNull @Override public GroupHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.row_group, parent, false);
        return new GroupHolder(view);
    }

    @Override public void onBindViewHolder(@NonNull GroupHolder holder, int position) {
        GroupSummary item = groups.get(position);
        holder.name.setText(item.group.name + (item.group.archived ? " · Archived" : ""));
        holder.avatar.setText(item.group.name == null || item.group.name.isEmpty()
                ? "G" : item.group.name.substring(0, 1).toUpperCase(Locale.getDefault()));
        holder.description.setText(item.group.description == null ? "" : item.group.description);
        holder.memberCount.setText(item.memberCount + (item.memberCount == 1 ? " member" : " members"));
        holder.itemView.setOnClickListener(v -> listener.onOpen(item));
    }

    @Override public int getItemCount() {
        return groups.size();
    }

    static final class GroupHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView avatar;
        final TextView description;
        final TextView memberCount;

        GroupHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.group_name);
            avatar = itemView.findViewById(R.id.group_avatar);
            description = itemView.findViewById(R.id.group_description);
            memberCount = itemView.findViewById(R.id.group_member_count);
        }
    }
}
