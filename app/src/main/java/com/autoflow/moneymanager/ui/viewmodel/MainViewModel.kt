package com.autoflow.moneymanager.ui.viewmodel

import android.app.Application
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.autoflow.moneymanager.MoneyManagerApp
import com.autoflow.moneymanager.data.local.MoneyManagerDatabase
import com.autoflow.moneymanager.data.local.entity.MerchantRuleEntity
import com.autoflow.moneymanager.data.repository.ExpenseSplitSpec
import com.autoflow.moneymanager.engine.RepeatTransactionProcessor
import com.autoflow.moneymanager.data.local.AppSettings
import com.autoflow.moneymanager.data.local.CurrencyOption
import com.autoflow.moneymanager.data.local.SettingsManager
import com.autoflow.moneymanager.data.local.entity.AccountEntity
import com.autoflow.moneymanager.data.local.entity.AccountType
import com.autoflow.moneymanager.data.local.entity.BudgetEntity
import com.autoflow.moneymanager.data.local.entity.CategoryEntity
import com.autoflow.moneymanager.data.local.entity.NoteEntity
import com.autoflow.moneymanager.data.local.entity.TagEntity
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails
import com.autoflow.moneymanager.ui.model.AccountGroupSummary
import com.autoflow.moneymanager.ui.model.BottomNavTab
import com.autoflow.moneymanager.ui.model.BudgetProgressItem
import com.autoflow.moneymanager.ui.model.CalendarDayCell
import com.autoflow.moneymanager.ui.model.CategoryBreakdown
import com.autoflow.moneymanager.ui.model.DayTransactionGroup
import com.autoflow.moneymanager.ui.model.MonthlyBreakdownRow
import com.autoflow.moneymanager.ui.model.PeriodSummary
import com.autoflow.moneymanager.ui.model.StatsPeriodMode
import com.autoflow.moneymanager.ui.model.TotalOverviewData
import com.autoflow.moneymanager.ui.model.TransSubTab
import com.autoflow.moneymanager.ui.model.TransactionFilter
import com.autoflow.moneymanager.ui.model.WeeklyBreakdownRow
import com.autoflow.moneymanager.util.AmountFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as MoneyManagerApp
    private val repository = app.repository
    val settingsManager: SettingsManager = app.settingsManager

    val settings: StateFlow<AppSettings> = settingsManager.settings

    // Navigation state
    private val _selectedBottomTab = MutableStateFlow(BottomNavTab.TRANS)
    val selectedBottomTab: StateFlow<BottomNavTab> = _selectedBottomTab.asStateFlow()

    private val _selectedTransTab = MutableStateFlow(
        TransSubTab.entries.getOrElse(settingsManager.settings.value.defaultTransTab) { TransSubTab.DAILY }
    )
    val selectedTransTab: StateFlow<TransSubTab> = _selectedTransTab.asStateFlow()

    // Active Month / Year anchor
    private val _selectedMonthCal = MutableStateFlow(Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    })
    val selectedMonthCal: StateFlow<Calendar> = _selectedMonthCal.asStateFlow()

    // Stats period state
    private val _statsPeriodMode = MutableStateFlow(StatsPeriodMode.MONTHLY)
    val statsPeriodMode: StateFlow<StatsPeriodMode> = _statsPeriodMode.asStateFlow()

    private val _statsWeekOffset = MutableStateFlow(0)
    val statsWeekOffset: StateFlow<Int> = _statsWeekOffset.asStateFlow()

    private val _statsSelectedType = MutableStateFlow(TransactionType.EXPENSE)
    val statsSelectedType: StateFlow<TransactionType> = _statsSelectedType.asStateFlow()

    // Filter state
    private val _filter = MutableStateFlow(TransactionFilter())
    val filter: StateFlow<TransactionFilter> = _filter.asStateFlow()

    // Selected calendar day for popup sheet
    private val _selectedCalendarDay = MutableStateFlow<CalendarDayCell?>(null)
    val selectedCalendarDay: StateFlow<CalendarDayCell?> = _selectedCalendarDay.asStateFlow()

    // Multi-select mode on Daily / Search
    private val _multiSelectIds = MutableStateFlow<Set<Long>>(emptySet())
    val multiSelectIds: StateFlow<Set<Long>> = _multiSelectIds.asStateFlow()

    // Full-screen Add/Edit Transaction sheet state (null = closed)
    private val _isEntryScreenOpen = MutableStateFlow(false)
    val isEntryScreenOpen: StateFlow<Boolean> = _isEntryScreenOpen.asStateFlow()

    private val _editingTransaction = MutableStateFlow<TransactionWithDetails?>(null)
    val editingTransaction: StateFlow<TransactionWithDetails?> = _editingTransaction.asStateFlow()

    private val _entryInitialType = MutableStateFlow(TransactionType.EXPENSE)
    val entryInitialType: StateFlow<TransactionType> = _entryInitialType.asStateFlow()

    private val _entryInitialTimestamp = MutableStateFlow<Long?>(null)
    val entryInitialTimestamp: StateFlow<Long?> = _entryInitialTimestamp.asStateFlow()

    private val _entryInitialAccountId = MutableStateFlow<Long?>(null)
    val entryInitialAccountId: StateFlow<Long?> = _entryInitialAccountId.asStateFlow()

    private val _entryInitialToAccountId = MutableStateFlow<Long?>(null)
    val entryInitialToAccountId: StateFlow<Long?> = _entryInitialToAccountId.asStateFlow()

    // Passcode lock gate
    private val _isLocked = MutableStateFlow(!settingsManager.settings.value.passcodePin.isNullOrEmpty())
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    // Raw DB flows
    val accounts: StateFlow<List<AccountEntity>> = repository.allAccounts
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val categories: StateFlow<List<CategoryEntity>> = repository.allCategories
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allTransactions: StateFlow<List<TransactionWithDetails>> = repository.allTransactions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val bookmarkedTransactions: StateFlow<List<TransactionWithDetails>> = repository.bookmarkedTransactions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allBudgets: StateFlow<List<BudgetEntity>> = repository.allBudgets
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allNotes: StateFlow<List<NoteEntity>> = repository.allNotes
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allTags: StateFlow<List<TagEntity>> = repository.allTags
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val merchantRules: StateFlow<List<com.autoflow.moneymanager.data.local.entity.MerchantRuleEntity>> = repository.allRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val pendingTransactions: StateFlow<List<TransactionWithDetails>> = repository.pendingTransactions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Filtered transactions for selected month (respects monthStartDay!)
    val periodTransactions: StateFlow<List<TransactionWithDetails>> = combine(
        allTransactions,
        _selectedMonthCal,
        settings,
        _filter
    ) { all, monthCal, cfg, flt ->
        val (startMs, endMs) = getBillingPeriodBounds(monthCal, cfg.monthStartDay)
        all.filter { item ->
            val ts = item.transaction.timestamp
            ts in startMs..endMs && item.transaction.isConfirmed && matchesFilter(item, flt)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Daily grouped transactions
    val dailyGroups: StateFlow<List<DayTransactionGroup>> = periodTransactions
        .combine(settings) { txs, cfg ->
            buildDailyGroups(txs, cfg.transferAsExpense)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Period summary bar for Trans. (Monthly for Daily/Calendar/Total, Yearly for Monthly tab!)
    val transPeriodSummary: StateFlow<PeriodSummary> = combine(
        allTransactions,
        _selectedMonthCal,
        _selectedTransTab,
        settings,
        _filter
    ) { all, monthCal, subTab, cfg, flt ->
        val (startMs, endMs) = if (subTab == TransSubTab.MONTHLY) {
            getYearBounds(monthCal.get(Calendar.YEAR), cfg.monthStartDay)
        } else {
            getBillingPeriodBounds(monthCal, cfg.monthStartDay)
        }
        val filtered = all.filter {
            it.transaction.timestamp in startMs..endMs &&
                it.transaction.isConfirmed &&
                matchesFilter(it, flt)
        }
        val income = filtered.filter { it.transaction.type == TransactionType.INCOME }
            .sumOf { it.transaction.amount }
        val expense = filtered.filter { it.transaction.type == TransactionType.EXPENSE }
            .sumOf { it.transaction.amount } +
            (if (cfg.transferAsExpense) filtered.filter { it.transaction.type == TransactionType.TRANSFER }.sumOf { it.transaction.amount } else 0.0)
        PeriodSummary(income = income, expense = expense, total = income - expense)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PeriodSummary())

    // Calendar grid cells (42 cells / 6 weeks)
    val calendarCells: StateFlow<List<CalendarDayCell>> = combine(
        allTransactions,
        _selectedMonthCal,
        settings,
        _filter
    ) { all, monthCal, cfg, flt ->
        buildCalendarCells(
            txs = all.filter { it.transaction.isConfirmed && matchesFilter(it, flt) },
            monthCal = monthCal,
            weekStartDay = cfg.weekStartDay,
            transferAsExpense = cfg.transferAsExpense
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Monthly 12-month summary for selected year
    val monthlyBreakdown: StateFlow<List<MonthlyBreakdownRow>> = combine(
        allTransactions,
        _selectedMonthCal,
        settings,
        _filter
    ) { all, monthCal, cfg, flt ->
        buildMonthlyBreakdown(
            year = monthCal.get(Calendar.YEAR),
            monthStartDay = cfg.monthStartDay,
            txs = all.filter { it.transaction.isConfirmed && matchesFilter(it, flt) },
            transferAsExpense = cfg.transferAsExpense
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Total Tab data
    val totalOverviewData: StateFlow<TotalOverviewData> = combine(
        allTransactions,
        categories,
        allBudgets,
        _selectedMonthCal,
        settings
    ) { all, cats, budgets, monthCal, cfg ->
        buildTotalOverview(all, cats, budgets, monthCal, cfg)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        TotalOverviewData("", 100, 0.0, 0.0, 0.0, null, emptyList())
    )

    // Stats Breakdown
    val statsPeriodLabel: StateFlow<String> = combine(
        _selectedMonthCal,
        _statsPeriodMode,
        _statsWeekOffset,
        settings
    ) { monthCal, mode, weekOff, cfg ->
        when (mode) {
            StatsPeriodMode.MONTHLY -> SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(monthCal.time)
            StatsPeriodMode.ANNUALLY -> monthCal.get(Calendar.YEAR).toString()
            StatsPeriodMode.WEEKLY -> {
                val (s, e) = getWeekBounds(weekOff, cfg.weekStartDay)
                val fmt = SimpleDateFormat("dd.MM", Locale.ENGLISH)
                "${fmt.format(Date(s))} ~ ${fmt.format(Date(e))}"
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    val statsFilteredTransactions: StateFlow<List<TransactionWithDetails>> = combine(
        allTransactions,
        _selectedMonthCal,
        _statsPeriodMode,
        _statsWeekOffset,
        settings
    ) { all, monthCal, mode, weekOff, cfg ->
        val (s, e) = when (mode) {
            StatsPeriodMode.MONTHLY -> getBillingPeriodBounds(monthCal, cfg.monthStartDay)
            StatsPeriodMode.ANNUALLY -> getYearBounds(monthCal.get(Calendar.YEAR), cfg.monthStartDay)
            StatsPeriodMode.WEEKLY -> getWeekBounds(weekOff, cfg.weekStartDay)
        }
        all.filter { it.transaction.isConfirmed && it.transaction.timestamp in s..e }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val statsTotalIncome: StateFlow<Double> = statsFilteredTransactions.combine(settings) { list, _ ->
        list.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val statsTotalExpense: StateFlow<Double> = statsFilteredTransactions.combine(settings) { list, cfg ->
        sumExpenses(list, cfg.transferAsExpense)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val statsBreakdown: StateFlow<List<CategoryBreakdown>> = combine(
        statsFilteredTransactions,
        _statsSelectedType,
        categories
    ) { list, type, allCats ->
        val byType = list.filter { it.transaction.type == type }
        val grandTotal = byType.sumOf { it.transaction.amount }
        val catMap = allCats.associateBy { it.id }

        byType.groupBy { it.transaction.categoryId }
            .mapNotNull { (catId, items) ->
                val cat = catMap[catId] ?: items.firstOrNull()?.category ?: return@mapNotNull null
                val amt = items.sumOf { it.transaction.amount }
                val pct = if (grandTotal > 0) (amt / grandTotal) * 100.0 else 0.0
                CategoryBreakdown(
                    category = cat,
                    amount = amt,
                    percentage = pct,
                    transactionCount = items.size,
                    transactions = items
                )
            }
            .sortedByDescending { it.amount }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Accounts tab totals & grouped rows
    val accountGroupSummaries: StateFlow<List<AccountGroupSummary>> = accounts.combine(settings) { list, _ ->
        val visible = list.filter { !it.isHidden }
        val groupOrder = listOf(
            "Cash", "Accounts", "Card", "Debit Card", "Savings",
            "Top-Up/Prepaid", "Investments", "Overdrafts", "Loan", "Insurance", "Others"
        )
        visible.groupBy { it.groupName.ifBlank { it.type.defaultGroupName } }
            .entries
            .sortedWith(compareBy { entry ->
                val idx = groupOrder.indexOf(entry.key)
                if (idx >= 0) idx else 999
            })
            .map { (gName, accs) ->
                AccountGroupSummary(
                    groupName = gName,
                    netTotal = accs.filter { it.includeInTotals }.sumOf { it.balance },
                    accounts = accs
                )
            }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val assetsTotal: StateFlow<Double> = accounts.combine(settings) { list, _ ->
        list.filter { it.includeInTotals && it.balance > 0 }.sumOf { it.balance }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val liabilitiesTotal: StateFlow<Double> = accounts.combine(settings) { list, _ ->
        list.filter { it.includeInTotals && it.balance < 0 }.sumOf { abs(it.balance) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // Autocomplete distinct notes
    val recentNotes: StateFlow<List<String>> = allTransactions.combine(settings) { txs, _ ->
        txs.mapNotNull { it.transaction.note.trim().takeIf { n -> n.isNotEmpty() } }.distinct().take(40)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Navigation & Controls
    fun selectBottomTab(tab: BottomNavTab) {
        _multiSelectIds.value = emptySet()
        _selectedBottomTab.value = tab
    }

    fun selectTransTab(tab: TransSubTab) {
        _multiSelectIds.value = emptySet()
        _selectedTransTab.value = tab
    }

    fun previousPeriod() {
        _multiSelectIds.value = emptySet()
        if (_selectedBottomTab.value == BottomNavTab.STATS && _statsPeriodMode.value == StatsPeriodMode.WEEKLY) {
            _statsWeekOffset.value -= 1
            return
        }
        val stepField = if (
            (_selectedBottomTab.value == BottomNavTab.TRANS && _selectedTransTab.value == TransSubTab.MONTHLY) ||
            (_selectedBottomTab.value == BottomNavTab.STATS && _statsPeriodMode.value == StatsPeriodMode.ANNUALLY)
        ) Calendar.YEAR else Calendar.MONTH
        _selectedMonthCal.value = (_selectedMonthCal.value.clone() as Calendar).apply {
            add(stepField, -1)
        }
    }

    fun nextPeriod() {
        _multiSelectIds.value = emptySet()
        if (_selectedBottomTab.value == BottomNavTab.STATS && _statsPeriodMode.value == StatsPeriodMode.WEEKLY) {
            _statsWeekOffset.value += 1
            return
        }
        val stepField = if (
            (_selectedBottomTab.value == BottomNavTab.TRANS && _selectedTransTab.value == TransSubTab.MONTHLY) ||
            (_selectedBottomTab.value == BottomNavTab.STATS && _statsPeriodMode.value == StatsPeriodMode.ANNUALLY)
        ) Calendar.YEAR else Calendar.MONTH
        _selectedMonthCal.value = (_selectedMonthCal.value.clone() as Calendar).apply {
            add(stepField, 1)
        }
    }

    fun jumpToMonthYear(year: Int, monthZeroBased: Int) {
        _multiSelectIds.value = emptySet()
        _selectedMonthCal.value = (_selectedMonthCal.value.clone() as Calendar).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthZeroBased)
            set(Calendar.DAY_OF_MONTH, 1)
        }
    }

    fun setStatsPeriodMode(mode: StatsPeriodMode) {
        _statsPeriodMode.value = mode
        if (mode == StatsPeriodMode.WEEKLY) _statsWeekOffset.value = 0
    }

    fun setStatsSelectedType(type: TransactionType) {
        _statsSelectedType.value = type
    }

    fun updateFilter(newFilter: TransactionFilter) {
        _filter.value = newFilter
    }

    fun clearFilter() {
        _filter.value = TransactionFilter()
    }

    fun selectCalendarDay(cell: CalendarDayCell?) {
        _selectedCalendarDay.value = cell
    }

    // Multi-select
    fun toggleMultiSelect(id: Long) {
        val current = _multiSelectIds.value
        _multiSelectIds.value = if (id in current) current - id else current + id
    }

    fun toggleDateMultiSelect(ids: List<Long>) {
        _multiSelectIds.value = toggleDateSelection(_multiSelectIds.value, ids)
    }

    fun selectAllMulti(ids: List<Long>) {
        _multiSelectIds.value = toggleAllSelection(_multiSelectIds.value, ids)
    }

    fun clearMultiSelect() {
        _multiSelectIds.value = emptySet()
    }

    fun deleteSelectedTransactions() {
        val ids = _multiSelectIds.value.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.deleteTransactionsByIds(ids)
            _multiSelectIds.value = emptySet()
        }
    }

    // Entry Screen actions
    fun openNewTransaction(
        type: TransactionType = TransactionType.EXPENSE,
        timestamp: Long? = null,
        accountId: Long? = null,
        toAccountId: Long? = null
    ) {
        _editingTransaction.value = null
        _entryInitialType.value = type
        _entryInitialTimestamp.value = timestamp
        _entryInitialAccountId.value = accountId
        _entryInitialToAccountId.value = toAccountId
        _isEntryScreenOpen.value = true
    }

    fun openEditTransaction(tx: TransactionWithDetails) {
        _editingTransaction.value = tx
        _entryInitialType.value = tx.transaction.type
        _entryInitialTimestamp.value = tx.transaction.timestamp
        _entryInitialAccountId.value = tx.transaction.accountId
        _entryInitialToAccountId.value = tx.transaction.toAccountId
        _isEntryScreenOpen.value = true
    }

    fun openTransactionById(txId: Long) {
        viewModelScope.launch {
            val found = repository.getTransactionById(txId)
            if (found != null) {
                openEditTransaction(found)
            }
        }
    }

    fun openDuplicateTransaction(tx: TransactionWithDetails) {
        val cloned = tx.copy(transaction = tx.transaction.copy(id = 0L, timestamp = System.currentTimeMillis()))
        _editingTransaction.value = cloned
        _entryInitialType.value = cloned.transaction.type
        _entryInitialTimestamp.value = cloned.transaction.timestamp
        _entryInitialAccountId.value = cloned.transaction.accountId
        _entryInitialToAccountId.value = cloned.transaction.toAccountId
        _isEntryScreenOpen.value = true
    }

    fun closeEntryScreen() {
        _isEntryScreenOpen.value = false
        _editingTransaction.value = null
    }

    fun saveTransaction(
        existingTx: TransactionEntity?,
        type: TransactionType,
        amount: Double,
        accountId: Long,
        toAccountId: Long?,
        categoryId: Long,
        subcategoryName: String?,
        feeAmount: Double,
        note: String,
        description: String,
        tags: String,
        photoUri: String?,
        repeatType: String,
        installmentMonths: Int,
        isBookmarked: Boolean,
        timestamp: Long,
        splitSpec: ExpenseSplitSpec? = null
    ) {
        viewModelScope.launch {
            val wasPending = existingTx != null && existingTx.id != 0L && !existingTx.isConfirmed
            val resolvedPayee = existingTx?.payee?.takeIf { it.isNotBlank() } ?: note.trim()
            if (splitSpec != null && type == TransactionType.EXPENSE && splitSpec.myAmount > 0.0 && splitSpec.othersAmount > 0.0) {
                val myTx = TransactionEntity(
                    id = existingTx?.id ?: 0L,
                    type = TransactionType.EXPENSE,
                    amount = splitSpec.myAmount,
                    accountId = accountId,
                    toAccountId = null,
                    categoryId = categoryId,
                    payee = resolvedPayee,
                    note = note.trim(),
                    timestamp = timestamp,
                    smsRaw = existingTx?.smsRaw,
                    smsSender = existingTx?.smsSender,
                    isAutoDetected = existingTx?.isAutoDetected ?: false,
                    isConfirmed = true,
                    subcategoryName = subcategoryName,
                    feeAmount = 0.0,
                    currencySymbol = settings.value.currencySymbol,
                    description = description.trim(),
                    tags = tags.trim(),
                    photoUri = photoUri,
                    repeatType = "NONE",
                    installmentMonths = 1,
                    isBookmarked = isBookmarked
                )
                val othersDefaultNote = splitSpec.othersNote.trim().ifBlank {
                    val base = note.trim()
                    if (base.isNotBlank()) "$base (Others)" else "Paid for others"
                }
                val othersTx = TransactionEntity(
                    id = 0L,
                    type = TransactionType.EXPENSE,
                    amount = splitSpec.othersAmount,
                    accountId = accountId,
                    toAccountId = null,
                    categoryId = splitSpec.othersCategoryId,
                    payee = resolvedPayee,
                    note = othersDefaultNote,
                    timestamp = timestamp,
                    smsRaw = null,
                    smsSender = null,
                    isAutoDetected = existingTx?.isAutoDetected ?: false,
                    isConfirmed = true,
                    subcategoryName = splitSpec.othersSubcategoryName,
                    feeAmount = 0.0,
                    currencySymbol = settings.value.currencySymbol,
                    description = description.trim(),
                    tags = tags.trim(),
                    photoUri = null,
                    repeatType = "NONE",
                    installmentMonths = 1,
                    isBookmarked = false
                )
                repository.saveSplitTransactions(
                    oldTx = existingTx?.takeIf { it.id != 0L },
                    myTx = myTx,
                    othersTx = othersTx
                )
            } else {
                val newTx = TransactionEntity(
                    id = existingTx?.id ?: 0L,
                    type = type,
                    amount = amount,
                    accountId = accountId,
                    toAccountId = if (type == TransactionType.TRANSFER) toAccountId else null,
                    categoryId = categoryId,
                    payee = resolvedPayee,
                    note = note.trim(),
                    timestamp = timestamp,
                    smsRaw = existingTx?.smsRaw,
                    smsSender = existingTx?.smsSender,
                    isAutoDetected = existingTx?.isAutoDetected ?: false,
                    isConfirmed = true,
                    subcategoryName = subcategoryName,
                    feeAmount = feeAmount,
                    currencySymbol = settings.value.currencySymbol,
                    description = description.trim(),
                    tags = tags.trim(),
                    photoUri = photoUri,
                    repeatType = repeatType,
                    installmentMonths = installmentMonths,
                    isBookmarked = isBookmarked
                )
                if (existingTx != null && existingTx.id != 0L) {
                    repository.updateTransaction(existingTx, newTx)
                } else {
                    repository.saveTransaction(newTx)
                }
            }
            if (wasPending && type != TransactionType.TRANSFER) {
                app.merchantLearningEngine.learnRule(
                    merchant = resolvedPayee.ifBlank { note.trim() },
                    categoryId = categoryId,
                    accountId = accountId,
                    defaultNote = note.trim(),
                    subcategoryName = subcategoryName,
                    lastAmount = amount
                )
            }
        }
    }

    fun toggleBookmark(tx: TransactionEntity) {
        viewModelScope.launch { repository.toggleBookmark(tx) }
    }

    fun deleteTransaction(tx: TransactionEntity) {
        viewModelScope.launch { repository.deleteTransaction(tx) }
    }

    // Accounts CRUD
    fun addAccount(account: AccountEntity) {
        viewModelScope.launch { repository.addAccount(account) }
    }

    fun updateAccount(account: AccountEntity, recordDifference: Boolean = false) {
        viewModelScope.launch { repository.updateAccount(account, recordDifference) }
    }

    fun deleteAccount(account: AccountEntity) {
        viewModelScope.launch { repository.deleteAccount(account) }
    }

    // Categories CRUD
    fun addCategory(name: String, icon: String, type: TransactionType, parentId: Long? = null, colorHex: Long = 0xFFFF603B) {
        viewModelScope.launch {
            val nextSeq = (categories.value
                .filter { it.type == type && it.parentId == parentId }
                .maxOfOrNull { it.orderSeq } ?: 0) + 1
            repository.addCategory(
                CategoryEntity(
                    name = name.trim(),
                    icon = icon.trim(),
                    type = type,
                    parentId = parentId,
                    orderSeq = nextSeq,
                    colorHex = colorHex
                )
            )
        }
    }

    fun updateCategory(cat: CategoryEntity) {
        viewModelScope.launch { repository.updateCategory(cat.copy(name = cat.name.trim(), icon = cat.icon.trim())) }
    }

    fun reorderCategories(reorderedSubset: List<CategoryEntity>) {
        if (reorderedSubset.isEmpty()) return
        val updated = computeReorderedCategories(reorderedSubset)
        viewModelScope.launch { repository.reorderCategories(updated) }
    }

    fun deleteCategory(cat: CategoryEntity) {
        viewModelScope.launch { repository.deleteCategory(cat) }
    }

    // Budgets
    fun saveBudget(categoryId: Long?, amount: Double, type: TransactionType = TransactionType.EXPENSE) {
        viewModelScope.launch {
            val existing = allBudgets.value.firstOrNull { it.categoryId == categoryId && it.type == type }
            if (amount <= 0.0) {
                existing?.let { repository.deleteBudget(it.id) }
            } else {
                repository.upsertBudget(
                    BudgetEntity(
                        id = existing?.id ?: 0L,
                        categoryId = categoryId,
                        type = type,
                        amount = amount,
                        periodType = "MONTHLY"
                    )
                )
            }
        }
    }

    fun deleteBudget(id: Long) {
        viewModelScope.launch { repository.deleteBudget(id) }
    }

    // Notes
    fun saveNote(note: NoteEntity) {
        viewModelScope.launch { repository.upsertNote(note.copy(updatedAt = System.currentTimeMillis())) }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch { repository.deleteNote(id) }
    }

    // Tags
    fun addTag(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.insertTag(name) }
    }

    fun deleteTag(id: Long) {
        viewModelScope.launch { repository.deleteTag(id) }
    }

    fun deleteRule(id: Long) {
        viewModelScope.launch { repository.deleteRule(id) }
    }

    fun acceptTerms() {
        settingsManager.update { it.copy(hasAcceptedTerms = true) }
    }

    fun ignorePendingSms(item: TransactionWithDetails) {
        viewModelScope.launch {
            repository.deleteTransaction(item.transaction)
            val merchant = item.transaction.payee.ifBlank { item.transaction.note }
            if (merchant.isNotBlank()) {
                app.merchantLearningEngine.markIgnored(merchant)
            }
        }
    }

    fun ignorePendingSmsOnce(item: TransactionWithDetails) {
        viewModelScope.launch {
            repository.deleteTransaction(item.transaction)
        }
    }

    fun setAccountIgnoreAutoSms(account: AccountEntity, ignore: Boolean) {
        viewModelScope.launch {
            repository.updateAccount(account.copy(ignoreAutoSms = ignore))
        }
    }

    fun ignoreAccountSuffixFromPending(item: TransactionWithDetails, suffix: String) {
        viewModelScope.launch {
            repository.deleteTransaction(item.transaction)
            val acc = item.account
            val cleanSuffix = suffix.filter { it.isDigit() }
            if (acc != null && acc.accountNumberSuffix?.filter { it.isDigit() } == cleanSuffix) {
                repository.updateAccount(acc.copy(ignoreAutoSms = true))
            } else {
                val isCard = acc?.type == AccountType.CARD
                val label = if (isCard) "Card XX$cleanSuffix" else "Bank A/c XX$cleanSuffix"
                settingsManager.addIgnoredSmsSource(cleanSuffix, label = label, isCard = isCard)
            }
        }
    }

    fun linkAccountSuffix(accountId: Long, suffix: String) {
        viewModelScope.launch {
            repository.linkAccountSuffixIfEmpty(accountId, suffix)
        }
    }

    // Settings & Lock
    fun setCurrency(option: CurrencyOption) {
        settingsManager.setCurrency(option)
    }

    fun unlockWithPin(pin: String): Boolean {
        val saved = settings.value.passcodePin
        return if (saved == null || saved == pin) {
            _isLocked.value = false
            true
        } else false
    }

    fun setPasscode(pin: String?) {
        settingsManager.update { it.copy(passcodePin = pin) }
    }

    fun resetAllData() {
        viewModelScope.launch {
            repository.resetAllData()
            RepeatTransactionProcessor.clearState(app)
            settingsManager.resetToDefaults()
            _filter.value = TransactionFilter()
            _multiSelectIds.value = emptySet()
        }
    }

    // CSV / Excel Export & JSON Backup
    suspend fun exportExcelCsv(): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val sb = StringBuilder()
            sb.appendLine("Period,Accounts,Category,Subcategory,Note,Amount,Income/Expense,Description,Tags")
            val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ENGLISH)
            val rows = allTransactions.value.filter { it.transaction.isConfirmed }
            for (item in rows) {
                val tx = item.transaction
                val accName = when (tx.type) {
                    TransactionType.TRANSFER -> "${item.account?.name.orEmpty()} -> ${item.toAccount?.name.orEmpty()}"
                    else -> item.account?.name.orEmpty()
                }
                val typeStr = when (tx.type) {
                    TransactionType.INCOME -> "Income"
                    TransactionType.EXPENSE -> "Expense"
                    TransactionType.TRANSFER -> "Transfer"
                }
                fun esc(v: String) = "\"${v.replace("\"", "\"\"")}\""
                sb.appendLine(
                    listOf(
                        esc(fmt.format(Date(tx.timestamp))),
                        esc(accName),
                        esc(item.category?.name.orEmpty()),
                        esc(tx.subcategoryName.orEmpty()),
                        esc(tx.note),
                        tx.amount.toString(),
                        esc(typeStr),
                        esc(tx.description),
                        esc(tx.tags)
                    ).joinToString(",")
                )
            }
            val fileName = "MoneyManager_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ENGLISH).format(Date())}.csv"
            saveExportFile(fileName, "text/csv", sb.toString())
        }
    }

    suspend fun exportBackupJson(): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject()
            root.put("version", 2)
            root.put("exportedAt", System.currentTimeMillis())

            val accArr = JSONArray()
            accounts.value.forEach { a ->
                accArr.put(JSONObject().apply {
                    put("id", a.id)
                    put("name", a.name)
                    put("type", a.type.name)
                    put("groupName", a.groupName)
                    put("balance", a.balance)
                    put("initialAmount", a.initialAmount)
                    put("currency", a.currency)
                    put("isDefault", a.isDefault)
                    put("includeInTotals", a.includeInTotals)
                    put("isHidden", a.isHidden)
                    put("accountNumberSuffix", a.accountNumberSuffix ?: "")
                    put("ignoreAutoSms", a.ignoreAutoSms)
                    put("orderSeq", a.orderSeq)
                    put("settlementDay", a.settlementDay ?: JSONObject.NULL)
                    put("paymentDay", a.paymentDay ?: JSONObject.NULL)
                    put("description", a.description)
                })
            }
            root.put("accounts", accArr)

            val catArr = JSONArray()
            val catById = categories.value.associateBy { it.id }
            val catNameById = catById.mapValues { it.value.name }
            categories.value.forEach { c ->
                catArr.put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("icon", c.icon)
                    put("type", c.type.name)
                    put("parentId", c.parentId ?: JSONObject.NULL)
                    put("orderSeq", c.orderSeq)
                    put("colorHex", c.colorHex)
                })
            }
            root.put("categories", catArr)

            val budgetArr = JSONArray()
            allBudgets.value.forEach { b ->
                budgetArr.put(JSONObject().apply {
                    put("categoryName", b.categoryId?.let { catNameById[it] } ?: "")
                    put("type", b.type.name)
                    put("amount", b.amount)
                    put("periodType", b.periodType)
                })
            }
            root.put("budgets", budgetArr)

            val tagArr = JSONArray()
            allTags.value.forEach { tg ->
                tagArr.put(JSONObject().apply {
                    put("name", tg.name)
                    put("orderSeq", tg.orderSeq)
                })
            }
            root.put("tags", tagArr)

            val ruleArr = JSONArray()
            repository.getAllRulesList().forEach { r ->
                ruleArr.put(JSONObject().apply {
                    put("merchantPattern", r.merchantPattern)
                    put("categoryName", catNameById[r.categoryId] ?: "Other")
                    put("categoryType", catById[r.categoryId]?.type?.name ?: TransactionType.EXPENSE.name)
                    put("accountName", r.defaultAccountId?.let { id -> accounts.value.firstOrNull { it.id == id }?.name } ?: "")
                    put("hitCount", r.hitCount)
                    put("isIgnored", r.isIgnored)
                    put("defaultNote", r.defaultNote)
                    put("subcategoryName", r.subcategoryName ?: "")
                    put("lastAmount", r.lastAmount ?: JSONObject.NULL)
                })
            }
            root.put("merchantRules", ruleArr)

            val txArr = JSONArray()
            allTransactions.value.filter { it.transaction.isConfirmed }.forEach { d ->
                val t = d.transaction
                txArr.put(JSONObject().apply {
                    put("type", t.type.name)
                    put("amount", t.amount)
                    put("accountName", d.account?.name ?: "Cash")
                    put("toAccountName", d.toAccount?.name ?: "")
                    put("categoryName", d.category?.name ?: "Other")
                    put("subcategoryName", t.subcategoryName ?: "")
                    put("feeAmount", t.feeAmount)
                    put("currencySymbol", t.currencySymbol)
                    put("note", t.note)
                    put("description", t.description)
                    put("tags", t.tags)
                    put("timestamp", t.timestamp)
                    put("repeatType", t.repeatType)
                    put("installmentMonths", t.installmentMonths)
                    put("isBookmarked", t.isBookmarked)
                })
            }
            root.put("transactions", txArr)

            val noteArr = JSONArray()
            allNotes.value.forEach { n ->
                noteArr.put(JSONObject().apply {
                    put("title", n.title)
                    put("content", n.content)
                    put("colorHex", n.colorHex)
                    put("isPinned", n.isPinned)
                    put("timestamp", n.timestamp)
                })
            }
            root.put("notes", noteArr)

            val fileName = "MoneyManager_Backup_${SimpleDateFormat("yyyyMMdd_HHmm", Locale.ENGLISH).format(Date())}.json"
            saveExportFile(fileName, "application/json", root.toString(2))
        }
    }

    suspend fun importMmbakBackup(uri: Uri): Result<com.autoflow.moneymanager.data.backup.MmbakImportResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                com.autoflow.moneymanager.data.backup.RealbyteMmbakImporter.importFromUri(
                    context = app,
                    uri = uri,
                    roomDb = app.database,
                    settingsManager = settingsManager
                ).also {
                    RepeatTransactionProcessor.clearState(app)
                    com.autoflow.moneymanager.ui.widget.MoneyWidgetUpdater.refreshAll(app)
                }
            }
        }

    suspend fun importBackupJson(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val content = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Cannot read backup file")
            val root = JSONObject(content)
            val txArr = root.optJSONArray("transactions") ?: JSONArray()
            val accArr = root.optJSONArray("accounts") ?: JSONArray()
            val catArr = root.optJSONArray("categories")
            val budgetArr = root.optJSONArray("budgets")
            val tagArr = root.optJSONArray("tags")
            val ruleArr = root.optJSONArray("merchantRules")
            val noteArr = root.optJSONArray("notes")
            val defaultSym = settings.value.currencySymbol

            var importedCount = 0
            app.database.withTransaction {
                val accDao = app.database.accountDao()
                val catDao = app.database.categoryDao()
                val txDao = app.database.transactionDao()
                val budgetDao = app.database.budgetDao()
                val noteDao = app.database.noteDao()
                val tagDao = app.database.tagDao()
                val ruleDao = app.database.merchantRuleDao()

                // Full clean restore so restoring never duplicates entries or doubles balances
                txDao.deleteAll()
                budgetDao.deleteAll()
                noteDao.deleteAll()
                tagDao.deleteAll()
                ruleDao.deleteAll()
                accDao.deleteAll()
                catDao.deleteAll()

                // 1. Restore categories (or seed defaults for legacy v1 backups without categories)
                val catIdByOldId = mutableMapOf<Long, Long>()
                if (catArr != null && catArr.length() > 0) {
                    val mainDefs = mutableListOf<JSONObject>()
                    val subDefs = mutableListOf<JSONObject>()
                    for (i in 0 until catArr.length()) {
                        val obj = catArr.getJSONObject(i)
                        if (obj.isNull("parentId")) mainDefs.add(obj) else subDefs.add(obj)
                    }
                    for (obj in mainDefs) {
                        val oldId = obj.optLong("id", 0L)
                        val type = runCatching { TransactionType.valueOf(obj.optString("type", "EXPENSE")) }
                            .getOrDefault(TransactionType.EXPENSE)
                        val newId = catDao.insert(
                            CategoryEntity(
                                name = obj.optString("name", "Other"),
                                icon = obj.optString("icon", ""),
                                type = type,
                                parentId = null,
                                orderSeq = obj.optInt("orderSeq", 0),
                                colorHex = obj.optLong("colorHex", 0xFFFF603BL)
                            )
                        )
                        if (oldId != 0L) catIdByOldId[oldId] = newId
                    }
                    for (obj in subDefs) {
                        val oldParentId = obj.optLong("parentId", 0L)
                        val newParentId = catIdByOldId[oldParentId] ?: continue
                        val type = runCatching { TransactionType.valueOf(obj.optString("type", "EXPENSE")) }
                            .getOrDefault(TransactionType.EXPENSE)
                        catDao.insert(
                            CategoryEntity(
                                name = obj.optString("name", "Other"),
                                icon = obj.optString("icon", ""),
                                type = type,
                                parentId = newParentId,
                                orderSeq = obj.optInt("orderSeq", 0),
                                colorHex = obj.optLong("colorHex", 0xFFFF603BL)
                            )
                        )
                    }
                } else {
                    MoneyManagerDatabase.populateInitialData(app.database)
                }

                // 2. Restore accounts with all metadata & balances
                val exportedBalances = mutableMapOf<Long, Double>()
                var hasExportedBalance = false
                for (i in 0 until accArr.length()) {
                    val obj = accArr.getJSONObject(i)
                    val type = runCatching { AccountType.valueOf(obj.optString("type", "BANK")) }
                        .getOrDefault(AccountType.BANK)
                    val initAmt = obj.optDouble("initialAmount", 0.0)
                    val savedBal = if (obj.has("balance") && !obj.isNull("balance")) {
                        hasExportedBalance = true
                        obj.optDouble("balance", initAmt)
                    } else initAmt
                    val settleDay = if (obj.has("settlementDay") && !obj.isNull("settlementDay")) obj.optInt("settlementDay") else null
                    val payDay = if (obj.has("paymentDay") && !obj.isNull("paymentDay")) obj.optInt("paymentDay") else null
                    val insertedId = accDao.insert(
                        AccountEntity(
                            name = obj.optString("name", "Account"),
                            type = type,
                            groupName = obj.optString("groupName", type.defaultGroupName),
                            balance = initAmt,
                            initialAmount = initAmt,
                            currency = obj.optString("currency", defaultSym),
                            isDefault = obj.optBoolean("isDefault", false),
                            includeInTotals = obj.optBoolean("includeInTotals", true),
                            isHidden = obj.optBoolean("isHidden", false),
                            accountNumberSuffix = obj.optString("accountNumberSuffix", "").takeIf { it.isNotBlank() },
                            ignoreAutoSms = obj.optBoolean("ignoreAutoSms", false),
                            orderSeq = obj.optInt("orderSeq", i + 1),
                            settlementDay = settleDay,
                            paymentDay = payDay,
                            description = obj.optString("description", "")
                        )
                    )
                    exportedBalances[insertedId] = savedBal
                }

                if (accDao.getAllAccounts().isEmpty()) {
                    MoneyManagerDatabase.populateInitialData(app.database)
                }
                val updatedAccs = accDao.getAllAccounts()
                val allCats = catDao.getAllCategories()
                val fallbackAcc = updatedAccs.firstOrNull() ?: error("No accounts available after restore")
                val fallbackCat = allCats.firstOrNull { it.parentId == null && it.name.equals("Other", true) }
                    ?: allCats.firstOrNull()
                    ?: CategoryEntity(
                        id = catDao.insert(CategoryEntity(name = "Other", icon = "", type = TransactionType.EXPENSE)),
                        name = "Other",
                        icon = "",
                        type = TransactionType.EXPENSE
                    )

                // 3. Restore transactions directly (no double-splitting or duplicate tags)
                for (i in 0 until txArr.length()) {
                    val obj = txArr.getJSONObject(i)
                    val type = runCatching { TransactionType.valueOf(obj.getString("type")) }.getOrDefault(TransactionType.EXPENSE)
                    val accName = obj.optString("accountName", "Cash")
                    val toAccName = obj.optString("toAccountName", "")
                    val catName = obj.optString("categoryName", "Other")
                    val acc = updatedAccs.firstOrNull { it.name.equals(accName, true) } ?: fallbackAcc
                    val toAcc = if (toAccName.isNotBlank()) updatedAccs.firstOrNull { it.name.equals(toAccName, true) } else null
                    val cat = allCats.firstOrNull { it.name.equals(catName, true) && it.type == type && it.parentId == null }
                        ?: allCats.firstOrNull { it.type == type && it.parentId == null }
                        ?: fallbackCat
                    val amount = obj.getDouble("amount")
                    val feeAmount = obj.optDouble("feeAmount", 0.0)
                    txDao.insert(
                        TransactionEntity(
                            type = type,
                            amount = amount,
                            accountId = acc.id,
                            toAccountId = if (type == TransactionType.TRANSFER) toAcc?.id else null,
                            categoryId = cat.id,
                            payee = obj.optString("note", ""),
                            note = obj.optString("note", ""),
                            description = obj.optString("description", ""),
                            tags = obj.optString("tags", ""),
                            subcategoryName = obj.optString("subcategoryName", "").takeIf { it.isNotBlank() },
                            feeAmount = feeAmount,
                            currencySymbol = obj.optString("currencySymbol", defaultSym).ifBlank { defaultSym },
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis()),
                            repeatType = obj.optString("repeatType", "NONE"),
                            installmentMonths = obj.optInt("installmentMonths", 1),
                            isBookmarked = obj.optBoolean("isBookmarked", false),
                            isConfirmed = true
                        )
                    )
                    if (!hasExportedBalance) {
                        when (type) {
                            TransactionType.EXPENSE -> accDao.updateBalance(acc.id, -amount)
                            TransactionType.INCOME -> accDao.updateBalance(acc.id, amount)
                            TransactionType.TRANSFER -> {
                                accDao.updateBalance(acc.id, -(amount + feeAmount))
                                toAcc?.let { accDao.updateBalance(it.id, amount) }
                            }
                        }
                    }
                    importedCount++
                }

                if (hasExportedBalance) {
                    exportedBalances.forEach { (accId, bal) ->
                        accDao.setBalance(accId, bal)
                    }
                }

                // 4. Restore tags, budgets, merchant rules & notes
                if (tagArr != null) {
                    for (i in 0 until tagArr.length()) {
                        val obj = tagArr.getJSONObject(i)
                        val name = obj.optString("name", "").trim()
                        if (name.isNotBlank()) tagDao.insert(TagEntity(name = name, orderSeq = obj.optInt("orderSeq", i + 1)))
                    }
                }
                if (budgetArr != null) {
                    for (i in 0 until budgetArr.length()) {
                        val obj = budgetArr.getJSONObject(i)
                        val cName = obj.optString("categoryName", "")
                        val type = runCatching { TransactionType.valueOf(obj.optString("type", "EXPENSE")) }
                            .getOrDefault(TransactionType.EXPENSE)
                        val catId = if (cName.isBlank()) null else allCats.firstOrNull { it.name.equals(cName, true) && it.type == type && it.parentId == null }?.id
                        budgetDao.upsert(
                            BudgetEntity(
                                categoryId = catId,
                                type = type,
                                amount = obj.optDouble("amount", 0.0),
                                periodType = obj.optString("periodType", "MONTHLY")
                            )
                        )
                    }
                }
                if (ruleArr != null) {
                    for (i in 0 until ruleArr.length()) {
                        val obj = ruleArr.getJSONObject(i)
                        val pattern = obj.optString("merchantPattern", "").trim().lowercase()
                        if (pattern.isBlank()) continue
                        val cName = obj.optString("categoryName", "Other")
                        val cType = obj.optString("categoryType", "").takeIf { it.isNotBlank() }?.let { raw ->
                            runCatching { TransactionType.valueOf(raw) }.getOrNull()
                        }
                        val aName = obj.optString("accountName", "")
                        val catId = allCats.firstOrNull {
                            it.name.equals(cName, true) && it.parentId == null && (cType == null || it.type == cType)
                        }?.id
                            ?: allCats.firstOrNull { it.name.equals(cName, true) && it.parentId == null }?.id
                            ?: fallbackCat.id
                        val accId = if (aName.isNotBlank()) updatedAccs.firstOrNull { it.name.equals(aName, true) }?.id else null
                        val lastAmt = if (obj.has("lastAmount") && !obj.isNull("lastAmount")) obj.optDouble("lastAmount") else null
                        ruleDao.insertOrUpdate(
                            MerchantRuleEntity(
                                merchantPattern = pattern,
                                categoryId = catId,
                                defaultAccountId = accId,
                                hitCount = obj.optInt("hitCount", 1),
                                isIgnored = obj.optBoolean("isIgnored", false),
                                defaultNote = obj.optString("defaultNote", ""),
                                subcategoryName = obj.optString("subcategoryName", "").takeIf { it.isNotBlank() },
                                lastAmount = lastAmt
                            )
                        )
                    }
                }
                if (noteArr != null) {
                    for (i in 0 until noteArr.length()) {
                        val obj = noteArr.getJSONObject(i)
                        noteDao.upsert(
                            NoteEntity(
                                title = obj.optString("title", ""),
                                content = obj.optString("content", ""),
                                colorHex = obj.optLong("colorHex", 0xFFFFFFFF),
                                isPinned = obj.optBoolean("isPinned", false),
                                timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                            )
                        )
                    }
                }
            }
            RepeatTransactionProcessor.clearState(app)
            com.autoflow.moneymanager.ui.widget.MoneyWidgetUpdater.refreshAll(app)
            importedCount
        }
    }

    private fun saveExportFile(fileName: String, mimeType: String, content: String): Uri {
        val exportDir = File(app.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        file.writeText(content)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                    put(MediaStore.Downloads.MIME_TYPE, mimeType)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val resolver = app.contentResolver
                val mediaUri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                if (mediaUri != null) {
                    resolver.openOutputStream(mediaUri)?.use { it.write(content.toByteArray()) }
                }
            }
        }
        return FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
    }

    fun buildShareIntent(uri: Uri, mimeType: String, title: String): Intent {
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    // Helper computations
    private fun matchesFilter(item: TransactionWithDetails, filter: TransactionFilter): Boolean {
        if (filter.type != null && item.transaction.type != filter.type) return false
        if (filter.accountIds.isNotEmpty()) {
            val matchAcc = item.transaction.accountId in filter.accountIds ||
                (item.transaction.toAccountId != null && item.transaction.toAccountId in filter.accountIds)
            if (!matchAcc) return false
        }
        if (filter.categoryIds.isNotEmpty()) {
            if (item.transaction.categoryId !in filter.categoryIds) return false
        }
        if (filter.tags.isNotEmpty()) {
            val txTags = item.transaction.tags.split(",").map { it.trim() }.toSet()
            if (filter.tags.none { it in txTags }) return false
        }
        return true
    }

    private fun sumExpenses(list: List<TransactionWithDetails>, transferAsExpense: Boolean): Double {
        return list.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amount } +
            if (transferAsExpense) list.filter { it.transaction.type == TransactionType.TRANSFER }.sumOf { it.transaction.amount } else 0.0
    }

    private fun buildDailyGroups(
        txs: List<TransactionWithDetails>,
        transferAsExpense: Boolean = false
    ): List<DayTransactionGroup> {
        val dayKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
        val dayNumFmt = SimpleDateFormat("dd", Locale.ENGLISH)
        val dowFmt = SimpleDateFormat("EEE", Locale.ENGLISH)
        val ymFmt = SimpleDateFormat("MM.yyyy", Locale.ENGLISH)

        return txs.groupBy { dayKeyFmt.format(Date(it.transaction.timestamp)) }
            .entries
            .sortedByDescending { it.key }
            .map { (key, list) ->
                val ts = list.first().transaction.timestamp
                val cal = Calendar.getInstance().apply { timeInMillis = ts }
                val d = Date(ts)
                DayTransactionGroup(
                    dayKey = key,
                    dayNumber = dayNumFmt.format(d),
                    dayOfWeekShort = dowFmt.format(d),
                    dayOfWeekInt = cal.get(Calendar.DAY_OF_WEEK),
                    yearMonthText = ymFmt.format(d),
                    dayTimestamp = ts,
                    totalIncome = list.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount },
                    totalExpense = sumExpenses(list, transferAsExpense),
                    transactions = list.sortedByDescending { it.transaction.timestamp }
                )
            }
    }

    private fun buildCalendarCells(
        txs: List<TransactionWithDetails>,
        monthCal: Calendar,
        weekStartDay: Int,
        transferAsExpense: Boolean = false
    ): List<CalendarDayCell> {
        val dayKeyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH)
        val byDay = txs.groupBy { dayKeyFmt.format(Date(it.transaction.timestamp)) }

        val todayCal = Calendar.getInstance()
        val targetMonth = monthCal.get(Calendar.MONTH)
        val targetYear = monthCal.get(Calendar.YEAR)

        val gridCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, targetYear)
            set(Calendar.MONTH, targetMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val firstDow = gridCal.get(Calendar.DAY_OF_WEEK)
        val offset = (firstDow - weekStartDay + 7) % 7
        gridCal.add(Calendar.DAY_OF_MONTH, -offset)

        val cells = ArrayList<CalendarDayCell>(42)
        for (i in 0 until 42) {
            val y = gridCal.get(Calendar.YEAR)
            val m = gridCal.get(Calendar.MONTH)
            val d = gridCal.get(Calendar.DAY_OF_MONTH)
            val dow = gridCal.get(Calendar.DAY_OF_WEEK)
            val key = String.format(Locale.ENGLISH, "%04d-%02d-%02d", y, m + 1, d)
            val items = byDay[key].orEmpty()
            val inc = items.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount }
            val exp = sumExpenses(items, transferAsExpense)
            val isToday = y == todayCal.get(Calendar.YEAR) && m == todayCal.get(Calendar.MONTH) && d == todayCal.get(Calendar.DAY_OF_MONTH)

            cells.add(
                CalendarDayCell(
                    dayOfMonth = d,
                    monthIndex = m,
                    year = y,
                    isCurrentMonth = (m == targetMonth && y == targetYear),
                    isFirstOfMonth = (d == 1),
                    isToday = isToday,
                    dayOfWeek = dow,
                    income = inc,
                    expense = exp,
                    transactions = items
                )
            )
            gridCal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return cells
    }

    private fun buildMonthlyBreakdown(
        year: Int,
        monthStartDay: Int,
        txs: List<TransactionWithDetails>,
        transferAsExpense: Boolean = false
    ): List<MonthlyBreakdownRow> {
        val monthShortFmt = SimpleDateFormat("MMM", Locale.ENGLISH)
        val rangeFmt = SimpleDateFormat("dd.MM", Locale.ENGLISH)
        val result = mutableListOf<MonthlyBreakdownRow>()

        for (m in 11 downTo 0) {
            val cal = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, m)
                set(Calendar.DAY_OF_MONTH, 1)
            }
            val (s, e) = getBillingPeriodBounds(cal, monthStartDay)
            val monthTxs = txs.filter { it.transaction.timestamp in s..e }
            val inc = monthTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount }
            val exp = sumExpenses(monthTxs, transferAsExpense)

            // Weekly slices inside month
            val weeks = mutableListOf<WeeklyBreakdownRow>()
            val cursor = Calendar.getInstance().apply { timeInMillis = s }
            while (cursor.timeInMillis <= e) {
                val wStart = cursor.timeInMillis
                cursor.add(Calendar.DAY_OF_MONTH, 6)
                cursor.set(Calendar.HOUR_OF_DAY, 23)
                cursor.set(Calendar.MINUTE, 59)
                cursor.set(Calendar.SECOND, 59)
                cursor.set(Calendar.MILLISECOND, 999)
                val wEnd = minOf(cursor.timeInMillis, e)
                val wTxs = monthTxs.filter { it.transaction.timestamp in wStart..wEnd }
                weeks.add(
                    WeeklyBreakdownRow(
                        label = "${rangeFmt.format(Date(wStart))} ~ ${rangeFmt.format(Date(wEnd))}",
                        income = wTxs.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount },
                        expense = sumExpenses(wTxs, transferAsExpense),
                        transactions = wTxs
                    )
                )
                cursor.add(Calendar.DAY_OF_MONTH, 1)
                cursor.set(Calendar.HOUR_OF_DAY, 0)
                cursor.set(Calendar.MINUTE, 0)
                cursor.set(Calendar.SECOND, 0)
                cursor.set(Calendar.MILLISECOND, 0)
            }

            result.add(
                MonthlyBreakdownRow(
                    year = year,
                    monthIndex = m,
                    monthLabel = monthShortFmt.format(cal.time),
                    dateRangeLabel = "${rangeFmt.format(Date(s))} ~ ${rangeFmt.format(Date(e))}",
                    income = inc,
                    expense = exp,
                    weeks = weeks
                )
            )
        }
        return result
    }

    private fun buildTotalOverview(
        all: List<TransactionWithDetails>,
        cats: List<CategoryEntity>,
        budgets: List<BudgetEntity>,
        monthCal: Calendar,
        cfg: AppSettings
    ): TotalOverviewData {
        val (s, e) = getBillingPeriodBounds(monthCal, cfg.monthStartDay)
        val prevCal = (monthCal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
        val (ps, pe) = getBillingPeriodBounds(prevCal, cfg.monthStartDay)

        val currentTxs = all.filter { it.transaction.isConfirmed && it.transaction.timestamp in s..e }
        val prevTxs = all.filter { it.transaction.isConfirmed && it.transaction.timestamp in ps..pe }

        val curTotalExpense = sumExpenses(currentTxs, cfg.transferAsExpense)
        val prevTotalExpense = sumExpenses(prevTxs, cfg.transferAsExpense)
        val pctCompared = when {
            prevTotalExpense > 0 -> Math.round((curTotalExpense / prevTotalExpense) * 100.0).toInt()
            curTotalExpense > 0 -> 100
            else -> 100
        }

        val cashAccountsExp = currentTxs.filter {
            it.transaction.type == TransactionType.EXPENSE && it.account?.type != AccountType.CARD && it.account?.type != AccountType.LIABILITY
        }.sumOf { it.transaction.amount }

        val cardExp = currentTxs.filter {
            it.transaction.type == TransactionType.EXPENSE && it.account?.type == AccountType.CARD
        }.sumOf { it.transaction.amount }

        val transferCashAcc = currentTxs.filter {
            it.transaction.type == TransactionType.TRANSFER && it.account?.type != AccountType.CARD
        }.sumOf { it.transaction.amount }

        val catMap = cats.associateBy { it.id }
        val overallBudgetEntity = budgets.firstOrNull { it.categoryId == null }
        val overallBudget = overallBudgetEntity?.let { b ->
            val spent = curTotalExpense
            BudgetProgressItem(
                budget = b,
                label = "Total",
                spent = spent,
                remaining = b.amount - spent,
                progressFraction = if (b.amount > 0) (spent / b.amount).toFloat().coerceIn(0f, 1f) else 0f
            )
        }

        val catBudgets = budgets.filter { it.categoryId != null }.mapNotNull { b ->
            val cat = catMap[b.categoryId] ?: return@mapNotNull null
            val spent = currentTxs.filter { it.transaction.type == TransactionType.EXPENSE && it.transaction.categoryId == b.categoryId }
                .sumOf { it.transaction.amount }
            BudgetProgressItem(
                budget = b,
                label = cat.name,
                spent = spent,
                remaining = b.amount - spent,
                progressFraction = if (b.amount > 0) (spent / b.amount).toFloat().coerceIn(0f, 1f) else 0f
            )
        }

        val fmt = SimpleDateFormat("d.MM.yy", Locale.ENGLISH)
        return TotalOverviewData(
            periodRangeLabel = "${fmt.format(Date(s))}  ~  ${fmt.format(Date(e))}",
            prevMonthExpensePct = pctCompared,
            cashAccountsExpense = cashAccountsExp,
            cardExpense = cardExp,
            transferCashAccounts = transferCashAcc,
            overallBudget = overallBudget,
            categoryBudgets = catBudgets
        )
    }

    companion object {
        fun getBillingPeriodBounds(monthCal: Calendar, monthStartDay: Int): Pair<Long, Long> {
            val s = (monthCal.clone() as Calendar).apply {
                val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                set(Calendar.DAY_OF_MONTH, monthStartDay.coerceAtMost(maxDay))
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val e = (s.clone() as Calendar).apply {
                add(Calendar.MONTH, 1)
                add(Calendar.MILLISECOND, -1)
            }
            return s.timeInMillis to e.timeInMillis
        }

        fun getYearBounds(year: Int, monthStartDay: Int): Pair<Long, Long> {
            val s = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, Calendar.JANUARY)
                set(Calendar.DAY_OF_MONTH, monthStartDay)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val e = (s.clone() as Calendar).apply {
                add(Calendar.YEAR, 1)
                add(Calendar.MILLISECOND, -1)
            }
            return s.timeInMillis to e.timeInMillis
        }

        fun getWeekBounds(
            weekOffset: Int,
            weekStartDay: Int = Calendar.SUNDAY,
            anchorMs: Long = System.currentTimeMillis()
        ): Pair<Long, Long> {
            val s = Calendar.getInstance().apply {
                timeInMillis = anchorMs
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                val dow = get(Calendar.DAY_OF_WEEK)
                val diff = (dow - weekStartDay + 7) % 7
                add(Calendar.DAY_OF_YEAR, -diff + (weekOffset * 7))
            }
            val e = (s.clone() as Calendar).apply {
                add(Calendar.DAY_OF_YEAR, 7)
                add(Calendar.MILLISECOND, -1)
            }
            return s.timeInMillis to e.timeInMillis
        }

        fun formatPlainAmount(
            amount: Double,
            decimals: Int = 2,
            currencyIso: String = "USD"
        ): String = AmountFormatter.formatPlainAmount(amount, decimals, currencyIso)

        fun formatPlainAmount(amount: Double, settings: AppSettings): String =
            AmountFormatter.formatPlainAmount(amount, settings)

        fun formatMoney(amount: Double, settings: AppSettings): String =
            AmountFormatter.formatMoney(amount, settings)

        /** Toggles all transaction IDs belonging to a single date header. */
        fun toggleDateSelection(current: Set<Long>, dateIds: List<Long>): Set<Long> {
            val target = dateIds.toSet()
            if (target.isEmpty()) return current
            return if (current.containsAll(target)) current - target else current + target
        }

        /** Selects all visible transaction IDs, or clears selection when all are already selected. */
        fun toggleAllSelection(current: Set<Long>, allIds: List<Long>): Set<Long> {
            val target = allIds.toSet()
            if (target.isEmpty()) return emptySet()
            return if (current.containsAll(target)) emptySet() else target
        }

        /** Computes an exact cent-rounded equal split into (myShare, othersShare) summing to [total]. */
        fun computeEqualSplit(total: Double, peopleCount: Int): Pair<Double, Double> {
            if (total <= 0.0 || peopleCount <= 1) return total.coerceAtLeast(0.0) to 0.0
            val myShare = Math.round((total / peopleCount) * 100.0) / 100.0
            val othersShare = Math.round((total - myShare) * 100.0) / 100.0
            return myShare to othersShare
        }

        /** Assigns sequential orderSeq values matching the current list order for Room persistence. */
        fun computeReorderedCategories(subset: List<CategoryEntity>): List<CategoryEntity> {
            return subset.mapIndexed { idx, cat -> cat.copy(orderSeq = idx + 1) }
        }

        /** Combines the calendar date (year/month/day) from [dayTimestamp] with the current time of day. */
        fun combineDateWithCurrentTime(dayTimestamp: Long, nowMs: Long = System.currentTimeMillis()): Long {
            val dateCal = Calendar.getInstance().apply { timeInMillis = dayTimestamp }
            return Calendar.getInstance().apply {
                timeInMillis = nowMs
                set(Calendar.YEAR, dateCal.get(Calendar.YEAR))
                set(Calendar.MONTH, dateCal.get(Calendar.MONTH))
                set(Calendar.DAY_OF_MONTH, dateCal.get(Calendar.DAY_OF_MONTH))
            }.timeInMillis
        }
    }
}
