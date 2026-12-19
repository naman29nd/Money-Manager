package com.autoflow.moneymanager

import android.app.Application
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.local.SettingsManager
import com.autoflow.moneymanager.data.repository.MoneyRepository
import com.autoflow.moneymanager.engine.DailyReminderScheduler
import com.autoflow.moneymanager.engine.RepeatTransactionProcessor
import com.autoflow.moneymanager.engine.notification.NotificationEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class MoneyManagerApp : Application() {

    lateinit var database: MoneyManagerDatabase
        private set

    lateinit var repository: MoneyRepository
        private set

    lateinit var settingsManager: SettingsManager
        private set

    val merchantLearningEngine: com.autoflow.moneymanager.engine.MerchantLearningEngine
        get() = com.autoflow.moneymanager.engine.MerchantLearningEngine.getInstance(this)

    override fun onCreate() {
        super.onCreate()
        database = MoneyManagerDatabase.getDatabase(this)
        repository = MoneyRepository(database) {
            com.autoflow.moneymanager.ui.widget.MoneyWidgetUpdater.refreshAll(this)
        }
        settingsManager = SettingsManager(this)

        NotificationEngine.createNotificationChannel(this)
        DailyReminderScheduler.scheduleAll(this)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching {
                val prefs = getSharedPreferences("money_manager_maintenance", MODE_PRIVATE)
                if (!prefs.getBoolean("v1_0_11_balances_reconciled", false)) {
                    repository.recalculateAllAccountBalances()
                    prefs.edit().putBoolean("v1_0_11_balances_reconciled", true).apply()
                }
            }
            runCatching { RepeatTransactionProcessor.processDueRepeats(this@MoneyManagerApp) }
        }
    }
}
