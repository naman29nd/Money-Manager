package com.autoflow.moneymanager.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import com.autoflow.moneymanager.MainActivity
import com.autoflow.moneymanager.R
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.receiver.DailyReminderReceiver

data class WidgetPalette(
    @DrawableRes val bgDrawableRes: Int,
    @DrawableRes val subtlePillRes: Int,
    val primaryText: Int,
    val secondaryText: Int,
    val incomeText: Int,
    val expenseText: Int,
    val isDark: Boolean
)

object MoneyWidgetUpdater {

    fun resolvePalette(config: WidgetConfig, settings: AppSettings): WidgetPalette {
        val isDark = when (config.themeMode) {
            WidgetThemeMode.FOLLOW_APP -> settings.darkMode
            WidgetThemeMode.LIGHT -> false
            WidgetThemeMode.DARK -> true
        }
        val bgRes = when {
            !isDark && config.alphaMode == WidgetAlphaMode.SOLID_100 -> R.drawable.widget_bg_light_100
            !isDark && config.alphaMode == WidgetAlphaMode.FROSTED_80 -> R.drawable.widget_bg_light_80
            !isDark -> R.drawable.widget_bg_light_50
            isDark && config.alphaMode == WidgetAlphaMode.SOLID_100 -> R.drawable.widget_bg_dark_100
            isDark && config.alphaMode == WidgetAlphaMode.FROSTED_80 -> R.drawable.widget_bg_dark_80
            else -> R.drawable.widget_bg_dark_50
        }
        val pillRes = if (isDark) R.drawable.widget_pill_subtle_dark else R.drawable.widget_pill_subtle_light
        val primary = if (isDark) 0xFFF1F2F6.toInt() else 0xFF1F2430.toInt()
        val secondary = if (isDark) 0xFF9EA4B3.toInt() else 0xFF6B7280.toInt()

        val baseIncome = if (isDark) 0xFF64B5F6.toInt() else 0xFF2196F3.toInt()
        val baseExpense = 0xFFFF603B.toInt()
        return WidgetPalette(
            bgDrawableRes = bgRes,
            subtlePillRes = pillRes,
            primaryText = primary,
            secondaryText = secondary,
            incomeText = if (settings.invertColors) baseExpense else baseIncome,
            expenseText = if (settings.invertColors) baseIncome else baseExpense,
            isDark = isDark
        )
    }

    fun newEntryPendingIntent(
        context: Context,
        requestCode: Int,
        type: TransactionType,
        preferCash: Boolean = false,
        accountId: Long? = null
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_WIDGET_NEW_ENTRY
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(MainActivity.EXTRA_WIDGET_TX_TYPE, type.name)
            putExtra(MainActivity.EXTRA_WIDGET_PREFER_CASH, preferCash)
            if (accountId != null) {
                putExtra(MainActivity.EXTRA_WIDGET_ACCOUNT_ID, accountId)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun openBookmarksPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = MainActivity.ACTION_WIDGET_OPEN_BOOKMARKS
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun openPendingSmsPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            action = DailyReminderReceiver.ACTION_OPEN_PENDING_SMS
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun openMainAppPendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun refreshAll(context: Context) {
        val appCtx = context.applicationContext
        val mgr = AppWidgetManager.getInstance(appCtx) ?: return

        val quickIds = mgr.getAppWidgetIds(ComponentName(appCtx, QuickAddWidgetProvider::class.java))
        if (quickIds.isNotEmpty()) {
            QuickAddWidgetProvider.updateWidgets(appCtx, mgr, quickIds)
        }

        val pulseIds = mgr.getAppWidgetIds(ComponentName(appCtx, PulseSummaryWidgetProvider::class.java))
        if (pulseIds.isNotEmpty()) {
            PulseSummaryWidgetProvider.updateWidgets(appCtx, mgr, pulseIds)
        }

        val accIds = mgr.getAppWidgetIds(ComponentName(appCtx, AccountsWidgetProvider::class.java))
        if (accIds.isNotEmpty()) {
            AccountsWidgetProvider.updateWidgets(appCtx, mgr, accIds)
            mgr.notifyAppWidgetViewDataChanged(accIds, R.id.widget_list_view)
        }

        val recentIds = mgr.getAppWidgetIds(ComponentName(appCtx, RecentFeedWidgetProvider::class.java))
        if (recentIds.isNotEmpty()) {
            RecentFeedWidgetProvider.updateWidgets(appCtx, mgr, recentIds)
            mgr.notifyAppWidgetViewDataChanged(recentIds, R.id.widget_list_view)
        }
    }

    suspend fun refreshAllSuspend(context: Context) {
        val appCtx = context.applicationContext
        val mgr = AppWidgetManager.getInstance(appCtx) ?: return

        val quickIds = mgr.getAppWidgetIds(ComponentName(appCtx, QuickAddWidgetProvider::class.java))
        if (quickIds.isNotEmpty()) {
            QuickAddWidgetProvider.updateWidgets(appCtx, mgr, quickIds)
        }

        val pulseIds = mgr.getAppWidgetIds(ComponentName(appCtx, PulseSummaryWidgetProvider::class.java))
        if (pulseIds.isNotEmpty()) {
            PulseSummaryWidgetProvider.updateWidgetsSuspend(appCtx, mgr, pulseIds)
        }

        val accIds = mgr.getAppWidgetIds(ComponentName(appCtx, AccountsWidgetProvider::class.java))
        if (accIds.isNotEmpty()) {
            AccountsWidgetProvider.updateWidgetsSuspend(appCtx, mgr, accIds)
            mgr.notifyAppWidgetViewDataChanged(accIds, R.id.widget_list_view)
        }

        val recentIds = mgr.getAppWidgetIds(ComponentName(appCtx, RecentFeedWidgetProvider::class.java))
        if (recentIds.isNotEmpty()) {
            RecentFeedWidgetProvider.updateWidgetsSuspend(appCtx, mgr, recentIds)
            mgr.notifyAppWidgetViewDataChanged(recentIds, R.id.widget_list_view)
        }
    }
}
