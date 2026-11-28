package com.splitmate.repositories;

import android.content.Context;
import com.splitmate.database.DatabaseProvider;
import com.splitmate.database.GroupDao;
import com.splitmate.database.SplitMateDao;
import com.splitmate.database.SplitMateDatabase;
import com.splitmate.models.ExpenseAllocation;
import com.splitmate.models.ExpenseGroup;
import com.splitmate.models.Friend;
import com.splitmate.models.GroupExpense;
import com.splitmate.models.GroupMember;
import com.splitmate.models.GroupSettlement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GroupRepository {
    private static final ExecutorService IO = Executors.newFixedThreadPool(2);
    private final SplitMateDatabase database;
    private final GroupDao groups;
    private final SplitMateDao friends;

    public interface Callback<T> {
        void onComplete(T result, RuntimeException error);
    }

    public GroupRepository(Context context) {
        this(DatabaseProvider.get(context));
    }

    public GroupRepository(SplitMateDatabase database) {
        this.database = database;
        groups = database.groupDao();
        friends = database.dao();
    }

    public void getGroups(Callback<List<ExpenseGroup>> callback) {
        execute(() -> groups.getActiveGroups(), callback);
    }

    public void getGroupSummaries(Callback<List<GroupSummary>> callback) {
        execute(() -> {
            List<GroupSummary> summaries = new ArrayList<>();
            for (ExpenseGroup group : groups.getAllGroups()) {
                int count = 0;
                for (GroupMember member : groups.getMembers(group.id)) if (member.isActive()) count++;
                summaries.add(new GroupSummary(group, count));
            }
            return summaries;
        }, callback);
    }

    public void getFriends(Callback<List<Friend>> callback) {
        execute(() -> {
            database.runInTransaction(() -> {
                if (friends.getSelfFriend() == null) {
                    Friend self = new Friend("Me");
                    self.isSelf = true;
                    friends.insertFriend(self);
                }
            });
            return friends.getGroupCandidates();
        }, callback);
    }

    public void createGroup(String name, String description, List<Integer> friendIds, Callback<Long> callback) {
        execute(() -> {
            String normalizedName = requireText(name, "Enter a group name.");
            List<Integer> selected = validateUniqueFriendIds(friendIds);
            if (selected.isEmpty()) throw new IllegalArgumentException("Select at least one group member.");
            long[] createdId = {-1};
            database.runInTransaction(() -> {
                for (Integer friendId : selected) {
                    if (friends.getFriend(friendId) == null) {
                        throw new IllegalArgumentException("A selected friend no longer exists.");
                    }
                }
                long now = System.currentTimeMillis();
                createdId[0] = groups.insertGroup(new ExpenseGroup(normalizedName, normalizeOptional(description), now));
                for (Integer friendId : selected) {
                    groups.insertMember(new GroupMember(createdId[0], friendId, now));
                }
            });
            return createdId[0];
        }, callback);
    }

    public void addMember(long groupId, int friendId, Callback<Long> callback) {
        execute(() -> {
            long[] memberId = {-1};
            database.runInTransaction(() -> {
                requireEditableGroup(groupId);
                if (friends.getFriend(friendId) == null) throw new IllegalArgumentException("Friend no longer exists.");
                GroupMember existing = groups.getMember(groupId, friendId);
                if (existing != null) {
                    if (existing.isActive()) throw new IllegalArgumentException("Friend is already in this group.");
                    groups.reactivateMember(groupId, existing.id);
                    memberId[0] = existing.id;
                } else {
                    memberId[0] = groups.insertMember(new GroupMember(groupId, friendId, System.currentTimeMillis()));
                }
            });
            return memberId[0];
        }, callback);
    }

    public void leaveMember(long groupId, long memberId, Callback<Boolean> callback) {
        execute(() -> {
            database.runInTransaction(() -> {
                requireEditableGroup(groupId);
                GroupMember member = groups.getMemberById(groupId, memberId);
                if (member == null || !member.isActive()) throw new IllegalArgumentException("Active group member not found.");
                if (groups.markMemberLeft(groupId, memberId, System.currentTimeMillis()) != 1) {
                    throw new IllegalStateException("Member status changed; reload the group and try again.");
                }
            });
            return true;
        }, callback);
    }

    public void archiveGroup(long groupId, Callback<Boolean> callback) {
        execute(() -> {
            if (groups.getGroup(groupId) == null) throw new IllegalArgumentException("Group not found.");
            if (groups.archiveGroup(groupId) != 1) throw new IllegalStateException("Group could not be archived.");
            return true;
        }, callback);
    }

    public void loadSnapshot(long groupId, Callback<GroupSnapshot> callback) {
        execute(() -> {
            GroupSnapshot[] result = new GroupSnapshot[1];
            database.runInTransaction(() -> {
                ExpenseGroup group = groups.getGroup(groupId);
                if (group == null) throw new IllegalArgumentException("Group not found.");
                List<GroupMember> members = groups.getMembers(groupId);
                List<GroupExpense> expenses = groups.getExpenses(groupId);
                List<ExpenseAllocation> allocations = groups.getAllocations(groupId);
                List<GroupSettlement> settlements = groups.getSettlements(groupId);
                Map<Long, String> names = new LinkedHashMap<>();
                for (GroupMember member : members) {
                    Friend friend = friends.getFriend(member.friendId);
                    names.put(member.id, friend == null ? "Deleted friend" : friend.name);
                }
                Map<Long, GroupMemberBalance> balances = GroupBalanceCalculator.calculate(
                        groupId, members, expenses, allocations, settlements);
                result[0] = new GroupSnapshot(group, members, expenses, allocations, settlements, balances,
                        SettlementCalculator.calculate(balances), names);
            });
            return result[0];
        }, callback);
    }

    public void createExpense(GroupExpense expense, Map<Long, Long> allocationAmounts, Callback<Long> callback) {
        execute(() -> persistExpense(expense, allocationAmounts, false), callback);
    }

    public void updateExpense(GroupExpense expense, Map<Long, Long> allocationAmounts, Callback<Long> callback) {
        execute(() -> persistExpense(expense, allocationAmounts, true), callback);
    }

    private long persistExpense(GroupExpense expense, Map<Long, Long> allocationAmounts, boolean update) {
        if (expense == null) throw new IllegalArgumentException("Expense is required.");
        long[] result = {-1};
        database.runInTransaction(() -> {
            requireEditableGroup(expense.groupId);
            if (update) {
                GroupExpense existing = groups.getExpense(expense.groupId, expense.id);
                if (existing == null || existing.deletedAt != null || !existing.finalized) {
                    throw new IllegalArgumentException("Expense is unavailable for editing.");
                }
                if (groups.hasSettlementHistory(expense.groupId)) {
                    throw new IllegalStateException("Expenses cannot be changed after a group settlement.");
                }
            } else if (expense.id != 0) {
                throw new IllegalArgumentException("New expense must not have an existing ID.");
            }
            validateExpense(expense, allocationAmounts);
            List<ExpenseAllocation> allocations = makeAllocations(expense.groupId, expense.id, allocationAmounts);
            if (update) {
                expense.finalized = false;
                expense.deletedAt = null;
                if (groups.updateExpense(expense) != 1) throw new IllegalStateException("Expense could not be updated.");
                groups.deleteAllocationsForExpense(expense.groupId, expense.id);
                result[0] = expense.id;
            } else {
                expense.finalized = false;
                expense.deletedAt = null;
                result[0] = groups.insertExpense(expense);
                for (ExpenseAllocation allocation : allocations) allocation.expenseId = result[0];
            }
            groups.insertAllocations(allocations);
            if (groups.finalizeExpense(expense.groupId, result[0]) != 1) {
                throw new IllegalStateException("Expense allocations could not be finalized.");
            }
        });
        return result[0];
    }

    public void softDeleteExpense(long groupId, long expenseId, Callback<Boolean> callback) {
        execute(() -> {
            database.runInTransaction(() -> {
                requireEditableGroup(groupId);
                GroupExpense expense = groups.getExpense(groupId, expenseId);
                if (expense == null || expense.deletedAt != null || !expense.finalized) {
                    throw new IllegalArgumentException("Expense is unavailable for deletion.");
                }
                if (groups.hasSettlementHistory(groupId)) {
                    throw new IllegalStateException("Expenses cannot be changed after a group settlement.");
                }
                if (groups.softDeleteExpense(groupId, expenseId, System.currentTimeMillis()) != 1) {
                    throw new IllegalStateException("Expense could not be deleted.");
                }
            });
            return true;
        }, callback);
    }

    public void recordSettlement(long groupId, long fromMemberId, long toMemberId, long amountPaise,
                                 String idempotencyKey, Callback<Long> callback) {
        execute(() -> {
            String key = requireText(idempotencyKey, "Settlement request key is required.");
            if (amountPaise <= 0 || fromMemberId == toMemberId) {
                throw new IllegalArgumentException("Settlement must be positive and between different members.");
            }
            long[] result = {-1};
            database.runInTransaction(() -> {
                GroupSettlement prior = groups.getSettlementByIdempotencyKey(key);
                if (prior != null) {
                    if (prior.isReversal() || prior.groupId != groupId || prior.fromMemberId != fromMemberId ||
                            prior.toMemberId != toMemberId || prior.amountPaise != amountPaise) {
                        throw new IllegalArgumentException("Settlement request key was already used for another payment.");
                    }
                    result[0] = prior.id;
                    return;
                }
                if (groups.getGroup(groupId) == null) throw new IllegalArgumentException("Group not found.");
                Map<Long, GroupMemberBalance> balances = loadBalances(groupId);
                GroupMemberBalance payer = balances.get(fromMemberId);
                GroupMemberBalance receiver = balances.get(toMemberId);
                if (payer == null || receiver == null || payer.netBalancePaise >= 0 ||
                        receiver.netBalancePaise <= 0 || amountPaise > payer.amountOwedPaise() ||
                        amountPaise > receiver.amountReceivablePaise()) {
                    throw new IllegalArgumentException("Payment exceeds the current debt or is in the wrong direction.");
                }
                result[0] = groups.insertSettlement(new GroupSettlement(groupId, fromMemberId, toMemberId,
                        amountPaise, System.currentTimeMillis(), key, null));
            });
            return result[0];
        }, callback);
    }

    public void reverseSettlement(long groupId, long settlementId, String idempotencyKey, Callback<Long> callback) {
        execute(() -> {
            String key = requireText(idempotencyKey, "Reversal request key is required.");
            long[] result = {-1};
            database.runInTransaction(() -> {
                GroupSettlement prior = groups.getSettlementByIdempotencyKey(key);
                if (prior != null) {
                    if (prior.groupId != groupId || !Long.valueOf(settlementId).equals(prior.reversesSettlementId)) {
                        throw new IllegalArgumentException("Reversal request key was already used for another operation.");
                    }
                    result[0] = prior.id;
                    return;
                }
                GroupSettlement original = groups.getSettlement(groupId, settlementId);
                if (original == null || original.isReversal()) {
                    throw new IllegalArgumentException("Completed settlement not found.");
                }
                if (groups.hasReversal(settlementId)) {
                    throw new IllegalArgumentException("Settlement has already been reversed.");
                }
                result[0] = groups.insertSettlement(new GroupSettlement(groupId, original.toMemberId,
                        original.fromMemberId, original.amountPaise, System.currentTimeMillis(), key,
                        original.id));
            });
            return result[0];
        }, callback);
    }

    private Map<Long, GroupMemberBalance> loadBalances(long groupId) {
        return GroupBalanceCalculator.calculate(groupId, groups.getMembers(groupId), groups.getExpenses(groupId),
                groups.getAllocations(groupId), groups.getSettlements(groupId));
    }

    private void validateExpense(GroupExpense expense, Map<Long, Long> allocationAmounts) {
        expense.title = requireText(expense.title, "Enter an expense title.");
        expense.expenseDate = requireDate(expense.expenseDate);
        if (!ExpenseAllocationCalculator.EQUAL.equals(expense.splitMethod) &&
                !ExpenseAllocationCalculator.CUSTOM.equals(expense.splitMethod)) {
            throw new IllegalArgumentException("Unsupported split method.");
        }
        ExpenseAllocationCalculator.validateAllocations(expense.totalPaise, allocationAmounts);
        GroupMember payer = groups.getMemberById(expense.groupId, expense.payerMemberId);
        if (payer == null || !payer.isActive()) throw new IllegalArgumentException("Payer must be an active group member.");
        for (Long memberId : allocationAmounts.keySet()) {
            GroupMember member = memberId == null ? null : groups.getMemberById(expense.groupId, memberId);
            if (member == null || !member.isActive()) {
                throw new IllegalArgumentException("Every participant must be an active member of this group.");
            }
        }
        if (ExpenseAllocationCalculator.EQUAL.equals(expense.splitMethod)) {
            Map<Long, Long> expected = ExpenseAllocationCalculator.equalSplit(
                    expense.totalPaise, new ArrayList<>(allocationAmounts.keySet()));
            if (!expected.equals(allocationAmounts)) {
                throw new IllegalArgumentException("Equal split allocations do not match the calculated shares.");
            }
        }
        expense.description = normalizeOptional(expense.description);
        expense.category = normalizeOptional(expense.category);
    }

    private static List<ExpenseAllocation> makeAllocations(long groupId, long expenseId,
                                                            Map<Long, Long> amounts) {
        Map<Long, Long> sorted = ExpenseAllocationCalculator.customSplit(
                sum(amounts), amounts);
        List<ExpenseAllocation> allocations = new ArrayList<>();
        for (Map.Entry<Long, Long> entry : sorted.entrySet()) {
            allocations.add(new ExpenseAllocation(groupId, expenseId, entry.getKey(), entry.getValue()));
        }
        return allocations;
    }

    private static long sum(Map<Long, Long> amounts) {
        long sum = 0;
        for (Long amount : amounts.values()) sum = GroupMoney.add(sum, amount);
        return sum;
    }

    private void requireEditableGroup(long groupId) {
        ExpenseGroup group = groups.getGroup(groupId);
        if (group == null || group.archived) throw new IllegalArgumentException("Group is unavailable or archived.");
    }

    private static List<Integer> validateUniqueFriendIds(List<Integer> friendIds) {
        if (friendIds == null) return new ArrayList<>();
        Set<Integer> unique = new HashSet<>();
        for (Integer id : friendIds) {
            if (id == null || !unique.add(id)) throw new IllegalArgumentException("Selected friends must be unique.");
        }
        return new ArrayList<>(unique);
    }

    private static String requireText(String value, String message) {
        if (value == null || value.trim().isEmpty()) throw new IllegalArgumentException(message);
        return value.trim();
    }

    private static String normalizeOptional(String value) {
        return value == null || value.trim().isEmpty() ? null : value.trim();
    }

    private static String requireDate(String value) {
        String date = requireText(value, "Select an expense date.");
        java.text.SimpleDateFormat format = new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US);
        format.setLenient(false);
        java.text.ParsePosition position = new java.text.ParsePosition(0);
        if (format.parse(date, position) == null || position.getIndex() != date.length()) {
            throw new IllegalArgumentException("Expense date must use YYYY-MM-DD.");
        }
        return date;
    }

    private interface Operation<T> {
        T run();
    }

    private static <T> void execute(Operation<T> operation, Callback<T> callback) {
        IO.execute(() -> {
            T result;
            try {
                result = operation.run();
            } catch (RuntimeException error) {
                callback.onComplete(null, error);
                return;
            }
            callback.onComplete(result, null);
        });
    }
}
