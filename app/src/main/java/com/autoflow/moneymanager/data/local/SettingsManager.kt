package com.autoflow.moneymanager.data.local

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

data class AppSettings(
    val currencySymbol: String = "$",
    val currencyIso: String = "USD",
    val currencyPositionLeft: Boolean = true,
    val decimalPlaces: Int = 2,
    val monthStartDay: Int = 1,
    val weekStartDay: Int = Calendar.SUNDAY,
    val defaultTransTab: Int = 0, // 0=Daily, 1=Calendar, 2=Monthly, 3=Total, 4=Note
    val themeColor: String = "RED", // RED, BLUE, BLACK, GREEN, PINK
    val darkMode: Boolean = false,
    val subcategoriesEnabled: Boolean = true,
    val invertColors: Boolean = false,
    val passcodePin: String? = null,
    val carryOverEnabled: Boolean = false,
    val transferAsExpense: Boolean = false,
    val autoSmsAlertsEnabled: Boolean = true,
    val showTimeInList: Boolean = true,
    val hasAcceptedTerms: Boolean = false,
    val upiNoteCaptureEnabled: Boolean = false,
    val customUpiPackages: Set<String> = emptySet()
)

data class CurrencyOption(
    val iso: String,
    val name: String,
    val symbol: String,
    val symbolLeft: Boolean = true,
    val decimals: Int = 2
)

val SUPPORTED_CURRENCIES = listOf(
    CurrencyOption("USD", "US Dollar", "$", true, 2),
    CurrencyOption("INR", "Indian Rupee", "₹", true, 2),
    CurrencyOption("EUR", "Euro", "€", true, 2),
    CurrencyOption("GBP", "British Pound", "£", true, 2),
    CurrencyOption("JPY", "Japanese Yen", "¥", true, 0),
    CurrencyOption("KRW", "South Korean Won", "₩", true, 0),
    CurrencyOption("CAD", "Canadian Dollar", "C$", true, 2),
    CurrencyOption("AUD", "Australian Dollar", "A$", true, 2),
    CurrencyOption("SGD", "Singapore Dollar", "S$", true, 2),
    CurrencyOption("AED", "UAE Dirham", "د.إ", true, 2),
    CurrencyOption("CNY", "Chinese Yuan", "¥", true, 2),
    CurrencyOption("CHF", "Swiss Franc", "CHF", true, 2),
    CurrencyOption("BRL", "Brazilian Real", "R$", true, 2),
    CurrencyOption("MXN", "Mexican Peso", "MX$", true, 2),
    CurrencyOption("IDR", "Indonesian Rupiah", "Rp", true, 0),
    CurrencyOption("MYR", "Malaysian Ringgit", "RM", true, 2),
    CurrencyOption("PHP", "Philippine Peso", "₱", true, 2),
    CurrencyOption("THB", "Thai Baht", "฿", true, 2),
    CurrencyOption("VND", "Vietnamese Dong", "₫", false, 0)
)

class SettingsManager(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("money_manager_settings", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private fun loadSettings(): AppSettings {
        return AppSettings(
            currencySymbol = prefs.getString("currency_symbol", "$") ?: "$",
            currencyIso = prefs.getString("currency_iso", "USD") ?: "USD",
            currencyPositionLeft = prefs.getBoolean("currency_left", true),
            decimalPlaces = prefs.getInt("decimal_places", 2),
            monthStartDay = prefs.getInt("month_start_day", 1).coerceIn(1, 28),
            weekStartDay = prefs.getInt("week_start_day", Calendar.SUNDAY),
            defaultTransTab = prefs.getInt("default_trans_tab", 0).coerceIn(0, 4),
            themeColor = prefs.getString("theme_color", "RED") ?: "RED",
            darkMode = prefs.getBoolean("dark_mode", false),
            subcategoriesEnabled = prefs.getBoolean("subcategories_enabled", true),
            invertColors = prefs.getBoolean("invert_colors", false),
            passcodePin = prefs.getString("passcode_pin", null),
            carryOverEnabled = prefs.getBoolean("carry_over_enabled", false),
            transferAsExpense = prefs.getBoolean("transfer_as_expense", false),
            autoSmsAlertsEnabled = prefs.getBoolean("auto_sms_alerts_enabled", true),
            showTimeInList = prefs.getBoolean("show_time_in_list", true),
            hasAcceptedTerms = prefs.getBoolean("has_accepted_terms", false),
            upiNoteCaptureEnabled = prefs.getBoolean("upi_note_capture_enabled", false),
            customUpiPackages = (prefs.getString("custom_upi_packages", "") ?: "")
                .split(",")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .toSet()
        )
    }

    fun update(transform: (AppSettings) -> AppSettings) {
        val next = transform(_settings.value)
        prefs.edit()
            .putString("currency_symbol", next.currencySymbol)
            .putString("currency_iso", next.currencyIso)
            .putBoolean("currency_left", next.currencyPositionLeft)
            .putInt("decimal_places", next.decimalPlaces)
            .putInt("month_start_day", next.monthStartDay)
            .putInt("week_start_day", next.weekStartDay)
            .putInt("default_trans_tab", next.defaultTransTab)
            .putString("theme_color", next.themeColor)
            .putBoolean("dark_mode", next.darkMode)
            .putBoolean("subcategories_enabled", next.subcategoriesEnabled)
            .putBoolean("invert_colors", next.invertColors)
            .apply {
                if (next.passcodePin == null) remove("passcode_pin")
                else putString("passcode_pin", next.passcodePin)
            }
            .putBoolean("carry_over_enabled", next.carryOverEnabled)
            .putBoolean("transfer_as_expense", next.transferAsExpense)
            .putBoolean("auto_sms_alerts_enabled", next.autoSmsAlertsEnabled)
            .putBoolean("show_time_in_list", next.showTimeInList)
            .putBoolean("has_accepted_terms", next.hasAcceptedTerms)
            .putBoolean("upi_note_capture_enabled", next.upiNoteCaptureEnabled)
            .putString("custom_upi_packages", next.customUpiPackages.sorted().joinToString(","))
            .apply()
        _settings.value = next
        com.autoflow.moneymanager.ui.widget.MoneyWidgetUpdater.refreshAll(appContext)
    }

    fun setCurrency(option: CurrencyOption) {
        update {
            it.copy(
                currencySymbol = option.symbol,
                currencyIso = option.iso,
                currencyPositionLeft = option.symbolLeft,
                decimalPlaces = option.decimals
            )
        }
    }

    fun resetToDefaults() {
        prefs.edit().clear().apply()
        _settings.value = loadSettings()
    }
}
