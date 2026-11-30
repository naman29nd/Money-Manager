package com.autoflow.moneymanager.engine

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.autoflow.moneymanager.receiver.DailyReminderReceiver
import java.util.Calendar

/**
 * Schedules fixed daily reminder notifications (non-editable by users):
 * - 21:00 (9:00 PM): Pending SMS review check
 * - 21:30 (9:30 PM): "Have you entered your cash entries today?"
 */
object DailyReminderScheduler {

    const val ACTION_PENDING_SMS_REMINDER = "com.autoflow.moneymanager.ACTION_PENDING_SMS_REMINDER"
    const val ACTION_CASH_ENTRY_REMINDER = "com.autoflow.moneymanager.ACTION_CASH_ENTRY_REMINDER"

    private const val REQ_PENDING_SMS = 9001
    private const val REQ_CASH_CHECK = 9002

    fun scheduleAll(context: Context) {
        scheduleDailyAlarm(context, hour = 21, minute = 0, action = ACTION_PENDING_SMS_REMINDER, requestCode = REQ_PENDING_SMS)
        scheduleDailyAlarm(context, hour = 21, minute = 30, action = ACTION_CASH_ENTRY_REMINDER, requestCode = REQ_CASH_CHECK)
    }

    fun scheduleNextForAction(context: Context, action: String) {
        when (action) {
            ACTION_PENDING_SMS_REMINDER -> scheduleDailyAlarm(context, 21, 0, action, REQ_PENDING_SMS, forceTomorrow = true)
            ACTION_CASH_ENTRY_REMINDER -> scheduleDailyAlarm(context, 21, 30, action, REQ_CASH_CHECK, forceTomorrow = true)
        }
    }

    private fun scheduleDailyAlarm(
        context: Context,
        hour: Int,
        minute: Int,
        action: String,
        requestCode: Int,
        forceTomorrow: Boolean = false
    ) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, DailyReminderReceiver::class.java).apply {
            this.action = action
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (forceTomorrow || timeInMillis <= System.currentTimeMillis() + 5_000L) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val triggerMs = target.timeInMillis
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true

        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
            }
        } catch (_: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi)
        }
    }
}
