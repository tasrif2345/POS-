package com.example.data

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.Security
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File

@Database(
    entities = [
        BusinessSettingsEntity::class,
        UserEntity::class,
        SessionEntity::class,
        AuthAttemptEntity::class,
        CategoryEntity::class,
        UnitEntity::class,
        ProductEntity::class,
        PartyEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        SalePaymentEntity::class,
        PurchaseEntity::class,
        PurchaseItemEntity::class,
        StockMovementEntity::class,
        LedgerTransactionEntity::class,
        ExpenseEntity::class,
        CashSessionEntity::class,
        AuditLogEntity::class,
        BackupRecordEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class PosDatabase : RoomDatabase() {
    abstract fun posDao(): PosDao

    companion object {
        private const val DB_NAME = "universal_pos.db"
        private const val SQLITE_PLAIN_HEADER = "SQLite format 3\u0000"

        @Volatile
        private var INSTANCE: PosDatabase? = null

        @Volatile
        private var sqlCipherLoaded = false

        private fun ensureSqlCipherLoaded() {
            if (!sqlCipherLoaded) {
                synchronized(this) {
                    if (!sqlCipherLoaded) {
                        System.loadLibrary("sqlcipher")
                        sqlCipherLoaded = true
                    }
                }
            }
        }

        /**
         * Non-destructive migration from schema v1 -> v2:
         * - Preserves all existing POS & user records.
         * - Adds email, shopName, lastLoginAtUtc, updatedAtUtc to users.
         * - Creates sessions & auth_attempts tables with foreign keys and indexes.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `users` ADD COLUMN `email` TEXT")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `shopName` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `lastLoginAtUtc` INTEGER")
                db.execSQL("ALTER TABLE `users` ADD COLUMN `updatedAtUtc` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_users_email` ON `users` (`email`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_users_role` ON `users` (`role`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sessions` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `tokenHash` TEXT NOT NULL,
                        `biometricUnlocked` INTEGER NOT NULL,
                        `issuedAtUtc` INTEGER NOT NULL,
                        `expiresAtUtc` INTEGER NOT NULL,
                        `revokedAtUtc` INTEGER,
                        `active` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_userId` ON `sessions` (`userId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sessions_tokenHash` ON `sessions` (`tokenHash`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_active` ON `sessions` (`active`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `auth_attempts` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT,
                        `roleAttempted` TEXT NOT NULL,
                        `emailAttempted` TEXT NOT NULL,
                        `method` TEXT NOT NULL,
                        `success` INTEGER NOT NULL,
                        `reason` TEXT NOT NULL,
                        `createdAtUtc` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_auth_attempts_userId` ON `auth_attempts` (`userId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_auth_attempts_createdAtUtc` ON `auth_attempts` (`createdAtUtc`)")
            }
        }

        /**
         * Non-destructive migration from schema v2 -> v3:
         * - Removes biometricEnabled from users and biometricUnlocked from sessions.
         * - Preserves all existing user accounts, sessions, and POS data.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Stage sessions rows before dropping/recreating users
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sessions_backup` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `tokenHash` TEXT NOT NULL,
                        `issuedAtUtc` INTEGER NOT NULL,
                        `expiresAtUtc` INTEGER NOT NULL,
                        `revokedAtUtc` INTEGER,
                        `active` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `sessions_backup` (`id`, `userId`, `role`, `tokenHash`, `issuedAtUtc`, `expiresAtUtc`, `revokedAtUtc`, `active`)
                    SELECT `id`, `userId`, `role`, `tokenHash`, `issuedAtUtc`, `expiresAtUtc`, `revokedAtUtc`, `active` FROM `sessions`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `sessions`")

                // Rebuild users table without biometricEnabled
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `users_new` (
                        `id` TEXT NOT NULL,
                        `name` TEXT NOT NULL,
                        `username` TEXT NOT NULL,
                        `email` TEXT,
                        `shopName` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `passwordHash` TEXT NOT NULL,
                        `passwordSalt` TEXT NOT NULL,
                        `pinHash` TEXT NOT NULL,
                        `pinSalt` TEXT NOT NULL,
                        `recoveryKeyHash` TEXT,
                        `recoveryKeySalt` TEXT,
                        `maxDiscountBps` INTEGER NOT NULL,
                        `canSeeCostProfit` INTEGER NOT NULL,
                        `active` INTEGER NOT NULL,
                        `failedAttempts` INTEGER NOT NULL,
                        `lockedUntilUtc` INTEGER NOT NULL,
                        `lastLoginAtUtc` INTEGER,
                        `createdAtUtc` INTEGER NOT NULL,
                        `updatedAtUtc` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `users_new` (
                        `id`, `name`, `username`, `email`, `shopName`, `role`,
                        `passwordHash`, `passwordSalt`, `pinHash`, `pinSalt`,
                        `recoveryKeyHash`, `recoveryKeySalt`, `maxDiscountBps`,
                        `canSeeCostProfit`, `active`, `failedAttempts`, `lockedUntilUtc`,
                        `lastLoginAtUtc`, `createdAtUtc`, `updatedAtUtc`
                    )
                    SELECT
                        `id`, `name`, `username`, `email`, `shopName`, `role`,
                        `passwordHash`, `passwordSalt`, `pinHash`, `pinSalt`,
                        `recoveryKeyHash`, `recoveryKeySalt`, `maxDiscountBps`,
                        `canSeeCostProfit`, `active`, `failedAttempts`, `lockedUntilUtc`,
                        `lastLoginAtUtc`, `createdAtUtc`, `updatedAtUtc`
                    FROM `users`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `users`")
                db.execSQL("ALTER TABLE `users_new` RENAME TO `users`")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_users_username` ON `users` (`username`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_users_email` ON `users` (`email`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_users_role` ON `users` (`role`)")

                // Recreate sessions table without biometricUnlocked
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sessions` (
                        `id` TEXT NOT NULL,
                        `userId` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `tokenHash` TEXT NOT NULL,
                        `issuedAtUtc` INTEGER NOT NULL,
                        `expiresAtUtc` INTEGER NOT NULL,
                        `revokedAtUtc` INTEGER,
                        `active` INTEGER NOT NULL,
                        PRIMARY KEY(`id`),
                        FOREIGN KEY(`userId`) REFERENCES `users`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `sessions` (`id`, `userId`, `role`, `tokenHash`, `issuedAtUtc`, `expiresAtUtc`, `revokedAtUtc`, `active`)
                    SELECT `id`, `userId`, `role`, `tokenHash`, `issuedAtUtc`, `expiresAtUtc`, `revokedAtUtc`, `active` FROM `sessions_backup`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `sessions_backup`")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_userId` ON `sessions` (`userId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_sessions_tokenHash` ON `sessions` (`tokenHash`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_active` ON `sessions` (`active`)")
            }
        }

        private fun isPlaintextSqliteFile(file: File): Boolean {
            if (!file.exists() || file.length() < 16L) return false
            return try {
                file.inputStream().use { input ->
                    val header = ByteArray(16)
                    val read = input.read(header)
                    read == 16 && String(header, Charsets.US_ASCII) == SQLITE_PLAIN_HEADER
                }
            } catch (_: Exception) {
                false
            }
        }

        /**
         * Safely migrates an existing unencrypted SQLite file in place to SQLCipher
         * using `sqlcipher_export`, keeping all existing shop records intact.
         */
        private fun migratePlaintextDbToSqlCipherIfNeeded(dbFile: File, passphrase: ByteArray) {
            if (!isPlaintextSqliteFile(dbFile)) return
            val tempEncrypted = File(dbFile.parentFile, "$DB_NAME.enc.tmp")
            if (tempEncrypted.exists()) tempEncrypted.delete()
            val hexKey = passphrase.joinToString("") { "%02x".format(it) }
            try {
                val plainDb = net.zetetic.database.sqlcipher.SQLiteDatabase.openDatabase(
                    dbFile.absolutePath,
                    ByteArray(0),
                    null,
                    net.zetetic.database.sqlcipher.SQLiteDatabase.OPEN_READWRITE,
                    null,
                    null
                )
                plainDb.rawExecSQL("ATTACH DATABASE '${tempEncrypted.absolutePath}' AS encrypted KEY \"x'$hexKey'\";")
                plainDb.rawExecSQL("SELECT sqlcipher_export('encrypted');")
                plainDb.rawExecSQL("DETACH DATABASE encrypted;")
                plainDb.close()

                // Remove old plaintext DB & WAL sidecars, move encrypted DB into place
                File(dbFile.path + "-wal").delete()
                File(dbFile.path + "-shm").delete()
                dbFile.delete()
                if (!tempEncrypted.renameTo(dbFile)) {
                    tempEncrypted.copyTo(dbFile, overwrite = true)
                    tempEncrypted.delete()
                }
            } catch (_: Exception) {
                // Leave original file untouched if export fails so no data is ever lost
                if (tempEncrypted.exists()) tempEncrypted.delete()
            }
        }

        fun getInstance(context: Context): PosDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildProductionDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildProductionDatabase(appContext: Context): PosDatabase {
            ensureSqlCipherLoaded()
            val passphrase = Security.getOrCreateDatabasePassphrase(appContext)
            val dbFile = appContext.getDatabasePath(DB_NAME)
            migratePlaintextDbToSqlCipherIfNeeded(dbFile, passphrase)
            val factory = SupportOpenHelperFactory(passphrase.copyOf())
            passphrase.fill(0)

            return Room.databaseBuilder(
                appContext,
                PosDatabase::class.java,
                DB_NAME
            )
                .openHelperFactory(factory)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.execSQL("PRAGMA foreign_keys = ON;")
                    }
                })
                .build()
        }

        @VisibleForTesting
        fun createInMemory(context: Context): PosDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                PosDatabase::class.java
            )
                .allowMainThreadQueries()
                .addCallback(object : Callback() {
                    override fun onOpen(db: SupportSQLiteDatabase) {
                        super.onOpen(db)
                        db.execSQL("PRAGMA foreign_keys = ON;")
                    }
                })
                .build()
        }
    }
}
