package com.splitmate.models;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "friends")
public class Friend {
    @PrimaryKey(autoGenerate = true)
    public int id;
    public String name;
    public double totalBalance;

    public Friend() {}

    @Ignore
    public Friend(String name) {
        this.name = name;
        this.totalBalance = 0.0;
    }
}
