package com.atlasfinance.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.atlasfinance.app.data.local.dao.*
import com.atlasfinance.app.data.local.entity.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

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
    version = 2,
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

        @Volatile
        private var INSTANCE: AtlasDatabase? = null

        fun getInstance(context: Context): AtlasDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AtlasDatabase::class.java,
                    "atlas_finance.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            // Seed default categories
                            CoroutineScope(Dispatchers.IO).launch {
                                INSTANCE?.let { database ->
                                    val catDao = database.categoryDao()
                                    val defaults = listOf(
                                        CategoryEntity(name = "Salário", type = "INCOME", icon = "work", colorHex = "#00E676"),
                                        CategoryEntity(name = "Freelance", type = "INCOME", icon = "code", colorHex = "#69F0AE"),
                                        CategoryEntity(name = "Investimentos", type = "INCOME", icon = "trending_up", colorHex = "#00C853"),
                                        CategoryEntity(name = "Alimentação", type = "EXPENSE", icon = "restaurant", colorHex = "#FF5252"),
                                        CategoryEntity(name = "Transporte", type = "EXPENSE", icon = "directions_car", colorHex = "#FF9800"),
                                        CategoryEntity(name = "Moradia", type = "EXPENSE", icon = "home", colorHex = "#FFC107"),
                                        CategoryEntity(name = "Lazer", type = "EXPENSE", icon = "sports_esports", colorHex = "#E040FB"),
                                        CategoryEntity(name = "Saúde", type = "EXPENSE", icon = "local_hospital", colorHex = "#F44336"),
                                        CategoryEntity(name = "Educação", type = "EXPENSE", icon = "school", colorHex = "#2196F3"),
                                        CategoryEntity(name = "Compras", type = "EXPENSE", icon = "shopping_bag", colorHex = "#9C27B0"),
                                        CategoryEntity(name = "Assinaturas", type = "EXPENSE", icon = "subscriptions", colorHex = "#00BCD4"),
                                        CategoryEntity(name = "Outros", type = "EXPENSE", icon = "more_horiz", colorHex = "#9E9E9E")
                                    )
                                    defaults.forEach { catDao.insert(it) }
                                }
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
