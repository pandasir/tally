package com.tally.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        AccountEntity::class,
        TransactionEntity::class,
        PostingEntity::class,
        NetWorthSnapshotEntity::class,
        ImportBatchEntity::class,
        AccountImportMappingEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun postingDao(): PostingDao
    abstract fun snapshotDao(): SnapshotDao
    abstract fun importBatchDao(): ImportBatchDao
    abstract fun accountImportMappingDao(): AccountImportMappingDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN source TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN externalId TEXT")
                db.execSQL("ALTER TABLE transactions ADD COLUMN importBatchId INTEGER")
                db.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS `index_transactions_source_externalId` " +
                        "ON `transactions` (`source`, `externalId`)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_transactions_importBatchId` " +
                        "ON `transactions` (`importBatchId`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `import_batches` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`source` TEXT NOT NULL, " +
                        "`fileName` TEXT NOT NULL, " +
                        "`importedAt` INTEGER NOT NULL, " +
                        "`importedCount` INTEGER NOT NULL, " +
                        "`skippedCount` INTEGER NOT NULL, " +
                        "`undoneAt` INTEGER)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `account_import_mappings` (" +
                        "`source` TEXT NOT NULL, " +
                        "`rawMethodName` TEXT NOT NULL, " +
                        "`accountId` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`source`, `rawMethodName`), " +
                        "FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_account_import_mappings_accountId` " +
                        "ON `account_import_mappings` (`accountId`)",
                )
            }
        }

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "tally.db")
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
