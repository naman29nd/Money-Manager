package com.autoflow.moneymanager.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.autoflow.moneymanager.data.local.dao.AccountDao
import com.autoflow.moneymanager.data.local.dao.BudgetDao
import com.autoflow.moneymanager.data.local.dao.CategoryDao
import com.autoflow.moneymanager.data.local.dao.MerchantRuleDao
import com.autoflow.moneymanager.data.local.dao.NoteDao
import com.autoflow.moneymanager.data.local.dao.TagDao
import com.autoflow.moneymanager.data.local.dao.TransactionDao
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.AccountType
import com.autoflow.moneymanager.data.local.entity.BudgetEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.MerchantRuleEntity
import com.autoflow.moneymanager.data.local.entity.NoteEntity
import com.autoflow.moneymanager.data.local.entity.TagEntity
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.room.withTransaction

@Database(
    entities = [
        AccountEntity::class,
        CategoryEntity::class,
        TransactionEntity::class,
        MerchantRuleEntity::class,
        BudgetEntity::class,
        NoteEntity::class,
        TagEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class MoneyManagerDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun merchantRuleDao(): MerchantRuleDao
    abstract fun budgetDao(): BudgetDao
    abstract fun noteDao(): NoteDao
    abstract fun tagDao(): TagDao

    companion object {
        @Volatile
        private var INSTANCE: MoneyManagerDatabase? = null
        private val populateMutex = Mutex()

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE merchant_rules ADD COLUMN isIgnored INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE merchant_rules ADD COLUMN defaultNote TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE merchant_rules ADD COLUMN subcategoryName TEXT")
                db.execSQL("ALTER TABLE merchant_rules ADD COLUMN lastAmount REAL")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE accounts ADD COLUMN ignoreAutoSms INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getDatabase(context: Context): MoneyManagerDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    MoneyManagerDatabase::class.java,
                    "money_manager_db"
                )
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration()
                    .addCallback(DatabaseCallback())
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    CoroutineScope(Dispatchers.IO).launch {
                        populateInitialData(database)
                    }
                }
            }
        }

        /**
         * Seeds ONLY clean starter defaults matching Money Manager v4.13.3:
         * - Zero fake balances
         * - Zero sample transactions
         * - Zero sample notes, budgets, or merchant rules
         * - Exact starter Accounts (Cash, Accounts, Card all at 0.00)
         * - Exact starter Income & Expense categories + subcategories
         */
        suspend fun populateInitialData(database: MoneyManagerDatabase) {
            if (database.inTransaction()) {
                populateInitialDataInternal(database)
            } else {
                populateMutex.withLock {
                    database.withTransaction {
                        populateInitialDataInternal(database)
                    }
                }
            }
        }

        private suspend fun populateInitialDataInternal(database: MoneyManagerDatabase) {
            val accountDao = database.accountDao()
            val categoryDao = database.categoryDao()

            if (accountDao.getAllAccounts().isEmpty()) {
                val accounts = listOf(
                    AccountEntity(
                        name = "Cash",
                        type = AccountType.CASH,
                        groupName = "Cash",
                        balance = 0.0,
                        initialAmount = 0.0,
                        currency = "₹",
                        isDefault = true,
                        orderSeq = 1
                    ),
                    AccountEntity(
                        name = "Accounts",
                        type = AccountType.BANK,
                        groupName = "Accounts",
                        balance = 0.0,
                        initialAmount = 0.0,
                        currency = "₹",
                        isDefault = false,
                        orderSeq = 2
                    ),
                    AccountEntity(
                        name = "Card",
                        type = AccountType.CARD,
                        groupName = "Card",
                        balance = 0.0,
                        initialAmount = 0.0,
                        currency = "₹",
                        isDefault = false,
                        settlementDay = 1,
                        paymentDay = 10,
                        orderSeq = 3
                    )
                )
                accountDao.insertAll(accounts)
            }

            if (categoryDao.getAllCategories().isEmpty()) {
                val incomeCategories = listOf(
                    CategoryEntity(name = "Allowance", icon = "", type = TransactionType.INCOME, orderSeq = 1, colorHex = 0xFF4A90E2),
                    CategoryEntity(name = "Salary", icon = "", type = TransactionType.INCOME, orderSeq = 2, colorHex = 0xFF2ECC71),
                    CategoryEntity(name = "Petty cash", icon = "", type = TransactionType.INCOME, orderSeq = 3, colorHex = 0xFFF5A623),
                    CategoryEntity(name = "Bonus", icon = "", type = TransactionType.INCOME, orderSeq = 4, colorHex = 0xFF9B59B6),
                    CategoryEntity(name = "Other", icon = "", type = TransactionType.INCOME, orderSeq = 5, colorHex = 0xFF8D8D8D)
                )
                categoryDao.insertAll(incomeCategories)

                val expenseDefs = listOf(
                    Triple("Food", "", 0xFFFF603B) to listOf("Lunch", "Dinner", "Eating out", "Beverages"),
                    Triple("Social Life", "", 0xFFF5A623) to listOf("Friend", "Fellowship", "Alumni", "Dues"),
                    Triple("Pets", "", 0xFF8E6E53) to emptyList(),
                    Triple("Transport", "", 0xFF1F88FF) to listOf("Bus", "Subway", "Taxi", "Train"),
                    Triple("Culture", "", 0xFF9B59B6) to listOf("Books", "Movie", "Music", "Performance"),
                    Triple("Household", "", 0xFF16A085) to listOf("Appliances", "Furniture", "Kitchen", "Toiletries"),
                    Triple("Apparel", "", 0xFFE84393) to listOf("Clothing", "Fashion", "Shoes", "Laundry"),
                    Triple("Beauty", "", 0xFFFF7675) to listOf("Cosmetics", "Haircut", "Make up", "Accessories"),
                    Triple("Health", "", 0xFF27AE60) to listOf("Health", "Yoga", "Hospital", "Medicine"),
                    Triple("Education", "", 0xFF2980B9) to listOf("Schooling", "Textbooks", "Academy"),
                    Triple("Gift", "", 0xFFE67E22) to emptyList(),
                    Triple("Other", "", 0xFF7F8C8D) to emptyList()
                )

                expenseDefs.forEachIndexed { idx, (meta, subs) ->
                    val parentId = categoryDao.insert(
                        CategoryEntity(
                            name = meta.first,
                            icon = meta.second,
                            type = TransactionType.EXPENSE,
                            parentId = null,
                            orderSeq = idx + 1,
                            colorHex = meta.third
                        )
                    )
                    subs.forEachIndexed { subIdx, subName ->
                        categoryDao.insert(
                            CategoryEntity(
                                name = subName,
                                icon = "",
                                type = TransactionType.EXPENSE,
                                parentId = parentId,
                                orderSeq = subIdx + 1,
                                colorHex = meta.third
                            )
                        )
                    }
                }
            }
        }
    }
}
