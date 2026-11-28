package com.splitmate.database;

import androidx.annotation.NonNull;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

public final class GroupDatabaseMigration {
    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("CREATE TABLE IF NOT EXISTS `expense_groups` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `description` TEXT, `created_at` INTEGER NOT NULL, " +
                    "`archived` INTEGER NOT NULL)");
            database.execSQL("CREATE TABLE IF NOT EXISTS `group_members` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `group_id` INTEGER NOT NULL, " +
                    "`friend_id` INTEGER NOT NULL, `joined_at` INTEGER NOT NULL, `left_at` INTEGER, " +
                    "FOREIGN KEY(`group_id`) REFERENCES `expense_groups`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, " +
                    "FOREIGN KEY(`friend_id`) REFERENCES `friends`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT)");
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_group_members_group_id_friend_id` " +
                    "ON `group_members` (`group_id`, `friend_id`)");
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_group_members_group_id_id` " +
                    "ON `group_members` (`group_id`, `id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_group_members_friend_id` ON `group_members` (`friend_id`)");

            database.execSQL("CREATE TABLE IF NOT EXISTS `group_expenses` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `group_id` INTEGER NOT NULL, " +
                    "`title` TEXT NOT NULL, `description` TEXT, `total_paise` INTEGER NOT NULL, " +
                    "`payer_member_id` INTEGER NOT NULL, `expense_date` TEXT NOT NULL, `category` TEXT, " +
                    "`split_method` TEXT NOT NULL, `created_at` INTEGER NOT NULL, `deleted_at` INTEGER, " +
                    "`finalized` INTEGER NOT NULL DEFAULT 0, " +
                    "FOREIGN KEY(`group_id`) REFERENCES `expense_groups`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, " +
                    "FOREIGN KEY(`group_id`, `payer_member_id`) REFERENCES `group_members`(`group_id`, `id`) " +
                    "ON UPDATE NO ACTION ON DELETE RESTRICT)");
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_group_expenses_group_id_id` " +
                    "ON `group_expenses` (`group_id`, `id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_group_expenses_group_id_expense_date` " +
                    "ON `group_expenses` (`group_id`, `expense_date`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_group_expenses_payer_member_id` " +
                    "ON `group_expenses` (`payer_member_id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_group_expenses_group_id_payer_member_id` " +
                    "ON `group_expenses` (`group_id`, `payer_member_id`)");

            database.execSQL("CREATE TABLE IF NOT EXISTS `expense_allocations` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `group_id` INTEGER NOT NULL, " +
                    "`expense_id` INTEGER NOT NULL, `member_id` INTEGER NOT NULL, `amount_paise` INTEGER NOT NULL, " +
                    "FOREIGN KEY(`group_id`, `expense_id`) REFERENCES `group_expenses`(`group_id`, `id`) " +
                    "ON UPDATE NO ACTION ON DELETE RESTRICT, " +
                    "FOREIGN KEY(`group_id`, `member_id`) REFERENCES `group_members`(`group_id`, `id`) " +
                    "ON UPDATE NO ACTION ON DELETE RESTRICT)");
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_expense_allocations_expense_id_member_id` " +
                    "ON `expense_allocations` (`expense_id`, `member_id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_allocations_group_id_expense_id` " +
                    "ON `expense_allocations` (`group_id`, `expense_id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_expense_allocations_group_id_member_id` " +
                    "ON `expense_allocations` (`group_id`, `member_id`)");

            database.execSQL("CREATE TABLE IF NOT EXISTS `group_settlements` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `group_id` INTEGER NOT NULL, " +
                    "`from_member_id` INTEGER NOT NULL, `to_member_id` INTEGER NOT NULL, " +
                    "`amount_paise` INTEGER NOT NULL, `completed_at` INTEGER NOT NULL, " +
                    "`idempotency_key` TEXT NOT NULL, `reverses_settlement_id` INTEGER, " +
                    "FOREIGN KEY(`group_id`) REFERENCES `expense_groups`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT, " +
                    "FOREIGN KEY(`group_id`, `from_member_id`) REFERENCES `group_members`(`group_id`, `id`) " +
                    "ON UPDATE NO ACTION ON DELETE RESTRICT, " +
                    "FOREIGN KEY(`group_id`, `to_member_id`) REFERENCES `group_members`(`group_id`, `id`) " +
                    "ON UPDATE NO ACTION ON DELETE RESTRICT, " +
                    "FOREIGN KEY(`group_id`, `reverses_settlement_id`) REFERENCES `group_settlements`(`group_id`, `id`) " +
                    "ON UPDATE NO ACTION ON DELETE RESTRICT)");
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_group_settlements_group_id_id` " +
                    "ON `group_settlements` (`group_id`, `id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_group_settlements_group_id_from_member_id` " +
                    "ON `group_settlements` (`group_id`, `from_member_id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_group_settlements_group_id_to_member_id` " +
                    "ON `group_settlements` (`group_id`, `to_member_id`)");
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_group_settlements_reverses_settlement_id` " +
                    "ON `group_settlements` (`reverses_settlement_id`)");
            database.execSQL("CREATE INDEX IF NOT EXISTS `index_group_settlements_group_id_reverses_settlement_id` " +
                    "ON `group_settlements` (`group_id`, `reverses_settlement_id`)");
            database.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_group_settlements_idempotency_key` " +
                    "ON `group_settlements` (`idempotency_key`)");
            installIntegrityGuards(database);
        }
    };

    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase database) {
            database.execSQL("ALTER TABLE `friends` ADD COLUMN `is_self` INTEGER NOT NULL DEFAULT 0");
        }
    };

    private GroupDatabaseMigration() {}

    public static void installIntegrityGuards(@NonNull SupportSQLiteDatabase database) {
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_expense_not_pre_finalized` " +
                "BEFORE INSERT ON `group_expenses` WHEN NEW.finalized != 0 " +
                "BEGIN SELECT RAISE(ABORT, 'Expense must be finalized after allocations are written'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_expense_validate_insert` " +
                "BEFORE INSERT ON `group_expenses` WHEN NEW.total_paise <= 0 OR NOT EXISTS (" +
                "SELECT 1 FROM `group_members` WHERE id = NEW.payer_member_id AND group_id = NEW.group_id AND left_at IS NULL) " +
                "BEGIN SELECT RAISE(ABORT, 'Expense requires a positive total and active group payer'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_expense_validate_payer_update` " +
                "BEFORE UPDATE OF payer_member_id, total_paise ON `group_expenses` " +
                "WHEN NEW.total_paise <= 0 OR (NEW.payer_member_id != OLD.payer_member_id AND NOT EXISTS (" +
                "SELECT 1 FROM `group_members` WHERE id = NEW.payer_member_id AND group_id = NEW.group_id AND left_at IS NULL)) " +
                "BEGIN SELECT RAISE(ABORT, 'Expense requires a positive total and active group payer'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_expense_allocation_total` " +
                "BEFORE UPDATE OF finalized ON `group_expenses` WHEN OLD.finalized = 0 AND NEW.finalized = 1 " +
                "AND (SELECT COALESCE(SUM(amount_paise), 0) FROM `expense_allocations` " +
                "WHERE group_id = NEW.group_id AND expense_id = NEW.id) != NEW.total_paise " +
                "BEGIN SELECT RAISE(ABORT, 'Expense allocations must equal the expense total'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_expense_allocation_nonempty` " +
                "BEFORE UPDATE OF finalized ON `group_expenses` WHEN OLD.finalized = 0 AND NEW.finalized = 1 " +
                "AND NOT EXISTS (SELECT 1 FROM `expense_allocations` WHERE group_id = NEW.group_id AND expense_id = NEW.id) " +
                "BEGIN SELECT RAISE(ABORT, 'Expense requires at least one allocation'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_expense_validate_finalized_update` " +
                "BEFORE UPDATE OF total_paise, finalized ON `group_expenses` WHEN NEW.finalized = 1 " +
                "AND (SELECT COALESCE(SUM(amount_paise), 0) FROM `expense_allocations` " +
                "WHERE group_id = NEW.group_id AND expense_id = NEW.id) != NEW.total_paise " +
                "BEGIN SELECT RAISE(ABORT, 'Expense allocations must equal the expense total'); END");

        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_allocation_validate_insert` " +
                "BEFORE INSERT ON `expense_allocations` WHEN NEW.amount_paise < 0 OR " +
                "(SELECT finalized FROM `group_expenses` WHERE id = NEW.expense_id AND group_id = NEW.group_id) = 1 " +
                "OR NOT EXISTS (" +
                "SELECT 1 FROM `group_members` WHERE id = NEW.member_id AND group_id = NEW.group_id AND left_at IS NULL) " +
                "BEGIN SELECT RAISE(ABORT, 'Allocation requires a positive amount and active group member'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_allocation_validate_update` " +
                "BEFORE UPDATE ON `expense_allocations` WHEN NEW.amount_paise < 0 OR " +
                "(SELECT finalized FROM `group_expenses` WHERE id = NEW.expense_id AND group_id = NEW.group_id) = 1 " +
                "OR NOT EXISTS (" +
                "SELECT 1 FROM `group_members` WHERE id = NEW.member_id AND group_id = NEW.group_id AND left_at IS NULL) " +
                "BEGIN SELECT RAISE(ABORT, 'Allocation requires a positive amount and active group member'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_allocation_prevent_finalized_delete` " +
                "BEFORE DELETE ON `expense_allocations` WHEN (SELECT finalized FROM `group_expenses` " +
                "WHERE id = OLD.expense_id AND group_id = OLD.group_id) = 1 " +
                "BEGIN SELECT RAISE(ABORT, 'Unfinalize an expense before changing allocations'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_expense_lock_update` " +
                "BEFORE UPDATE ON `group_expenses` WHEN OLD.finalized = 1 AND EXISTS (" +
                "SELECT 1 FROM `group_settlements` WHERE group_id = OLD.group_id) " +
                "BEGIN SELECT RAISE(ABORT, 'Group expenses are locked after settlement'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_expense_lock_delete` " +
                "BEFORE DELETE ON `group_expenses` WHEN EXISTS (" +
                "SELECT 1 FROM `group_settlements` WHERE group_id = OLD.group_id) " +
                "BEGIN SELECT RAISE(ABORT, 'Group expenses are locked after settlement'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_allocation_lock_update` " +
                "BEFORE UPDATE ON `expense_allocations` WHEN EXISTS (" +
                "SELECT 1 FROM `group_settlements` WHERE group_id = OLD.group_id) " +
                "BEGIN SELECT RAISE(ABORT, 'Group expenses are locked after settlement'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_allocation_lock_delete` " +
                "BEFORE DELETE ON `expense_allocations` WHEN EXISTS (" +
                "SELECT 1 FROM `group_settlements` WHERE group_id = OLD.group_id) " +
                "BEGIN SELECT RAISE(ABORT, 'Group expenses are locked after settlement'); END");

        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_settlement_immutable_update` " +
                "BEFORE UPDATE ON `group_settlements` BEGIN SELECT RAISE(ABORT, 'Settlements are immutable'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_settlement_immutable_delete` " +
                "BEFORE DELETE ON `group_settlements` BEGIN SELECT RAISE(ABORT, 'Settlements are immutable'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_settlement_validate_insert` " +
                "BEFORE INSERT ON `group_settlements` WHEN NEW.amount_paise <= 0 OR NEW.from_member_id = NEW.to_member_id " +
                "OR TRIM(NEW.idempotency_key) = '' " +
                "BEGIN SELECT RAISE(ABORT, 'Settlement must be positive and between different members'); END");
        database.execSQL("CREATE TRIGGER IF NOT EXISTS `group_settlement_validate_reversal` " +
                "BEFORE INSERT ON `group_settlements` WHEN NEW.reverses_settlement_id IS NOT NULL AND NOT EXISTS (" +
                "SELECT 1 FROM `group_settlements` original WHERE original.id = NEW.reverses_settlement_id " +
                "AND original.group_id = NEW.group_id AND original.reverses_settlement_id IS NULL " +
                "AND original.from_member_id = NEW.to_member_id AND original.to_member_id = NEW.from_member_id " +
                "AND original.amount_paise = NEW.amount_paise) " +
                "BEGIN SELECT RAISE(ABORT, 'Reversal must exactly undo an unreversed settlement'); END");
    }
}
