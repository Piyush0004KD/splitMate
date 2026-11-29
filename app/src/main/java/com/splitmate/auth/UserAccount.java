package com.splitmate.auth;

import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "user_accounts",
    indices = {@Index(value = "normalized_email", unique = true)}
)
public class UserAccount {
    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "normalized_email")
    public String normalizedEmail;

    @ColumnInfo(name = "password_hash")
    public String passwordHash;

    @ColumnInfo(name = "password_salt")
    public String passwordSalt;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    public UserAccount() {}

    public UserAccount(String normalizedEmail, String passwordHash, String passwordSalt, long createdAt) {
        this.normalizedEmail = normalizedEmail;
        this.passwordHash = passwordHash;
        this.passwordSalt = passwordSalt;
        this.createdAt = createdAt;
    }
}
