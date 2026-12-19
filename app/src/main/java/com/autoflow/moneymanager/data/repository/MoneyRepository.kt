package com.autoflow.moneymanager.data.repository

import androidx.room.withTransaction
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.BudgetEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.MerchantRuleEntity
import com.autoflow.moneymanager.data.local.entity.NoteEntity
import com.autoflow.moneymanager.data.local.entity.TagEntity
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

data class ExpenseSplitSpec(
    val myAmount: Double,
    val othersAmount: Double,
    val othersCategoryId: Long,
    val othersSubcategoryName: String? = null,
    val othersNote: String = ""
)

class MoneyRepository(
    private val db: MoneyManagerDatabase,
    private val onDataChanged: () -> Unit = {}
) {

    private val accountDao = db.accountDao()
    private val categoryDao = db.categoryDao()
    private val transactionDao = db.transactionDao()
    private val ruleDao = db.merchantRuleDao()
    private val budgetDao = db.budgetDao()
    private val noteDao = db.noteDao()
    private val tagDao = db.tagDao()

    val allAccounts: Flow<List<AccountEntity>> = accountDao.getAllAccountsFlow()
    val allCategories: Flow<List<CategoryEntity>> = categoryDao.getAllCategoriesFlow()
    val allTransactions: Flow<List<TransactionWithDetails>> = transactionDao.getAllTransactionsFlow()
    val bookmarkedTransactions: Flow<List<TransactionWithDetails>> = transactionDao.getBookmarkedTransactionsFlow()
    val allRules: Flow<List<MerchantRuleEntity>> = ruleDao.getAllRulesFlow()
    val pendingTransactions: Flow<List<TransactionWithDetails>> = transactionDao.getPendingTransactionsFlow()
    val allBudgets: Flow<List<BudgetEntity>> = budgetDao.getAllBudgetsFlow()
    val allNotes: Flow<List<NoteEntity>> = noteDao.getAllNotesFlow()
    val allTags: Flow<List<TagEntity>> = tagDao.getAllTagsFlow()

    fun getTransactionsBetween(start: Long, end: Long): Flow<List<TransactionWithDetails>> =
        transactionDao.getTransactionsBetweenFlow(start, end)

    fun getCategoriesByType(type: TransactionType): Flow<List<CategoryEntity>> =
        categoryDao.getCategoriesByType(type)

    fun getTotalExpenseBetween(start: Long, end: Long): Flow<Double?> =
        transactionDao.getTotalExpenseBetween(start, end)

    fun getTotalIncomeBetween(start: Long, end: Long): Flow<Double?> =
        transactionDao.getTotalIncomeBetween(start, end)

    suspend fun getAccountById(id: Long): AccountEntity? = accountDao.getAccountById(id)
    suspend fun getDefaultAccount(): AccountEntity? = accountDao.getDefaultAccount()
    suspend fun findAccountBySuffix(suffix: String): AccountEntity? = accountDao.findAccountBySuffix(suffix)
    suspend fun findAccountByName(query: String): AccountEntity? = accountDao.findAccountByName(query)

    suspend fun getCategoryById(id: Long): CategoryEntity? = categoryDao.getCategoryById(id)
    suspend fun findCategoryByName(name: String): CategoryEntity? = categoryDao.findCategoryByName(name)
    suspend fun getAllCategoriesList(): List<CategoryEntity> = categoryDao.getAllCategories()
    suspend fun getAllAccountsList(): List<AccountEntity> = accountDao.getAllAccounts()

    suspend fun getAllRulesList(): List<MerchantRuleEntity> = ruleDao.getAllRules()
    suspend fun recordMerchantRuleHit(ruleId: Long) = ruleDao.recordHit(ruleId)
    suspend fun deleteRule(ruleId: Long) = ruleDao.deleteById(ruleId)
    suspend fun deleteRuleById(ruleId: Long) = ruleDao.deleteById(ruleId)
    suspend fun getRuleByPattern(pattern: String): MerchantRuleEntity? = ruleDao.getRuleByPattern(pattern)
    suspend fun getTransactionById(id: Long): TransactionWithDetails? = transactionDao.getTransactionById(id)
    suspend fun getPendingTransactionsCount(): Int = transactionDao.getPendingTransactionsCount()

    suspend fun getConfirmedTotalByTypeBetween(type: TransactionType, start: Long, end: Long): Double =
        transactionDao.getConfirmedTotalByTypeBetween(type, start, end)

    suspend fun getConfirmedCashTotalByTypeBetween(type: TransactionType, start: Long, end: Long): Double =
        transactionDao.getConfirmedCashTotalByTypeBetween(type, start, end)

    suspend fun getRecentConfirmedTransactions(limit: Int): List<TransactionWithDetails> =
        transactionDao.getRecentConfirmedTransactions(limit)

    suspend fun getRecentConfirmedCashTransactions(limit: Int): List<TransactionWithDetails> =
        transactionDao.getRecentConfirmedCashTransactions(limit)

    suspend fun isDuplicateAutoTransaction(
        amount: Double,
        type: TransactionType,
        timestamp: Long,
        merchant: String = "",
        rawSms: String? = null,
        windowMs: Long = 120_000L
    ): Boolean {
        val recent = transactionDao.findRecentAutoTransactions(
            type = type,
            minAmt = amount - 0.01,
            maxAmt = amount + 0.01,
            sinceMs = timestamp - windowMs,
            untilMs = timestamp + windowMs
        )
        if (recent.isEmpty()) return false
        val normMerchant = merchant.trim().lowercase()
        val normRaw = rawSms?.trim()
        return recent.any { tx ->
            val sameRaw = !normRaw.isNullOrBlank() && tx.smsRaw?.trim() == normRaw
            val txPayee = tx.payee.trim().lowercase()
            val sameMerchant = normMerchant.isNotBlank() && txPayee.isNotBlank() && txPayee == normMerchant
            val unknownBoth = normMerchant.isBlank() && txPayee.isBlank()
            sameRaw || sameMerchant || unknownBoth
        }
    }

    suspend fun getRepeatingTransactions(): List<TransactionEntity> = transactionDao.getRepeatingTransactions()

    suspend fun ensureSeededData() {
        MoneyManagerDatabase.populateInitialData(db)
    }

    suspend fun linkAccountSuffixIfEmpty(accountId: Long, suffix: String) {
        val clean = suffix.filter { it.isDigit() }
        if (clean.length < 3) return
        accountDao.linkSuffixIfEmpty(accountId, clean)
        onDataChanged()
    }

    suspend fun learnOrUpdateMerchantRule(
        merchantPattern: String,
        categoryId: Long,
        accountId: Long? = null,
        defaultNote: String = "",
        subcategoryName: String? = null,
        lastAmount: Double? = null
    ) = upsertMerchantRule(
        merchantPattern = merchantPattern,
        categoryId = categoryId,
        accountId = accountId,
        defaultNote = defaultNote,
        subcategoryName = subcategoryName,
        lastAmount = lastAmount,
        isIgnored = false
    )

    suspend fun markMerchantIgnored(merchantPattern: String, fallbackCategoryId: Long = 1L) {
        val pattern = merchantPattern.trim().lowercase()
        if (pattern.isBlank()) return
        val existing = ruleDao.getRuleByPattern(pattern)
        val safeCatId = existing?.categoryId ?: categoryDao.getAllCategories().firstOrNull()?.id ?: fallbackCategoryId
        if (existing != null) {
            ruleDao.update(
                existing.copy(
                    isIgnored = true,
                    lastLearnedTimestamp = System.currentTimeMillis()
                )
            )
        } else {
            ruleDao.insertOrUpdate(
                MerchantRuleEntity(
                    merchantPattern = pattern,
                    categoryId = safeCatId,
                    isIgnored = true,
                    hitCount = 1,
                    lastLearnedTimestamp = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun upsertMerchantRule(
        merchantPattern: String,
        categoryId: Long,
        accountId: Long? = null,
        defaultNote: String = "",
        subcategoryName: String? = null,
        lastAmount: Double? = null,
        isIgnored: Boolean = false
    ) {
        val pattern = merchantPattern.trim().lowercase()
        if (pattern.isBlank()) return
        val existing = ruleDao.getRuleByPattern(pattern)
        if (existing != null) {
            ruleDao.update(
                existing.copy(
                    categoryId = categoryId,
                    defaultAccountId = accountId ?: existing.defaultAccountId,
                    hitCount = existing.hitCount + 1,
                    lastLearnedTimestamp = System.currentTimeMillis(),
                    isIgnored = isIgnored,
                    defaultNote = defaultNote.ifBlank { existing.defaultNote },
                    subcategoryName = subcategoryName ?: existing.subcategoryName,
                    lastAmount = lastAmount ?: existing.lastAmount
                )
            )
        } else {
            ruleDao.insertOrUpdate(
                MerchantRuleEntity(
                    merchantPattern = pattern,
                    categoryId = categoryId,
                    defaultAccountId = accountId,
                    hitCount = 1,
                    lastLearnedTimestamp = System.currentTimeMillis(),
                    isIgnored = isIgnored,
                    defaultNote = defaultNote,
                    subcategoryName = subcategoryName,
                    lastAmount = lastAmount
                )
            )
        }
    }

    private suspend fun insertInstallments(transaction: TransactionEntity, installments: Int): Long {
        var firstId = 0L
        val perMonthAmount = Math.round((transaction.amount / installments) * 100.0) / 100.0
        val cal = Calendar.getInstance().apply { timeInMillis = transaction.timestamp }
        for (i in 0 until installments) {
            val itemAmount = if (i == installments - 1) {
                transaction.amount - perMonthAmount * (installments - 1)
            } else perMonthAmount
            val itemTs = (cal.clone() as Calendar).apply { add(Calendar.MONTH, i) }.timeInMillis
            val baseNote = if (transaction.note.isNotBlank()) transaction.note else "Installment"
            val entry = transaction.copy(
                id = 0,
                amount = itemAmount,
                timestamp = itemTs,
                repeatType = "NONE",
                note = "$baseNote (${i + 1}/$installments)"
            )
            val insertedId = transactionDao.insert(entry)
            if (i == 0) firstId = insertedId
            if (entry.isConfirmed) {
                applyBalanceImpact(entry, multiplier = 1.0)
            }
        }
        return firstId
    }

    suspend fun saveTransaction(transaction: TransactionEntity): Long {
        return db.withTransaction {
            val installments = if (transaction.type == TransactionType.EXPENSE && transaction.installmentMonths > 1) {
                transaction.installmentMonths
            } else 1

            val firstId = if (installments > 1 && transaction.id == 0L) {
                insertInstallments(transaction, installments)
            } else {
                val id = transactionDao.insert(transaction)
                if (transaction.isConfirmed) {
                    applyBalanceImpact(transaction, multiplier = 1.0)
                }
                id
            }

            persistNewTags(transaction.tags)
            firstId
        }.also { onDataChanged() }
    }

    /**
     * Atomically saves/updates an expense transaction split into two separate ledger entries:
     * one for the user's personal share ([myTx]) and one for what was spent on others/friends/family
     * ([othersTx]), keeping the bank account balance deduction equal to `myTx.amount + othersTx.amount`.
     */
    suspend fun saveSplitTransactions(
        oldTx: TransactionEntity?,
        myTx: TransactionEntity,
        othersTx: TransactionEntity
    ) {
        val saved = db.withTransaction {
            val existingId = oldTx?.id?.takeIf { it != 0L }
            val persistedMyTx = if (existingId != null) {
                val current = transactionDao.getTransactionById(existingId)?.transaction
                    ?: return@withTransaction false
                if (current.isConfirmed) {
                    applyBalanceImpact(current, multiplier = -1.0)
                }
                val updated = myTx.copy(id = current.id)
                transactionDao.update(updated)
                updated
            } else {
                val inserted = myTx.copy(id = 0L)
                val insertedId = transactionDao.insert(inserted)
                inserted.copy(id = insertedId)
            }
            if (persistedMyTx.isConfirmed) {
                applyBalanceImpact(persistedMyTx, multiplier = 1.0)
            }

            val othersToInsert = othersTx.copy(id = 0L)
            transactionDao.insert(othersToInsert)
            if (othersToInsert.isConfirmed) {
                applyBalanceImpact(othersToInsert, multiplier = 1.0)
            }

            persistNewTags(persistedMyTx.tags)
            true
        }
        if (saved) {
            onDataChanged()
        }
    }

    suspend fun updateTransaction(oldTx: TransactionEntity, newTx: TransactionEntity) {
        val updated = db.withTransaction {
            val current = newTx.id.takeIf { it != 0L }?.let {
                transactionDao.getTransactionById(it)?.transaction
            } ?: return@withTransaction false
            if (current.isConfirmed) {
                applyBalanceImpact(current, multiplier = -1.0)
            }
            val shouldSplitInstallments = current.installmentMonths <= 1 &&
                newTx.type == TransactionType.EXPENSE &&
                newTx.installmentMonths > 1
            if (shouldSplitInstallments) {
                transactionDao.deleteById(current.id)
                insertInstallments(newTx, newTx.installmentMonths)
            } else {
                transactionDao.update(newTx)
                if (newTx.isConfirmed) {
                    applyBalanceImpact(newTx, multiplier = 1.0)
                }
            }
            persistNewTags(newTx.tags)
            true
        }
        if (updated) {
            onDataChanged()
        }
    }

    suspend fun toggleBookmark(tx: TransactionEntity) {
        transactionDao.update(tx.copy(isBookmarked = !tx.isBookmarked))
        onDataChanged()
    }

    suspend fun deleteTransaction(transaction: TransactionEntity) {
        val deleted = db.withTransaction {
            val current = transactionDao.getTransactionById(transaction.id)?.transaction
                ?: return@withTransaction 0
            val count = transactionDao.deleteById(current.id)
            if (count > 0 && current.isConfirmed) {
                applyBalanceImpact(current, multiplier = -1.0)
            }
            count
        }
        if (deleted > 0) {
            onDataChanged()
        }
    }

    suspend fun deleteTransactionsByIds(ids: List<Long>) {
        if (ids.isEmpty()) return
        db.withTransaction {
            val allRaw = transactionDao.getAllTransactionsRaw().filter { it.id in ids }
            for (tx in allRaw) {
                if (tx.isConfirmed) {
                    applyBalanceImpact(tx, multiplier = -1.0)
                }
            }
            transactionDao.deleteByIds(ids)
        }
        onDataChanged()
    }

    private suspend fun applyBalanceImpact(tx: TransactionEntity, multiplier: Double) {
        when (tx.type) {
            TransactionType.EXPENSE -> {
                accountDao.updateBalance(tx.accountId, -tx.amount * multiplier)
            }
            TransactionType.INCOME -> {
                accountDao.updateBalance(tx.accountId, tx.amount * multiplier)
            }
            TransactionType.TRANSFER -> {
                accountDao.updateBalance(tx.accountId, -(tx.amount + tx.feeAmount) * multiplier)
                tx.toAccountId?.let { toId ->
                    accountDao.updateBalance(toId, tx.amount * multiplier)
                }
            }
        }
    }

    suspend fun confirmTransaction(transactionId: Long) {
        db.withTransaction {
            val details = transactionDao.getTransactionById(transactionId) ?: return@withTransaction
            if (!details.transaction.isConfirmed) {
                transactionDao.confirmTransaction(transactionId)
                applyBalanceImpact(details.transaction, multiplier = 1.0)
            }
        }
        onDataChanged()
    }

    suspend fun addAccount(account: AccountEntity): Long {
        return db.withTransaction {
            if (account.isDefault) accountDao.clearDefault()
            accountDao.insert(account)
        }.also { onDataChanged() }
    }

    suspend fun updateAccount(account: AccountEntity, recordDifferenceAsTransaction: Boolean = false) {
        db.withTransaction {
            val old = accountDao.getAccountById(account.id)
            if (account.isDefault) accountDao.clearDefault()

            val adjustedAccount = if (!recordDifferenceAsTransaction && old != null) {
                val diff = account.balance - old.balance
                if (kotlin.math.abs(diff) > 0.001) {
                    account.copy(initialAmount = Math.round((old.initialAmount + diff) * 100.0) / 100.0)
                } else {
                    account
                }
            } else {
                account
            }
            accountDao.update(adjustedAccount)

            if (recordDifferenceAsTransaction && old != null) {
                val diff = adjustedAccount.balance - old.balance
                if (kotlin.math.abs(diff) > 0.001) {
                    val txType = if (diff > 0) TransactionType.INCOME else TransactionType.EXPENSE
                    val otherCat = categoryDao.getAllCategories()
                        .firstOrNull { it.type == txType && it.parentId == null && it.name.equals("Other", ignoreCase = true) }
                        ?: categoryDao.getAllCategories().firstOrNull { it.type == txType && it.parentId == null }
                    if (otherCat != null) {
                        transactionDao.insert(
                            TransactionEntity(
                                type = txType,
                                amount = kotlin.math.abs(diff),
                                accountId = adjustedAccount.id,
                                categoryId = otherCat.id,
                                note = "Modified Bal.",
                                timestamp = System.currentTimeMillis(),
                                currencySymbol = adjustedAccount.currency
                            )
                        )
                    }
                }
            }
        }
        onDataChanged()
    }

    /**
     * Recomputes every account's stored balance from `initialAmount + confirmed transactions`.
     * Returns the number of accounts whose stored balance changed.
     */
    suspend fun recalculateAllAccountBalances(): Int {
        val updatedCount = db.withTransaction {
            val allAccounts = accountDao.getAllAccounts()
            val allConfirmed = transactionDao.getAllTransactionsRaw().filter { it.isConfirmed }
            var changed = 0
            for (acc in allAccounts) {
                val expected = computeExpectedBalance(acc, allConfirmed)
                if (kotlin.math.abs(acc.balance - expected) > 0.009) {
                    accountDao.setBalance(acc.id, expected)
                    changed++
                }
            }
            changed
        }
        if (updatedCount > 0) {
            onDataChanged()
        }
        return updatedCount
    }

    companion object {
        fun computeExpectedBalance(
            account: AccountEntity,
            transactions: List<TransactionEntity>
        ): Double {
            var total = account.initialAmount
            for (tx in transactions) {
                if (!tx.isConfirmed) continue
                when (tx.type) {
                    TransactionType.INCOME -> if (tx.accountId == account.id) total += tx.amount
                    TransactionType.EXPENSE -> if (tx.accountId == account.id) total -= tx.amount
                    TransactionType.TRANSFER -> {
                        if (tx.accountId == account.id) total -= (tx.amount + tx.feeAmount)
                        if (tx.toAccountId == account.id) total += tx.amount
                    }
                }
            }
            return Math.round(total * 100.0) / 100.0
        }
    }

    suspend fun deleteAccount(account: AccountEntity) {
        db.withTransaction {
            val related = transactionDao.getTransactionsForAccount(account.id)
            for (tx in related) {
                if (tx.type != TransactionType.TRANSFER) continue
                if (tx.accountId == account.id && tx.toAccountId != null && tx.toAccountId != account.id) {
                    // Outgoing transfer will be cascade-deleted; undo destination credit only if confirmed
                    if (tx.isConfirmed) {
                        accountDao.updateBalance(tx.toAccountId, -tx.amount)
                    } else {
                        transactionDao.delete(tx)
                    }
                } else if (tx.toAccountId == account.id && tx.accountId != account.id) {
                    // Incoming transfer won't cascade-delete; undo source debit+fee only if confirmed, and remove row
                    if (tx.isConfirmed) {
                        accountDao.updateBalance(tx.accountId, tx.amount + tx.feeAmount)
                    }
                    transactionDao.delete(tx)
                }
            }
            accountDao.delete(account)
        }
        onDataChanged()
    }

    suspend fun addCategory(category: CategoryEntity): Long = categoryDao.insert(category)

    suspend fun updateCategory(category: CategoryEntity) {
        db.withTransaction {
            val old = categoryDao.getCategoryById(category.id)
            categoryDao.update(category)
            if (old != null && old.parentId != null && old.name != category.name) {
                transactionDao.renameSubcategoryInTransactions(old.parentId, old.name, category.name)
                ruleDao.renameSubcategoryInRules(old.parentId, old.name, category.name)
            }
        }
        onDataChanged()
    }

    suspend fun reorderCategories(reordered: List<CategoryEntity>) {
        if (reordered.isEmpty()) return
        db.withTransaction {
            categoryDao.updateAll(reordered)
        }
    }

    suspend fun deleteCategory(category: CategoryEntity) {
        db.withTransaction {
            if (category.parentId == null) {
                val allOfType = categoryDao.getAllCategories().filter { it.type == category.type && it.parentId == null && it.id != category.id }
                val fallback = allOfType.firstOrNull { it.name.equals("Other", ignoreCase = true) } ?: allOfType.firstOrNull()
                if (fallback == null) {
                    // Never delete the very last main category of a type so transactions keep a valid foreign key
                    return@withTransaction
                }
                transactionDao.reassignCategory(category.id, fallback.id)
                ruleDao.reassignCategory(category.id, fallback.id)
                budgetDao.deleteByCategoryId(category.id)
                categoryDao.deleteSubcategories(category.id)
            } else {
                transactionDao.clearSubcategoryInTransactions(category.parentId, category.name)
                ruleDao.clearSubcategoryInRules(category.parentId, category.name)
            }
            categoryDao.delete(category)
        }
        onDataChanged()
    }

    suspend fun upsertBudget(budget: BudgetEntity): Long = budgetDao.upsert(budget)

    suspend fun deleteBudget(id: Long) = budgetDao.deleteById(id)

    suspend fun upsertNote(note: NoteEntity): Long = noteDao.upsert(note)

    suspend fun deleteNote(id: Long) = noteDao.deleteById(id)

    private suspend fun persistNewTags(rawTags: String) {
        if (rawTags.isBlank()) return
        val existingNames = tagDao.getAllTags().map { it.name.lowercase() }.toMutableSet()
        rawTags.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { tagName ->
            if (existingNames.add(tagName.lowercase())) {
                tagDao.insert(TagEntity(name = tagName))
            }
        }
    }

    suspend fun insertTag(name: String): Long {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return -1L
        val existing = tagDao.getAllTags().firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
        if (existing != null) return existing.id
        return tagDao.insert(TagEntity(name = trimmed))
    }

    suspend fun deleteTag(id: Long) = tagDao.deleteById(id)

    /**
     * Wipes all transactions, notes, budgets, tags, merchant rules, and custom accounts,
     * then re-seeds clean 0.00 starter accounts & categories.
     */
    suspend fun resetAllData() {
        db.withTransaction {
            transactionDao.deleteAll()
            budgetDao.deleteAll()
            noteDao.deleteAll()
            tagDao.deleteAll()
            ruleDao.deleteAll()
            accountDao.deleteAll()
            categoryDao.deleteAll()
            MoneyManagerDatabase.populateInitialData(db)
        }
        onDataChanged()
    }
}
