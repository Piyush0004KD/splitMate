package com.splitmate.models;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "group_settlements",
        foreignKeys = {
                @ForeignKey(entity = ExpenseGroup.class, parentColumns = "id", childColumns = "group_id",
                        onDelete = ForeignKey.RESTRICT),
                @ForeignKey(entity = GroupMember.class, parentColumns = {"group_id", "id"},
                        childColumns = {"group_id", "from_member_id"}, onDelete = ForeignKey.RESTRICT),
                @ForeignKey(entity = GroupMember.class, parentColumns = {"group_id", "id"},
                        childColumns = {"group_id", "to_member_id"}, onDelete = ForeignKey.RESTRICT),
                @ForeignKey(entity = GroupSettlement.class, parentColumns = {"group_id", "id"},
                        childColumns = {"group_id", "reverses_settlement_id"}, onDelete = ForeignKey.RESTRICT)
        },
        indices = {
                @Index(value = {"group_id", "id"}, unique = true),
                @Index(value = {"group_id", "from_member_id"}),
                @Index(value = {"group_id", "to_member_id"}),
                @Index(value = "reverses_settlement_id", unique = true),
                @Index(value = {"group_id", "reverses_settlement_id"}),
                @Index(value = "idempotency_key", unique = true)
        })
public class GroupSettlement {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @ColumnInfo(name = "group_id")
    public long groupId;
    @ColumnInfo(name = "from_member_id")
    public long fromMemberId;
    @ColumnInfo(name = "to_member_id")
    public long toMemberId;
    @ColumnInfo(name = "amount_paise")
    public long amountPaise;
    @ColumnInfo(name = "completed_at")
    public long completedAt;
    @NonNull
    @ColumnInfo(name = "idempotency_key")
    public String idempotencyKey;
    @ColumnInfo(name = "reverses_settlement_id")
    public Long reversesSettlementId;

    public GroupSettlement(long groupId, long fromMemberId, long toMemberId, long amountPaise,
                           long completedAt, String idempotencyKey, Long reversesSettlementId) {
        this.groupId = groupId;
        this.fromMemberId = fromMemberId;
        this.toMemberId = toMemberId;
        this.amountPaise = amountPaise;
        this.completedAt = completedAt;
        this.idempotencyKey = idempotencyKey;
        this.reversesSettlementId = reversesSettlementId;
    }

    public boolean isReversal() {
        return reversesSettlementId != null;
    }
}
