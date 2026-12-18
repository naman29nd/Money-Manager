package com.autoflow.moneymanager.engine.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.autoflow.moneymanager.MainActivity
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.receiver.TransactionActionReceiver
import java.text.NumberFormat
import java.util.Locale

object NotificationEngine {

    const val CHANNEL_ID = "money_manager_transactions"
    const val CHANNEL_NAME = "Transaction Alerts"
    const val CHANNEL_DESC = "Notifications for detected bank and card transactions"

    const val ACTION_CONFIRM = "com.naman.moneymanager.ACTION_CONFIRM_TRANSACTION"
    const val ACTION_DISMISS = "com.naman.moneymanager.ACTION_DISMISS_NOTIFICATION"
    const val ACTION_EDIT = "com.naman.moneymanager.ACTION_EDIT_TRANSACTION"

    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_AMOUNT = "extra_amount"
    const val EXTRA_TYPE = "extra_type"
    const val EXTRA_ACCOUNT_ID = "extra_account_id"
    const val EXTRA_CATEGORY_ID = "extra_category_id"
    const val EXTRA_PAYEE = "extra_payee"
    const val EXTRA_NOTE = "extra_note"
    const val EXTRA_RAW_SMS = "extra_raw_sms"
    const val EXTRA_TIMESTAMP = "extra_timestamp"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESC
                enableVibration(true)
                setShowBadge(true)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Shows an interactive notification for a detected transaction with [✓ Yes] and [✎ Change] buttons.
     */
    fun showTransactionNotification(
        context: Context,
        amount: Double,
        type: TransactionType,
        payee: String,
        category: CategoryEntity,
        account: AccountEntity,
        rawSms: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): Int {
        createNotificationChannel(context)

        val notificationId = 1_000_000 + (System.currentTimeMillis() % 900_000L).toInt()
        val formattedAmount = formatCurrency(amount, account.currency)

        val typeText = if (type == TransactionType.INCOME) "Income Detected" else "Expense Detected"
        val title = "$typeText: $formattedAmount"
        val content = "${category.icon} ${category.name} • ${account.name} • $payee"

        // 1. [✓ Yes] Background Save Action
        val confirmIntent = Intent(context, TransactionActionReceiver::class.java).apply {
            action = ACTION_CONFIRM
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_AMOUNT, amount)
            putExtra(EXTRA_TYPE, type.name)
            putExtra(EXTRA_ACCOUNT_ID, account.id)
            putExtra(EXTRA_CATEGORY_ID, category.id)
            putExtra(EXTRA_PAYEE, payee)
            putExtra(EXTRA_NOTE, "Auto-detected via SMS")
            putExtra(EXTRA_RAW_SMS, rawSms)
            putExtra(EXTRA_TIMESTAMP, timestamp)
        }
        val confirmPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 1,
            confirmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 2. [✎ Change] Deep Link into Edit UI
        val editIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_EDIT
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_AMOUNT, amount)
            putExtra(EXTRA_TYPE, type.name)
            putExtra(EXTRA_ACCOUNT_ID, account.id)
            putExtra(EXTRA_CATEGORY_ID, category.id)
            putExtra(EXTRA_PAYEE, payee)
            putExtra(EXTRA_NOTE, "Auto-detected via SMS")
            putExtra(EXTRA_RAW_SMS, rawSms)
            putExtra(EXTRA_TIMESTAMP, timestamp)
        }
        val editPendingIntent = PendingIntent.getActivity(
            context,
            notificationId * 10 + 2,
            editIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 3. [✕ Ignore] Dismiss Action
        val dismissIntent = Intent(context, TransactionActionReceiver::class.java).apply {
            action = ACTION_DISMISS
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 3,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$content\n\"${rawSms.take(120)}\"")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(editPendingIntent)
            .addAction(
                android.R.drawable.checkbox_on_background,
                "✓ Yes",
                confirmPendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_edit,
                "✎ Change",
                editPendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Ignore",
                dismissPendingIntent
            )

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (e: SecurityException) {
            // Notification permission might need to be granted on Android 13+
            e.printStackTrace()
        }

        return notificationId
    }

    private fun formatCurrency(amount: Double, symbol: String): String {
        val format = NumberFormat.getNumberInstance(Locale("en", "IN"))
        format.minimumFractionDigits = 2
        format.maximumFractionDigits = 2
        return "$symbol${format.format(amount)}"
    }
}
