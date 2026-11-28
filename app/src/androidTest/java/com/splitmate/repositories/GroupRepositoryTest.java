package com.splitmate.repositories;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import android.content.Context;
import com.splitmate.database.GroupDatabaseMigration;
import com.splitmate.database.SplitMateDatabase;
import com.splitmate.models.ExpenseGroup;
import com.splitmate.models.Friend;
import com.splitmate.models.GroupExpense;
import com.splitmate.models.GroupMember;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class GroupRepositoryTest {
    @Test public void groupExpenseSettlementAndHistoryOperationsAreAtomic() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        SplitMateDatabase database = Room.inMemoryDatabaseBuilder(context, SplitMateDatabase.class)
                .allowMainThreadQueries()
                .addCallback(new RoomDatabase.Callback() {
                    @Override public void onCreate(androidx.sqlite.db.SupportSQLiteDatabase db) {
                        GroupDatabaseMigration.installIntegrityGuards(db);
                    }
                }).build();
        try {
            long firstFriendId = database.dao().insertFriend(new Friend("A"));
            long secondFriendId = database.dao().insertFriend(new Friend("B"));
            GroupRepository repository = new GroupRepository(database);
            long groupId = await(callback -> repository.createGroup("Trip", null,
                    Arrays.asList((int) firstFriendId, (int) secondFriendId), callback));
            long overlappingGroupId = await(callback -> repository.createGroup("Another trip", null,
                    Collections.singletonList((int) firstFriendId), callback));
            assertTrue(overlappingGroupId > 0);
            GroupRepositoryTest.<Long>assertFailure(callback ->
                    repository.addMember(groupId, (int) firstFriendId, callback));
            GroupSnapshot initial = await(callback -> repository.loadSnapshot(groupId, callback));
            long firstMember = memberId(initial, (int) firstFriendId);
            long secondMember = memberId(initial, (int) secondFriendId);

            GroupExpense expense = expense(groupId, "Tickets", 10000, firstMember);
            Map<Long, Long> shares = new HashMap<>();
            shares.put(firstMember, 5000L);
            shares.put(secondMember, 5000L);
            long expenseId = await(callback -> repository.createExpense(expense, shares, callback));
            GroupSnapshot afterExpense = await(callback -> repository.loadSnapshot(groupId, callback));
            assertEquals(5000L, afterExpense.balances.get(firstMember).netBalancePaise);
            assertEquals(-5000L, afterExpense.balances.get(secondMember).netBalancePaise);

            long settlementId = await(callback -> repository.recordSettlement(
                    groupId, secondMember, firstMember, 2000, "test-payment-1", callback));
            long duplicateSettlementId = await(callback -> repository.recordSettlement(
                    groupId, secondMember, firstMember, 2000, "test-payment-1", callback));
            assertEquals(settlementId, duplicateSettlementId);
            assertEquals(1, database.groupDao().getSettlements(groupId).size());
            GroupRepositoryTest.<Long>assertFailure(callback -> repository.recordSettlement(
                    groupId, secondMember, firstMember, 4000, "test-payment-2", callback));

            GroupExpense edited = expense(groupId, "Changed", 10000, firstMember);
            edited.id = expenseId;
            GroupRepositoryTest.<Long>assertFailure(callback -> repository.updateExpense(edited, shares, callback));
            GroupRepositoryTest.<Boolean>assertFailure(callback -> repository.softDeleteExpense(groupId, expenseId, callback));

            long reversalId = await(callback -> repository.reverseSettlement(
                    groupId, settlementId, "test-reversal-1", callback));
            assertTrue(reversalId > 0);
            GroupSnapshot reversed = await(callback -> repository.loadSnapshot(groupId, callback));
            assertEquals(5000L, reversed.balances.get(firstMember).netBalancePaise);
            assertEquals(-5000L, reversed.balances.get(secondMember).netBalancePaise);
            assertEquals(2, reversed.settlements.size());
            boolean left = await(callback -> repository.leaveMember(groupId, secondMember, callback));
            assertTrue(left);
            GroupSnapshot afterLeaving = await(callback -> repository.loadSnapshot(groupId, callback));
            assertTrue(!isActive(afterLeaving, secondMember));
            assertEquals(1, afterLeaving.expenses.size());
            long secondGroupId = await(callback -> repository.createGroup("B's other group", null,
                    Collections.singletonList((int) secondFriendId), callback));
            assertTrue(secondGroupId > 0);
            GroupExpense involvingFormerMember = expense(groupId, "New", 10000, firstMember);
            Map<Long, Long> formerMemberShare = new HashMap<>();
            formerMemberShare.put(secondMember, 10000L);
            GroupRepositoryTest.<Long>assertFailure(callback ->
                    repository.createExpense(involvingFormerMember, formerMemberShare, callback));

            GroupRepositoryTest.<Long>assertFailure(callback -> repository.createExpense(expense(groupId, "Broken", 10000, firstMember),
                    Collections.singletonMap(firstMember, 9000L), callback));
            GroupSnapshot afterFailedWrite = await(callback -> repository.loadSnapshot(groupId, callback));
            assertEquals(1, afterFailedWrite.expenses.size());
            assertNotNull(afterFailedWrite.expenses.get(0));
        } finally {
            database.close();
        }
    }

    @Test public void softDeletedExpensesRemainInHistoryButLeaveBalances() throws Exception {
        Context context = ApplicationProvider.getApplicationContext();
        SplitMateDatabase database = Room.inMemoryDatabaseBuilder(context, SplitMateDatabase.class)
                .allowMainThreadQueries()
                .addCallback(new RoomDatabase.Callback() {
                    @Override public void onCreate(androidx.sqlite.db.SupportSQLiteDatabase db) {
                        GroupDatabaseMigration.installIntegrityGuards(db);
                    }
                }).build();
        try {
            long payerFriendId = database.dao().insertFriend(new Friend("Payer"));
            long participantFriendId = database.dao().insertFriend(new Friend("Participant"));
            GroupRepository repository = new GroupRepository(database);
            long groupId = await(callback -> repository.createGroup("Dinner", null,
                    Arrays.asList((int) payerFriendId, (int) participantFriendId), callback));
            GroupSnapshot snapshot = await(callback -> repository.loadSnapshot(groupId, callback));
            long payerId = memberId(snapshot, (int) payerFriendId);
            long participantId = memberId(snapshot, (int) participantFriendId);
            long expenseId = await(callback -> repository.createExpense(expense(groupId, "Meal", 500, payerId),
                    Collections.singletonMap(participantId, 500L), callback));
            boolean deleted = await(callback -> repository.softDeleteExpense(groupId, expenseId, callback));
            assertTrue(deleted);
            GroupSnapshot afterDelete = await(callback -> repository.loadSnapshot(groupId, callback));
            assertEquals(1, afterDelete.expenses.size());
            assertNotNull(afterDelete.expenses.get(0).deletedAt);
            assertEquals(0L, afterDelete.balances.get(payerId).netBalancePaise);
            assertEquals(0L, afterDelete.balances.get(participantId).netBalancePaise);
        } finally {
            database.close();
        }
    }

    private static GroupExpense expense(long groupId, String title, long total, long payerId) {
        return new GroupExpense(groupId, title, null, total, payerId, "2026-11-28",
                "Food", ExpenseAllocationCalculator.CUSTOM, System.currentTimeMillis());
    }

    private static long memberId(GroupSnapshot snapshot, int friendId) {
        for (GroupMember member : snapshot.members) if (member.friendId == friendId) return member.id;
        throw new AssertionError("Member not found");
    }

    private static boolean isActive(GroupSnapshot snapshot, long memberId) {
        for (GroupMember member : snapshot.members) if (member.id == memberId) return member.isActive();
        return false;
    }

    private static <T> T await(Operation<T> operation) throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Object[] result = new Object[1];
        RuntimeException[] error = new RuntimeException[1];
        operation.run((value, failure) -> {
            result[0] = value;
            error[0] = failure;
            latch.countDown();
        });
        assertTrue("Repository operation timed out", latch.await(10, TimeUnit.SECONDS));
        if (error[0] != null) throw error[0];
        @SuppressWarnings("unchecked")
        T value = (T) result[0];
        return value;
    }

    private static <T> void assertFailure(Operation<T> operation) throws Exception {
        try {
            await(operation);
            throw new AssertionError("Expected repository operation to fail.");
        } catch (RuntimeException expected) {
            assertNotNull(expected.getMessage());
        }
    }

    private interface Operation<T> {
        void run(GroupRepository.Callback<T> callback);
    }
}
