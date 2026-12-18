package com.autoflow.moneymanager.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Transaction
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactionsFlow(): Flow<List<TransactionWithDetails>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE timestamp BETWEEN :start AND :end ORDER BY timestamp DESC")
    fun getTransactionsBetweenFlow(start: Long, end: Long): Flow<List<TransactionWithDetails>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE isBookmarked = 1 ORDER BY timestamp DESC")
    fun getBookmarkedTransactionsFlow(): Flow<List<TransactionWithDetails>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE isConfirmed = 0 ORDER BY timestamp DESC")
    fun getPendingTransactionsFlow(): Flow<List<TransactionWithDetails>>

    @Query("SELECT COUNT(*) FROM transactions WHERE isConfirmed = 0")
    suspend fun getPendingTransactionsCount(): Int

    @Query("SELECT COUNT(*) FROM transactions WHERE isAutoDetected = 1 AND type = :type AND amount BETWEEN :minAmt AND :maxAmt AND timestamp BETWEEN :sinceMs AND :untilMs")
    suspend fun countRecentAutoTransactions(
        type: com.autoflow.moneymanager.data.local.entity.TransactionType,
        minAmt: Double,
        maxAmt: Double,
        sinceMs: Long,
        untilMs: Long
    ): Int

    @Transaction
    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionWithDetails?

    @Query("SELECT SUM(amount) FROM transactions WHERE type = 'EXPENSE' AND timestamp BETWEEN :start AND :end AND isConfirmed = 1")
    fun getTotalExpenseBetween(start: Long, end: Long): Flow<Double?>

    @Query("SELECT SUM(amount) FROM transactions WHERE type = 'INCOME' AND timestamp BETWEEN :start AND :end AND isConfirmed = 1")
    fun getTotalIncomeBetween(start: Long, end: Long): Flow<Double?>

    @Query("SELECT COALESCE(SUM(amount), 0.0) FROM transactions WHERE type = :type AND timestamp BETWEEN :start AND :end AND isConfirmed = 1")
    suspend fun getConfirmedTotalByTypeBetween(
        type: com.autoflow.moneymanager.data.local.entity.TransactionType,
        start: Long,
        end: Long
    ): Double

    @Query("SELECT COALESCE(SUM(t.amount), 0.0) FROM transactions t INNER JOIN accounts a ON t.accountId = a.id WHERE t.type = :type AND a.type = 'CASH' AND t.timestamp BETWEEN :start AND :end AND t.isConfirmed = 1")
    suspend fun getConfirmedCashTotalByTypeBetween(
        type: com.autoflow.moneymanager.data.local.entity.TransactionType,
        start: Long,
        end: Long
    ): Double

    @Transaction
    @Query("SELECT * FROM transactions WHERE isConfirmed = 1 ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentConfirmedTransactions(limit: Int): List<TransactionWithDetails>

    @Transaction
    @Query("SELECT t.* FROM transactions t INNER JOIN accounts a ON t.accountId = a.id WHERE t.isConfirmed = 1 AND a.type = 'CASH' ORDER BY t.timestamp DESC LIMIT :limit")
    suspend fun getRecentConfirmedCashTransactions(limit: Int): List<TransactionWithDetails>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAllTransactionsRaw(): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Delete
    suspend fun delete(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()

    @Query("UPDATE transactions SET isConfirmed = 1 WHERE id = :id")
    suspend fun confirmTransaction(id: Long)

    @Query("UPDATE transactions SET subcategoryName = :newName WHERE categoryId = :parentCategoryId AND subcategoryName = :oldName")
    suspend fun renameSubcategoryInTransactions(parentCategoryId: Long, oldName: String, newName: String)

    @Query("UPDATE transactions SET subcategoryName = NULL WHERE categoryId = :parentCategoryId AND subcategoryName = :oldName")
    suspend fun clearSubcategoryInTransactions(parentCategoryId: Long, oldName: String)

    @Query("UPDATE transactions SET categoryId = :toCategoryId, subcategoryName = NULL WHERE categoryId = :fromCategoryId")
    suspend fun reassignCategory(fromCategoryId: Long, toCategoryId: Long)

    @Query("SELECT * FROM transactions WHERE isAutoDetected = 1 AND type = :type AND amount BETWEEN :minAmt AND :maxAmt AND timestamp BETWEEN :sinceMs AND :untilMs")
    suspend fun findRecentAutoTransactions(
        type: com.autoflow.moneymanager.data.local.entity.TransactionType,
        minAmt: Double,
        maxAmt: Double,
        sinceMs: Long,
        untilMs: Long
    ): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE accountId = :accountId OR toAccountId = :accountId")
    suspend fun getTransactionsForAccount(accountId: Long): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE isConfirmed = 1 AND repeatType != 'NONE'")
    suspend fun getRepeatingTransactions(): List<TransactionEntity>
}
