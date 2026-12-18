package com.autoflow.moneymanager.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.autoflow.moneymanager.data.local.entity.MerchantRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MerchantRuleDao {
    @Query("SELECT * FROM merchant_rules ORDER BY hitCount DESC, lastLearnedTimestamp DESC")
    fun getAllRulesFlow(): Flow<List<MerchantRuleEntity>>

    @Query("SELECT * FROM merchant_rules ORDER BY hitCount DESC")
    suspend fun getAllRules(): List<MerchantRuleEntity>

    @Query("SELECT * FROM merchant_rules WHERE merchantPattern = :pattern LIMIT 1")
    suspend fun getRuleByPattern(pattern: String): MerchantRuleEntity?

    @Query("UPDATE merchant_rules SET hitCount = hitCount + 1, lastLearnedTimestamp = :timestamp WHERE id = :id")
    suspend fun recordHit(id: Long, timestamp: Long = System.currentTimeMillis())

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(rule: MerchantRuleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(rules: List<MerchantRuleEntity>)

    @Update
    suspend fun update(rule: MerchantRuleEntity)

    @Delete
    suspend fun delete(rule: MerchantRuleEntity)

    @Query("DELETE FROM merchant_rules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE merchant_rules SET subcategoryName = :newName WHERE categoryId = :parentCategoryId AND subcategoryName = :oldName")
    suspend fun renameSubcategoryInRules(parentCategoryId: Long, oldName: String, newName: String)

    @Query("UPDATE merchant_rules SET subcategoryName = NULL WHERE categoryId = :parentCategoryId AND subcategoryName = :oldName")
    suspend fun clearSubcategoryInRules(parentCategoryId: Long, oldName: String)

    @Query("UPDATE merchant_rules SET categoryId = :toCategoryId, subcategoryName = NULL WHERE categoryId = :fromCategoryId")
    suspend fun reassignCategory(fromCategoryId: Long, toCategoryId: Long)

    @Query("DELETE FROM merchant_rules")
    suspend fun deleteAll()
}
