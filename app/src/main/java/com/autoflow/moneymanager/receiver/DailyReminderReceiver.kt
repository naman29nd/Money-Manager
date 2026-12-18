package com.autoflow.moneymanager.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.autoflow.moneymanager.MainActivity
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.repository.MoneyRepository
import com.autoflow.moneymanager.engine.DailyReminderScheduler
import com.autoflow.moneymanager.engine.RepeatTransactionProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class DailyReminderReceiver : BroadcastReceiver() {

    companion object {
        const val REMINDER_CHANNEL_ID = "money_manager_daily_reminders"
        const val ACTION_OPEN_PENDING_SMS = "com.naman.moneymanager.ACTION_OPEN_PENDING_SMS"
        const val ACTION_NEW_CASH_ENTRY = "com.naman.moneymanager.ACTION_NEW_CASH_ENTRY"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        DailyReminderScheduler.scheduleNextForAction(context, action)

        when (action) {
            DailyReminderScheduler.ACTION_PENDING_SMS_REMINDER -> {
                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    try {
                        val app = context.applicationContext as? MoneyManagerApp
                        val repo = app?.repository ?: MoneyRepository(MoneyManagerDatabase.getDatabase(context.applicationContext))
                        runCatching { RepeatTransactionProcessor.processDueRepeats(context.applicationContext) }
                        val pendingCount = repo.getPendingTransactionsCount()
                        if (pendingCount > 0) {
                            showReminderNotification(
                                context = context,
                                notificationId = 9101,
                                title = "Pending SMS Reviews ($pendingCount)",
                                message = "You have $pendingCount uncategorized SMS payment${if (pendingCount > 1) "s" else ""}. Tap to review.",
                                tapAction = ACTION_OPEN_PENDING_SMS
                            )
                        }
                    } finally {
                        pendingResult.finish()
                    }
                }
            }

            DailyReminderScheduler.ACTION_CASH_ENTRY_REMINDER -> {
                showReminderNotification(
                    context = context,
                    notificationId = 9102,
                    title = "Daily Cash Check",
                    message = "Have you entered your cash entries today?",
                    tapAction = ACTION_NEW_CASH_ENTRY
                )
            }
        }
    }

    private fun showReminderNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        tapAction: String
    ) {
        ensureChannel(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            this.action = tapAction
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                "Daily Finance Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Daily 9:00 PM pending SMS check and 9:30 PM cash entry reminder"
                enableVibration(true)
            }
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(channel)
        }
    }
}
