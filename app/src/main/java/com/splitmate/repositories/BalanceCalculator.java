package com.splitmate.repositories;

import com.splitmate.models.Friend;
import com.splitmate.models.FriendTransaction;
import java.util.List;

/** Pure balance rules shared by database updates and the dashboard. */
public final class BalanceCalculator {
    private BalanceCalculator() {}

    public static double calculate(List<FriendTransaction> transactions) {
        double balance = 0.0;
        for (FriendTransaction transaction : transactions) {
            if (transaction.type == FriendTransaction.GIVEN) balance += transaction.amount;
            else balance -= transaction.amount;
        }
        return balance;
    }

    public static double totalOwedToMe(List<Friend> friends) {
        double total = 0.0;
        for (Friend friend : friends) if (friend.totalBalance > 0) total += friend.totalBalance;
        return total;
    }

    public static double totalIOwe(List<Friend> friends) {
        double total = 0.0;
        for (Friend friend : friends) if (friend.totalBalance < 0) total += Math.abs(friend.totalBalance);
        return total;
    }
}
