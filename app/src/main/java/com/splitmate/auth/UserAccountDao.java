package com.splitmate.auth;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import java.util.List;

@Dao
public interface UserAccountDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    long insertAccount(UserAccount account);

    @Query("SELECT * FROM user_accounts WHERE normalized_email = :email LIMIT 1")
    UserAccount findByEmail(String email);

    @Query("SELECT COUNT(*) FROM user_accounts WHERE normalized_email = :email")
    int countByEmail(String email);

    @Query("SELECT * FROM user_accounts WHERE id = :id LIMIT 1")
    UserAccount findById(long id);

    @Query("SELECT * FROM user_accounts")
    List<UserAccount> getAllAccounts();
}
