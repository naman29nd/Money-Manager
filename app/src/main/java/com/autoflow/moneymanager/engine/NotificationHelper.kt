package com.autoflow.moneymanager.engine

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.autoflow.moneymanager.MainActivity
import com.autoflow.moneymanager.receiver.ConfirmTransactionReceiver
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import java.text.NumberFormat
import java.util.Locale

/**
 * Sets up NotificationChannel with HIGH importance and builds interactive
 * NotificationCompat notifications with action buttons ([✓ Yes], [✎ Change]).
 */
object NotificationHelper {

    const val CHANNEL_ID = "money_manager_transactions"
    const val CHANNEL_NAME = "Transaction Alerts"
    const val CHANNEL_DESC = "Interactive notifications for detected bank SMS and UPI alerts"

    const val ACTION_CONFIRM_TRANSACTION = "com.autoflow.moneymanager.ACTION_CONFIRM_TRANSACTION"
    const val ACTION_DISMISS_NOTIFICATION = "com.autoflow.moneymanager.ACTION_DISMISS_NOTIFICATION"
    const val ACTION_EDIT_TRANSACTION = "com.autoflow.moneymanager.ACTION_EDIT_TRANSACTION"
    const val ACTION_CATEGORIZE_TRANSACTION = "com.autoflow.moneymanager.ACTION_CATEGORIZE_TRANSACTION"

    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_AMOUNT = "extra_amount"
    const val EXTRA_TYPE = "extra_type"
    const val EXTRA_MERCHANT = "extra_merchant"
    const val EXTRA_PAYEE = "extra_payee"
    const val EXTRA_ACCOUNT_ID = "extra_account_id"
    const val EXTRA_CATEGORY_ID = "extra_category_id"
    const val EXTRA_CATEGORY_NAME = "extra_category_name"
    const val EXTRA_ACCOUNT_SUFFIX = "extra_account_suffix"
    const val EXTRA_NOTE = "extra_note"
    const val EXTRA_RAW_SMS = "extra_raw_sms"
    const val EXTRA_TIMESTAMP = "extra_timestamp"

    /**
     * Sets up NotificationChannel with HIGH importance.
     */
    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESC
                enableVibration(true)
                enableLights(true)
                setShowBadge(true)
                lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Builds interactive drop-down notification with [✓ Yes] and [✎ Change] buttons
     * for a KNOWN expense where MerchantRule is found.
     *
     * - [✓ Yes] triggers ConfirmTransactionReceiver.
     * - [✎ Change] launches MainActivity with transaction details preloaded.
     */
    fun showInteractiveTransactionNotification(
        context: Context,
        amount: Double,
        type: TransactionType,
        merchant: String,
        category: CategoryEntity,
        account: AccountEntity,
        rawSms: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): Int {
        createNotificationChannel(context)

        val notificationId = (System.currentTimeMillis() % 100000).toInt()
        val formattedAmount = formatCurrency(amount)

        val actionVerb = if (type == TransactionType.INCOME) "Received" else "Spent"
        val title = "$actionVerb $formattedAmount at $merchant"
        val content = "Categorized as ${category.icon ?: ""} ${category.name} (${account.name})"

        // 1. [✓ Yes] Action -> ConfirmTransactionReceiver
        val confirmIntent = Intent(context, ConfirmTransactionReceiver::class.java).apply {
            action = ACTION_CONFIRM_TRANSACTION
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_AMOUNT, amount)
            putExtra(EXTRA_TYPE, type.name)
            putExtra(EXTRA_MERCHANT, merchant)
            putExtra(EXTRA_PAYEE, merchant)
            putExtra(EXTRA_ACCOUNT_ID, account.id)
            putExtra(EXTRA_CATEGORY_ID, category.id)
            putExtra(EXTRA_CATEGORY_NAME, category.name)
            putExtra(EXTRA_ACCOUNT_SUFFIX, account.accountNumberSuffix)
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

        // 2. [✎ Change] Action -> MainActivity (preloaded)
        val changeIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_EDIT_TRANSACTION
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_AMOUNT, amount)
            putExtra(EXTRA_TYPE, type.name)
            putExtra(EXTRA_MERCHANT, merchant)
            putExtra(EXTRA_PAYEE, merchant)
            putExtra(EXTRA_ACCOUNT_ID, account.id)
            putExtra(EXTRA_CATEGORY_ID, category.id)
            putExtra(EXTRA_CATEGORY_NAME, category.name)
            putExtra(EXTRA_ACCOUNT_SUFFIX, account.accountNumberSuffix)
            putExtra(EXTRA_NOTE, "Auto-detected via SMS")
            putExtra(EXTRA_RAW_SMS, rawSms)
            putExtra(EXTRA_TIMESTAMP, timestamp)
        }
        val changePendingIntent = PendingIntent.getActivity(
            context,
            notificationId * 10 + 2,
            changeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 3. [Dismiss] Action
        val dismissIntent = Intent(context, ConfirmTransactionReceiver::class.java).apply {
            action = ACTION_DISMISS_NOTIFICATION
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 3,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bigText = StringBuilder()
            .append("Auto-categorized as: ").append(category.icon ?: "").append(" ").append(category.name).append("\n")
            .append("Account: ").append(account.name)
        if (!account.accountNumberSuffix.isNullOrBlank()) {
            bigText.append(" (..").append(account.accountNumberSuffix).append(")")
        }
        bigText.append("\nTap [✓ Yes] to confirm or [✎ Change] to edit.")

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText.toString()))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(changePendingIntent)
            .addAction(
                android.R.drawable.checkbox_on_background,
                "✓ Yes",
                confirmPendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_edit,
                "✎ Change",
                changePendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Dismiss",
                dismissPendingIntent
            )

        postNotification(context, notificationId, builder)
        return notificationId
    }

    /**
     * Builds prompt notification for an UNKNOWN expense (MerchantRule NOT found):
     * "Spent ₹X at Merchant. What was this for?"
     * Clicking it launches MainActivity to categorize.
     */
    fun showPromptUnknownTransactionNotification(
        context: Context,
        amount: Double,
        type: TransactionType,
        merchant: String,
        account: AccountEntity,
        rawSms: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): Int {
        createNotificationChannel(context)

        val notificationId = (System.currentTimeMillis() % 100000).toInt()
        val formattedAmount = formatCurrency(amount)

        val actionVerb = if (type == TransactionType.INCOME) "Received" else "Spent"
        val title = "$actionVerb $formattedAmount at $merchant"
        val content = "What was this for? Tap to categorize."

        val categorizeIntent = Intent(context, MainActivity::class.java).apply {
            action = ACTION_CATEGORIZE_TRANSACTION
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(EXTRA_AMOUNT, amount)
            putExtra(EXTRA_TYPE, type.name)
            putExtra(EXTRA_MERCHANT, merchant)
            putExtra(EXTRA_PAYEE, merchant)
            putExtra(EXTRA_ACCOUNT_ID, account.id)
            putExtra(EXTRA_ACCOUNT_SUFFIX, account.accountNumberSuffix)
            putExtra(EXTRA_RAW_SMS, rawSms)
            putExtra(EXTRA_TIMESTAMP, timestamp)
        }
        val categorizePendingIntent = PendingIntent.getActivity(
            context,
            notificationId * 10 + 4,
            categorizeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dismissIntent = Intent(context, ConfirmTransactionReceiver::class.java).apply {
            action = ACTION_DISMISS_NOTIFICATION
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 5,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val bigText = "$title\nAccount: ${account.name}\nWhat was this for? Tap to choose category."

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(categorizePendingIntent)
            .addAction(
                android.R.drawable.ic_menu_edit,
                "✎ Categorize",
                categorizePendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Dismiss",
                dismissPendingIntent
            )

        postNotification(context, notificationId, builder)
        return notificationId
    }

    /**
     * Dismisses an active notification by ID.
     */
    fun dismissNotification(context: Context, notificationId: Int) {
        if (notificationId != -1) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(notificationId)
        }
    }

    private fun postNotification(context: Context, notificationId: Int, builder: NotificationCompat.Builder) {
        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
    }

    private fun formatCurrency(amount: Double): String {
        val format = NumberFormat.getNumberInstance(Locale("en", "IN"))
        format.minimumFractionDigits = 2
        format.maximumFractionDigits = 2
        return "₹${format.format(amount)}"
    }
}
