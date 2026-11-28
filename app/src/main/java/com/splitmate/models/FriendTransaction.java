package com.splitmate.models;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "transactions",
        foreignKeys = @ForeignKey(entity = Friend.class, parentColumns = "id", childColumns = "friend_id",
                onDelete = ForeignKey.CASCADE),
        indices = {@Index("friend_id")})
public class FriendTransaction {
    public static final int GIVEN = 0;
    public static final int RECEIVED = 1;

    @PrimaryKey(autoGenerate = true)
    public int id;
    @ColumnInfo(name = "friend_id")
    public int friendId;
    public double amount;
    public String description;
    /** ISO-8601 local date-time, matching the original SQLite representation. */
    public String date;
    /** 0 = given, 1 = received, matching the original enum indices. */
    public int type;

    public FriendTransaction(int friendId, double amount, String description, String date, int type) {
        this.friendId = friendId;
        this.amount = amount;
        this.description = description;
        this.date = date;
        this.type = type;
    }
}
