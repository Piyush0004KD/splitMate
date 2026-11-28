package com.splitmate.repositories;

import com.splitmate.models.ExpenseAllocation;
import com.splitmate.models.GroupExpense;
import com.splitmate.models.GroupMember;
import com.splitmate.models.GroupSettlement;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class GroupBalanceCalculator {
    private GroupBalanceCalculator() {}

    public static Map<Long, GroupMemberBalance> calculate(long groupId, List<GroupMember> members,
            List<GroupExpense> expenses, List<ExpenseAllocation> allocations,
            List<GroupSettlement> settlements) {
        Map<Long, long[]> totals = new LinkedHashMap<>();
        for (GroupMember member : members) {
            if (member.groupId == groupId) totals.put(member.id, new long[4]);
        }

        Map<Long, GroupExpense> includedExpenses = new HashMap<>();
        Map<Long, Long> allocationSums = new HashMap<>();
        Map<Long, HashSet<Long>> allocatedMembers = new HashMap<>();
        for (GroupExpense expense : expenses) {
            if (expense.groupId != groupId || expense.deletedAt != null || !expense.finalized) continue;
            if (expense.totalPaise <= 0) throw new IllegalArgumentException("Expense total must be positive.");
            long[] payerTotals = totals.get(expense.payerMemberId);
            if (payerTotals == null) throw new IllegalArgumentException("Expense payer is not a group member.");
            payerTotals[0] = add(payerTotals[0], expense.totalPaise);
            includedExpenses.put(expense.id, expense);
        }

        for (ExpenseAllocation allocation : allocations) {
            GroupExpense expense = includedExpenses.get(allocation.expenseId);
            if (expense == null) continue;
            if (allocation.groupId != groupId || expense.groupId != allocation.groupId) {
                throw new IllegalArgumentException("Expense allocation belongs to another group.");
            }
            if (allocation.amountPaise < 0) throw new IllegalArgumentException("Expense allocation cannot be negative.");
            long[] memberTotals = totals.get(allocation.memberId);
            if (memberTotals == null) throw new IllegalArgumentException("Allocation member is not in the group.");
            memberTotals[1] = add(memberTotals[1], allocation.amountPaise);
            HashSet<Long> membersForExpense = allocatedMembers.get(allocation.expenseId);
            if (membersForExpense == null) {
                membersForExpense = new HashSet<>();
                allocatedMembers.put(allocation.expenseId, membersForExpense);
            }
            if (!membersForExpense.add(allocation.memberId)) {
                throw new IllegalArgumentException("Expense contains a duplicate participant allocation.");
            }
            Long current = allocationSums.get(allocation.expenseId);
            allocationSums.put(allocation.expenseId, add(current == null ? 0L : current, allocation.amountPaise));
        }
        for (GroupExpense expense : includedExpenses.values()) {
            Long allocationSum = allocationSums.get(expense.id);
            if (allocationSum == null || allocationSum != expense.totalPaise) {
                throw new IllegalArgumentException("Expense allocations do not equal the expense total.");
            }
        }

        for (GroupSettlement settlement : settlements) {
            if (settlement.groupId != groupId) continue;
            if (settlement.amountPaise <= 0 || settlement.fromMemberId == settlement.toMemberId) {
                throw new IllegalArgumentException("Settlement record is invalid.");
            }
            long[] fromTotals = totals.get(settlement.fromMemberId);
            long[] toTotals = totals.get(settlement.toMemberId);
            if (fromTotals == null || toTotals == null) {
                throw new IllegalArgumentException("Settlement member is not in the group.");
            }
            fromTotals[2] = add(fromTotals[2], settlement.amountPaise);
            toTotals[3] = add(toTotals[3], settlement.amountPaise);
        }

        Map<Long, GroupMemberBalance> result = new LinkedHashMap<>();
        long balanceSum = 0;
        for (Map.Entry<Long, long[]> entry : totals.entrySet()) {
            long[] values = entry.getValue();
            long net = add(subtract(values[0], values[1]), subtract(values[2], values[3]));
            result.put(entry.getKey(), new GroupMemberBalance(entry.getKey(), values[0], values[1], net));
            balanceSum = add(balanceSum, net);
        }
        if (balanceSum != 0) throw new IllegalStateException("Group balances do not sum to zero.");
        return result;
    }

    private static long add(long left, long right) {
        return GroupMoney.add(left, right);
    }

    private static long subtract(long left, long right) {
        return GroupMoney.subtract(left, right);
    }
}
