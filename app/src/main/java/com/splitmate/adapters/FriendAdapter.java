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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class FriendAdapter extends RecyclerView.Adapter<FriendAdapter.FriendHolder> {
    public interface Listener { void onOpen(Friend friend); void onLongPress(Friend friend); }
    private final Context context;
    private final Listener listener;
    private final List<Friend> friends = new ArrayList<>();

    public FriendAdapter(Context context, Listener listener) { this.context = context; this.listener = listener; }

    public void submit(List<Friend> items) {
        friends.clear();
        friends.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull @Override public FriendHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new FriendHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.row_friend, parent, false));
    }

    @Override public void onBindViewHolder(@NonNull FriendHolder holder, int position) {
        Friend friend = friends.get(position);
        holder.name.setText(friend.name);
        holder.avatar.setText(friend.name == null || friend.name.isEmpty() ? "?" : friend.name.substring(0, 1).toUpperCase(Locale.getDefault()));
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
        holder.itemView.setOnClickListener(v -> listener.onOpen(friend));
        holder.itemView.setOnLongClickListener(v -> { listener.onLongPress(friend); return true; });
    }

    @Override public int getItemCount() { return friends.size(); }

    static class FriendHolder extends RecyclerView.ViewHolder {
        final TextView avatar, name, balance;
        FriendHolder(@NonNull View itemView) {
            super(itemView);
            avatar = itemView.findViewById(R.id.avatar);
            name = itemView.findViewById(R.id.friend_name);
            balance = itemView.findViewById(R.id.friend_balance);
        }
    }
}
