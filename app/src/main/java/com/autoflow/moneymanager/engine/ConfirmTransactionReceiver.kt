package com.autoflow.moneymanager.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.repository.MoneyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Background BroadcastReceiver for the [✓ Yes] notification action button.
 * Saves the transaction to Room DB in the background without launching the UI,
 * updates account balances, learns the merchant rule, and dismisses the notification.
 */
class ConfirmTransactionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(NotificationHelper.EXTRA_NOTIFICATION_ID, -1)
        NotificationHelper.dismissNotification(context, notificationId)

        when (intent.action) {
            NotificationHelper.ACTION_CONFIRM_TRANSACTION -> {
                val amount = intent.getDoubleExtra(NotificationHelper.EXTRA_AMOUNT, 0.0)
                val typeStr = intent.getStringExtra(NotificationHelper.EXTRA_TYPE) ?: TransactionType.EXPENSE.name
                val type = try {
                    TransactionType.valueOf(typeStr)
                } catch (_: Exception) {
                    TransactionType.EXPENSE
                }
                val merchant = intent.getStringExtra(NotificationHelper.EXTRA_MERCHANT)
                    ?: intent.getStringExtra(NotificationHelper.EXTRA_PAYEE)
                    ?: "Merchant"
                val accountId = intent.getLongExtra(NotificationHelper.EXTRA_ACCOUNT_ID, 1L)
                val categoryId = intent.getLongExtra(NotificationHelper.EXTRA_CATEGORY_ID, 1L)
                val note = intent.getStringExtra(NotificationHelper.EXTRA_NOTE) ?: "Auto-detected via SMS"
                val rawSms = intent.getStringExtra(NotificationHelper.EXTRA_RAW_SMS)
                val timestamp = intent.getLongExtra(NotificationHelper.EXTRA_TIMESTAMP, System.currentTimeMillis())

                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as? MoneyManagerApp
                        val repo = app?.repository ?: run {
                            val db = MoneyManagerDatabase.getDatabase(context.applicationContext)
                            MoneyRepository(db)
                        }

                        // 1. Save transaction into Room DB as confirmed
                        val transaction = TransactionEntity(
                            type = type,
                            amount = amount,
                            accountId = accountId,
                            categoryId = categoryId,
                            payee = merchant,
                            note = note,
                            timestamp = timestamp,
                            smsRaw = rawSms,
                            isAutoDetected = true,
                            isConfirmed = true
                        )
                        repo.saveTransaction(transaction)

                        // 2. Reinforce / learn merchant rule for auto-categorization
                        val learningEngine = MerchantLearningEngine.getInstance(context)
                        learningEngine.learnRule(merchant, categoryId, accountId)

                        // 3. User feedback toast on main thread
                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(
                                context,
                                "✓ Saved ₹$amount at $merchant",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            NotificationHelper.ACTION_DISMISS_NOTIFICATION -> {
                // Dismissed above
            }
        }
    }
}
