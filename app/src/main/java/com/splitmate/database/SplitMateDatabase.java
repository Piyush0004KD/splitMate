package com.splitmate.database;

import androidx.room.Database;
import androidx.room.RoomDatabase;
import com.splitmate.models.Friend;
import com.splitmate.models.FriendTransaction;

@Database(entities = {Friend.class, FriendTransaction.class}, version = 1, exportSchema = false)
public abstract class SplitMateDatabase extends RoomDatabase {
    public abstract SplitMateDao dao();
}
