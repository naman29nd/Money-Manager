package com.autoflow.moneymanager.ui.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.R
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.local.SettingsManager
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.repository.MoneyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PulseSummaryWidgetProvider : AppWidgetProvider() {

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

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        onUpdate(context, appWidgetManager, intArrayOf(appWidgetId))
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

            val now = System.currentTimeMillis()
            val (monthStart, monthEnd) = WidgetDateHelper.monthWindow(now, settings.monthStartDay)
            val (dayStart, dayEnd) = WidgetDateHelper.dayWindow(now)

            val allRaw = MoneyManagerDatabase.getDatabase(context)
                .transactionDao()
                .getAllTransactionsRaw()
            val allConfirmed = allRaw.filter { it.isConfirmed }

            fun expenseContribution(tx: TransactionEntity): Double = when (tx.type) {
                TransactionType.EXPENSE -> tx.amount
                TransactionType.TRANSFER -> if (settings.transferAsExpense) tx.amount + tx.feeAmount else tx.feeAmount
                TransactionType.INCOME -> 0.0
            }

            val monthTxs = allConfirmed.filter { it.timestamp in monthStart..monthEnd }
            val todayTxs = allConfirmed.filter { it.timestamp in dayStart..dayEnd }

            val monthIncome = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
            val monthExpense = monthTxs.sumOf(::expenseContribution)
            val monthNet = monthIncome - monthExpense
            val todayExpense = todayTxs.sumOf(::expenseContribution)
            val pendingCount = allRaw.count { !it.isConfirmed }
            val periodTitle = SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(Date(now))

            for (appWidgetId in appWidgetIds) {
                val config = WidgetConfigPrefs.load(context, appWidgetId)
                val palette = MoneyWidgetUpdater.resolvePalette(config, settings)

                val views = RemoteViews(context.packageName, R.layout.widget_pulse_summary).apply {
                    setInt(R.id.widget_container, "setBackgroundResource", palette.bgDrawableRes)

                    setTextViewText(R.id.txt_period, periodTitle)
                    setTextColor(R.id.txt_period, palette.primaryText)

                    if (pendingCount > 0 && config.showPendingSmsBadge) {
                        setViewVisibility(R.id.btn_pending_sms, View.VISIBLE)
                        setTextViewText(R.id.btn_pending_sms, "$pendingCount Pending SMS")
                        setOnClickPendingIntent(
                            R.id.btn_pending_sms,
                            MoneyWidgetUpdater.openPendingSmsPendingIntent(context, 4200 + appWidgetId)
                        )
                    } else {
                        setViewVisibility(R.id.btn_pending_sms, View.GONE)
                    }

                    if (config.showTodaySpend) {
                        setViewVisibility(R.id.txt_today_spend, View.VISIBLE)
                        setTextViewText(
                            R.id.txt_today_spend,
                            "Today ${WidgetDateHelper.formatWidgetAmount(todayExpense, settings, config.hideBalances)}"
                        )
                        setTextColor(R.id.txt_today_spend, palette.secondaryText)
                    } else {
                        setViewVisibility(R.id.txt_today_spend, View.GONE)
                    }

                    setTextColor(R.id.lbl_income, palette.secondaryText)
                    setTextColor(R.id.lbl_expense, palette.secondaryText)
                    setTextColor(R.id.lbl_total, palette.secondaryText)

                    setTextViewText(
                        R.id.val_income,
                        WidgetDateHelper.formatWidgetAmount(monthIncome, settings, config.hideBalances)
                    )
                    setTextViewText(
                        R.id.val_expense,
                        WidgetDateHelper.formatWidgetAmount(monthExpense, settings, config.hideBalances)
                    )
                    setTextViewText(
                        R.id.val_total,
                        WidgetDateHelper.formatWidgetAmount(monthNet, settings, config.hideBalances)
                    )

                    setTextColor(R.id.val_income, palette.incomeText)
                    setTextColor(R.id.val_expense, palette.expenseText)
                    setTextColor(R.id.val_total, palette.primaryText)

                    setOnClickPendingIntent(
                        R.id.btn_add_cash,
                        MoneyWidgetUpdater.newEntryPendingIntent(
                            context, 4250 + appWidgetId, TransactionType.EXPENSE, preferCash = true
                        )
                    )
                    setOnClickPendingIntent(
                        R.id.widget_container,
                        MoneyWidgetUpdater.openMainAppPendingIntent(context, 4290 + appWidgetId)
                    )
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
