package com.autoflow.moneymanager.ui.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.os.Bundle
import android.widget.RemoteViews
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.R
import com.autoflow.moneymanager.data.local.SettingsManager
import com.autoflow.moneymanager.data.local.entity.TransactionType

class QuickAddWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle?
    ) {
        updateWidgets(context, appWidgetManager, intArrayOf(appWidgetId))
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetConfigPrefs.delete(context, it) }
    }

    companion object {
        fun updateWidgets(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
            val app = context.applicationContext as? MoneyManagerApp
            val settings = (app?.settingsManager ?: SettingsManager(context)).settings.value

            for (appWidgetId in appWidgetIds) {
                val config = WidgetConfigPrefs.load(context, appWidgetId)
                val palette = MoneyWidgetUpdater.resolvePalette(config, settings)
                val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
                val minWidthDp = options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250) ?: 250

                val useCompact = config.quickAddAction != QuickAddAction.AUTO_BAR || minWidthDp < 150
                val views = if (useCompact) {
                    val chosen = if (config.quickAddAction == QuickAddAction.AUTO_BAR) {
                        QuickAddAction.CASH_EXPENSE
                    } else config.quickAddAction

                    val badge = if (chosen == QuickAddAction.CASH_EXPENSE) "+ ${settings.currencySymbol}" else chosen.badgeText
                    val pillBg = if (chosen == QuickAddAction.CASH_EXPENSE || chosen == QuickAddAction.EXPENSE) {
                        R.drawable.widget_pill_accent
                    } else palette.subtlePillRes
                    val fgColor = if (chosen == QuickAddAction.CASH_EXPENSE || chosen == QuickAddAction.EXPENSE) {
                        0xFFFFFFFF.toInt()
                    } else palette.primaryText

                    val pending = when (chosen) {
                        QuickAddAction.CASH_EXPENSE, QuickAddAction.AUTO_BAR -> MoneyWidgetUpdater.newEntryPendingIntent(
                            context, 4100 + appWidgetId, TransactionType.EXPENSE, preferCash = true
                        )
                        QuickAddAction.EXPENSE -> MoneyWidgetUpdater.newEntryPendingIntent(
                            context, 4100 + appWidgetId, TransactionType.EXPENSE, preferCash = false
                        )
                        QuickAddAction.INCOME -> MoneyWidgetUpdater.newEntryPendingIntent(
                            context, 4100 + appWidgetId, TransactionType.INCOME
                        )
                        QuickAddAction.TRANSFER -> MoneyWidgetUpdater.newEntryPendingIntent(
                            context, 4100 + appWidgetId, TransactionType.TRANSFER
                        )
                        QuickAddAction.BOOKMARKS -> MoneyWidgetUpdater.openBookmarksPendingIntent(
                            context, 4100 + appWidgetId
                        )
                    }

                    RemoteViews(context.packageName, R.layout.widget_quick_add_compact).apply {
                        setInt(R.id.widget_container, "setBackgroundResource", palette.bgDrawableRes)
                        setInt(R.id.btn_single_action, "setBackgroundResource", pillBg)
                        setTextViewText(R.id.txt_single_badge, badge)
                        setTextViewText(R.id.txt_single_label, chosen.shortLabel)
                        setTextColor(R.id.txt_single_badge, fgColor)
                        setTextColor(R.id.txt_single_label, fgColor)
                        setOnClickPendingIntent(R.id.btn_single_action, pending)
                    }
                } else {
                    RemoteViews(context.packageName, R.layout.widget_quick_add_bar).apply {
                        setInt(R.id.widget_container, "setBackgroundResource", palette.bgDrawableRes)
                        setTextViewText(R.id.icon_cash, "+ ${settings.currencySymbol}")

                        setInt(R.id.btn_expense, "setBackgroundResource", palette.subtlePillRes)
                        setInt(R.id.btn_income, "setBackgroundResource", palette.subtlePillRes)
                        setInt(R.id.btn_transfer, "setBackgroundResource", palette.subtlePillRes)
                        setInt(R.id.btn_bookmarks, "setBackgroundResource", palette.subtlePillRes)

                        setTextColor(R.id.txt_expense, palette.primaryText)
                        setTextColor(R.id.txt_income, palette.primaryText)
                        setTextColor(R.id.txt_transfer, palette.primaryText)
                        setTextColor(R.id.txt_bookmarks, palette.primaryText)
                        setTextColor(R.id.icon_transfer, palette.secondaryText)

                        setOnClickPendingIntent(
                            R.id.btn_cash,
                            MoneyWidgetUpdater.newEntryPendingIntent(
                                context, appWidgetId * 10 + 1, TransactionType.EXPENSE, preferCash = true
                            )
                        )
                        setOnClickPendingIntent(
                            R.id.btn_expense,
                            MoneyWidgetUpdater.newEntryPendingIntent(
                                context, appWidgetId * 10 + 2, TransactionType.EXPENSE, preferCash = false
                            )
                        )
                        setOnClickPendingIntent(
                            R.id.btn_income,
                            MoneyWidgetUpdater.newEntryPendingIntent(
                                context, appWidgetId * 10 + 3, TransactionType.INCOME
                            )
                        )
                        setOnClickPendingIntent(
                            R.id.btn_transfer,
                            MoneyWidgetUpdater.newEntryPendingIntent(
                                context, appWidgetId * 10 + 4, TransactionType.TRANSFER
                            )
                        )
                        setOnClickPendingIntent(
                            R.id.btn_bookmarks,
                            MoneyWidgetUpdater.openBookmarksPendingIntent(
                                context, appWidgetId * 10 + 5
                            )
                        )
                    }
                }

                appWidgetManager.updateAppWidget(appWidgetId, views)
            }
        }
    }
}
