package com.autoflow.moneymanager.engine

import android.content.Context
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.repository.MoneyRepository
import kotlinx.coroutines.Dispatchers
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

    fun clearState(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    suspend fun processDueRepeats(context: Context, nowMs: Long = System.currentTimeMillis()) = withContext(Dispatchers.IO) {
        val app = context.applicationContext as? MoneyManagerApp
        val repo = app?.repository ?: MoneyRepository(MoneyManagerDatabase.getDatabase(context.applicationContext))
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val templates = repo.getRepeatingTransactions()
        if (templates.isEmpty()) return@withContext

        for (template in templates) {
            val field = when (template.repeatType.uppercase()) {
                "DAILY" -> Calendar.DAY_OF_YEAR
                "WEEKLY" -> Calendar.WEEK_OF_YEAR
                "MONTHLY" -> Calendar.MONTH
                "YEARLY" -> Calendar.YEAR
                else -> continue
            }

            val key = "$KEY_PREFIX${template.id}"
            val lastProcessed = prefs.getLong(key, template.timestamp)
            val baseCal = Calendar.getInstance().apply { timeInMillis = template.timestamp }

            var latestGenerated = lastProcessed
            var generatedCount = 0

            for (step in 1..MAX_OCCURRENCES_PER_PASS * 2) {
                val occCal = (baseCal.clone() as Calendar).apply { add(field, step) }
                val occMs = occCal.timeInMillis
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
                latestGenerated = occMs
                generatedCount++
                if (generatedCount >= MAX_OCCURRENCES_PER_PASS) break
            }

            if (latestGenerated > lastProcessed) {
                prefs.edit().putLong(key, latestGenerated).apply()
            }
        }
    }
}
