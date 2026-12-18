package com.autoflow.moneymanager.engine

import com.autoflow.moneymanager.data.local.dao.MerchantRuleDao
import com.autoflow.moneymanager.data.local.entity.MerchantRuleEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MerchantLearningEngineTest {

    @Test
    fun testNormalizeMerchant() {
        val fakeDao = FakeMerchantRuleDao()
        val engine = MerchantLearningEngine(fakeDao)

        // 1. UPI VPA Handles
        assertEquals("natural ice cream", engine.normalizeMerchant("natural_ice_cream@okhdfcbank"))
        assertEquals("baskin robbins", engine.normalizeMerchant("baskin_robbins@okhdfcbank"))
        assertEquals("swiggy", engine.normalizeMerchant("swiggy@icici"))

        // 2. Billing & POS prefixes
        assertEquals("swiggy instamart", engine.normalizeMerchant("BIL*Swiggy Instamart"))
        assertEquals("starbucks", engine.normalizeMerchant("POS Starbucks"))
        assertEquals("mcdonalds", engine.normalizeMerchant("UPI/mcdonalds"))

        // 3. Corporate suffixes
        assertEquals("natural ice cream", engine.normalizeMerchant("Natural Ice Cream Pvt Ltd"))
        assertEquals("reliance fresh", engine.normalizeMerchant("Reliance Fresh Limited"))
    }

    @Test
    fun testFindMatchingRule() = runBlocking {
        val fakeDao = FakeMerchantRuleDao()
        fakeDao.insertOrUpdate(MerchantRuleEntity(id = 1, merchantPattern = "swiggy", categoryId = 10, hitCount = 5))
        fakeDao.insertOrUpdate(MerchantRuleEntity(id = 2, merchantPattern = "natural ice cream", categoryId = 10, hitCount = 2))

        val engine = MerchantLearningEngine(fakeDao)

        // 1. Exact or substring match
        val matchedSwiggy = engine.findMatchingRule("Swiggy Instamart")
        assertNotNull("Should find rule for Swiggy Instamart", matchedSwiggy)
        assertEquals(10L, matchedSwiggy!!.categoryId)

        // 2. VPA match
        val matchedVpa = engine.findMatchingRule("natural_ice_cream@okhdfcbank")
        assertNotNull("Should find rule for VPA", matchedVpa)
        assertEquals(10L, matchedVpa!!.categoryId)

        // 3. Unknown merchant returns null
        val unknown = engine.findMatchingRule("Random Unknown Shop")
        assertNull("Unknown merchant must return null", unknown)
    }

    @Test
    fun testLearnRule() = runBlocking {
        val fakeDao = FakeMerchantRuleDao()
        val engine = MerchantLearningEngine(fakeDao)

        // Learn new rule for "Starbucks"
        val rule1 = engine.learnRule("Starbucks Coffee", categoryId = 20L, accountId = 2L)
        assertEquals("starbucks coffee", rule1.merchantPattern)
        assertEquals(20L, rule1.categoryId)
        assertEquals(1, fakeDao.getAllRules().size)

        // Reinforce same rule
        val rule2 = engine.learnRule("Starbucks Coffee", categoryId = 20L, accountId = 2L)
        assertEquals(2, rule2.hitCount)
        assertEquals(1, fakeDao.getAllRules().size)
    }

    @Test
    fun testLearnRuleWithNoteAndMarkIgnored() = runBlocking {
        val fakeDao = FakeMerchantRuleDao()
        val engine = MerchantLearningEngine(fakeDao)

        // Ignore merchant first
        engine.markIgnored("Zepto Fresh")
        val ignoredRule = fakeDao.getAllRules().first { it.merchantPattern == "zepto fresh" }
        assertTrue(ignoredRule.isIgnored)

        // Learning a rule for it clears isIgnored and stores defaultNote & subcategoryName
        val learned = engine.learnRule(
            merchant = "Zepto Fresh",
            categoryId = 15L,
            accountId = 3L,
            defaultNote = "Zepto",
            subcategoryName = "Groceries",
            lastAmount = 420.0
        )
        assertFalse(learned.isIgnored)
        assertEquals("Zepto", learned.defaultNote)
        assertEquals("Groceries", learned.subcategoryName)
        assertEquals(420.0, learned.lastAmount!!, 0.001)
    }

    @Test
    fun testShortMerchantDoesNotFalseMatchLongerRule() = runBlocking {
        val fakeDao = FakeMerchantRuleDao()
        fakeDao.insertOrUpdate(MerchantRuleEntity(id = 1, merchantPattern = "shriram finance", categoryId = 10, hitCount = 5))
        fakeDao.insertOrUpdate(MerchantRuleEntity(id = 2, merchantPattern = "steamboat cafe", categoryId = 12, hitCount = 4))
        val engine = MerchantLearningEngine(fakeDao)

        assertNull("Short 'ram' must not match 'shriram finance'", engine.findMatchingRule("Ram"))
        assertNull("Short 'tea' must not match 'steamboat cafe'", engine.findMatchingRule("Tea"))
    }
}

class FakeMerchantRuleDao : MerchantRuleDao {
    private val rules = mutableListOf<MerchantRuleEntity>()
    private var nextId = 1L

    override fun getAllRulesFlow(): Flow<List<MerchantRuleEntity>> = flowOf(rules.toList())

    override suspend fun getAllRules(): List<MerchantRuleEntity> = rules.toList()

    override suspend fun getRuleByPattern(pattern: String): MerchantRuleEntity? {
        return rules.firstOrNull { it.merchantPattern == pattern }
    }

    override suspend fun recordHit(id: Long, timestamp: Long) {
        val index = rules.indexOfFirst { it.id == id }
        if (index != -1) {
            val r = rules[index]
            rules[index] = r.copy(hitCount = r.hitCount + 1, lastLearnedTimestamp = timestamp)
        }
    }

    override suspend fun insertOrUpdate(rule: MerchantRuleEntity): Long {
        val index = rules.indexOfFirst { it.merchantPattern == rule.merchantPattern || (rule.id != 0L && it.id == rule.id) }
        val id = if (rule.id == 0L) nextId++ else rule.id
        val finalRule = rule.copy(id = id)
        if (index != -1) {
            rules[index] = finalRule
        } else {
            rules.add(finalRule)
        }
        return id
    }

    override suspend fun insertAll(rules: List<MerchantRuleEntity>) {
        rules.forEach { insertOrUpdate(it) }
    }

    override suspend fun update(rule: MerchantRuleEntity) {
        insertOrUpdate(rule)
    }

    override suspend fun delete(rule: MerchantRuleEntity) {
        rules.removeAll { it.id == rule.id }
    }

    override suspend fun deleteById(id: Long) {
        rules.removeAll { it.id == id }
    }

    override suspend fun renameSubcategoryInRules(parentCategoryId: Long, oldName: String, newName: String) {
        rules.replaceAll { r ->
            if (r.categoryId == parentCategoryId && r.subcategoryName == oldName) r.copy(subcategoryName = newName) else r
        }
    }

    override suspend fun clearSubcategoryInRules(parentCategoryId: Long, oldName: String) {
        rules.replaceAll { r ->
            if (r.categoryId == parentCategoryId && r.subcategoryName == oldName) r.copy(subcategoryName = null) else r
        }
    }

    override suspend fun reassignCategory(fromCategoryId: Long, toCategoryId: Long) {
        rules.replaceAll { r ->
            if (r.categoryId == fromCategoryId) r.copy(categoryId = toCategoryId, subcategoryName = null) else r
        }
    }

    override suspend fun deleteAll() {
        rules.clear()
    }
}
