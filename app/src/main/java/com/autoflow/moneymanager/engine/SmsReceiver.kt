package com.autoflow.moneymanager.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Unified BroadcastReceiver for `android.provider.Telephony.SMS_RECEIVED`.
 * Delegates to [SmsPipelineProcessor] which enforces toggles, deduplication,
 * ignore rules, instant auto-save for known merchants, and full-screen popup launch.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        val sender = messages.firstOrNull()?.originatingAddress ?: ""
        val timestamp = messages.firstOrNull()?.timestampMillis ?: System.currentTimeMillis()
        val fullBody = buildString {
            for (sms in messages) append(sms.messageBody)
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SmsPipelineProcessor.processIncomingSms(
                    context = context,
                    smsBody = fullBody,
                    sender = sender,
                    timestamp = timestamp,
                    bypassEnabledToggle = false
                )
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
