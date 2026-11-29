package com.splitmate.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.splitmate.R;
import com.splitmate.models.Friend;
import com.splitmate.repositories.GroupSummary;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HomeAdapter extends RecyclerView.Adapter<HomeAdapter.HomeHolder> {
    public interface Listener {
        void onOpenFriend(Friend friend);
        void onLongPressFriend(Friend friend);
        void onOpenGroup(GroupSummary summary);
    }

    private static final int GROUP_HEADER = 0;
    private static final int GROUP_ROW = 1;
    private static final int GROUP_EMPTY = 2;
    private static final int FRIEND_HEADER = 3;
    private static final int FRIEND_ROW = 4;
    private static final int FRIEND_EMPTY = 5;

    private final Context context;
    private final Listener listener;
    private final List<Object> rows = new ArrayList<>();

    public HomeAdapter(Context context, Listener listener) {
        this.context = context;
        this.listener = listener;
        rows.add(new SectionHeader(true));
        rows.add(EmptyRow.GROUPS);
        rows.add(new SectionHeader(false));
        rows.add(EmptyRow.FRIENDS);
    }

    public void submitGroups(List<GroupSummary> groups) {
        replaceSection(true, groups);
    }

    public void submitFriends(List<Friend> friends) {
        replaceSection(false, friends);
    }

    private void replaceSection(boolean groupsSection, List<?> values) {
        int headerPosition = groupsSection ? 0 : findHeaderPosition(false);
        int start = headerPosition + 1;
        int end = groupsSection ? findHeaderPosition(false) : rows.size();
        rows.subList(start, end).clear();
        if (values.isEmpty()) {
            rows.add(start, groupsSection ? EmptyRow.GROUPS : EmptyRow.FRIENDS);
        } else {
            rows.addAll(start, values);
        }
        notifyDataSetChanged();
    }

    private int findHeaderPosition(boolean groupsSection) {
        for (int i = 0; i < rows.size(); i++) {
            Object row = rows.get(i);
            if (row instanceof SectionHeader && ((SectionHeader) row).groups == groupsSection) return i;
        }
        throw new IllegalStateException("Home section header is missing.");
    }

    @Override public int getItemViewType(int position) {
        Object row = rows.get(position);
        if (row instanceof SectionHeader) return ((SectionHeader) row).groups ? GROUP_HEADER : FRIEND_HEADER;
        if (row == EmptyRow.GROUPS) return GROUP_EMPTY;
        if (row == EmptyRow.FRIENDS) return FRIEND_EMPTY;
        return row instanceof GroupSummary ? GROUP_ROW : FRIEND_ROW;
    }

    @NonNull @Override public HomeHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        if (viewType == GROUP_ROW) {
            return new HomeHolder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.row_group, parent, false));
        }
        if (viewType == FRIEND_ROW) {
            return new HomeHolder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.row_friend, parent, false));
        }
        if (viewType == GROUP_HEADER) return new HomeHolder(createGroupsHeader(parent));
        if (viewType == FRIEND_HEADER) return new HomeHolder(createSectionHeader(parent, "Friends"));
        return new HomeHolder(createEmptyRow(parent,
                viewType == GROUP_EMPTY ? "No groups yet. Create one to start sharing expenses." : "No friends added yet."));
    }

    @Override public void onBindViewHolder(@NonNull HomeHolder holder, int position) {
        Object row = rows.get(position);
        if (row instanceof GroupSummary) {
            GroupSummary summary = (GroupSummary) row;
            holder.groupName.setText(summary.group.name + (summary.group.archived ? " · Archived" : ""));
            holder.groupAvatar.setText(summary.group.name == null || summary.group.name.isEmpty()
                    ? "G" : summary.group.name.substring(0, 1).toUpperCase(Locale.getDefault()));
            holder.description.setText(summary.group.description == null ? "" : summary.group.description);
            holder.memberCount.setText(summary.memberCount + (summary.memberCount == 1 ? " member" : " members"));
            holder.itemView.setOnClickListener(v -> listener.onOpenGroup(summary));
        } else if (row instanceof Friend) {
            Friend friend = (Friend) row;
            holder.friendName.setText(friend.name);
            holder.avatar.setText(friend.name == null || friend.name.isEmpty()
                    ? "?" : friend.name.substring(0, 1).toUpperCase(Locale.getDefault()));
            double balance = friend.totalBalance;
            if (balance == 0) {
                holder.balance.setText("Settled up");
                holder.balance.setTextColor(context.getColor(R.color.balance_neutral));
            } else if (balance > 0) {
                holder.balance.setText(String.format(Locale.getDefault(), "Owes you: %.2f", Math.abs(balance)));
                holder.balance.setTextColor(context.getColor(R.color.balance_positive));
            } else {
                holder.balance.setText(String.format(Locale.getDefault(), "You owe: %.2f", Math.abs(balance)));
                holder.balance.setTextColor(context.getColor(R.color.balance_negative));
            }
            holder.itemView.setOnClickListener(v -> listener.onOpenFriend(friend));
            holder.itemView.setOnLongClickListener(v -> {
                listener.onLongPressFriend(friend);
                return true;
            });
        }
    }

    @Override public int getItemCount() {
        return rows.size();
    }

    private View createGroupsHeader(ViewGroup parent) {
        return createSectionHeader(parent, "Groups");
    }

    private View createSectionHeader(ViewGroup parent, String titleText) {

        TextView title = new TextView(parent.getContext());

        title.setText(titleText);
        title.setTextSize(18);

        title.setTextColor(context.getColor(R.color.text_primary));

        title.setTypeface(
                android.graphics.Typeface.create(
                        "sans-serif-medium",
                        android.graphics.Typeface.NORMAL
                )
        );

        title.setPadding(dp(8), dp(16), dp(8), dp(10));

        androidx.core.view.ViewCompat.setAccessibilityHeading(title, true);

        return title;
    }

    private View createEmptyRow(ViewGroup parent, String message) {

        TextView empty = new TextView(parent.getContext());

        empty.setText(message);
        empty.setTextSize(14);

        empty.setTextColor(
                context.getColor(R.color.text_secondary)
        );

        empty.setGravity(android.view.Gravity.CENTER);

        empty.setPadding(
                dp(20),
                dp(24),
                dp(20),
                dp(24)
        );

        android.graphics.drawable.GradientDrawable background =
                new android.graphics.drawable.GradientDrawable();

        background.setColor(
                context.getColor(R.color.surface)
        );

        background.setCornerRadius(dp(18));

        background.setStroke(
                dp(1),
                context.getColor(R.color.outline)
        );

        empty.setBackground(background);

        RecyclerView.LayoutParams params =
                new RecyclerView.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                );

        params.setMargins(dp(4), dp(4), dp(4), dp(8));

        empty.setLayoutParams(params);

        return empty;
    }

    private int dp(int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    private static final class SectionHeader {
        final boolean groups;

        SectionHeader(boolean groups) {
            this.groups = groups;
        }
    }

    private enum EmptyRow { GROUPS, FRIENDS }

    static final class HomeHolder extends RecyclerView.ViewHolder {
        final TextView groupName;
        final TextView groupAvatar;
        final TextView friendName;
        final TextView description;
        final TextView memberCount;
        final TextView avatar;
        final TextView balance;

        HomeHolder(@NonNull View itemView) {
            super(itemView);
            groupName = itemView.findViewById(R.id.group_name);
            groupAvatar = itemView.findViewById(R.id.group_avatar);
            friendName = itemView.findViewById(R.id.friend_name);
            description = itemView.findViewById(R.id.group_description);
            memberCount = itemView.findViewById(R.id.group_member_count);
            avatar = itemView.findViewById(R.id.avatar);
            balance = itemView.findViewById(R.id.friend_balance);
        }
    }
}
