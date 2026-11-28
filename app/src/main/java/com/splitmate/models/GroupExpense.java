package com.splitmate.models;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "group_expenses",
        foreignKeys = {
                @ForeignKey(entity = ExpenseGroup.class, parentColumns = "id", childColumns = "group_id",
                        onDelete = ForeignKey.RESTRICT),
                @ForeignKey(entity = GroupMember.class, parentColumns = {"group_id", "id"},
                        childColumns = {"group_id", "payer_member_id"}, onDelete = ForeignKey.RESTRICT)
        },
        indices = {
                @Index(value = {"group_id", "id"}, unique = true),
                @Index(value = {"group_id", "expense_date"}),
                @Index("payer_member_id"),
                @Index(value = {"group_id", "payer_member_id"})
        })
public class GroupExpense {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @ColumnInfo(name = "group_id")
    public long groupId;
    @NonNull
    public String title;
    public String description;
    @ColumnInfo(name = "total_paise")
    public long totalPaise;
    @ColumnInfo(name = "payer_member_id")
    public long payerMemberId;
    @NonNull
    @ColumnInfo(name = "expense_date")
    public String expenseDate;
    public String category;
    @NonNull
    @ColumnInfo(name = "split_method")
    public String splitMethod;
    @ColumnInfo(name = "created_at")
    public long createdAt;
    @ColumnInfo(name = "deleted_at")
    public Long deletedAt;
    @ColumnInfo(name = "finalized", defaultValue = "0")
    public boolean finalized;

    public GroupExpense(long groupId, String title, String description, long totalPaise,
                        long payerMemberId, String expenseDate, String category, String splitMethod,
                        long createdAt) {
        this.groupId = groupId;
        this.title = title;
        this.description = description;
        this.totalPaise = totalPaise;
        this.payerMemberId = payerMemberId;
        this.expenseDate = expenseDate;
        this.category = category;
        this.splitMethod = splitMethod;
        this.createdAt = createdAt;
        this.deletedAt = null;
        this.finalized = false;
    }
}
