package com.splitmate.database;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import com.splitmate.models.Friend;
import com.splitmate.models.FriendTransaction;
import java.util.List;

@Dao
public interface SplitMateDao {
    @Insert
    long insertFriend(Friend friend);

    @Query("SELECT * FROM friends WHERE is_self = 0 ORDER BY name ASC")
    List<Friend> getAllFriends();

    @Query("SELECT * FROM friends ORDER BY is_self DESC, name ASC")
    List<Friend> getGroupCandidates();

    @Query("SELECT * FROM friends WHERE is_self = 1 LIMIT 1")
    Friend getSelfFriend();

    @Query("SELECT * FROM friends WHERE id = :friendId LIMIT 1")
    Friend getFriend(int friendId);

    @Query("DELETE FROM friends WHERE id = :friendId")
    int deleteFriend(int friendId);

    @Insert
    long insertTransaction(FriendTransaction transaction);

    @Query("SELECT * FROM transactions WHERE friend_id = :friendId ORDER BY date DESC")
    List<FriendTransaction> getTransactionsByFriend(int friendId);

    @Query("DELETE FROM transactions WHERE id = :transactionId")
    int deleteTransaction(int transactionId);

    @Query("UPDATE friends SET totalBalance = :balance WHERE id = :friendId")
    int updateFriendBalance(int friendId, double balance);
}
