package com.autoflow.moneymanager.engine.memory

import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.repository.MoneyRepository

data class PredictionResult(
    val category: CategoryEntity,
    val account: AccountEntity,
    val confidence: Float,
    val matchedRuleId: Long? = null,
    val isAutoLearned: Boolean = false
)

class MerchantMemoryEngine(private val repository: MoneyRepository) {

    private val KEYWORD_CATEGORY_MAP = mapOf(
        // Food & Dining
        listOf("swiggy", "zomato", "mcdonald", "burger", "starbucks", "cafe", "coffee", "pizza", "domino", "kfc", "restaurant", "dhaba", "bar", "pub", "baker") to "Food & Dining",
        // Groceries
        listOf("blinkit", "zepto", "instamart", "dmart", "bigbasket", "grofers", "supermarket", "grocery", "spencer", "nature basket") to "Groceries",
        // Transportation
        listOf("uber", "ola", "metro", "irctc", "railway", "rapido", "petrol", "diesel", "fuel", "hpcl", "bpcl", "iocl", "shell", "fastag", "toll") to "Transportation",
        // Shopping
        listOf("amazon", "flipkart", "myntra", "ajio", "zara", "h&m", "nykaa", "tata cliq", "meesho", "decathlon", "croma", "reliance digital", "ikea") to "Shopping",
        // Bills & Utilities
        listOf("bescom", "airtel", "jio", "vi", "vodafone", "tatasky", "electricity", "broadband", "wifi", "cylinder", "gas", "water", "recharge", "billdesk") to "Bills & Utilities",
        // Entertainment
        listOf("netflix", "spotify", "prime", "hotstar", "bookmyshow", "pvr", "inox", "youtube", "cinema", "theatre", "movie", "apple music") to "Entertainment",
        // Health & Medical
        listOf("apollo", "1mg", "pharmeasy", "medplus", "practo", "hospital", "clinic", "pharmacy", "diagnostic", "dr ", "doctor", "dentist") to "Health & Medical",
        // Housing & Rent
        listOf("nobroker", "rent", "society", "maintenance", "landlord") to "Housing & Rent",
        // Income / Salary
        listOf("salary", "payroll", "dividend", "interest", "cashback", "refund", "stipend") to "Salary"
    )

    /**
     * Resolves the best category and account for the given merchant and account suffix.
     */
    suspend fun resolve(
        merchant: String,
        type: TransactionType,
        accountSuffix: String? = null
    ): PredictionResult {
        val merchantNorm = merchant.trim().lowercase()

        // 1. Account resolution: match by suffix first, then fallback to default
        val matchedAccount = if (!accountSuffix.isNullOrBlank()) {
            repository.findAccountBySuffix(accountSuffix)
        } else null
        val account = matchedAccount ?: repository.getDefaultAccount() ?: AccountEntity(
            name = "Default Account",
            type = com.autoflow.moneymanager.data.local.entity.AccountType.BANK,
            balance = 0.0
        )

        // 2. Exact or substring match in learned MerchantRules
        val learnedRules = repository.getAllRulesList()
        for (rule in learnedRules) {
            if (merchantNorm.contains(rule.merchantPattern) || rule.merchantPattern.contains(merchantNorm)) {
                val category = repository.getCategoryById(rule.categoryId)
                if (category != null) {
                    repository.recordMerchantRuleHit(rule.id)
                    val ruleAccount = rule.defaultAccountId?.let { repository.getAccountById(it) } ?: account
                    return PredictionResult(
                        category = category,
                        account = ruleAccount,
                        confidence = 0.95f,
                        matchedRuleId = rule.id,
                        isAutoLearned = true
                    )
                }
            }
        }

        // 3. Fallback to keyword heuristics
        for ((keywords, categoryName) in KEYWORD_CATEGORY_MAP) {
            if (keywords.any { merchantNorm.contains(it) }) {
                val cat = repository.findCategoryByName(categoryName)
                if (cat != null) {
                    return PredictionResult(
                        category = cat,
                        account = account,
                        confidence = 0.80f,
                        isAutoLearned = false
                    )
                }
            }
        }

        // 4. Default fallback category based on transaction type
        val fallbackName = if (type == TransactionType.INCOME) "Other Income" else "Other Expense"
        val fallbackCat = repository.findCategoryByName(fallbackName)
            ?: CategoryEntity(name = fallbackName, icon = "💳", type = type)

        return PredictionResult(
            category = fallbackCat,
            account = account,
            confidence = 0.50f,
            isAutoLearned = false
        )
    }

    /**
     * Learns or reinforces a merchant rule when confirmed or edited by the user.
     */
    suspend fun learn(merchant: String, categoryId: Long, accountId: Long?) {
        repository.learnOrUpdateMerchantRule(merchant, categoryId, accountId)
    }
}
