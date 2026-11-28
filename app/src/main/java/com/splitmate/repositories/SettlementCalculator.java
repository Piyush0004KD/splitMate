package com.splitmate.repositories;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

public final class SettlementCalculator {
    private SettlementCalculator() {}

    public static List<SettlementSuggestion> calculate(Map<Long, GroupMemberBalance> balances) {
        List<Outstanding> debtors = new ArrayList<>();
        List<Outstanding> creditors = new ArrayList<>();
        for (GroupMemberBalance balance : balances.values()) {
            if (balance.netBalancePaise < 0) {
                debtors.add(new Outstanding(balance.memberId, balance.amountOwedPaise()));
            } else if (balance.netBalancePaise > 0) {
                creditors.add(new Outstanding(balance.memberId, balance.amountReceivablePaise()));
            }
        }
        Comparator<Outstanding> order = (left, right) -> {
            int amountOrder = Long.compare(right.amount, left.amount);
            return amountOrder != 0 ? amountOrder : Long.compare(left.memberId, right.memberId);
        };
        Collections.sort(debtors, order);
        Collections.sort(creditors, order);

        List<SettlementSuggestion> suggestions = new ArrayList<>();
        int debtorIndex = 0;
        int creditorIndex = 0;
        while (debtorIndex < debtors.size() && creditorIndex < creditors.size()) {
            Outstanding debtor = debtors.get(debtorIndex);
            Outstanding creditor = creditors.get(creditorIndex);
            long amount = Math.min(debtor.amount, creditor.amount);
            if (amount <= 0) throw new IllegalStateException("Outstanding balance must be positive.");
            suggestions.add(new SettlementSuggestion(debtor.memberId, creditor.memberId, amount));
            debtor.amount -= amount;
            creditor.amount -= amount;
            if (debtor.amount == 0) debtorIndex++;
            if (creditor.amount == 0) creditorIndex++;
        }
        if (debtorIndex != debtors.size() || creditorIndex != creditors.size()) {
            throw new IllegalArgumentException("Group balances do not reconcile.");
        }
        return suggestions;
    }

    private static final class Outstanding {
        final long memberId;
        long amount;

        Outstanding(long memberId, long amount) {
            this.memberId = memberId;
            this.amount = amount;
        }
    }
}
