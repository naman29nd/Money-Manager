package com.autoflow.moneymanager.ui.widget

import android.content.Context
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.ui.viewmodel.MainViewModel
import java.util.Calendar

enum class WidgetThemeMode(val label: String) {
    FOLLOW_APP("Follow App"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class WidgetAlphaMode(val label: String, val alphaPercent: Int) {
    SOLID_100("Solid (100%)", 100),
    FROSTED_80("Frosted (80%)", 80),
    TRANSLUCENT_50("Translucent (50%)", 50)
}

enum class QuickAddAction(val label: String, val shortLabel: String, val badgeText: String) {
    AUTO_BAR("Auto (Bar / 1x1 on resize)", "Auto", "+"),
    CASH_EXPENSE("Cash Expense", "Cash", "+"),
    EXPENSE("Expense", "Expense", "−"),
    INCOME("Income", "Income", "+"),
    TRANSFER("Transfer", "Transfer", "⇄"),
    BOOKMARKS("Bookmarks", "Saved", "★")
}

data class WidgetConfig(
    val themeMode: WidgetThemeMode = WidgetThemeMode.FOLLOW_APP,
    val alphaMode: WidgetAlphaMode = WidgetAlphaMode.SOLID_100,
    val hideBalances: Boolean = false,
    val quickAddAction: QuickAddAction = QuickAddAction.AUTO_BAR,
    val showTodaySpend: Boolean = true,
    val showPendingSmsBadge: Boolean = true,
    val selectedAccountIds: Set<Long> = emptySet(),
    val cashOnlyFeed: Boolean = true
)

object WidgetDateHelper {

    fun dayWindow(nowMs: Long = System.currentTimeMillis()): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val end = cal.timeInMillis - 1L
        return start to end
    }

    fun monthWindow(nowMs: Long = System.currentTimeMillis(), monthStartDay: Int = 1): Pair<Long, Long> {
        val safeStart = monthStartDay.coerceIn(1, 28)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        if (cal.get(Calendar.DAY_OF_MONTH) < safeStart) {
            cal.add(Calendar.MONTH, -1)
        }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, safeStart.coerceAtMost(maxDay))
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis
        cal.add(Calendar.MONTH, 1)
        val end = cal.timeInMillis - 1L
        return start to end
    }

    fun formatWidgetAmount(amount: Double, settings: AppSettings, hideBalances: Boolean): String {
        if (hideBalances) return "${settings.currencySymbol} ••••"
        return MainViewModel.formatMoney(amount, settings)
    }
}

object WidgetConfigPrefs {
    private const val PREFS_NAME = "money_widget_prefs"

    fun load(context: Context, appWidgetId: Int): WidgetConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val themeStr = prefs.getString("theme_$appWidgetId", WidgetThemeMode.FOLLOW_APP.name)
        val alphaStr = prefs.getString("alpha_$appWidgetId", WidgetAlphaMode.SOLID_100.name)
        val quickStr = prefs.getString("quick_$appWidgetId", QuickAddAction.AUTO_BAR.name)
        val accIdsStr = prefs.getString("accs_$appWidgetId", "") ?: ""
        val accIds = accIdsStr.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .toSet()

        return WidgetConfig(
            themeMode = runCatching { WidgetThemeMode.valueOf(themeStr ?: "") }.getOrDefault(WidgetThemeMode.FOLLOW_APP),
            alphaMode = runCatching { WidgetAlphaMode.valueOf(alphaStr ?: "") }.getOrDefault(WidgetAlphaMode.SOLID_100),
            hideBalances = prefs.getBoolean("hide_$appWidgetId", false),
            quickAddAction = runCatching { QuickAddAction.valueOf(quickStr ?: "") }.getOrDefault(QuickAddAction.AUTO_BAR),
            showTodaySpend = prefs.getBoolean("today_$appWidgetId", true),
            showPendingSmsBadge = prefs.getBoolean("pending_$appWidgetId", true),
            selectedAccountIds = accIds,
            cashOnlyFeed = prefs.getBoolean("cash_only_$appWidgetId", true)
        )
    }

    fun save(context: Context, appWidgetId: Int, config: WidgetConfig) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString("theme_$appWidgetId", config.themeMode.name)
            .putString("alpha_$appWidgetId", config.alphaMode.name)
            .putBoolean("hide_$appWidgetId", config.hideBalances)
            .putString("quick_$appWidgetId", config.quickAddAction.name)
            .putBoolean("today_$appWidgetId", config.showTodaySpend)
            .putBoolean("pending_$appWidgetId", config.showPendingSmsBadge)
            .putString("accs_$appWidgetId", config.selectedAccountIds.sorted().joinToString(","))
            .putBoolean("cash_only_$appWidgetId", config.cashOnlyFeed)
            .apply()
    }

    fun delete(context: Context, appWidgetId: Int) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove("theme_$appWidgetId")
            .remove("alpha_$appWidgetId")
            .remove("hide_$appWidgetId")
            .remove("quick_$appWidgetId")
            .remove("today_$appWidgetId")
            .remove("pending_$appWidgetId")
            .remove("accs_$appWidgetId")
            .remove("cash_only_$appWidgetId")
            .apply()
    }
}
