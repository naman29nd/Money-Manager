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
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.repository.MoneyRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AccountsWidgetProvider : AppWidgetProvider() {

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
            val accounts = repo.getAllAccountsList()

            for (appWidgetId in appWidgetIds) {
                val config = WidgetConfigPrefs.load(context, appWidgetId)
                val palette = MoneyWidgetUpdater.resolvePalette(config, settings)

                val allVisible = if (config.selectedAccountIds.isNotEmpty()) {
                    accounts.filter { it.id in config.selectedAccountIds }
                } else {
                    accounts.filter { !it.isHidden }
                }
                val displayed = if (config.selectedAccountIds.isNotEmpty()) {
                    allVisible
                } else {
                    allVisible.take(10)
                }
                val netTotal = displayed.filter { it.includeInTotals }.sumOf { it.balance }
                val extraCount = (allVisible.size - displayed.size).coerceAtLeast(0)
                val netLabel = buildString {
                    append("Net ")
                    append(WidgetDateHelper.formatWidgetAmount(netTotal, settings, config.hideBalances))
                    if (extraCount > 0) append(" (+$extraCount more)")
                }

                val serviceIntent = Intent(context, WidgetRemoteViewsService::class.java).apply {
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    putExtra(WidgetRemoteViewsService.EXTRA_KIND, WidgetRemoteViewsService.KIND_ACCOUNTS)
                    data = Uri.parse("moneymanager://widget/accounts/$appWidgetId")
                }

                val templateIntent = Intent(context, MainActivity::class.java).apply {
                    action = MainActivity.ACTION_WIDGET_OPEN_ACCOUNT
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                val templatePending = PendingIntent.getActivity(
                    context,
                    4300 + appWidgetId,
                    templateIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )

                val views = RemoteViews(context.packageName, R.layout.widget_accounts).apply {
                    setInt(R.id.widget_container, "setBackgroundResource", palette.bgDrawableRes)
                    setTextColor(R.id.txt_title, palette.primaryText)
                    setTextViewText(R.id.txt_net_total, netLabel)
                    setTextColor(R.id.txt_net_total, palette.secondaryText)
                    setTextColor(R.id.widget_empty_view, palette.secondaryText)

                    setOnClickPendingIntent(
                        R.id.btn_add_entry,
                        MoneyWidgetUpdater.newEntryPendingIntent(context, 4350 + appWidgetId, TransactionType.EXPENSE)
                    )
                    setRemoteAdapter(R.id.widget_list_view, serviceIntent)
                    setEmptyView(R.id.widget_list_view, R.id.widget_empty_view)
                    setPendingIntentTemplate(R.id.widget_list_view, templatePending)
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
