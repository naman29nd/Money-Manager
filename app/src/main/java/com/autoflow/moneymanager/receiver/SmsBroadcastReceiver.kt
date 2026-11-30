package com.autoflow.moneymanager.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.engine.notification.NotificationEngine
import com.autoflow.moneymanager.engine.sms.SmsParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class SmsBroadcastReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val sender = messages.firstOrNull()?.originatingAddress ?: ""
        val timestamp = messages.firstOrNull()?.timestampMillis ?: System.currentTimeMillis()
        val fullBody = StringBuilder()
        for (sms in messages) {
            fullBody.append(sms.messageBody)
        }
        val bodyText = fullBody.toString()

        // Asynchronously parse and process
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val parsed = SmsParser.parse(bodyText, sender, timestamp)
                if (parsed != null) {
                    val app = context.applicationContext as MoneyManagerApp
                    val memoryEngine = app.merchantMemoryEngine

                    val prediction = memoryEngine.resolve(
                        merchant = parsed.merchant,
                        type = parsed.type,
                        accountSuffix = parsed.accountSuffix
                    )

                    NotificationEngine.showTransactionNotification(
                        context = context,
                        amount = parsed.amount,
                        type = parsed.type,
                        payee = parsed.merchant,
                        category = prediction.category,
                        account = prediction.account,
                        rawSms = bodyText,
                        timestamp = timestamp
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
