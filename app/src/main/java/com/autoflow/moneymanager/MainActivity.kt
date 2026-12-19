package com.autoflow.moneymanager

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.autoflow.moneymanager.data.local.entity.AccountType
import com.autoflow.moneymanager.data.local.entity.NoteEntity
import com.autoflow.moneymanager.data.local.entity.TransactionEntity
import com.autoflow.moneymanager.data.local.entity.TransactionType
import com.autoflow.moneymanager.data.local.entity.TransactionWithDetails
import com.autoflow.moneymanager.engine.notification.NotificationEngine
import com.autoflow.moneymanager.engine.sms.SmsParser
import com.autoflow.moneymanager.receiver.DailyReminderReceiver
import com.autoflow.moneymanager.ui.components.BookmarksDialog
import com.autoflow.moneymanager.ui.components.FilterDialog
import com.autoflow.moneymanager.ui.components.FirstLaunchOnboardingOverlay
import com.autoflow.moneymanager.ui.components.MoneyBottomNavBar
import com.autoflow.moneymanager.ui.components.MonthYearPickerDialog
import com.autoflow.moneymanager.ui.components.PendingSmsReviewsDialog
import com.autoflow.moneymanager.ui.components.PeriodSummaryBar
import com.autoflow.moneymanager.ui.components.TransSubTabBar
import com.autoflow.moneymanager.ui.components.TransTopBar
import com.autoflow.moneymanager.ui.model.BottomNavTab
import com.autoflow.moneymanager.ui.model.StatsPeriodMode
import com.autoflow.moneymanager.ui.model.TransSubTab
import com.autoflow.moneymanager.ui.screens.accounts.AccountsScreen
import com.autoflow.moneymanager.ui.screens.daily.DailyScreen
import com.autoflow.moneymanager.ui.screens.entry.TransactionEntryScreen
import com.autoflow.moneymanager.ui.screens.monthly.MonthlyScreen
import com.autoflow.moneymanager.ui.screens.more.MoreScreen
import com.autoflow.moneymanager.ui.screens.more.PasscodeLockOverlay
import com.autoflow.moneymanager.ui.screens.stats.StatsScreen
import com.autoflow.moneymanager.ui.screens.trans.CalendarDayDetailDialog
import com.autoflow.moneymanager.ui.screens.trans.CalendarScreen
import com.autoflow.moneymanager.ui.screens.trans.NoteEditorDialog
import com.autoflow.moneymanager.ui.screens.trans.NoteScreen
import com.autoflow.moneymanager.ui.screens.trans.SearchScreen
import com.autoflow.moneymanager.ui.screens.trans.TotalScreen
import com.autoflow.moneymanager.ui.theme.LocalMoneyColors
import com.autoflow.moneymanager.ui.theme.MoneyManagerTheme
import com.autoflow.moneymanager.ui.theme.MoneyMotion
import com.autoflow.moneymanager.ui.theme.PeriodSlideContainer
import com.autoflow.moneymanager.ui.theme.PeriodSlideKey
import com.autoflow.moneymanager.ui.theme.pressBounce
import com.autoflow.moneymanager.ui.theme.rememberActiveSnapshot
import com.autoflow.moneymanager.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class WidgetNewEntryRequest(
    val type: TransactionType = TransactionType.EXPENSE,
    val preferCash: Boolean = false,
    val accountId: Long? = null
)

class MainActivity : ComponentActivity() {

    companion object {
        const val ACTION_WIDGET_NEW_ENTRY = "com.naman.moneymanager.ACTION_WIDGET_NEW_ENTRY"
        const val ACTION_WIDGET_OPEN_BOOKMARKS = "com.naman.moneymanager.ACTION_WIDGET_OPEN_BOOKMARKS"
        const val ACTION_WIDGET_OPEN_ACCOUNT = "com.naman.moneymanager.ACTION_WIDGET_OPEN_ACCOUNT"
        const val ACTION_WIDGET_OPEN_TX = "com.naman.moneymanager.ACTION_WIDGET_OPEN_TX"
        const val EXTRA_WIDGET_TX_TYPE = "extra_widget_tx_type"
        const val EXTRA_WIDGET_PREFER_CASH = "extra_widget_prefer_cash"
        const val EXTRA_WIDGET_ACCOUNT_ID = "extra_widget_account_id"
        const val EXTRA_WIDGET_TX_ID = "extra_widget_tx_id"
    }

    private val viewModel: MainViewModel by viewModels()

    private val pendingOpenSmsReviews = mutableStateOf(false)
    private val pendingNewEntryRequest = mutableStateOf<WidgetNewEntryRequest?>(null)
    private val pendingOpenBookmarks = mutableStateOf(false)
    private val pendingOpenAccountId = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        handleNotificationIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsState()
            MoneyManagerTheme(
                darkTheme = settings.darkMode,
                themeAccentName = settings.themeColor,
                invertColors = settings.invertColors
            ) {
                MoneyManagerRoot(
                    viewModel = viewModel,
                    openPendingReviewsSignal = pendingOpenSmsReviews.value,
                    onConsumedPendingReviewsSignal = { pendingOpenSmsReviews.value = false },
                    openNewEntrySignal = pendingNewEntryRequest.value,
                    onConsumedNewEntrySignal = { pendingNewEntryRequest.value = null },
                    openBookmarksSignal = pendingOpenBookmarks.value,
                    onConsumedBookmarksSignal = { pendingOpenBookmarks.value = false },
                    openAccountIdSignal = pendingOpenAccountId.value,
                    onConsumedAccountIdSignal = { pendingOpenAccountId.value = null },
                    onExitApp = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        when (intent?.action) {
            NotificationEngine.ACTION_EDIT -> {
                val amount = intent.getDoubleExtra(NotificationEngine.EXTRA_AMOUNT, 0.0)
                val typeStr = intent.getStringExtra(NotificationEngine.EXTRA_TYPE) ?: TransactionType.EXPENSE.name
                val type = runCatching { TransactionType.valueOf(typeStr) }.getOrDefault(TransactionType.EXPENSE)
                val accountId = intent.getLongExtra(NotificationEngine.EXTRA_ACCOUNT_ID, 1L)
                val categoryId = intent.getLongExtra(NotificationEngine.EXTRA_CATEGORY_ID, 1L)
                val payee = intent.getStringExtra(NotificationEngine.EXTRA_PAYEE) ?: ""
                val note = intent.getStringExtra(NotificationEngine.EXTRA_NOTE) ?: payee
                val timestamp = intent.getLongExtra(NotificationEngine.EXTRA_TIMESTAMP, System.currentTimeMillis())

                val draft = TransactionWithDetails(
                    transaction = TransactionEntity(
                        id = 0L,
                        type = type,
                        amount = amount,
                        accountId = accountId,
                        categoryId = categoryId,
                        payee = payee,
                        note = note,
                        timestamp = timestamp,
                        isAutoDetected = true,
                        isConfirmed = true
                    ),
                    account = null,
                    toAccount = null,
                    category = null
                )
                viewModel.openEditTransaction(draft)
            }
            DailyReminderReceiver.ACTION_OPEN_PENDING_SMS -> {
                viewModel.selectBottomTab(BottomNavTab.TRANS)
                viewModel.selectTransTab(TransSubTab.DAILY)
                pendingOpenSmsReviews.value = true
            }
            DailyReminderReceiver.ACTION_NEW_CASH_ENTRY -> {
                pendingNewEntryRequest.value = WidgetNewEntryRequest(
                    type = TransactionType.EXPENSE,
                    preferCash = true
                )
            }
            ACTION_WIDGET_NEW_ENTRY -> {
                val typeStr = intent.getStringExtra(EXTRA_WIDGET_TX_TYPE) ?: TransactionType.EXPENSE.name
                val txType = runCatching { TransactionType.valueOf(typeStr) }.getOrDefault(TransactionType.EXPENSE)
                val preferCash = intent.getBooleanExtra(EXTRA_WIDGET_PREFER_CASH, false)
                val accId = intent.getLongExtra(EXTRA_WIDGET_ACCOUNT_ID, -1L).takeIf { it > 0L }
                viewModel.selectBottomTab(BottomNavTab.TRANS)
                viewModel.selectTransTab(TransSubTab.DAILY)
                pendingNewEntryRequest.value = WidgetNewEntryRequest(
                    type = txType,
                    preferCash = preferCash,
                    accountId = accId
                )
            }
            ACTION_WIDGET_OPEN_BOOKMARKS -> {
                viewModel.selectBottomTab(BottomNavTab.TRANS)
                viewModel.selectTransTab(TransSubTab.DAILY)
                pendingOpenBookmarks.value = true
            }
            ACTION_WIDGET_OPEN_ACCOUNT -> {
                val accId = intent.getLongExtra(EXTRA_WIDGET_ACCOUNT_ID, -1L).takeIf { it > 0L }
                viewModel.selectBottomTab(BottomNavTab.ACCOUNTS)
                pendingOpenAccountId.value = accId
            }
            ACTION_WIDGET_OPEN_TX -> {
                val txId = intent.getLongExtra(EXTRA_WIDGET_TX_ID, -1L).takeIf { it > 0L }
                viewModel.selectBottomTab(BottomNavTab.TRANS)
                viewModel.selectTransTab(TransSubTab.DAILY)
                if (txId != null) {
                    viewModel.openTransactionById(txId)
                }
            }
        }
    }
}

@Composable
fun MoneyManagerRoot(
    viewModel: MainViewModel,
    openPendingReviewsSignal: Boolean = false,
    onConsumedPendingReviewsSignal: () -> Unit = {},
    openNewEntrySignal: WidgetNewEntryRequest? = null,
    onConsumedNewEntrySignal: () -> Unit = {},
    openBookmarksSignal: Boolean = false,
    onConsumedBookmarksSignal: () -> Unit = {},
    openAccountIdSignal: Long? = null,
    onConsumedAccountIdSignal: () -> Unit = {},
    onExitApp: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = LocalMoneyColors.current

    val settings by viewModel.settings.collectAsState()
    val isLocked by viewModel.isLocked.collectAsState()
    val selectedBottomTab by viewModel.selectedBottomTab.collectAsState()
    val selectedTransTab by viewModel.selectedTransTab.collectAsState()
    val selectedMonthCal by viewModel.selectedMonthCal.collectAsState()
    val dailyGroups by viewModel.dailyGroups.collectAsState()
    val transPeriodSummary by viewModel.transPeriodSummary.collectAsState()
    val calendarCells by viewModel.calendarCells.collectAsState()
    val monthlyBreakdown by viewModel.monthlyBreakdown.collectAsState()
    val totalOverviewData by viewModel.totalOverviewData.collectAsState()
    val accounts by viewModel.accounts.collectAsState()
    val categories by viewModel.categories.collectAsState()
    val allTransactions by viewModel.allTransactions.collectAsState()
    val bookmarkedTransactions by viewModel.bookmarkedTransactions.collectAsState()
    val allBudgets by viewModel.allBudgets.collectAsState()
    val allNotes by viewModel.allNotes.collectAsState()
    val allTags by viewModel.allTags.collectAsState()
    val recentNotes by viewModel.recentNotes.collectAsState()
    val merchantRules by viewModel.merchantRules.collectAsState()
    val pendingTransactions by viewModel.pendingTransactions.collectAsState()

    val filter by viewModel.filter.collectAsState()
    val multiSelectIds by viewModel.multiSelectIds.collectAsState()
    val selectedCalendarDay by viewModel.selectedCalendarDay.collectAsState()

    val statsPeriodLabel by viewModel.statsPeriodLabel.collectAsState()
    val statsPeriodMode by viewModel.statsPeriodMode.collectAsState()
    val statsWeekOffset by viewModel.statsWeekOffset.collectAsState()
    val statsSelectedType by viewModel.statsSelectedType.collectAsState()
    val statsTotalIncome by viewModel.statsTotalIncome.collectAsState()
    val statsTotalExpense by viewModel.statsTotalExpense.collectAsState()
    val statsBreakdown by viewModel.statsBreakdown.collectAsState()

    val accountGroups by viewModel.accountGroupSummaries.collectAsState()
    val assetsTotal by viewModel.assetsTotal.collectAsState()
    val liabilitiesTotal by viewModel.liabilitiesTotal.collectAsState()

    val isEntryOpen by viewModel.isEntryScreenOpen.collectAsState()
    val editingTx by viewModel.editingTransaction.collectAsState()
    val entryInitType by viewModel.entryInitialType.collectAsState()
    val entryInitTs by viewModel.entryInitialTimestamp.collectAsState()
    val entryInitAccId by viewModel.entryInitialAccountId.collectAsState()
    val entryInitToAccId by viewModel.entryInitialToAccountId.collectAsState()

    var showMonthPicker by remember { mutableStateOf(false) }
    var showFilterDialog by remember { mutableStateOf(false) }
    var showBookmarksDialog by remember { mutableStateOf(false) }
    var showPendingSmsDialog by remember { mutableStateOf(false) }
    var showSearchScreen by remember { mutableStateOf(false) }
    var showMultiDeleteConfirm by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteEntity?>(null) }
    var isNoteEditorOpen by remember { mutableStateOf(false) }

    LaunchedEffect(multiSelectIds) {
        if (multiSelectIds.isEmpty()) showMultiDeleteConfirm = false
    }

    LaunchedEffect(openPendingReviewsSignal) {
        if (openPendingReviewsSignal) {
            showPendingSmsDialog = true
            onConsumedPendingReviewsSignal()
        }
    }

    LaunchedEffect(openBookmarksSignal) {
        if (openBookmarksSignal) {
            showBookmarksDialog = true
            onConsumedBookmarksSignal()
        }
    }

    LaunchedEffect(openNewEntrySignal, accounts) {
        val req = openNewEntrySignal
        if (req != null && accounts.isNotEmpty()) {
            val targetAccountId = when {
                req.accountId != null -> req.accountId
                req.preferCash -> accounts.firstOrNull { !it.isHidden && it.type == AccountType.CASH }?.id
                    ?: accounts.firstOrNull { it.type == AccountType.CASH }?.id
                    ?: accounts.first().id
                else -> null
            }
            viewModel.openNewTransaction(req.type, accountId = targetAccountId)
            onConsumedNewEntrySignal()
        }
    }

    if (!settings.hasAcceptedTerms) {
        FirstLaunchOnboardingOverlay(
            onComplete = viewModel::acceptTerms
        )
        return
    }

    if (isLocked) {
        PasscodeLockOverlay(onUnlockAttempt = { pin -> viewModel.unlockWithPin(pin) })
        return
    }

    val lastBackPressMs = remember { longArrayOf(0L) }
    val activeToast = remember { arrayOfNulls<Toast>(1) }
    BackHandler(enabled = true) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBackPressMs[0] <= 2500L) {
            activeToast[0]?.cancel()
            onExitApp()
        } else {
            lastBackPressMs[0] = now
            activeToast[0]?.cancel()
            val toast = Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT)
            activeToast[0] = toast
            toast.show()
        }
    }

    BackHandler(enabled = multiSelectIds.isNotEmpty()) {
        viewModel.clearMultiSelect()
    }

    val transHeaderTitle = remember(selectedMonthCal, selectedTransTab) {
        if (selectedTransTab == TransSubTab.MONTHLY) {
            selectedMonthCal.get(Calendar.YEAR).toString()
        } else {
            SimpleDateFormat("MMM yyyy", Locale.ENGLISH).format(selectedMonthCal.time)
        }
    }

    val monthPeriodOrder = remember(selectedMonthCal) {
        selectedMonthCal.get(Calendar.YEAR) * 12 + selectedMonthCal.get(Calendar.MONTH)
    }
    val statsPeriodOrder = remember(statsPeriodMode, monthPeriodOrder, selectedMonthCal, statsWeekOffset) {
        when (statsPeriodMode) {
            StatsPeriodMode.MONTHLY -> monthPeriodOrder
            StatsPeriodMode.ANNUALLY -> selectedMonthCal.get(Calendar.YEAR)
            StatsPeriodMode.WEEKLY -> statsWeekOffset
        }
    }
    val statsActiveYear = remember(statsPeriodMode, selectedMonthCal, statsWeekOffset, settings.weekStartDay) {
        if (statsPeriodMode == StatsPeriodMode.WEEKLY) {
            val (weekStartMs, _) = MainViewModel.getWeekBounds(statsWeekOffset, settings.weekStartDay)
            Calendar.getInstance().apply { timeInMillis = weekStartMs }.get(Calendar.YEAR)
        } else {
            selectedMonthCal.get(Calendar.YEAR)
        }
    }

    fun triggerExcelExport() {
        scope.launch {
            viewModel.exportExcelCsv().onSuccess { uri ->
                val msg = if (viewModel.lastExportSavedToDownloads) {
                    "Exported CSV to Downloads!"
                } else {
                    "Exported CSV (ready to share)"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                val share = viewModel.buildShareIntent(uri, "text/csv", "Money Manager Export")
                runCatching { context.startActivity(Intent.createChooser(share, "Export Excel CSV")) }
            }.onFailure { err ->
                Toast.makeText(context, "Export failed: ${err.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun triggerJsonBackup() {
        scope.launch {
            viewModel.exportBackupJson().onSuccess { uri ->
                val msg = if (viewModel.lastExportSavedToDownloads) {
                    "Backup saved to Downloads!"
                } else {
                    "Backup created (ready to share)"
                }
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                val share = viewModel.buildShareIntent(uri, "application/json", "Money Manager Backup")
                runCatching { context.startActivity(Intent.createChooser(share, "Share Backup File")) }
            }.onFailure { err ->
                Toast.makeText(context, "Backup failed: ${err.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        containerColor = colors.canvasBg,
        bottomBar = {
            MoneyBottomNavBar(
                selectedTab = selectedBottomTab,
                onSelectTab = viewModel::selectBottomTab
            )
        },
        floatingActionButton = {
            val fabMode = when {
                selectedBottomTab != BottomNavTab.TRANS -> 0
                selectedTransTab == TransSubTab.NOTE -> 2
                else -> 1
            }
            AnimatedContent(
                targetState = fabMode,
                transitionSpec = {
                    (scaleIn(initialScale = 0.6f, animationSpec = MoneyMotion.SnapFloat) + fadeIn(tween(100)))
                        .togetherWith(scaleOut(targetScale = 0.6f, animationSpec = MoneyMotion.SnapFloat) + fadeOut(tween(80)))
                },
                label = "TransFabMorph"
            ) { mode ->
                when (mode) {
                    2 -> Surface(
                        shape = CircleShape,
                        color = colors.surfaceBg,
                        border = BorderStroke(1.2.dp, colors.accent),
                        shadowElevation = 4.dp,
                        onClick = {
                            editingNote = null
                            isNoteEditorOpen = true
                        },
                        modifier = Modifier
                            .size(52.dp)
                            .pressBounce(0.92f)
                    ) {
                        Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Add Note",
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    1 -> FloatingActionButton(
                        onClick = { viewModel.openNewTransaction(TransactionType.EXPENSE) },
                        shape = CircleShape,
                        containerColor = colors.accent,
                        contentColor = Color.White,
                        elevation = FloatingActionButtonDefaults.elevation(4.dp, 6.dp),
                        modifier = Modifier
                            .size(54.dp)
                            .pressBounce(0.92f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Add Transaction",
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    else -> Box(modifier = Modifier.size(0.dp))
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .background(colors.canvasBg)
        ) {
            AnimatedContent(
                targetState = selectedBottomTab,
                transitionSpec = {
                    (fadeIn(MoneyMotion.Tween180) + scaleIn(initialScale = 0.96f, animationSpec = MoneyMotion.GlideFloat))
                        .togetherWith(fadeOut(tween(120)))
                },
                label = "BottomTabContent"
            ) { bottomTab ->
                when (bottomTab) {
                    BottomNavTab.TRANS -> {
                        val transSlideKey = PeriodSlideKey(
                            group = 0,
                            period = monthPeriodOrder,
                            sub = selectedTransTab.ordinal
                        )
                        Column(modifier = Modifier.fillMaxSize()) {
                            val dailyTxIds = remember(dailyGroups) {
                                dailyGroups.flatMap { group -> group.transactions.map { it.transaction.id } }
                            }
                            val isAllDailySelected = dailyTxIds.isNotEmpty() && dailyTxIds.all { it in multiSelectIds }

                            TransTopBar(
                                periodTitle = transHeaderTitle,
                                isFilterActive = filter.isActive,
                                multiSelectCount = multiSelectIds.size,
                                isAllSelected = isAllDailySelected,
                                showSelectAllAction = selectedTransTab == TransSubTab.DAILY && dailyTxIds.isNotEmpty(),
                                onPrevPeriod = viewModel::previousPeriod,
                                onNextPeriod = viewModel::nextPeriod,
                                onTitleClick = { showMonthPicker = true },
                                onBookmarksClick = { showBookmarksDialog = true },
                                onSearchClick = { showSearchScreen = true },
                                onFilterClick = { showFilterDialog = true },
                                onSelectAll = { viewModel.selectAllMulti(dailyTxIds) },
                                onClearMultiSelect = viewModel::clearMultiSelect,
                                onDeleteSelected = {
                                    if (multiSelectIds.isNotEmpty()) showMultiDeleteConfirm = true
                                }
                            )
                            TransSubTabBar(
                                selectedTab = selectedTransTab,
                                onSelectTab = viewModel::selectTransTab
                            )
                            AnimatedVisibility(visible = selectedTransTab != TransSubTab.NOTE) {
                                PeriodSummaryBar(
                                    summary = transPeriodSummary,
                                    settings = settings
                                )
                            }
                            PeriodSlideContainer(
                                targetKey = transSlideKey,
                                onSwipeLeft = viewModel::nextPeriod,
                                onSwipeRight = viewModel::previousPeriod,
                                modifier = Modifier.weight(1f)
                            ) { renderedKey ->
                                val isActive = renderedKey == transSlideKey
                                val snapDaily = rememberActiveSnapshot(isActive, dailyGroups)
                                val snapCalendar = rememberActiveSnapshot(isActive, calendarCells)
                                val snapMonthly = rememberActiveSnapshot(isActive, monthlyBreakdown)
                                val snapTotal = rememberActiveSnapshot(isActive, totalOverviewData)
                                val snapNotes = rememberActiveSnapshot(isActive, allNotes)
                                when (TransSubTab.entries[renderedKey.sub]) {
                                    TransSubTab.DAILY -> DailyScreen(
                                        dailyGroups = snapDaily,
                                        settings = settings,
                                        multiSelectIds = multiSelectIds,
                                        onTransactionClick = { item ->
                                            if (multiSelectIds.isNotEmpty()) {
                                                viewModel.toggleMultiSelect(item.transaction.id)
                                            } else {
                                                viewModel.openEditTransaction(item)
                                            }
                                        },
                                        onTransactionLongClick = { item ->
                                            viewModel.toggleMultiSelect(item.transaction.id)
                                        },
                                        onDateHeaderClick = { group ->
                                            if (multiSelectIds.isEmpty()) {
                                                viewModel.openNewTransaction(
                                                    type = TransactionType.EXPENSE,
                                                    timestamp = MainViewModel.combineDateWithCurrentTime(group.dayTimestamp)
                                                )
                                            } else {
                                                viewModel.toggleDateMultiSelect(group.transactions.map { it.transaction.id })
                                            }
                                        },
                                        onDateHeaderLongClick = { group ->
                                            viewModel.toggleDateMultiSelect(group.transactions.map { it.transaction.id })
                                        },
                                        pendingSmsCount = pendingTransactions.size,
                                        onOpenPendingReviews = { showPendingSmsDialog = true }
                                    )
                                    TransSubTab.CALENDAR -> CalendarScreen(
                                        cells = snapCalendar,
                                        settings = settings,
                                        onDayClick = { viewModel.selectCalendarDay(it) }
                                    )
                                    TransSubTab.MONTHLY -> MonthlyScreen(
                                        months = snapMonthly,
                                        settings = settings,
                                        onJumpToDailyMonth = { y, m ->
                                            viewModel.jumpToMonthYear(y, m)
                                            viewModel.selectTransTab(TransSubTab.DAILY)
                                        }
                                    )
                                    TransSubTab.TOTAL -> TotalScreen(
                                        data = snapTotal,
                                        settings = settings,
                                        categories = categories,
                                        budgets = allBudgets,
                                        onSaveBudget = { catId, amt -> viewModel.saveBudget(catId, amt) },
                                        onExportExcelClick = ::triggerExcelExport
                                    )
                                    TransSubTab.NOTE -> NoteScreen(
                                        notes = snapNotes,
                                        onNoteClick = { note ->
                                            editingNote = note
                                            isNoteEditorOpen = true
                                        },
                                        onDeleteNote = viewModel::deleteNote
                                    )
                                }
                            }
                        }
                    }

                    BottomNavTab.STATS -> StatsScreen(
                        periodLabel = statsPeriodLabel,
                        periodOrderKey = PeriodSlideKey(
                            group = statsPeriodMode.ordinal,
                            period = statsPeriodOrder,
                            sub = statsSelectedType.ordinal
                        ),
                        periodMode = statsPeriodMode,
                        selectedType = statsSelectedType,
                        totalIncome = statsTotalIncome,
                        totalExpense = statsTotalExpense,
                        breakdown = statsBreakdown,
                        allTransactions = allTransactions,
                        selectedYear = statsActiveYear,
                        settings = settings,
                        onPrevPeriod = viewModel::previousPeriod,
                        onNextPeriod = viewModel::nextPeriod,
                        onTitleClick = { showMonthPicker = true },
                        onSelectPeriodMode = viewModel::setStatsPeriodMode,
                        onSelectType = viewModel::setStatsSelectedType,
                        onEditTransaction = viewModel::openEditTransaction
                    )

                    BottomNavTab.ACCOUNTS -> AccountsScreen(
                        allAccounts = accounts,
                        groupSummaries = accountGroups,
                        assetsTotal = assetsTotal,
                        liabilitiesTotal = liabilitiesTotal,
                        allTransactions = allTransactions,
                        settings = settings,
                        onAddAccount = viewModel::addAccount,
                        onUpdateAccount = viewModel::updateAccount,
                        onDeleteAccount = viewModel::deleteAccount,
                        onRecalculateBalances = {
                            scope.launch {
                                val changed = viewModel.recalculateAccountBalances()
                                val msg = if (changed > 0) {
                                    "Synced $changed account balance${if (changed == 1) "" else "s"} with ledger."
                                } else {
                                    "All account balances already match your ledger."
                                }
                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onOpenNewTxForAccount = { accId, type, toId ->
                            viewModel.openNewTransaction(
                                type = type,
                                accountId = accId,
                                toAccountId = toId
                            )
                        },
                        onEditTransaction = viewModel::openEditTransaction,
                        deepLinkAccountId = openAccountIdSignal,
                        onConsumedDeepLinkAccount = onConsumedAccountIdSignal
                    )

                    BottomNavTab.MORE -> MoreScreen(
                        settings = settings,
                        settingsManager = viewModel.settingsManager,
                        accounts = accounts,
                        categories = categories,
                        budgets = allBudgets,
                        merchantRules = merchantRules,
                        onToggleAccountIgnoreSms = viewModel::setAccountIgnoreAutoSms,
                        onGoToAccounts = { viewModel.selectBottomTab(BottomNavTab.ACCOUNTS) },
                        onAddCategory = { n, icon, t, parent, colorHex -> viewModel.addCategory(n, icon, t, parent, colorHex) },
                        onUpdateCategory = viewModel::updateCategory,
                        onReorderCategories = viewModel::reorderCategories,
                        onDeleteCategory = viewModel::deleteCategory,
                        onSaveBudget = { catId, amt -> viewModel.saveBudget(catId, amt) },
                        onDeleteRule = viewModel::deleteRule,
                        onSetPasscode = viewModel::setPasscode,
                        onExportExcel = ::triggerExcelExport,
                        onExportJsonBackup = ::triggerJsonBackup,
                        onImportJsonBackup = { uri ->
                            scope.launch {
                                viewModel.importBackupJson(uri).onSuccess { count ->
                                    Toast.makeText(context, "Imported $count transactions!", Toast.LENGTH_SHORT).show()
                                }.onFailure { err ->
                                    Toast.makeText(context, "Import failed: ${err.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        onImportMmbakBackup = { uri ->
                            scope.launch {
                                viewModel.importMmbakBackup(uri).onSuccess { res ->
                                    Toast.makeText(
                                        context,
                                        "Restored ${res.transactionsImported} transactions & ${res.accountsImported} accounts (${res.currencyIso})!",
                                        Toast.LENGTH_LONG
                                    ).show()
                                    viewModel.selectBottomTab(BottomNavTab.TRANS)
                                }.onFailure { err ->
                                    Toast.makeText(context, "Restore failed: ${err.message}", Toast.LENGTH_LONG).show()
                                }
                            }
                        },
                        onResetAllData = viewModel::resetAllData,
                        pendingSmsCount = pendingTransactions.size,
                        onOpenPendingReviews = { showPendingSmsDialog = true }
                    )
                }
            }
        }
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            initialYear = selectedMonthCal.get(Calendar.YEAR),
            initialMonth = selectedMonthCal.get(Calendar.MONTH),
            onDismiss = { showMonthPicker = false },
            onSelect = { y, m ->
                if (selectedBottomTab == BottomNavTab.STATS && statsPeriodMode == StatsPeriodMode.WEEKLY) {
                    viewModel.setStatsPeriodMode(StatsPeriodMode.MONTHLY)
                }
                viewModel.jumpToMonthYear(y, m)
            }
        )
    }

    if (showFilterDialog) {
        FilterDialog(
            currentFilter = filter,
            accounts = accounts,
            categories = categories,
            onDismiss = { showFilterDialog = false },
            onApply = viewModel::updateFilter
        )
    }

    if (showBookmarksDialog) {
        BookmarksDialog(
            bookmarked = bookmarkedTransactions,
            settings = settings,
            onDismiss = { showBookmarksDialog = false },
            onUseTemplate = { template -> viewModel.openDuplicateTransaction(template) },
            onEditTransaction = { item -> viewModel.openEditTransaction(item) }
        )
    }

    if (showPendingSmsDialog) {
        PendingSmsReviewsDialog(
            pending = pendingTransactions,
            settings = settings,
            onDismiss = { showPendingSmsDialog = false },
            onReview = { item -> viewModel.openEditTransaction(item) },
            onIgnore = { item -> viewModel.ignorePendingSms(item) },
            onIgnoreOnce = { item -> viewModel.ignorePendingSmsOnce(item) }
        )
    }

    if (showMultiDeleteConfirm && multiSelectIds.isNotEmpty()) {
        val selectedItems = allTransactions.filter { it.transaction.id in multiSelectIds }
        val incomeSum = selectedItems.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amount }
        val expenseSum = selectedItems.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amount }
        val transferSum = selectedItems.filter { it.transaction.type == TransactionType.TRANSFER }.sumOf { it.transaction.amount }
        val transferFeeSum = selectedItems.filter { it.transaction.type == TransactionType.TRANSFER }.sumOf { it.transaction.feeAmount }
        val summaryParts = buildList {
            if (incomeSum > 0.0) add("Income ${MainViewModel.formatMoney(incomeSum, settings)}")
            if (expenseSum > 0.0) add("Expense ${MainViewModel.formatMoney(expenseSum, settings)}")
            if (transferSum > 0.0 || transferFeeSum > 0.0) {
                val feePart = if (transferFeeSum > 0.0) " + Fee ${MainViewModel.formatMoney(transferFeeSum, settings)}" else ""
                add("Transfer ${MainViewModel.formatMoney(transferSum, settings)}$feePart")
            }
        }
        val summaryText = if (summaryParts.isNotEmpty()) " (${summaryParts.joinToString(", ")})" else ""
        val count = multiSelectIds.size
        AlertDialog(
            onDismissRequest = { showMultiDeleteConfirm = false },
            containerColor = colors.surfaceBg,
            titleContentColor = colors.textPrimary,
            textContentColor = colors.textMedium,
            title = {
                Text(
                    text = "Delete $count Transaction${if (count == 1) "" else "s"}?",
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete the selected $count entr${if (count == 1) "y" else "ies"}$summaryText? Account balances will be updated automatically."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteSelectedTransactions()
                        showMultiDeleteConfirm = false
                    }
                ) {
                    Text("Delete", color = colors.expenseColor, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showMultiDeleteConfirm = false }) {
                    Text("Cancel", color = colors.textStrong)
                }
            }
        )
    }

    selectedCalendarDay?.let { cell ->
        CalendarDayDetailDialog(
            cell = cell,
            settings = settings,
            onDismiss = { viewModel.selectCalendarDay(null) },
            onAddTransactionForDay = { ts -> viewModel.openNewTransaction(TransactionType.EXPENSE, timestamp = ts) },
            onEditTransaction = { item -> viewModel.openEditTransaction(item) }
        )
    }

    if (isNoteEditorOpen) {
        NoteEditorDialog(
            existingNote = editingNote,
            onDismiss = { isNoteEditorOpen = false },
            onSave = viewModel::saveNote
        )
    }

    AnimatedVisibility(
        visible = showSearchScreen,
        enter = slideInVertically(MoneyMotion.GlideInt) { it / 5 } + fadeIn(MoneyMotion.Tween220),
        exit = slideOutVertically(MoneyMotion.GlideInt) { it / 6 } + fadeOut(MoneyMotion.Tween140)
    ) {
        BackHandler(enabled = showSearchScreen) {
            showSearchScreen = false
        }
        SearchScreen(
            allTransactions = allTransactions,
            accounts = accounts,
            categories = categories,
            settings = settings,
            onClose = { showSearchScreen = false },
            onEditTransaction = { item -> viewModel.openEditTransaction(item) }
        )
    }

    val snapEditingTx = rememberActiveSnapshot(isEntryOpen, editingTx)
    val snapInitType = rememberActiveSnapshot(isEntryOpen, entryInitType)
    val snapInitTs = rememberActiveSnapshot(isEntryOpen, entryInitTs)
    val snapInitAccId = rememberActiveSnapshot(isEntryOpen, entryInitAccId)
    val snapInitToAccId = rememberActiveSnapshot(isEntryOpen, entryInitToAccId)

    AnimatedVisibility(
        visible = isEntryOpen,
        enter = slideInVertically(MoneyMotion.GlideInt) { it / 5 } + fadeIn(MoneyMotion.Tween220),
        exit = slideOutVertically(MoneyMotion.GlideInt) { it / 6 } + fadeOut(MoneyMotion.Tween140)
    ) {
        BackHandler(enabled = isEntryOpen) {
            viewModel.closeEntryScreen()
        }
        key(snapEditingTx?.transaction?.id, snapInitType, snapInitTs, snapInitAccId, snapInitToAccId) {
            val isPendingSms = snapEditingTx?.transaction?.let { !it.isConfirmed && it.isAutoDetected } == true
            val pendingParsed = remember(snapEditingTx?.transaction?.id, isPendingSms) {
                val raw = snapEditingTx?.transaction?.smsRaw?.takeIf { isPendingSms && it.isNotBlank() }
                if (raw != null) SmsParser.parse(raw, snapEditingTx?.transaction?.smsSender ?: "") else null
            }
            TransactionEntryScreen(
                existing = snapEditingTx,
                initialType = snapInitType,
                initialTimestamp = snapInitTs,
                initialAccountId = snapInitAccId,
                initialToAccountId = snapInitToAccId,
                accounts = accounts,
                categories = categories,
                tags = allTags,
                recentNotes = recentNotes,
                settings = settings,
                onSelectCurrency = viewModel::setCurrency,
                onAddCategory = { n, icon, t, parent, colorHex -> viewModel.addCategory(n, icon, t, parent, colorHex) },
                onUpdateCategory = viewModel::updateCategory,
                onReorderCategories = viewModel::reorderCategories,
                onDeleteCategory = viewModel::deleteCategory,
                onAddTag = viewModel::addTag,
                onSave = { ex, t, amt, accId, toId, catId, sub, fee, n, desc, tgs, photo, rep, inst, bm, ts, splitSpec ->
                    viewModel.saveTransaction(ex, t, amt, accId, toId, catId, sub, fee, n, desc, tgs, photo, rep, inst, bm, ts, splitSpec)
                },
                onDelete = viewModel::deleteTransaction,
                onDuplicate = { item -> viewModel.openDuplicateTransaction(item) },
                onDismiss = viewModel::closeEntryScreen,
                isSmsReview = isPendingSms,
                smsMerchant = snapEditingTx?.transaction?.payee?.takeIf { isPendingSms },
                smsCategoryPreselected = !isPendingSms,
                smsSuffixToLink = pendingParsed?.accountSuffix,
                smsIsCard = pendingParsed?.isCard ?: false,
                onLinkSuffixToAccount = viewModel::linkAccountSuffix,
                onIgnore = if (isPendingSms && snapEditingTx != null) {
                    {
                        viewModel.ignorePendingSms(snapEditingTx)
                        viewModel.closeEntryScreen()
                    }
                } else null,
                onIgnoreOnce = if (isPendingSms && snapEditingTx != null) {
                    {
                        viewModel.ignorePendingSmsOnce(snapEditingTx)
                        viewModel.closeEntryScreen()
                    }
                } else null,
                onIgnoreAccountSuffix = if (isPendingSms && snapEditingTx != null) {
                    { suffix ->
                        viewModel.ignoreAccountSuffixFromPending(snapEditingTx, suffix)
                        viewModel.closeEntryScreen()
                    }
                } else null
            )
        }
    }
}
