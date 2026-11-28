package com.splitmate.database;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;
import com.splitmate.models.ExpenseAllocation;
import com.splitmate.models.ExpenseGroup;
import com.splitmate.models.GroupExpense;
import com.splitmate.models.GroupMember;
import com.splitmate.models.GroupSettlement;
import java.util.List;

@Dao
public interface GroupDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    long insertGroup(ExpenseGroup group);

    @Query("SELECT * FROM expense_groups WHERE archived = 0 ORDER BY name COLLATE NOCASE")
    List<ExpenseGroup> getActiveGroups();

    @Query("SELECT * FROM expense_groups ORDER BY archived, name COLLATE NOCASE")
    List<ExpenseGroup> getAllGroups();

    @Query("SELECT * FROM expense_groups WHERE id = :groupId LIMIT 1")
    ExpenseGroup getGroup(long groupId);

    @Query("UPDATE expense_groups SET archived = 1 WHERE id = :groupId")
    int archiveGroup(long groupId);

    @Insert(onConflict = OnConflictStrategy.ABORT)
    long insertMember(GroupMember member);

    @Query("SELECT * FROM group_members WHERE group_id = :groupId ORDER BY id")
    List<GroupMember> getMembers(long groupId);

    @Query("SELECT * FROM group_members WHERE group_id = :groupId AND friend_id = :friendId LIMIT 1")
    GroupMember getMember(long groupId, int friendId);

    @Query("SELECT * FROM group_members WHERE id = :memberId AND group_id = :groupId LIMIT 1")
    GroupMember getMemberById(long groupId, long memberId);

    @Query("SELECT COUNT(*) FROM group_members WHERE friend_id = :friendId")
    int countGroupHistoryForFriend(int friendId);

    @Query("UPDATE group_members SET left_at = NULL WHERE id = :memberId AND group_id = :groupId")
    int reactivateMember(long groupId, long memberId);

    @Query("UPDATE group_members SET left_at = :leftAt WHERE id = :memberId AND group_id = :groupId AND left_at IS NULL")
    int markMemberLeft(long groupId, long memberId, long leftAt);

    @Insert(onConflict = OnConflictStrategy.ABORT)
    long insertExpense(GroupExpense expense);

    @Update
    int updateExpense(GroupExpense expense);

    @Query("SELECT * FROM group_expenses WHERE group_id = :groupId ORDER BY expense_date DESC, id DESC")
    List<GroupExpense> getExpenses(long groupId);

    @Query("SELECT * FROM group_expenses WHERE id = :expenseId AND group_id = :groupId LIMIT 1")
    GroupExpense getExpense(long groupId, long expenseId);

    @Query("SELECT EXISTS(SELECT 1 FROM group_settlements WHERE group_id = :groupId)")
    boolean hasSettlementHistory(long groupId);

    @Query("UPDATE group_expenses SET finalized = 1 WHERE id = :expenseId AND group_id = :groupId AND finalized = 0")
    int finalizeExpense(long groupId, long expenseId);

    @Query("UPDATE group_expenses SET deleted_at = :deletedAt WHERE id = :expenseId AND group_id = :groupId AND deleted_at IS NULL")
    int softDeleteExpense(long groupId, long expenseId, long deletedAt);

    @Query("DELETE FROM expense_allocations WHERE group_id = :groupId AND expense_id = :expenseId")
    int deleteAllocationsForExpense(long groupId, long expenseId);

    @Insert(onConflict = OnConflictStrategy.ABORT)
    void insertAllocations(List<ExpenseAllocation> allocations);

    @Query("SELECT * FROM expense_allocations WHERE group_id = :groupId ORDER BY expense_id, member_id")
    List<ExpenseAllocation> getAllocations(long groupId);

    @Query("SELECT * FROM expense_allocations WHERE group_id = :groupId AND expense_id = :expenseId ORDER BY member_id")
    List<ExpenseAllocation> getAllocationsForExpense(long groupId, long expenseId);

    @Insert(onConflict = OnConflictStrategy.ABORT)
    long insertSettlement(GroupSettlement settlement);

    @Query("SELECT * FROM group_settlements WHERE group_id = :groupId ORDER BY completed_at, id")
    List<GroupSettlement> getSettlements(long groupId);

    @Query("SELECT * FROM group_settlements WHERE id = :settlementId AND group_id = :groupId LIMIT 1")
    GroupSettlement getSettlement(long groupId, long settlementId);

    @Query("SELECT * FROM group_settlements WHERE idempotency_key = :key LIMIT 1")
    GroupSettlement getSettlementByIdempotencyKey(String key);

    @Query("SELECT EXISTS(SELECT 1 FROM group_settlements WHERE reverses_settlement_id = :settlementId)")
    boolean hasReversal(long settlementId);
}
