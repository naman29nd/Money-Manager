package com.autoflow.moneymanager

import android.app.Application
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.local.SettingsManager
import com.autoflow.moneymanager.data.repository.MoneyRepository
import com.autoflow.moneymanager.engine.DailyReminderScheduler
import com.autoflow.moneymanager.engine.memory.MerchantMemoryEngine
import com.autoflow.moneymanager.engine.notification.NotificationEngine

class MoneyManagerApp : Application() {

    lateinit var database: MoneyManagerDatabase
        private set

    lateinit var repository: MoneyRepository
        private set

    lateinit var settingsManager: SettingsManager
        private set

    lateinit var merchantMemoryEngine: MerchantMemoryEngine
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
        merchantMemoryEngine = MerchantMemoryEngine(repository)

        NotificationEngine.createNotificationChannel(this)
        DailyReminderScheduler.scheduleAll(this)
    }
}
