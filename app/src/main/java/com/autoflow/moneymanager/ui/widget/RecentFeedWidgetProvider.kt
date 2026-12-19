package com.autoflow.moneymanager.ui.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import com.autoflow.moneymanager.MainActivity
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.R
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.local.SettingsManager
import com.autoflow.moneymanager.data.local.entity.AccountType
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.repository.MoneyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class RecentFeedWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pendingResult = goAsync()
        scope.launch {
            try {
                renderWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetConfigPrefs.delete(context, it) }
    }

    companion object {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        fun updateWidgets(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
            scope.launch {
                renderWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
            }
        }

        suspend fun updateWidgetsSuspend(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
            renderWidgets(context.applicationContext, appWidgetManager, appWidgetIds)
        }

        private suspend fun renderWidgets(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val app = context.applicationContext as? MoneyManagerApp
            val settings = (app?.settingsManager ?: SettingsManager(context)).settings.value
            val repo = app?.repository ?: MoneyRepository(MoneyManagerDatabase.getDatabase(context))

            val (dayStart, dayEnd) = WidgetDateHelper.dayWindow()
            val allConfirmedToday = MoneyManagerDatabase.getDatabase(context)
                .transactionDao()
                .getAllTransactionsRaw()
                .filter { it.isConfirmed && it.timestamp in dayStart..dayEnd }
            val cashAccountIds = repo.getAllAccountsList()
                .filter { it.type == AccountType.CASH }
                .mapTo(mutableSetOf()) { it.id }

            fun expenseContribution(tx: TransactionEntity): Double = when (tx.type) {
                TransactionType.EXPENSE -> tx.amount
                TransactionType.TRANSFER -> if (settings.transferAsExpense) tx.amount + tx.feeAmount else tx.feeAmount
                TransactionType.INCOME -> 0.0
            }

            val todayCashSpend = allConfirmedToday
                .filter { it.accountId in cashAccountIds }
                .sumOf(::expenseContribution)
            val todayTotalSpend = allConfirmedToday.sumOf(::expenseContribution)

            for (appWidgetId in appWidgetIds) {
                val config = WidgetConfigPrefs.load(context, appWidgetId)
                val palette = MoneyWidgetUpdater.resolvePalette(config, settings)

                val title = if (config.cashOnlyFeed) "Recent Cash" else "Recent Entries"
                val todayAmt = if (config.cashOnlyFeed) todayCashSpend else todayTotalSpend

                val serviceIntent = Intent(context, WidgetRemoteViewsService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    putExtra(WidgetRemoteViewsService.EXTRA_KIND, WidgetRemoteViewsService.KIND_RECENT)
                    data = Uri.parse("moneymanager://widget/recent/$appWidgetId")
                }

                val templateIntent = Intent(context, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_WIDGET_OPEN_TX
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                val templatePending = PendingIntent.getActivity(
                    context,
                    4400 + appWidgetId,
                    templateIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )

                val views = RemoteViews(context.packageName, R.layout.widget_recent_feed).apply {
                    setInt(R.id.widget_container, "setBackgroundResource", palette.bgDrawableRes)
                    setTextViewText(R.id.txt_title, title)
                    setTextColor(R.id.txt_title, palette.primaryText)
                    setTextViewText(
                        R.id.txt_today_chip,
                        "Today ${WidgetDateHelper.formatWidgetAmount(todayAmt, settings, config.hideBalances)}"
                    )
                    setTextColor(R.id.txt_today_chip, palette.secondaryText)
                    setTextColor(R.id.widget_empty_view, palette.secondaryText)

                    setOnClickPendingIntent(
                        R.id.btn_add_cash,
                        MoneyWidgetUpdater.newEntryPendingIntent(
                            context, 4450 + appWidgetId, TransactionType.EXPENSE, preferCash = config.cashOnlyFeed
                        )
                    )
                    setTextViewText(R.id.btn_add_cash, if (config.cashOnlyFeed) "+ Cash" else "+ Entry")
                    setRemoteAdapter(R.id.widget_list_view, serviceIntent)
                    setEmptyView(R.id.widget_list_view, R.id.widget_empty_view)
                    setPendingIntentTemplate(R.id.widget_list_view, templatePending)
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
