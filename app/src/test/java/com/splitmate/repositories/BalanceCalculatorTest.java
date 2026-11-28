package com.splitmate.repositories;

import static org.junit.Assert.assertEquals;
import com.splitmate.models.Friend;
import com.splitmate.models.FriendTransaction;
import java.util.Arrays;
import java.util.Collections;
import org.junit.Test;

public class BalanceCalculatorTest {
    @Test public void givenAddsAndReceivedSubtracts() {
        assertEquals(35.5, BalanceCalculator.calculate(Arrays.asList(
                new FriendTransaction(1, 50.0, "", "2026-01-01T10:00:00", FriendTransaction.GIVEN),
                new FriendTransaction(1, 14.5, "", "2026-01-02T10:00:00", FriendTransaction.RECEIVED))), 0.00001);
    }

    @Test public void emptyHistoryHasZeroBalance() {
        assertEquals(0.0, BalanceCalculator.calculate(Collections.emptyList()), 0.0);
    }

    @Test public void dashboardTotalsOnlySumTheMatchingBalanceSigns() {
        Friend owesMe = new Friend("Alex"); owesMe.totalBalance = 120.25;
        Friend iOwe = new Friend("Sam"); iOwe.totalBalance = -35.5;
        Friend settled = new Friend("Lee"); settled.totalBalance = 0;
        assertEquals(120.25, BalanceCalculator.totalOwedToMe(Arrays.asList(owesMe, iOwe, settled)), 0.00001);
        assertEquals(35.5, BalanceCalculator.totalIOwe(Arrays.asList(owesMe, iOwe, settled)), 0.00001);
    }
}
