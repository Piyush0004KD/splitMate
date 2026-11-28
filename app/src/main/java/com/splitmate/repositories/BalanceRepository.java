package com.splitmate.repositories;

import android.content.Context;
import com.splitmate.database.DatabaseProvider;
import com.splitmate.database.GroupDao;
import com.splitmate.database.SplitMateDao;
import com.splitmate.database.SplitMateDatabase;
import com.splitmate.models.Friend;
import com.splitmate.models.FriendTransaction;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Owns background database operations and preserves the Flutter app's signed balance calculation. */
public class BalanceRepository {
    private static final ExecutorService IO = Executors.newFixedThreadPool(2);
    private final SplitMateDatabase database;
    private final SplitMateDao dao;
    private final GroupDao groupDao;

    public interface Result<T> { void onResult(T value); }
    public interface Completion { void onComplete(); }
    public interface DeleteFriendResult { void onComplete(boolean deleted, String error); }

    public BalanceRepository(Context context) {
        database = DatabaseProvider.get(context);
        dao = database.dao();
        groupDao = database.groupDao();
    }

    public void getFriends(Result<List<Friend>> callback) {
        IO.execute(() -> callback.onResult(dao.getAllFriends()));
    }

    public void addFriend(String name, Completion callback) {
        IO.execute(() -> { dao.insertFriend(new Friend(name)); callback.onComplete(); });
    }

    public void deleteFriend(int friendId, DeleteFriendResult callback) {
        IO.execute(() -> {
            boolean deleted = false;
            String errorMessage = null;
            try {
                if (groupDao.countGroupHistoryForFriend(friendId) > 0) {
                    errorMessage = "This friend has group history. Remove or archive the group instead; their history is preserved.";
                } else {
                    deleted = dao.deleteFriend(friendId) == 1;
                    if (!deleted) errorMessage = "Friend could not be deleted.";
                }
            } catch (RuntimeException error) {
                errorMessage = error.getMessage() == null ? "Friend could not be deleted." : error.getMessage();
            }
            callback.onComplete(deleted, errorMessage);
        });
    }

    public void getFriendTransactions(int friendId, Result<List<FriendTransaction>> callback) {
        IO.execute(() -> callback.onResult(dao.getTransactionsByFriend(friendId)));
    }

    public void getFriend(int friendId, Result<Friend> callback) {
        IO.execute(() -> callback.onResult(dao.getFriend(friendId)));
    }

    public void addTransaction(FriendTransaction transaction, Completion callback) {
        IO.execute(() -> {
            database.runInTransaction(() -> {
                dao.insertTransaction(transaction);
                recalculateBalance(transaction.friendId);
            });
            callback.onComplete();
        });
    }

    public void deleteTransaction(int transactionId, int friendId, Completion callback) {
        IO.execute(() -> {
            database.runInTransaction(() -> {
                dao.deleteTransaction(transactionId);
                recalculateBalance(friendId);
            });
            callback.onComplete();
        });
    }

    private void recalculateBalance(int friendId) {
        List<FriendTransaction> transactions = dao.getTransactionsByFriend(friendId);
        dao.updateFriendBalance(friendId, BalanceCalculator.calculate(transactions));
    }
}
