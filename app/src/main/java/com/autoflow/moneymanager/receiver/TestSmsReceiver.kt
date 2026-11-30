package com.autoflow.moneymanager.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.autoflow.moneymanager.engine.SmsPipelineProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TestSmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.autoflow.moneymanager.SIMULATE_SMS") return

        val smsText = intent.getStringExtra("sms")
            ?: "Rs. 450.00 debited from A/c XX1234 on 24-Oct-26 by UPI to Swiggy UPI Ref 123456. Avail Bal: Rs 15,200.00"
        val sender = intent.getStringExtra("sender") ?: "VK-HDFCBK"
        val bypassToggle = intent.getBooleanExtra("bypass_toggle", false)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SmsPipelineProcessor.processIncomingSms(
                    context = context,
                    smsBody = smsText,
                    sender = sender,
                    timestamp = System.currentTimeMillis(),
                    bypassEnabledToggle = bypassToggle
                )
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
