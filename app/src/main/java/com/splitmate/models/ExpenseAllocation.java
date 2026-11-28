package com.splitmate.models;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "expense_allocations",
        foreignKeys = {
                @ForeignKey(entity = GroupExpense.class, parentColumns = {"group_id", "id"},
                        childColumns = {"group_id", "expense_id"}, onDelete = ForeignKey.RESTRICT),
                @ForeignKey(entity = GroupMember.class, parentColumns = {"group_id", "id"},
                        childColumns = {"group_id", "member_id"}, onDelete = ForeignKey.RESTRICT)
        },
        indices = {
                @Index(value = {"expense_id", "member_id"}, unique = true),
                @Index(value = {"group_id", "expense_id"}),
                @Index(value = {"group_id", "member_id"})
        })
public class ExpenseAllocation {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @ColumnInfo(name = "group_id")
    public long groupId;
    @ColumnInfo(name = "expense_id")
    public long expenseId;
    @ColumnInfo(name = "member_id")
    public long memberId;
    @ColumnInfo(name = "amount_paise")
    public long amountPaise;

    public ExpenseAllocation(long groupId, long expenseId, long memberId, long amountPaise) {
        this.groupId = groupId;
        this.expenseId = expenseId;
        this.memberId = memberId;
        this.amountPaise = amountPaise;
    }
}
