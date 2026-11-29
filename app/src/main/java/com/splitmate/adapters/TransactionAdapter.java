package com.splitmate.adapters;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.splitmate.R;
import com.splitmate.models.FriendTransaction;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class TransactionAdapter extends RecyclerView.Adapter<TransactionAdapter.TransactionHolder> {
    public interface Listener { void onDelete(FriendTransaction transaction); }
    private final Context context;
    private final Listener listener;
    private final List<FriendTransaction> transactions = new ArrayList<>();
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.getDefault());

    public TransactionAdapter(Context context, Listener listener) { this.context = context; this.listener = listener; }

    public void submit(List<FriendTransaction> items) {
        transactions.clear();
        transactions.addAll(items);
        notifyDataSetChanged();
    }

    @NonNull @Override public TransactionHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new TransactionHolder(LayoutInflater.from(parent.getContext()).inflate(R.layout.row_transaction, parent, false));
    }

    @Override
    public void onBindViewHolder(
            @NonNull TransactionHolder holder,
            int position) {

        FriendTransaction tx = transactions.get(position);

        boolean given = tx.type == FriendTransaction.GIVEN;

        int color = context.getColor(
                given
                        ? R.color.balance_positive
                        : R.color.balance_negative
        );

        int backgroundColor = context.getColor(
                given
                        ? R.color.positive_background
                        : R.color.negative_background
        );

        // Transaction icon

        holder.icon.setText(given ? "\u2197" : "\u2199");

        holder.icon.setTextColor(color);

        holder.icon.setBackgroundTintList(
                android.content.res.ColorStateList.valueOf(
                        backgroundColor
                )
        );

        // Transaction description

        holder.description.setText(
                tx.description == null || tx.description.isEmpty()
                        ? (given ? "Given" : "Received")
                        : tx.description
        );

        // Transaction information

        holder.meta.setText(
                (given ? "Money given" : "Money received")
                        + " \u00B7 "
                        + formatDate(tx.date)
        );

        // Transaction amount

        holder.amount.setText(
                String.format(
                        Locale.getDefault(),
                        "%s%.2f",
                        given ? "+" : "-",
                        tx.amount
                )
        );

        holder.amount.setTextColor(color);

        // Delete transaction

        holder.delete.setOnClickListener(
                v -> listener.onDelete(tx)
        );
    }

    private String formatDate(String rawDate) {
        try { return LocalDateTime.parse(rawDate).format(DATE_FORMAT); }
        catch (Exception ignored) {
            try { return OffsetDateTime.parse(rawDate).toLocalDate().format(DATE_FORMAT); }
            catch (Exception ignoredAgain) { return rawDate; }
        }
    }

    @Override public int getItemCount() { return transactions.size(); }

    static class TransactionHolder extends RecyclerView.ViewHolder {
        final TextView icon, description, meta, amount;
        final ImageButton delete;
        TransactionHolder(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.transaction_icon);
            description = itemView.findViewById(R.id.transaction_description);
            meta = itemView.findViewById(R.id.transaction_meta);
            amount = itemView.findViewById(R.id.transaction_amount);
            delete = itemView.findViewById(R.id.delete_transaction);
        }
    }
}
