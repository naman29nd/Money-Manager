package com.autoflow.moneymanager.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY orderSeq ASC, id ASC")
    fun getAllAccountsFlow(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY orderSeq ASC, id ASC")
    suspend fun getAllAccounts(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getAccountById(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE isDefault = 1 LIMIT 1")
    suspend fun getDefaultAccount(): AccountEntity?

    @Query("SELECT * FROM accounts WHERE accountNumberSuffix = :suffix LIMIT 1")
    suspend fun findAccountBySuffix(suffix: String): AccountEntity?

    @Query("SELECT * FROM accounts WHERE name LIKE '%' || :query || '%' LIMIT 1")
    suspend fun findAccountByName(query: String): AccountEntity?

    @Query("UPDATE accounts SET balance = balance + :delta WHERE id = :accountId")
    suspend fun updateBalance(accountId: Long, delta: Double)

    @Query("UPDATE accounts SET balance = :newBalance WHERE id = :accountId")
    suspend fun setBalance(accountId: Long, newBalance: Double)

    @Query("UPDATE accounts SET isDefault = 0")
    suspend fun clearDefault()

    @Query("UPDATE accounts SET accountNumberSuffix = :suffix WHERE id = :accountId AND (accountNumberSuffix IS NULL OR accountNumberSuffix = '')")
    suspend fun linkSuffixIfEmpty(accountId: Long, suffix: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AccountEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(accounts: List<AccountEntity>)

    @Update
    suspend fun update(account: AccountEntity)

    @Delete
    suspend fun delete(account: AccountEntity)

    @Query("DELETE FROM accounts")
    suspend fun deleteAll()
}
