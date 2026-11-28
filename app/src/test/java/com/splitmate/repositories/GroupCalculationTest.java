package com.splitmate.repositories;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import com.splitmate.models.ExpenseAllocation;
import com.splitmate.models.GroupExpense;
import com.splitmate.models.GroupMember;
import com.splitmate.models.GroupSettlement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class GroupCalculationTest {
    @Test public void parsesRupeesExactlyToPaise() {
        assertEquals(12345L, GroupMoney.parsePaise("123.45"));
        assertEquals(100L, GroupMoney.parsePaise("1"));
        assertThrows(IllegalArgumentException.class, () -> GroupMoney.parsePaise("1.234"));
        assertThrows(IllegalArgumentException.class, () -> GroupMoney.parsePaise("-1.00"));
        assertThrows(IllegalArgumentException.class, () -> GroupMoney.parsePaise("92233720368547758.08"));
    }

    @Test public void equalSplitDistributesRemainderByMembershipId() {
        Map<Long, Long> result = ExpenseAllocationCalculator.equalSplit(10000L, Arrays.asList(3L, 1L, 2L));
        assertEquals(Long.valueOf(3334L), result.get(1L));
        assertEquals(Long.valueOf(3333L), result.get(2L));
        assertEquals(Long.valueOf(3333L), result.get(3L));
    }

    @Test public void equalSplitAllowsParticipantsWithZeroPaiseShares() {
        Map<Long, Long> result = ExpenseAllocationCalculator.equalSplit(1L, Arrays.asList(1L, 2L, 3L));
        assertEquals(Long.valueOf(1L), result.get(1L));
        assertEquals(Long.valueOf(0L), result.get(2L));
        assertEquals(Long.valueOf(0L), result.get(3L));
    }

    @Test public void rejectsDuplicateParticipantsAndInvalidCustomTotals() {
        assertThrows(IllegalArgumentException.class,
                () -> ExpenseAllocationCalculator.equalSplit(100L, Arrays.asList(1L, 1L)));
        Map<Long, Long> custom = new LinkedHashMap<>();
        custom.put(1L, 50L);
        custom.put(2L, 40L);
        assertThrows(IllegalArgumentException.class,
                () -> ExpenseAllocationCalculator.customSplit(100L, custom));
    }

    @Test public void calculatesGoaTripBalancesFromIndependentParticipants() {
        List<GroupMember> members = new ArrayList<>();
        for (long id = 1; id <= 6; id++) {
            GroupMember member = new GroupMember(1, (int) id, 1);
            member.id = id;
            members.add(member);
        }

        List<GroupExpense> expenses = new ArrayList<>();
        expenses.add(expense(1, 120000, 1));
        expenses.add(expense(2, 45000, 2));
        expenses.add(expense(3, 20000, 3));

        List<ExpenseAllocation> allocations = new ArrayList<>();
        addShares(allocations, 1, new long[]{1, 2, 3, 4, 5, 6}, 20000);
        addShares(allocations, 2, new long[]{1, 2, 3}, 15000);
        addShares(allocations, 3, new long[]{1, 4, 5, 6}, 5000);

        Map<Long, GroupMemberBalance> balances = GroupBalanceCalculator.calculate(
                1, members, expenses, allocations, new ArrayList<>());
        assertMember(balances.get(1L), 120000, 40000, 80000);
        assertMember(balances.get(2L), 45000, 35000, 10000);
        assertMember(balances.get(3L), 20000, 35000, -15000);
        assertMember(balances.get(4L), 0, 25000, -25000);
        assertMember(balances.get(5L), 0, 25000, -25000);
        assertMember(balances.get(6L), 0, 25000, -25000);
    }

    @Test public void settlementsChangeBalancesWithoutBreakingZeroSum() {
        GroupSettlement settlement = new GroupSettlement(1, 3, 1, 2000, 1, "payment-1", null);
        Map<Long, GroupMemberBalance> balances = GroupBalanceCalculator.calculate(
                1,
                Arrays.asList(member(1), member(2), member(3)),
                Arrays.asList(expense(1, 12000, 1)),
                Arrays.asList(new ExpenseAllocation(1, 1, 1, 4000),
                        new ExpenseAllocation(1, 1, 2, 4000),
                        new ExpenseAllocation(1, 1, 3, 4000)),
                Arrays.asList(settlement));
        assertEquals(-2000L, balances.get(3L).netBalancePaise);
        assertEquals(6000L, balances.get(1L).netBalancePaise);
        assertEquals(-4000L, balances.get(2L).netBalancePaise);
    }

    @Test public void payerMayBeOutsideTheParticipantSet() {
        GroupMember payer = member(1);
        GroupMember participant = member(2);
        GroupExpense expense = expense(1, 10000, 1);
        Map<Long, GroupMemberBalance> balances = GroupBalanceCalculator.calculate(1,
                Arrays.asList(payer, participant), Arrays.asList(expense),
                Arrays.asList(new ExpenseAllocation(1, 1, 2, 10000)), new ArrayList<>());
        assertMember(balances.get(1L), 10000, 0, 10000);
        assertMember(balances.get(2L), 0, 10000, -10000);
    }

    private static GroupExpense expense(long id, long amount, long payer) {
        GroupExpense expense = new GroupExpense(1, "expense " + id, null, amount, payer,
                "2026-01-01", "Other", ExpenseAllocationCalculator.EQUAL, 1);
        expense.id = id;
        expense.finalized = true;
        return expense;
    }

    private static GroupMember member(long id) {
        GroupMember member = new GroupMember(1, (int) id, 1);
        member.id = id;
        return member;
    }

    private static void addShares(List<ExpenseAllocation> destination, long expenseId, long[] ids, long share) {
        for (long id : ids) destination.add(new ExpenseAllocation(1, expenseId, id, share));
    }

    private static void assertMember(GroupMemberBalance balance, long paid, long share, long net) {
        assertEquals(paid, balance.totalPaidPaise);
        assertEquals(share, balance.totalSharePaise);
        assertEquals(net, balance.netBalancePaise);
    }
}
