package com.autoflow.moneymanager.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.autoflow.moneymanager.engine.DailyReminderScheduler

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            DailyReminderScheduler.scheduleAll(context)
        }
    }
}
