package com.autoflow.moneymanager.engine

import android.content.Context
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.repository.MoneyRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Calendar

/**
 * Generates due occurrences for repeating transactions (DAILY, WEEKLY, MONTHLY, YEARLY).
 * Tracks the last generated occurrence timestamp per source transaction ID in SharedPreferences
 * so it stays idempotent across app launches and daily checks without a DB migration.
 */
object RepeatTransactionProcessor {

    private const val PREFS_NAME = "money_manager_repeat_state"
    private const val KEY_PREFIX = "last_repeat_ts_"
    private const val MAX_OCCURRENCES_PER_PASS = 60
    private val processMutex = Mutex()

    /**
     * Runs [block] exclusively with respect to [processDueRepeats], e.g. across DB reset/restore
     * and repeat-state preference updates.
     */
    suspend fun <T> withLock(block: suspend () -> T): T = processMutex.withLock { block() }

    fun clearState(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    /**
     * Records each repeating template's latest due timestamp <= [nowMs] so restoring a backup
     * does not re-generate historical occurrences on top of restored balances.
     */
    fun seedStateAfterRestore(
        context: Context,
        templates: List<TransactionEntity>,
        nowMs: Long = System.currentTimeMillis()
    ) {
        if (templates.isEmpty()) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
        var wroteAny = false

        for (template in templates) {
            if (template.id == 0L || !template.isConfirmed) continue
            val field = repeatFieldFor(template.repeatType) ?: continue
            var latestDue = template.timestamp
            if (template.timestamp <= nowMs) {
                val baseCal = Calendar.getInstance().apply { timeInMillis = template.timestamp }
                var step = 1
                while (true) {
                    val occMs = (baseCal.clone() as Calendar).apply { add(field, step) }.timeInMillis
                    if (occMs > nowMs) break
                    latestDue = occMs
                    step++
                }
            }
            editor.putLong("$KEY_PREFIX${template.id}", latestDue)
            wroteAny = true
        }
        if (wroteAny) {
            editor.apply()
        }
    }

    suspend fun processDueRepeats(context: Context, nowMs: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        processMutex.withLock {
            val app = context.applicationContext as? MoneyManagerApp
            val repo = app?.repository ?: MoneyRepository(MoneyManagerDatabase.getDatabase(context.applicationContext))
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val templates = repo.getRepeatingTransactions()
            if (templates.isEmpty()) return@withLock

            for (template in templates) {
                try {
                    val field = repeatFieldFor(template.repeatType) ?: continue

                    val key = "$KEY_PREFIX${template.id}"
                    val lastProcessed = prefs.getLong(key, template.timestamp)
                    val baseCal = Calendar.getInstance().apply { timeInMillis = template.timestamp }

                    var generatedCount = 0
                    var step = 1

                    while (true) {
                        val occCal = (baseCal.clone() as Calendar).apply { add(field, step) }
                        val occMs = occCal.timeInMillis
                        step++
                        if (occMs > nowMs) break
                        if (occMs <= lastProcessed) continue

                        repo.saveTransaction(
                            template.copy(
                                id = 0L,
                                timestamp = occMs,
                                repeatType = "NONE",
                                installmentMonths = 1,
                                smsRaw = null,
                                smsSender = null,
                                isAutoDetected = false,
                                isConfirmed = true,
                                isBookmarked = false
                            )
                        )
                        // Checkpoint immediately after each persisted occurrence to prevent duplicates on partial failure
                        prefs.edit().putLong(key, occMs).commit()
                        generatedCount++
                        if (generatedCount >= MAX_OCCURRENCES_PER_PASS) break
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (_: Exception) {
                    // Isolate template failures so remaining templates continue processing
                }
            }
        }
    }

    private fun repeatFieldFor(repeatType: String): Int? = when (repeatType.uppercase()) {
        "DAILY" -> Calendar.DAY_OF_YEAR
        "WEEKLY" -> Calendar.WEEK_OF_YEAR
        "MONTHLY" -> Calendar.MONTH
        "YEARLY" -> Calendar.YEAR
        else -> null
    }
}
