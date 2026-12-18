package com.autoflow.moneymanager.ui.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.autoflow.moneymanager.MainActivity
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.R
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.local.SettingsManager
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.AccountType
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails
import com.autoflow.moneymanager.data.repository.MoneyRepository
import kotlinx.coroutines.runBlocking
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WidgetRemoteViewsService : RemoteViewsService() {

    companion object {
        const val EXTRA_KIND = "extra_widget_kind"
        const val KIND_ACCOUNTS = "ACCOUNTS"
        const val KIND_RECENT = "RECENT"
    }

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory {
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        val kind = intent.getStringExtra(EXTRA_KIND) ?: KIND_RECENT
        return if (kind == KIND_ACCOUNTS) {
            AccountsRemoteFactory(applicationContext, appWidgetId)
        } else {
            RecentTransactionsRemoteFactory(applicationContext, appWidgetId)
        }
    }
}

private class AccountsRemoteFactory(
    private val context: Context,
    private val appWidgetId: Int
) : RemoteViewsService.RemoteViewsFactory {

    private var rows: List<AccountEntity> = emptyList()
    private var config = WidgetConfig()
    private var settings = AppSettings()
    private var palette = MoneyWidgetUpdater.resolvePalette(config, settings)

    override fun onCreate() {
        // Android invokes onDataSetChanged() on a background binder thread immediately after onCreate().
    }

    override fun onDataSetChanged() {
        val app = context.applicationContext as? MoneyManagerApp
        settings = (app?.settingsManager ?: SettingsManager(context)).settings.value
        config = WidgetConfigPrefs.load(context, appWidgetId)
        palette = MoneyWidgetUpdater.resolvePalette(config, settings)
        val repo = app?.repository ?: MoneyRepository(MoneyManagerDatabase.getDatabase(context))

        val all = runBlocking { repo.getAllAccountsList() }
        rows = if (config.selectedAccountIds.isNotEmpty()) {
            all.filter { it.id in config.selectedAccountIds }
        } else {
            all.filter { !it.isHidden }.take(10)
        }
    }

    override fun onDestroy() {
        rows = emptyList()
    }

    override fun getCount(): Int = rows.size

    override fun getViewAt(position: Int): RemoteViews {
        val acc = rows.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_account_row)
        val balColor = when {
            acc.balance < 0.0 -> palette.expenseText
            acc.type == AccountType.CARD && acc.balance == 0.0 -> palette.secondaryText
            else -> palette.incomeText
        }
        val fillIn = Intent().apply {
            putExtra(MainActivity.EXTRA_WIDGET_ACCOUNT_ID, acc.id)
        }
        return RemoteViews(context.packageName, R.layout.widget_account_row).apply {
            setTextViewText(R.id.row_name, acc.name)
            setTextColor(R.id.row_name, palette.primaryText)
            setTextViewText(R.id.row_group, acc.groupName.ifBlank { acc.type.defaultGroupName })
            setTextColor(R.id.row_group, palette.secondaryText)
            setTextViewText(
                R.id.row_balance,
                WidgetDateHelper.formatWidgetAmount(acc.balance, settings, config.hideBalances)
            )
            setTextColor(R.id.row_balance, balColor)
            setOnClickFillInIntent(R.id.row_root, fillIn)
        }
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = rows.getOrNull(position)?.id ?: position.toLong()
    override fun hasStableIds(): Boolean = true
}

private class RecentTransactionsRemoteFactory(
    private val context: Context,
    private val appWidgetId: Int
) : RemoteViewsService.RemoteViewsFactory {

    private var rows: List<TransactionWithDetails> = emptyList()
    private var config = WidgetConfig()
    private var settings = AppSettings()
    private var palette = MoneyWidgetUpdater.resolvePalette(config, settings)
    private val dateFmt = SimpleDateFormat("dd/MM", Locale.ENGLISH)

    override fun onCreate() {
        // Android invokes onDataSetChanged() on a background binder thread immediately after onCreate().
    }

    override fun onDataSetChanged() {
        val app = context.applicationContext as? MoneyManagerApp
        settings = (app?.settingsManager ?: SettingsManager(context)).settings.value
        config = WidgetConfigPrefs.load(context, appWidgetId)
        palette = MoneyWidgetUpdater.resolvePalette(config, settings)
        val repo = app?.repository ?: MoneyRepository(MoneyManagerDatabase.getDatabase(context))

        rows = runBlocking {
            if (config.cashOnlyFeed) {
                repo.getRecentConfirmedCashTransactions(10)
            } else {
                repo.getRecentConfirmedTransactions(10)
            }
        }
    }

    override fun onDestroy() {
        rows = emptyList()
    }

    override fun getCount(): Int = rows.size

    override fun getViewAt(position: Int): RemoteViews {
        val item = rows.getOrNull(position) ?: return RemoteViews(context.packageName, R.layout.widget_recent_row)
        val tx = item.transaction
        val title = tx.note.ifBlank {
            tx.payee.ifBlank { item.category?.name ?: "Entry" }
        }
        val catName = item.category?.name ?: if (tx.type == TransactionType.TRANSFER) "Transfer" else "Entry"
        val accName = item.account?.name ?: "Account"
        val dateText = dateFmt.format(Date(tx.timestamp))
        val amtColor = when (tx.type) {
            TransactionType.INCOME -> palette.incomeText
            TransactionType.EXPENSE -> palette.expenseText
            TransactionType.TRANSFER -> palette.primaryText
        }
        val fillIn = Intent().apply {
            putExtra(MainActivity.EXTRA_WIDGET_TX_ID, tx.id)
        }
        return RemoteViews(context.packageName, R.layout.widget_recent_row).apply {
            setTextViewText(R.id.row_title, title)
            setTextColor(R.id.row_title, palette.primaryText)
            setTextViewText(R.id.row_subtitle, "$catName • $accName • $dateText")
            setTextColor(R.id.row_subtitle, palette.secondaryText)
            setTextViewText(
                R.id.row_amount,
                WidgetDateHelper.formatWidgetAmount(tx.amount, settings, config.hideBalances)
            )
            setTextColor(R.id.row_amount, amtColor)
            setOnClickFillInIntent(R.id.row_root, fillIn)
        }
    }

    override fun getLoadingView(): RemoteViews? = null
    override fun getViewTypeCount(): Int = 1
    override fun getItemId(position: Int): Long = rows.getOrNull(position)?.transaction?.id ?: position.toLong()
    override fun hasStableIds(): Boolean = true
}
