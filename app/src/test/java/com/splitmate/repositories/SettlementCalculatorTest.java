package com.splitmate.repositories;

import static org.junit.Assert.assertEquals;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

public class SettlementCalculatorTest {
    @Test public void greedySuggestionsAreDeterministicAndSettleAllBalances() {
        Map<Long, GroupMemberBalance> balances = new LinkedHashMap<>();
        balances.put(1L, new GroupMemberBalance(1, 120000, 40000, 80000));
        balances.put(2L, new GroupMemberBalance(2, 45000, 35000, 10000));
        balances.put(3L, new GroupMemberBalance(3, 20000, 35000, -15000));
        balances.put(4L, new GroupMemberBalance(4, 0, 25000, -25000));
        balances.put(5L, new GroupMemberBalance(5, 0, 25000, -25000));
        balances.put(6L, new GroupMemberBalance(6, 0, 25000, -25000));

        List<SettlementSuggestion> suggestions = SettlementCalculator.calculate(balances);
        assertEquals(5, suggestions.size());
        Map<Long, Long> totalsByReceiver = new LinkedHashMap<>();
        long totalPaid = 0;
        for (SettlementSuggestion suggestion : suggestions) {
            Long current = totalsByReceiver.get(suggestion.toMemberId);
            totalsByReceiver.put(suggestion.toMemberId,
                    (current == null ? 0L : current) + suggestion.amountPaise);
            totalPaid += suggestion.amountPaise;
        }
        assertEquals(Long.valueOf(80000L), totalsByReceiver.get(1L));
        assertEquals(Long.valueOf(10000L), totalsByReceiver.get(2L));
        assertEquals(90000L, totalPaid);
    }

    @Test public void emptyAndSettledBalancesHaveNoSuggestions() {
        assertEquals(0, SettlementCalculator.calculate(new LinkedHashMap<>()).size());
        Map<Long, GroupMemberBalance> settled = new LinkedHashMap<>();
        settled.put(1L, new GroupMemberBalance(1, 100, 100, 0));
        assertEquals(0, SettlementCalculator.calculate(settled).size());
    }

    @Test public void rejectsUnbalancedLedger() {
        Map<Long, GroupMemberBalance> invalid = new LinkedHashMap<>();
        invalid.put(1L, new GroupMemberBalance(1, 0, 0, -100));
        org.junit.Assert.assertThrows(IllegalArgumentException.class,
                () -> SettlementCalculator.calculate(invalid));
    }
}
