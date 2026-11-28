package com.splitmate.models;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "expense_groups")
public class ExpenseGroup {
    @PrimaryKey(autoGenerate = true)
    public long id;
    @NonNull
    public String name;
    public String description;
    @ColumnInfo(name = "created_at")
    public long createdAt;
    public boolean archived;

    public ExpenseGroup(String name, String description, long createdAt) {
        this.name = name;
        this.description = description;
        this.createdAt = createdAt;
        this.archived = false;
    }
}
