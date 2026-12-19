package com.autoflow.moneymanager.engine

import android.content.Context
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.local.dao.CategoryDao
import com.autoflow.moneymanager.data.local.dao.MerchantRuleDao
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.MerchantRuleEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.repository.MoneyRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Intelligent Merchant Learning and Rule Matching Engine.
 *
 * Saves and remembers merchant categorization rules whenever a user categorizes a transaction,
 * ensuring subsequent spends at the same merchant or UPI handle are automatically categorized.
 */
class MerchantLearningEngine(
    private val repository: MoneyRepository? = null,
    private val ruleDao: MerchantRuleDao? = null,
    private val categoryDao: CategoryDao? = null
) {

    constructor(repository: MoneyRepository) : this(repository, null, null)

    constructor(ruleDao: MerchantRuleDao, categoryDao: CategoryDao? = null) : this(null, ruleDao, categoryDao)

    /**
     * Common keyword-to-category heuristic fallback map for Indian & global merchants.
     * Used as an auxiliary prediction when an exact user-learned rule doesn't exist yet.
     */
    private val HEURISTIC_KEYWORDS = mapOf(
        listOf("swiggy", "zomato", "mcdonald", "burger", "starbucks", "cafe", "coffee", "pizza", "domino", "kfc", "restaurant", "dhaba", "bar", "pub", "baker", "baskin") to "Food",
        listOf("blinkit", "zepto", "instamart", "dmart", "bigbasket", "grofers", "supermarket", "grocery", "spencer", "nature basket") to "Household",
        listOf("uber", "ola", "metro", "irctc", "railway", "rapido", "petrol", "diesel", "fuel", "hpcl", "bpcl", "iocl", "shell", "fastag", "toll") to "Transport",
        listOf("amazon", "flipkart", "myntra", "ajio", "zara", "h&m", "nykaa", "tata cliq", "meesho", "decathlon", "croma", "reliance digital", "ikea") to "Other",
        listOf("netflix", "spotify", "prime", "hotstar", "bookmyshow", "pvr", "inox", "youtube", "cinema", "theatre", "movie", "apple music") to "Culture",
        listOf("bescom", "airtel", "jio", "vi", "vodafone", "tatasky", "electricity", "broadband", "wifi", "cylinder", "gas", "water", "recharge", "billdesk") to "Household",
        listOf("apollo", "1mg", "pharmeasy", "medplus", "practo", "hospital", "clinic", "pharmacy", "diagnostic", "doctor", "dentist") to "Health",
        listOf("nobroker", "rent", "society", "maintenance", "landlord") to "Household",
        listOf("salary", "payroll", "dividend", "interest", "cashback", "refund", "stipend") to "Salary"
    )

    /**
     * Looks up an existing learned rule for the given merchant name or UPI VPA.
     *
     * @param merchant The raw or sanitized merchant name (e.g. "Natural Ice Cream", "swiggy", "baskin_robbins@okhdfcbank").
     * @return [MerchantRuleEntity] if a match exists in the database, null otherwise.
     */
    suspend fun findMatchingRule(merchant: String, recordHit: Boolean = true): MerchantRuleEntity? = withContext(Dispatchers.IO) {
        val normalized = normalizeMerchant(merchant)
        if (normalized.isBlank()) return@withContext null

        val rules = repository?.getAllRulesList() ?: ruleDao?.getAllRules() ?: emptyList()

        // 1. Exact match on normalized pattern
        var match = rules.firstOrNull { it.merchantPattern.equals(normalized, ignoreCase = true) }

        // 2. Word-boundary substring match (preferring longest pattern to avoid false hits from short names)
        fun matchesWithBoundaries(candidate: String, pattern: String): Boolean {
            if (pattern.length < 3) return false
            val forward = Regex("\\b${Regex.escape(pattern)}\\b").containsMatchIn(candidate)
            val reverse = candidate.length >= 4 && Regex("\\b${Regex.escape(candidate)}\\b").containsMatchIn(pattern)
            return forward || reverse
        }

        if (match == null) {
            match = rules
                .filter { matchesWithBoundaries(normalized, it.merchantPattern.lowercase()) }
                .maxByOrNull { it.merchantPattern.length }
        }

        // 3. VPA handle prefix match (e.g. "baskin_robbins@okhdfcbank" -> "baskin robbins")
        if (match == null && merchant.contains("@")) {
            val handlePrefix = normalizeMerchant(merchant.substringBefore("@"))
            match = rules
                .filter { matchesWithBoundaries(handlePrefix, it.merchantPattern.lowercase()) }
                .maxByOrNull { it.merchantPattern.length }
        }

        // Increment hit count if matched
        if (match != null && recordHit) {
            if (repository != null) {
                repository.recordMerchantRuleHit(match.id)
            } else {
                ruleDao?.recordHit(match.id)
            }
        }

        match
    }

    /**
     * Saves and remembers a categorization rule for a merchant.
     * Subsequent transactions at this merchant will be auto-categorized with this rule.
     *
     * @param merchant The merchant name or UPI handle.
     * @param categoryId The category ID chosen by the user.
     * @param accountId Optional preferred account ID for this merchant.
     * @return The created or updated [MerchantRuleEntity].
     */
    suspend fun learnRule(
        merchant: String,
        categoryId: Long,
        accountId: Long? = null,
        defaultNote: String = "",
        subcategoryName: String? = null,
        lastAmount: Double? = null,
        clearNote: Boolean = false,
        clearSubcategory: Boolean = false,
        transactionType: TransactionType? = null,
        categoryTypeById: ((Long) -> TransactionType?)? = null,
        incrementHit: Boolean = true
    ): MerchantRuleEntity = withContext(Dispatchers.IO) {
        val pattern = normalizeMerchant(merchant)
        val existing = repository?.getRuleByPattern(pattern) ?: ruleDao?.getRuleByPattern(pattern)

        if (existing != null) {
            if (transactionType != null && categoryTypeById != null) {
                val existingType = categoryTypeById(existing.categoryId)
                if (existingType != null && existingType != transactionType) {
                    return@withContext existing
                }
            }
            val resolvedNote = if (clearNote) {
                defaultNote
            } else {
                defaultNote.ifBlank { existing.defaultNote }
            }
            val resolvedSubcategory = if (clearSubcategory) {
                subcategoryName
            } else {
                subcategoryName ?: existing.subcategoryName
            }
            val updated = existing.copy(
                categoryId = categoryId,
                defaultAccountId = accountId ?: existing.defaultAccountId,
                hitCount = if (incrementHit) existing.hitCount + 1 else existing.hitCount,
                lastLearnedTimestamp = System.currentTimeMillis(),
                isIgnored = false,
                defaultNote = resolvedNote,
                subcategoryName = resolvedSubcategory,
                lastAmount = lastAmount ?: existing.lastAmount
            )
            if ((clearNote || clearSubcategory || !incrementHit) && ruleDao != null) {
                ruleDao.update(updated)
            } else if (repository != null) {
                repository.learnOrUpdateMerchantRule(
                    merchantPattern = pattern,
                    categoryId = categoryId,
                    accountId = updated.defaultAccountId,
                    defaultNote = defaultNote,
                    subcategoryName = subcategoryName,
                    lastAmount = lastAmount
                )
            } else {
                ruleDao?.update(updated)
            }
            updated
        } else {
            val newRule = MerchantRuleEntity(
                merchantPattern = pattern,
                categoryId = categoryId,
                defaultAccountId = accountId,
                hitCount = 1,
                lastLearnedTimestamp = System.currentTimeMillis(),
                isIgnored = false,
                defaultNote = defaultNote,
                subcategoryName = subcategoryName,
                lastAmount = lastAmount
            )
            if (repository != null) {
                repository.learnOrUpdateMerchantRule(
                    merchantPattern = pattern,
                    categoryId = categoryId,
                    accountId = accountId,
                    defaultNote = defaultNote,
                    subcategoryName = subcategoryName,
                    lastAmount = lastAmount
                )
            } else {
                ruleDao?.insertOrUpdate(newRule)
            }
            newRule
        }
    }

    suspend fun markIgnored(merchant: String) = withContext(Dispatchers.IO) {
        val pattern = normalizeMerchant(merchant)
        if (pattern.isBlank()) return@withContext
        if (repository != null) {
            repository.markMerchantIgnored(pattern)
        } else {
            val existing = ruleDao?.getRuleByPattern(pattern)
            if (existing != null) {
                ruleDao.update(existing.copy(isIgnored = true, lastLearnedTimestamp = System.currentTimeMillis()))
            } else {
                ruleDao?.insertOrUpdate(
                    MerchantRuleEntity(
                        merchantPattern = pattern,
                        categoryId = 1L,
                        isIgnored = true,
                        hitCount = 1,
                        lastLearnedTimestamp = System.currentTimeMillis()
                    )
                )
            }
        }
    }

    /**
     * Predicts a category using heuristic keywords if no database rule was found.
     * Useful for smart pre-selection in UI or fallback displays.
     */
    suspend fun predictHeuristicCategory(merchant: String, type: TransactionType): CategoryEntity? = withContext(Dispatchers.IO) {
        val norm = normalizeMerchant(merchant)
        val allCategories = repository?.getAllCategoriesList() ?: categoryDao?.getAllCategories() ?: emptyList()
        val typedCategories = allCategories.filter { it.type == type }

        suspend fun resolveCategoryByType(categoryName: String): CategoryEntity? {
            if (allCategories.isNotEmpty()) {
                return typedCategories.firstOrNull { it.name.equals(categoryName, ignoreCase = true) }
                    ?: typedCategories.firstOrNull { it.name.contains(categoryName, ignoreCase = true) }
            }
            return (repository?.findCategoryByName(categoryName) ?: categoryDao?.findCategoryByName(categoryName))
                ?.takeIf { it.type == type }
        }

        for ((keywords, categoryName) in HEURISTIC_KEYWORDS) {
            if (keywords.any { kw -> Regex("\\b${Regex.escape(kw)}\\b").containsMatchIn(norm) }) {
                val cat = resolveCategoryByType(categoryName)
                if (cat != null) return@withContext cat
            }
        }

        resolveCategoryByType("Other") ?: typedCategories.firstOrNull()
    }

    /**
     * Normalizes a merchant string into a canonical keyword pattern:
     * - Strips UPI VPA domains (e.g. "@okhdfcbank", "@okaxis", "@paytm")
     * - Strips billing/pos prefixes ("BIL*", "POS ", "UPI/", "VPA ", "IN*")
     * - Strips corporate suffixes ("pvt ltd", "limited", "ltd", "india")
     * - Converts to lowercase and removes symbols
     */
    fun normalizeMerchant(merchant: String): String {
        var clean = merchant.trim().lowercase()

        // Remove UPI VPA domain suffix
        if (clean.contains("@")) {
            clean = clean.substringBefore("@")
        }

        // Remove prefixes
        clean = clean.replace(Regex("^(bil\\*|vpa\\s+|upi\\/|pos\\s+|in\\*\\s*)", RegexOption.IGNORE_CASE), "")

        // Remove trailing noise
        clean = clean.replace(
            Regex(
                "\\b(?:pvt\\s*ltd|ltd|limited|inc|llp|india|store|online|pay)\\b\\.?$|\\b(?:ref\\s*no|upi\\s*ref|ref|ending|via\\s*upi)\\b.*$",
                RegexOption.IGNORE_CASE
            ),
            ""
        )

        // Replace special characters with spaces
        clean = clean.replace(Regex("[^a-z0-9]"), " ").trim()
        clean = clean.replace(Regex("\\s+"), " ")

        return clean.ifBlank { merchant.trim().lowercase() }
    }

    /**
     * Retrieves all learned rules in order of hit count.
     */
    suspend fun getAllRules(): List<MerchantRuleEntity> = withContext(Dispatchers.IO) {
        repository?.getAllRulesList() ?: ruleDao?.getAllRules() ?: emptyList()
    }

    /**
     * Deletes a merchant rule by ID.
     */
    suspend fun deleteRule(ruleId: Long) = withContext(Dispatchers.IO) {
        if (repository != null) {
            repository.deleteRuleById(ruleId)
        } else {
            ruleDao?.deleteById(ruleId)
        }
    }

    companion object {
        @Volatile
        private var INSTANCE: MerchantLearningEngine? = null

        fun getInstance(context: Context): MerchantLearningEngine {
            return INSTANCE ?: synchronized(this) {
                val app = context.applicationContext as? MoneyManagerApp
                val db = MoneyManagerDatabase.getDatabase(context.applicationContext)
                val repo = app?.repository ?: MoneyRepository(db)
                val engine = MerchantLearningEngine(
                    repository = repo,
                    ruleDao = db.merchantRuleDao(),
                    categoryDao = db.categoryDao()
                )
                INSTANCE = engine
                engine
            }
        }
    }
}
