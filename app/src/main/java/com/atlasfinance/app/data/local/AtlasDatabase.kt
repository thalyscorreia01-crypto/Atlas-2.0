package com.atlasfinance.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.atlasfinance.app.data.local.dao.*
import com.atlasfinance.app.data.local.entity.*

@Database(
    entities = [
        TransactionEntity::class,
        DebtEntity::class,
        CreditCardEntity::class,
        GoalEntity::class,
        CategoryEntity::class,
        ChatMessageEntity::class,
        CategoryBudgetEntity::class,
        ChallengeEntity::class,
        BillEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AtlasDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun debtDao(): DebtDao
    abstract fun creditCardDao(): CreditCardDao
    abstract fun goalDao(): GoalDao
    abstract fun categoryDao(): CategoryDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun categoryBudgetDao(): CategoryBudgetDao
    abstract fun challengeDao(): ChallengeDao
    abstract fun billDao(): BillDao

    companion object {
        /** v2: orçamentos por categoria, desafios e contas recorrentes. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `category_budgets` " +
                        "(`category` TEXT NOT NULL, `monthlyLimit` REAL NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, PRIMARY KEY(`category`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `challenges` " +
                        "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, " +
                        "`category` TEXT NOT NULL, `days` INTEGER NOT NULL, " +
                        "`startDate` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `bills` " +
                        "(`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                        "`amount` REAL NOT NULL, `dueDay` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL)"
                )
            }
        }

        /**
         * v3 (1.2.0, automação): fila de revisão de lançamentos
         * automáticos e contas recorrentes com lançamento automático.
         * Só adiciona colunas com default — nenhum dado é apagado.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `transactions` ADD COLUMN `reviewed` " +
                        "INTEGER NOT NULL DEFAULT 1"
                )
                db.execSQL(
                    "ALTER TABLE `bills` ADD COLUMN `category` " +
                        "TEXT NOT NULL DEFAULT 'Outros'"
                )
                db.execSQL(
                    "ALTER TABLE `bills` ADD COLUMN `autoLaunch` " +
                        "INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `bills` ADD COLUMN `lastLaunchedMonth` TEXT"
                )
                db.execSQL(
                    "ALTER TABLE `bills` ADD COLUMN `kind` " +
                        "TEXT NOT NULL DEFAULT 'EXPENSE'"
                )
                db.execSQL(
                    "ALTER TABLE `bills` ADD COLUMN `fromSpreadsheet` " +
                        "INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        /**
         * v4 (1.3.0, cartões inteligentes): parcelas futuras já
         * comprometidas no cartão. Só adiciona colunas com default.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `credit_cards` ADD COLUMN " +
                        "`futureInstallmentsTotal` REAL NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `credit_cards` ADD COLUMN " +
                        "`futureInstallmentsCount` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        @Volatile
        private var INSTANCE: AtlasDatabase? = null

        fun getInstance(context: Context): AtlasDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AtlasDatabase::class.java,
                    "atlas_finance.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Seed síncrono: coroutine solta podia morrer
                            // com o processo e o app ficava sem categorias.
                            val defaults = listOf(
                                Triple("Salário", "INCOME", "#00E676"),
                                Triple("Freelance", "INCOME", "#69F0AE"),
                                Triple("Investimentos", "INCOME", "#00C853"),
                                Triple("Alimentação", "EXPENSE", "#FF5252"),
                                Triple("Transporte", "EXPENSE", "#FF9800"),
                                Triple("Moradia", "EXPENSE", "#FFC107"),
                                Triple("Lazer", "EXPENSE", "#E040FB"),
                                Triple("Saúde", "EXPENSE", "#F44336"),
                                Triple("Educação", "EXPENSE", "#2196F3"),
                                Triple("Compras", "EXPENSE", "#9C27B0"),
                                Triple("Assinaturas", "EXPENSE", "#00BCD4"),
                                Triple("Outros", "EXPENSE", "#9E9E9E")
                            )
                            defaults.forEach { (name, type, color) ->
                                db.execSQL(
                                    "INSERT INTO categories (name, type, icon, colorHex) " +
                                        "VALUES (?, ?, 'category', ?)",
                                    arrayOf(name, type, color)
                                )
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
