package com.splitmate.models;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "group_members",
        foreignKeys = {
                @ForeignKey(entity = ExpenseGroup.class, parentColumns = "id", childColumns = "group_id",
                        onDelete = ForeignKey.RESTRICT),
                @ForeignKey(entity = Friend.class, parentColumns = "id", childColumns = "friend_id",
                        onDelete = ForeignKey.RESTRICT)
        },
        indices = {
                @Index(value = {"group_id", "friend_id"}, unique = true),
                @Index(value = {"group_id", "id"}, unique = true),
                @Index("friend_id")
        })
public class GroupMember {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @ColumnInfo(name = "group_id")
    public long groupId;
    @ColumnInfo(name = "friend_id")
    public int friendId;
    @ColumnInfo(name = "joined_at")
    public long joinedAt;
    @ColumnInfo(name = "left_at")
    public Long leftAt;

    public GroupMember(long groupId, int friendId, long joinedAt) {
        this.groupId = groupId;
        this.friendId = friendId;
        this.joinedAt = joinedAt;
        this.leftAt = null;
    }

    public boolean isActive() {
        return leftAt == null;
    }
}
