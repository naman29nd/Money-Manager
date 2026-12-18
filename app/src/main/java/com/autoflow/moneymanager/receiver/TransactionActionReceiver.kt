package com.autoflow.moneymanager.receiver

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.engine.notification.NotificationEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TransactionActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationId = intent.getIntExtra(NotificationEngine.EXTRA_NOTIFICATION_ID, -1)

        if (notificationId != -1) {
            notificationManager.cancel(notificationId)
        }

        when (intent.action) {
            NotificationEngine.ACTION_CONFIRM -> {
                val amount = intent.getDoubleExtra(NotificationEngine.EXTRA_AMOUNT, 0.0)
                val typeStr = intent.getStringExtra(NotificationEngine.EXTRA_TYPE) ?: TransactionType.EXPENSE.name
                val type = runCatching { TransactionType.valueOf(typeStr) }.getOrDefault(TransactionType.EXPENSE)
                val accountId = intent.getLongExtra(NotificationEngine.EXTRA_ACCOUNT_ID, 1L)
                val categoryId = intent.getLongExtra(NotificationEngine.EXTRA_CATEGORY_ID, 1L)
                val payee = intent.getStringExtra(NotificationEngine.EXTRA_PAYEE) ?: "Merchant"
                val note = intent.getStringExtra(NotificationEngine.EXTRA_NOTE) ?: "Auto-detected via SMS"
                val rawSms = intent.getStringExtra(NotificationEngine.EXTRA_RAW_SMS)
                val timestamp = intent.getLongExtra(NotificationEngine.EXTRA_TIMESTAMP, System.currentTimeMillis())

                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as MoneyManagerApp
                        val repository = app.repository
                        val currencySymbol = app.settingsManager.settings.value.currencySymbol

                        val transaction = TransactionEntity(
                            type = type,
                            amount = amount,
                            accountId = accountId,
                            categoryId = categoryId,
                            payee = payee,
                            note = note,
                            timestamp = timestamp,
                            smsRaw = rawSms,
                            isAutoDetected = true,
                            isConfirmed = true,
                            currencySymbol = currencySymbol
                        )
                        repository.saveTransaction(transaction)
                        if (type != TransactionType.TRANSFER) {
                            app.merchantLearningEngine.learnRule(
                                merchant = payee,
                                categoryId = categoryId,
                                accountId = accountId,
                                lastAmount = amount
                            )
                        }

                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(
                                context,
                                "Saved: $currencySymbol$amount at $payee",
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
            NotificationEngine.ACTION_DISMISS -> {
                // Handled
            }
        }
    }
}
