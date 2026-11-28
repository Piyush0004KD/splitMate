package com.splitmate.models;

import androidx.room.Entity;
import androidx.room.ColumnInfo;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "friends")
public class Friend {
    @PrimaryKey(autoGenerate = true)
    public int id;
    public String name;
    public double totalBalance;
    @ColumnInfo(name = "is_self", defaultValue = "0")
    public boolean isSelf;

    public Friend() {}

    @Ignore
    public Friend(String name) {
        this.name = name;
        this.totalBalance = 0.0;
        this.isSelf = false;
    }
}
