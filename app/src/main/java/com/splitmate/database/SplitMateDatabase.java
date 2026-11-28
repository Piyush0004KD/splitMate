package com.splitmate.database;

import androidx.room.Database;
import androidx.room.RoomDatabase;
import com.splitmate.models.ExpenseAllocation;
import com.splitmate.models.ExpenseGroup;
import com.splitmate.models.Friend;
import com.splitmate.models.FriendTransaction;
import com.splitmate.models.GroupExpense;
import com.splitmate.models.GroupMember;
import com.splitmate.models.GroupSettlement;

@Database(entities = {Friend.class, FriendTransaction.class, ExpenseGroup.class, GroupMember.class,
        GroupExpense.class, ExpenseAllocation.class, GroupSettlement.class},
        version = 2, exportSchema = true)
public abstract class SplitMateDatabase extends RoomDatabase {
    public abstract SplitMateDao dao();
    public abstract GroupDao groupDao();
}
